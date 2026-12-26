package com.github.wangbo96.liquidplayer.player

import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.model.AspectRatioMode
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlin.math.roundToInt

/**
 * 决定当前视频画面应使用 TextureView 还是 SurfaceView：
 * 1. 当启用了水平镜像、双指缩放或平移时，强制选用 TextureView（SurfaceView 硬件打孔层在多数安卓设备上不支持镜像翻转与自由变换）；
 * 2. 若用户显式开启“极致省电渲染视图”，回退为低功耗 SurfaceView；
 * 3. 其余场景按液态玻璃档位自适应：FullRefraction 启用 TextureView 配合 layerBackdrop，
 *    常规状态下提供动态视频透镜折射，开启无障碍“降低透明度”时提供真实的 32dp 重度磨砂视频背景柔光；
 *    Lightweight / Off 使用低功耗 SurfaceView。
 */
fun shouldUseTextureViewSurface(
    glassRenderTier: GlassRenderTier,
    preferPowerSavingSurface: Boolean,
    transform: VideoTransformState,
    @Suppress("UNUSED_PARAMETER")
    reduceTransparency: Boolean = false,
): Boolean {
    if (transform.hasActiveTransform) {
        return true
    }
    if (preferPowerSavingSurface) {
        return false
    }
    return glassRenderTier.usesRealtimeBackdrop
}

/**
 * 根据容器尺寸、视频原始宽高比及 [AspectRatioMode] 计算视频视图的目标像素尺寸。
 * 设为纯函数便于 JVM 单元测试直接核验六种画面比例。
 */
fun computeVideoViewportSize(
    containerWidthPx: Int,
    containerHeightPx: Int,
    videoWidth: Int,
    videoHeight: Int,
    pixelWidthHeightRatio: Float,
    aspectRatioMode: AspectRatioMode,
): Pair<Int, Int> {
    if (containerWidthPx <= 0 || containerHeightPx <= 0) {
        return 0 to 0
    }

    if (aspectRatioMode == AspectRatioMode.Stretch) {
        return containerWidthPx to containerHeightPx
    }

    val safePixelRatio = if (pixelWidthHeightRatio > 0f) pixelWidthHeightRatio else 1.0f
    val intrinsicWidth = if (videoWidth > 0) (videoWidth * safePixelRatio) else 0f
    val intrinsicHeight = if (videoHeight > 0) videoHeight.toFloat() else 0f

    if (aspectRatioMode == AspectRatioMode.Original && intrinsicWidth > 0f && intrinsicHeight > 0f) {
        return intrinsicWidth.roundToInt().coerceAtLeast(1) to intrinsicHeight.roundToInt().coerceAtLeast(1)
    }

    val targetRatio = when (aspectRatioMode) {
        AspectRatioMode.Ratio16x9 -> 16f / 9f
        AspectRatioMode.Ratio4x3 -> 4f / 3f
        else -> {
            if (intrinsicWidth > 0f && intrinsicHeight > 0f) {
                intrinsicWidth / intrinsicHeight
            } else {
                containerWidthPx.toFloat() / containerHeightPx.toFloat()
            }
        }
    }

    val containerRatio = containerWidthPx.toFloat() / containerHeightPx.toFloat()

    return when (aspectRatioMode) {
        AspectRatioMode.Fill -> {
            // 居中裁切铺满整个屏幕，不留黑边
            if (targetRatio > containerRatio) {
                val width = (containerHeightPx * targetRatio).roundToInt().coerceAtLeast(1)
                width to containerHeightPx
            } else {
                val height = (containerWidthPx / targetRatio).roundToInt().coerceAtLeast(1)
                containerWidthPx to height
            }
        }

        else -> {
            // Fit / Ratio16x9 / Ratio4x3（以及未知尺寸下的 Original 回退）：完整显示画面，保持比例
            if (targetRatio > containerRatio) {
                val height = (containerWidthPx / targetRatio).roundToInt().coerceAtLeast(1)
                containerWidthPx to height
            } else {
                val width = (containerHeightPx * targetRatio).roundToInt().coerceAtLeast(1)
                width to containerHeightPx
            }
        }
    }
}

/**
 * 自适应液态玻璃视频承载视图：
 * - FullRefraction 档位下使用 TextureView + `layerBackdrop`，让播放页液态玻璃控制条实时折射运动中的视频光影；
 * - Lightweight / Off 或省电模式下使用 SurfaceView（HWC 硬件直出，更省电）；
 * - 完整支持适应/填充/拉伸/原始/16:9/4:3 画面比例、水平镜像翻转、双指缩放与平移，并回传活跃视图引用用于截帧。
 */
