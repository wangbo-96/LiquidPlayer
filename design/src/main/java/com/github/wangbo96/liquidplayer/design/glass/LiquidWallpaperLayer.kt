package com.github.wangbo96.liquidplayer.design.glass

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * 全屏全局壁纸层（Layer 0）：
 * - 默认渲染纯净无色日夜流光渐变底图与柔和环境光晕；
 * - 支持传入本地文件路径 / `content://` URI（[customWallpaperPath]）、预加载 [customWallpaperBitmap]
 *   或自定义插槽 [wallpaperContent] 作为自定义壁纸，并自动叠加柔和可读性面纱；
 * - 若传入 [wallBackdrop]，自动挂载 `Modifier.layerBackdrop(wallBackdrop)` 供上层卡片实时光学折射采样。
 */
@Composable
fun LiquidWallpaperLayer(
    modifier: Modifier = Modifier,
    isNight: Boolean = LocalIsNight.current,
    frostedForTextPage: Boolean = false,
    customWallpaperPath: String? = null,
    customWallpaperBitmap: ImageBitmap? = null,
    wallpaperContent: (@Composable () -> Unit)? = null,
    wallBackdrop: LayerBackdrop? = null,
) {
    val context = LocalContext.current
    val windowBgColor = LiquidPlayerTheme.colors.windowBackground

    val decodedWallpaper by produceState<ImageBitmap?>(
        initialValue = customWallpaperBitmap,
        key1 = customWallpaperPath,
        key2 = customWallpaperBitmap,
    ) {
        if (customWallpaperBitmap != null) {
            value = customWallpaperBitmap
            return@produceState
        }
        val path = customWallpaperPath?.takeIf { it.isNotBlank() }
        if (path == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            decodeSampledWallpaper(context = context, pathOrUri = path)
        }
    }

    val backdropModifier = if (wallBackdrop != null) {
        modifier.fillMaxSize().layerBackdrop(wallBackdrop)
    } else {
        modifier.fillMaxSize()
    }

    Box(modifier = backdropModifier.background(windowBgColor)) {
        when {
            wallpaperContent != null -> {
                wallpaperContent()
                CustomWallpaperScrim(isNight = isNight, frostedForTextPage = frostedForTextPage)
            }

            decodedWallpaper != null -> {
                Image(
                    bitmap = decodedWallpaper!!,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                CustomWallpaperScrim(isNight = isNight, frostedForTextPage = frostedForTextPage)
            }

            else -> {
                DefaultLiquidWallpaper(
                    isNight = isNight,
                    frostedForTextPage = frostedForTextPage,
                )
            }
        }
    }
}

@Composable
private fun CustomWallpaperScrim(
    isNight: Boolean,
    frostedForTextPage: Boolean,
) {
    val veilColor = when {
        isNight && frostedForTextPage -> Color(0x660B0E14)
        isNight -> Color(0x4D0B0E14)
        frostedForTextPage -> Color(0x52F5F7FA)
        else -> Color(0x30FFFFFF)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(veilColor),
    )
}

/**
 * 在后台线程安全降采样解码用户自定义壁纸，避免超大图片引发内存溢出。
 */
private fun decodeSampledWallpaper(
    context: Context,
    pathOrUri: String,
    maxDimensionPx: Int = 1920,
): ImageBitmap? {
    return runCatching {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openWallpaperStream(context, pathOrUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (rawW / sampleSize > maxDimensionPx || rawH / sampleSize > maxDimensionPx) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        openWallpaperStream(context, pathOrUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)?.asImageBitmap()
        }
    }.getOrNull()
}

private fun openWallpaperStream(context: Context, pathOrUri: String) =
    if (pathOrUri.startsWith("content://") || pathOrUri.startsWith("file://")) {
        context.contentResolver.openInputStream(Uri.parse(pathOrUri))
    } else {
        val file = File(pathOrUri)
        if (file.exists() && file.canRead()) file.inputStream() else null
    }

@Composable
private fun DefaultLiquidWallpaper(
    isNight: Boolean,
    frostedForTextPage: Boolean,
) {
    // 日夜纯净流光渐变底图（浅色冰晶雾白 / 暗夜深邃墨蓝）
    val paletteColors = remember(isNight) {
        if (isNight) {
            listOf(Color(0xFF101520), Color(0xFF182030), Color(0xFF0A0D13))
        } else {
            listOf(Color(0xFFE3EAF4), Color(0xFFF5F8FC), Color(0xFFDAE2EE))
        }
    }
    val topGlowColor = remember(isNight) {
        if (isNight) Color(0x38CBD5E1) else Color(0xB8FFFFFF)
    }
    val midAccentGlowColor = remember(isNight) {
        if (isNight) Color(0x20E2E8F0) else Color(0x52FFFFFF)
    }
    val bottomGlowColor = remember(isNight) {
        if (isNight) Color(0x2E94A3B8) else Color(0x58C5D2E6)
    }
    val textVeilColor = if (isNight) Color(0x2E0B0E14) else Color(0x38FFFFFF)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        drawRect(
            brush = Brush.linearGradient(
                colors = paletteColors,
                start = Offset.Zero,
                end = Offset(w, h),
            )
        )

        val radius = max(w, h) * 0.62f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(topGlowColor, Color.Transparent),
                center = Offset(w * 0.18f, h * 0.14f),
                radius = radius,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(midAccentGlowColor, Color.Transparent),
                center = Offset(w * 0.78f, h * 0.28f),
                radius = radius * 0.78f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(bottomGlowColor, Color.Transparent),
                center = Offset(w * 0.85f, h * 0.82f),
                radius = radius,
            )
        )

        if (frostedForTextPage) {
            drawRect(color = textVeilColor)
        }
    }
}

/**
 * 标准三层 Backdrop 液态玻璃根容器：
 * - Layer 0：全局壁纸层（挂载 `wallBackdrop`，供页面卡片独立采样壁纸）；
 * - Layer 1：页面内容层（与壁纸共同包裹进 `contentBackdrop`，供上层悬浮 Chrome 与浮层实时光学折射）；
 * - Layer 2/3：[overlay] 浮层插槽（底部导航栏、迷你播放条、Toast、模态弹窗），直接通过
 *   [LocalWallBackdrop] 与 [LocalContentBackdrop] 读取采样源，彻底杜绝自采样递归。
 */
@Composable
fun LiquidBackdropContainer(
    modifier: Modifier = Modifier,
    frostedForTextPage: Boolean = false,
    customWallpaperPath: String? = null,
    customWallpaperBitmap: ImageBitmap? = null,
    wallpaperContent: (@Composable () -> Unit)? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val usesRealtimeBackdrop = LocalGlassRenderTier.current.usesRealtimeBackdrop
    val wallLayerBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null
    val contentLayerBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null

    val providedWallBackdrop = wallLayerBackdrop ?: emptyBackdrop()
    val providedContentBackdrop = contentLayerBackdrop ?: emptyBackdrop()

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 0 + Layer 1：content() 位于 contentLayerBackdrop 录制子树内，
        // 将其 LocalContentBackdrop 收敛为已录制完成的 wallBackdrop，彻底杜绝自采样递归
        CompositionLocalProvider(
            LocalWallBackdrop provides providedWallBackdrop,
            LocalContentBackdrop provides providedWallBackdrop,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (contentLayerBackdrop != null) {
                            Modifier.layerBackdrop(contentLayerBackdrop)
                        } else {
                            Modifier
                        }
                    ),
            ) {
                LiquidWallpaperLayer(
                    frostedForTextPage = frostedForTextPage,
                    customWallpaperPath = customWallpaperPath,
                    customWallpaperBitmap = customWallpaperBitmap,
                    wallpaperContent = wallpaperContent,
                    wallBackdrop = wallLayerBackdrop,
                )
                content()
            }
        }

        // Layer 2 & Layer 3：悬浮底栏、Toast 与模态弹窗，安全采样完整 contentBackdrop
        CompositionLocalProvider(
            LocalWallBackdrop provides providedWallBackdrop,
            LocalContentBackdrop provides providedContentBackdrop,
        ) {
            overlay()
        }
    }
}