@Composable
fun VideoPlayerSurface(
    controller: LiquidPlayerController,
    modifier: Modifier = Modifier,
    glassRenderTier: GlassRenderTier = LocalGlassRenderTier.current,
    preferPowerSavingSurface: Boolean = false,
    aspectRatioMode: AspectRatioMode = AspectRatioMode.Fit,
    transform: VideoTransformState = VideoTransformState(),
    videoBackdrop: LayerBackdrop? = null,
    onTextureViewChanged: (TextureView?) -> Unit = {},
    onSurfaceViewChanged: (SurfaceView?) -> Unit = {},
) {
    val playerState by controller.state.collectAsState()
    val reduceTransparency = LocalLiquidAccessibility.current.reduceTransparency
    val useTextureView = shouldUseTextureViewSurface(
        glassRenderTier = glassRenderTier,
        preferPowerSavingSurface = preferPowerSavingSurface,
        transform = transform,
        reduceTransparency = reduceTransparency,
    )

    // 仅在 TextureView 模式下接入 layerBackdrop，避免对硬件打孔 SurfaceView 做无效离屏采样
    val backdropModifier = if (videoBackdrop != null && useTextureView) {
        Modifier.layerBackdrop(videoBackdrop)
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
            .then(backdropModifier),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val (targetWidthPx, targetHeightPx) = computeVideoViewportSize(
            containerWidthPx = constraints.maxWidth,
            containerHeightPx = constraints.maxHeight,
            videoWidth = playerState.videoWidth,
            videoHeight = playerState.videoHeight,
            pixelWidthHeightRatio = playerState.pixelWidthHeightRatio,
            aspectRatioMode = aspectRatioMode,
        )

        val targetWidthDp = with(density) { targetWidthPx.toDp() }
        val targetHeightDp = with(density) { targetHeightPx.toDp() }

        val videoModifier = Modifier
            .size(width = targetWidthDp, height = targetHeightDp)
            .graphicsLayer {
                val mirrorFactor = if (transform.isMirrored) -1f else 1f
                scaleX = transform.scale * mirrorFactor
                scaleY = transform.scale
                translationX = transform.translationX
                translationY = transform.translationY
            }

        // 使用 key(useTextureView) 确保视图类型切换时先完整卸载旧 Surface，再绑定新 Surface
        key(useTextureView) {
            if (useTextureView) {
                var boundTextureView by remember { mutableStateOf<TextureView?>(null) }

                DisposableEffect(controller) {
                    onDispose {
                        boundTextureView?.let { view ->
                            controller.detachTextureView(view)
                        }
                        boundTextureView = null
                        onTextureViewChanged(null)
                    }
                }

                Box(modifier = videoModifier) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            TextureView(context).apply {
                                isOpaque = true
                                keepScreenOn = true
                                boundTextureView = this
                                controller.attachTextureView(this)
                                onTextureViewChanged(this)
                                onSurfaceViewChanged(null)
                            }
                        },
                        update = { view ->
                            if (boundTextureView !== view) {
                                boundTextureView = view
                                controller.attachTextureView(view)
                                onTextureViewChanged(view)
                            }
                        },
                        onRelease = { view ->
                            controller.detachTextureView(view)
                            if (boundTextureView === view) {
                                boundTextureView = null
                            }
                            onTextureViewChanged(null)
                        },
                    )
                }
            } else {
                var boundSurfaceView by remember { mutableStateOf<SurfaceView?>(null) }

                DisposableEffect(controller) {
                    onDispose {
                        boundSurfaceView?.let { view ->
                            controller.detachSurfaceView(view)
                        }
                        boundSurfaceView = null
                        onSurfaceViewChanged(null)
                    }
                }

                Box(modifier = videoModifier) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            SurfaceView(context).apply {
                                keepScreenOn = true
                                boundSurfaceView = this
                                controller.attachSurfaceView(this)
                                onSurfaceViewChanged(this)
                                onTextureViewChanged(null)
                            }
                        },
                        update = { view ->
                            if (boundSurfaceView !== view) {
                                boundSurfaceView = view
                                controller.attachSurfaceView(view)
                                onSurfaceViewChanged(view)
                            }
                        },
                        onRelease = { view ->
                            controller.detachSurfaceView(view)
                            if (boundSurfaceView === view) {
                                boundSurfaceView = null
                            }
                            onSurfaceViewChanged(null)
                        },
                    )
                }
            }
        }
    }
}
