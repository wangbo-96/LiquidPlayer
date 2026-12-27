package com.github.wangbo96.liquidplayer.design.glass

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal const val DROPLET_LENS_REFRACTION_HEIGHT_DP = 13.5f
internal const val DROPLET_LENS_REFRACTION_AMOUNT_DP = 10.5f

/**
 * 基于 `LensKt` 的精确 AGSL 曲面折射公式 `s_sample(s) = s + circleMap(1 - s / H) * A`，
 * 计算距水滴外轮廓法向深度 [inwardDistanceDp] 处的向内采样坐标（单位 dp）：
 * - 当 `H = 13.5dp, A = 10.5dp` 时：`s_sample(0) = 10.5dp` 捕捉纤薄明亮的液滴外唇弯月面折光；
 *   `min(s_sample) ≈ 6.90dp << 9-10dp` 留出约 `6.5-8.5dp` 宽的清透外壁斜切带透出栏外背景，
 *   并在 `s ≈ 8.2-9.3dp` 清晰穿越导航栏上下左右半圆外边框，使导航栏边框在水滴内完整锐利可见且柔和内弯（1:1 图二）。
 */
internal fun evaluateDropletLensInwardSampleDp(
    inwardDistanceDp: Float,
    refractionHeightDp: Float = DROPLET_LENS_REFRACTION_HEIGHT_DP,
    refractionAmountDp: Float = DROPLET_LENS_REFRACTION_AMOUNT_DP,
): Float {
    val s = inwardDistanceDp.coerceAtLeast(0f)
    if (refractionHeightDp <= 0f || s >= refractionHeightDp) return s
    val x = (1f - s / refractionHeightDp).coerceIn(0f, 1f)
    val circleMap = 1f - sqrt((1f - x * x).coerceAtLeast(0f))
    return s + circleMap * refractionAmountDp
}

/**
 * 底部导航栏液滴/放大透镜指示器几何快照（纯函数计算结果，便于 JVM 单元测试校验）：
 * - 静止态（`liftFactor = 0f`）：遵循 *Avoid Glass-on-Glass*，高度为 `trackHeight - restInsetVertical * 2`（如 `58dp - 10dp = 48dp`），
 *   宽度等于单槽 `slotWidth`，不挂载二层折射透镜，仅绘制安静极薄内部胶囊底衬；
 * - 按压 / 拖拽 / 跨页滑行态（`liftFactor = 1f`，`allowOversizedLift = true`）：1:1 对齐 iOS 26 Apple Music 越界晶莹水滴（高度 `trackHeight + 20dp`，
 *   在 `58dp` 底栏上达 **`78dp`，上下各越出底栏 `10dp`**；宽度丰满扩张至 `max(1.35x slotWidth, slotWidth + 26dp)`，首尾页签左右越出底栏圆弧端头约 **`8-9.5dp`**）！
 */
@Immutable
internal data class DropletLensGeometry(
    val widthPx: Float,
    val heightPx: Float,
    val leftPx: Float,
    val topPx: Float,
    val rightPx: Float,
    val bottomPx: Float,
    val cornerRadiusPx: Float,
)

internal fun computeDropletLensGeometry(
    trackWidthPx: Float,
    trackHeightPx: Float,
    centerX: Float,
    slotWidthPx: Float,
    liftFactor: Float,
    density: Float,
    restInsetVerticalDp: Float = 5f,
    maxCornerRadiusDp: Float = 24f,
    velocityNorm: Float = 0f,
    allowOversizedLift: Boolean = true,
): DropletLensGeometry {
    val lift = liftFactor.coerceIn(0f, 1f)
    val restHeight = (trackHeightPx - density * restInsetVerticalDp * 2f).coerceAtLeast(density * 20f)
    val liftedHeight = if (allowOversizedLift) {
        trackHeightPx + density * 20f
    } else {
        (trackHeightPx - density * 3f).coerceAtLeast(restHeight)
    }
    val curHeight = lerpFloat(restHeight, liftedHeight, lift)

    val targetLiftedWidth = if (allowOversizedLift) {
        val basePlumpWidth = max(slotWidthPx * 1.38f, slotWidthPx + density * 28f)
            .coerceAtMost((trackWidthPx + density * 12f).coerceAtLeast(slotWidthPx))
        val velocityStretch = 1f + 0.04f * abs(velocityNorm).coerceIn(0f, 1f)
        basePlumpWidth * velocityStretch
    } else {
        slotWidthPx * 1.04f
    }
    val curWidth = lerpFloat(slotWidthPx, targetLiftedWidth, lift)
    val halfW = curWidth * 0.5f

    val edgeClamp = if (allowOversizedLift) {
        lerpFloat(density * 2.5f, -density * 10f, lift)
    } else {
        density * 2.5f
    }
    val minLeft = edgeClamp
    val maxRight = (trackWidthPx - edgeClamp).coerceAtLeast(minLeft + curWidth)
    val clampedLeft = (centerX - halfW).coerceIn(minLeft, (maxRight - curWidth).coerceAtLeast(minLeft))
    val clampedRight = clampedLeft + curWidth
    val top = (trackHeightPx - curHeight) * 0.5f
    val bottom = top + curHeight

    val restRadius = min(restHeight * 0.5f, density * maxCornerRadiusDp)
    val liftedRadius = min(curWidth, curHeight) * 0.5f
    val radius = lerpFloat(restRadius, liftedRadius, lift)

    return DropletLensGeometry(
        widthPx = curWidth,
        heightPx = curHeight,
        leftPx = clampedLeft,
        topPx = top,
        rightPx = clampedRight,
        bottomPx = bottom,
        cornerRadiusPx = radius,
    )
}

/**
 * 1:1 iOS 26 底部页签液态放大透镜状态机（`01:25` 安静内胶囊 <-> `02:11` / `07:21` 越界放大凸透镜）：
 * - 静止态（`liftFactor == 0f`）：不挂载二层透镜（零 Glass-on-Glass），绘制安静轻薄填充胶囊；
 * - 按压 / 拖拽 / 跨页切换（`liftFactor -> 1f`）：浮起并膨胀为越界透明放大凸透镜（高 `trackHeight + 12dp`、宽 `1.22x-1.28x slotWidth`），
 *   抵达目标槽位后平滑沉降收敛回安静轻薄内胶囊。
 */
@Stable
class LiquidDropletState(
    internal val density: Float,
    restInsetVerticalDp: Float = 5f,
    maxCornerRadiusDp: Float = 24f,
) {
    var restInsetVerticalDp by mutableFloatStateOf(restInsetVerticalDp)
    var maxCornerRadiusDp by mutableFloatStateOf(maxCornerRadiusDp)
    var allowOversizedLift by mutableStateOf(true)

    private enum class MotionMode {
        Idle,
        RollingTransition,
        SpreadOnly,
        Dragging,
        Pressing,
    }

    var initialized by mutableStateOf(false)
        private set
    var currentCenterX by mutableFloatStateOf(0f)
        private set
    var currentWidth by mutableFloatStateOf(0f)
        private set

    /**
     * 浮起放大系数（`0f` = 静止态极薄内胶囊，`1f` = 浮起越界透明放大凸透镜）。
     * 保留 `beadFactor` 属性名以兼容外部槽位 `swell` 读取。
     */
    var beadFactor by mutableFloatStateOf(0f)
        private set

    val liftFactor: Float
        get() = beadFactor

    var rollPhaseRad by mutableFloatStateOf(0f)
        private set
    var smoothedVelocityX by mutableFloatStateOf(0f)
        private set
    var isDragging by mutableStateOf(false)
        private set

    val isPressing: Boolean
        get() = motionMode == MotionMode.Pressing

    internal var trackHeightPx: Float = 0f
    internal var animatorDurationScale: Float = 1f
    internal var reduceMotionEnabled: Boolean = false
    internal var animationToken by mutableIntStateOf(0)
        private set
    internal var isAnimating by mutableStateOf(false)
        private set

    private var motionMode: MotionMode = MotionMode.Idle
    private var animStartFrameNanos: Long = 0L
    private var animDurationNanos: Long = 460_000_000L
    private var lastFrameNanos: Long = 0L
    private var animStartCenterX: Float = 0f
    private var animStartWidth: Float = 0f
    private var animStartLiftFactor: Float = 0f
    private var targetCenterX: Float = 0f
    private var targetWidth: Float = 0f

    fun snapTo(left: Float, right: Float) {
        if (right <= left) return
        val center = (left + right) * 0.5f
        val width = right - left
        currentCenterX = center
        currentWidth = width
        targetCenterX = center
        targetWidth = width
        beadFactor = 0f
        smoothedVelocityX = 0f
        isDragging = false
        motionMode = MotionMode.Idle
        animStartFrameNanos = 0L
        isAnimating = false
        initialized = true
    }

    /**
     * 启动三段 iOS 26 晶莹越界水滴滑行或原位脉冲收尾动画：
     * - 若手指长按/拖拽已抵达目标槽位且处于高浮起态（`distance < 8dp && beadFactor > 0.90f`），直接平滑沉降归零；
     * - 若为快速轻点（`beadFactor <= 0.90f`）或跨槽切换，统一冲顶至完整 `1.0f` 越界大液滴后再平滑沉降归零，保证轻点、长按、拖拽视觉尺寸 100% 一致。
     */
    fun animateTo(left: Float, right: Float) {
        if (right <= left) return
        if (!initialized || animatorDurationScale <= 0f) {
            snapTo(left, right)
            return
        }

        val newCenter = (left + right) * 0.5f
        val newWidth = right - left
        // 手势释放先行触发 animateTo 后，父级 selectedIndex 回流触发 LaunchedEffect 时保持当前收尾动画不被重置双跳
        if (isAnimating &&
            (motionMode == MotionMode.RollingTransition || motionMode == MotionMode.SpreadOnly) &&
            abs(newCenter - targetCenterX) < 0.5f &&
            abs(newWidth - targetWidth) < 0.5f
        ) {
            return
        }

        val distance = abs(newCenter - currentCenterX)

        animStartFrameNanos = 0L
        animStartCenterX = currentCenterX
        animStartWidth = currentWidth
        animStartLiftFactor = beadFactor
        targetCenterX = newCenter
        targetWidth = newWidth
        isDragging = false

        val baseDurationMs = if (reduceMotionEnabled) {
            motionMode = MotionMode.SpreadOnly
            140L
        } else if (distance < density * 8f && beadFactor > 0.90f) {
            motionMode = MotionMode.SpreadOnly
            195L
        } else if (distance < density * 8f) {
            motionMode = MotionMode.RollingTransition
            250L
        } else {
            val slotsMoved = (distance / newWidth.coerceAtLeast(1f)).coerceIn(1f, 3f)
            motionMode = MotionMode.RollingTransition
            // 对齐 iOS 26 实测切换节奏（相邻页签约 330ms，跨多槽小幅递延）
            330L + ((slotsMoved - 1f) * 45f).toLong()
        }
        val effectiveScale = animatorDurationScale.coerceIn(0.1f, 5f)
        animDurationNanos = (baseDurationMs * effectiveScale * 1_000_000f)
            .toLong()
            .coerceAtLeast(16_000_000L)
        startAnimationLoop()
    }

    /**
     * 按住横向拖动时浮起膨胀为紧跟指尖的完整 `1.0f` 越界晶莹水滴透镜。
     */
    fun dragTo(centerX: Float, slotWidth: Float, minLeft: Float, maxRight: Float) {
        if (slotWidth <= 0f) return
        val halfSlot = slotWidth * 0.36f
        val clampedCenter = centerX.coerceIn(
            minLeft + halfSlot,
            (maxRight - halfSlot).coerceAtLeast(minLeft + halfSlot),
        )

        targetCenterX = clampedCenter
        targetWidth = slotWidth
        isDragging = true
        motionMode = MotionMode.Dragging
        if (!initialized || animatorDurationScale <= 0f || reduceMotionEnabled) {
            currentCenterX = clampedCenter
            currentWidth = slotWidth
            beadFactor = if (reduceMotionEnabled) 0f else 1f
            smoothedVelocityX = 0f
            initialized = true
            if (animatorDurationScale <= 0f || reduceMotionEnabled) {
                isAnimating = false
                return
            }
        }
        startAnimationLoop()
    }

    /**
     * 按下任意页签（无论当前已选中或未选中，也无论上一轮跨页动画是否尚未结束）：
     * 立即中断旧状态，将水滴平滑滑向指尖按压槽位并同步膨胀至完整 **`1.0f`** 越界晶莹大液滴（绝不缩水停在 `0.86f`）。
     */
    fun pressAt(left: Float, right: Float) {
        if (right <= left) return
        if (!initialized) {
            snapTo(left, right)
        }
        targetCenterX = (left + right) * 0.5f
        targetWidth = right - left
        isDragging = false
        if (animatorDurationScale <= 0f || reduceMotionEnabled) {
            return
        }
        motionMode = MotionMode.Pressing
        startAnimationLoop()
    }

    /**
     * 兼容保留的原位按压接口：统一委派至 [pressAt] 冲顶至完整 `1.0f`。
     */
    fun setPressing(pressing: Boolean) {
        if (!initialized) return
        if (pressing) {
            val halfW = (if (targetWidth > 1f) targetWidth else currentWidth) * 0.5f
            pressAt(targetCenterX - halfW, targetCenterX + halfW)
        } else if (motionMode == MotionMode.Pressing) {
            animateTo(targetCenterX - targetWidth * 0.5f, targetCenterX + targetWidth * 0.5f)
        }
    }

    /**
     * 容器宽度或内边距在弹性形变期间逐帧变化（如切换至「设置」时底栏向右伸展隐藏搜索球）时调用：
     * - 静止态直接对齐新槽位，避免无端浮起透明大水滴；
     * - 动画进行态仅原地更新目标位置与宽度，不重置 `animStartFrameNanos` / `motionMode` / `beadFactor`，
     *   防止水滴透明玻璃动画卡在半空或二次冲顶抽搐。
     */
    fun retargetBounds(left: Float, right: Float) {
        if (right <= left) return
        val newCenter = (left + right) * 0.5f
        val newWidth = right - left
        if (!initialized) {
            snapTo(left, right)
            return
        }
        if (isDragging || isPressing) {
            return
        }
        if (isAnimating && (motionMode == MotionMode.RollingTransition || motionMode == MotionMode.SpreadOnly)) {
            targetCenterX = newCenter
            targetWidth = newWidth
        } else {
            snapTo(left, right)
        }
    }

    /**
     * 手势被纵向滚动或系统取消时，直接平滑沉降并滑回当前已选中槽位（不冲顶脉冲，必定收敛回 `beadFactor == 0f`）。
     */
    fun cancelToSlot(left: Float, right: Float) {
        if (right <= left) return
        if (!initialized || animatorDurationScale <= 0f || reduceMotionEnabled) {
            snapTo(left, right)
            return
        }
        animStartFrameNanos = 0L
        animStartCenterX = currentCenterX
        animStartWidth = currentWidth
        animStartLiftFactor = beadFactor
        targetCenterX = (left + right) * 0.5f
        targetWidth = right - left
        isDragging = false
        motionMode = MotionMode.SpreadOnly
        val effectiveScale = animatorDurationScale.coerceIn(0.1f, 5f)
        animDurationNanos = (230L * effectiveScale * 1_000_000f)
            .toLong()
            .coerceAtLeast(16_000_000L)
        startAnimationLoop()
    }

    internal fun cancelInteractionToRest() {
        isDragging = false
        if (targetWidth > 0f && initialized) {
            cancelToSlot(targetCenterX - targetWidth * 0.5f, targetCenterX + targetWidth * 0.5f)
            return
        }
        beadFactor = 0f
        smoothedVelocityX = 0f
        motionMode = MotionMode.Idle
        isAnimating = false
    }

    fun proximityForSlot(slotLeft: Float, slotRight: Float): Float {
        if (!initialized) return 0f
        val span = (slotRight - slotLeft).coerceAtLeast(1f)
        val slotCenter = (slotLeft + slotRight) * 0.5f
        return (1f - abs(currentCenterX - slotCenter) / span).coerceIn(0f, 1f)
    }

    internal fun computeGeometry(trackWidthPx: Float, trackHeightPx: Float): DropletLensGeometry {
        val velNorm = (smoothedVelocityX / (density * 950f)).coerceIn(-1f, 1f)
        val baseSlotW = if (targetWidth > 1f) targetWidth else currentWidth
        return computeDropletLensGeometry(
            trackWidthPx = trackWidthPx,
            trackHeightPx = trackHeightPx,
            centerX = currentCenterX,
            slotWidthPx = baseSlotW,
            liftFactor = beadFactor,
            density = density,
            restInsetVerticalDp = restInsetVerticalDp,
            maxCornerRadiusDp = maxCornerRadiusDp,
            velocityNorm = velNorm,
            allowOversizedLift = allowOversizedLift,
        )
    }

    private fun startAnimationLoop() {
        if (!isAnimating) {
            lastFrameNanos = 0L
            isAnimating = true
            animationToken++
        }
    }

    internal fun stepFrame(frameNanos: Long): Boolean {
        val dt = if (lastFrameNanos == 0L) {
            1f / 60f
        } else {
            (((frameNanos - lastFrameNanos) / 1_000_000f).coerceIn(1f, 32f)) / 1000f
        }
        lastFrameNanos = frameNanos

        val prevCenterX = currentCenterX
        var finished = false

        when (motionMode) {
            MotionMode.RollingTransition -> {
                if (animStartFrameNanos == 0L) {
                    animStartFrameNanos = frameNanos
                }
                val elapsedNanos = (frameNanos - animStartFrameNanos).coerceAtLeast(0L)
                val rawT = (elapsedNanos.toDouble() / animDurationNanos.toDouble())
                    .toFloat()
                    .coerceIn(0f, 1f)
                val totalDelta = targetCenterX - animStartCenterX

                val isShortPulse = abs(totalDelta) < density * 8f
                val liftEnd = when {
                    isShortPulse -> 0.34f
                    animStartLiftFactor > 0.7f -> 0.08f
                    else -> 0.16f
                }
                val glideEnd = if (isShortPulse) 0.46f else 0.64f

                if (rawT < liftEnd) {
                    // 第一段：对齐 iOS 26 起手节奏——透镜快速冲顶浮起的同时立即大步启动横向滑移
                    val u = rawT / liftEnd
                    val k = evaluateCubicBezierY(u, 0.28f, 0.00f, 0.16f, 1.00f)
                    beadFactor = lerpFloat(animStartLiftFactor, 1f, k)
                    currentCenterX = animStartCenterX + totalDelta * (0.22f * k)
                    currentWidth = targetWidth
                } else if (rawT < glideEnd) {
                    // 第二段：保持 100% 饱满越界凸透镜形态顺滑横越并落向目标槽位中心
                    val u = (rawT - liftEnd) / (glideEnd - liftEnd)
                    val k = evaluateCubicBezierY(u, 0.25f, 0.05f, 0.20f, 1.00f)
                    currentCenterX = lerpFloat(animStartCenterX + totalDelta * 0.22f, targetCenterX, k)
                    beadFactor = 1f
                    currentWidth = targetWidth
                } else {
                    // 第三段：抵达目标槽位后干脆柔和沉降收敛回安静轻薄内胶囊
                    val u = ((rawT - glideEnd) / (1f - glideEnd)).coerceIn(0f, 1f)
                    val settle = evaluateCubicBezierY(u, 0.22f, 1.00f, 0.36f, 1.00f)
                    currentCenterX = targetCenterX
                    beadFactor = (1f - settle).coerceIn(0f, 1f)
                    currentWidth = targetWidth
                }

                if (rawT >= 1f) {
                    currentCenterX = targetCenterX
                    currentWidth = targetWidth
                    beadFactor = 0f
                    smoothedVelocityX = 0f
                    motionMode = MotionMode.Idle
                    finished = true
                }
            }

            MotionMode.SpreadOnly -> {
                if (animStartFrameNanos == 0L) {
                    animStartFrameNanos = frameNanos
                }
                val elapsedNanos = (frameNanos - animStartFrameNanos).coerceAtLeast(0L)
                val rawT = (elapsedNanos.toDouble() / animDurationNanos.toDouble())
                    .toFloat()
                    .coerceIn(0f, 1f)
                val relax = evaluateCubicBezierY(rawT, 0.25f, 0.10f, 0.25f, 1.00f)
                currentCenterX = lerpFloat(animStartCenterX, targetCenterX, relax)
                currentWidth = lerpFloat(animStartWidth, targetWidth, relax)
                beadFactor = if (reduceMotionEnabled) 0f else lerpFloat(animStartLiftFactor, 0f, relax)

                if (rawT >= 1f) {
                    currentCenterX = targetCenterX
                    currentWidth = targetWidth
                    beadFactor = 0f
                    smoothedVelocityX = 0f
                    motionMode = MotionMode.Idle
                    finished = true
                }
            }

            MotionMode.Dragging -> {
                val followLerp = (dt * 26f).coerceAtMost(1f)
                val liftLerp = (dt * 20f).coerceAtMost(1f)
                currentCenterX += (targetCenterX - currentCenterX) * followLerp
                currentWidth = targetWidth
                beadFactor += (1f - beadFactor) * liftLerp

                if (abs(targetCenterX - currentCenterX) < 0.25f &&
                    abs(1f - beadFactor) < 0.005f
                ) {
                    currentCenterX = targetCenterX
                    beadFactor = 1f
                    smoothedVelocityX = 0f
                    finished = true
                }
            }

            MotionMode.Pressing -> {
                val followLerp = (dt * 24f).coerceAtMost(1f)
                val liftLerp = (dt * 24f).coerceAtMost(1f)
                currentCenterX += (targetCenterX - currentCenterX) * followLerp
                currentWidth = lerpFloat(currentWidth, targetWidth, followLerp)
                beadFactor += (1f - beadFactor) * liftLerp
                if (abs(targetCenterX - currentCenterX) < 0.25f &&
                    abs(targetWidth - currentWidth) < 0.25f &&
                    abs(1f - beadFactor) < 0.004f
                ) {
                    currentCenterX = targetCenterX
                    currentWidth = targetWidth
                    beadFactor = 1f
                    smoothedVelocityX = 0f
                    finished = true
                }
            }

            MotionMode.Idle -> {
                finished = true
            }
        }

        val deltaX = currentCenterX - prevCenterX
        val instantVelocityX = deltaX / dt.coerceAtLeast(0.001f)
        if (!finished) {
            smoothedVelocityX += (instantVelocityX - smoothedVelocityX) * (dt * 18f).coerceAtMost(1f)
        }

        val radius = (targetWidth * 0.5f).coerceAtLeast(12f)
        rollPhaseRad = (rollPhaseRad + deltaX / radius) % (2f * PI.toFloat())

        if (finished) {
            isAnimating = false
        }
        return !finished
    }
}

internal fun readAnimatorDurationScale(context: Context): Float {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }.getOrDefault(1f)
}

@Composable
fun rememberLiquidDropletState(
    restInsetVertical: Dp = 5.dp,
    maxCornerRadius: Dp = 24.dp,
): LiquidDropletState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current.density
    val reduceMotion = LocalLiquidAccessibility.current.reduceMotion
    val state = remember(density) {
        LiquidDropletState(
            density = density,
            restInsetVerticalDp = restInsetVertical.value,
            maxCornerRadiusDp = maxCornerRadius.value,
        ).apply {
            animatorDurationScale = readAnimatorDurationScale(context)
            reduceMotionEnabled = reduceMotion
        }
    }

    SideEffect {
        if (state.restInsetVerticalDp != restInsetVertical.value) {
            state.restInsetVerticalDp = restInsetVertical.value
        }
        if (state.maxCornerRadiusDp != maxCornerRadius.value) {
            state.maxCornerRadiusDp = maxCornerRadius.value
        }
        if (state.reduceMotionEnabled != reduceMotion) {
            state.reduceMotionEnabled = reduceMotion
        }
    }

    DisposableEffect(lifecycleOwner, context, state) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                state.animatorDurationScale = readAnimatorDurationScale(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    return state
}

/**
 * 底部页签液态指示器绘制层：
 * - 静止态（`liftFactor == 0f`）：绘制安静极薄内部胶囊底衬（浅色 `#0F172A 0.07f` + 细顶柔光 / 深色 `White 0.13f`），零嵌套玻璃；
 * - 浮起态（`liftFactor > 0f`）：平滑过渡为清透放大透镜的顶部弯月面折光弧与发丝菲涅尔高光环。
 */
@Composable
fun LiquidDropletIndicator(
    state: LiquidDropletState,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    overlayOnLens: Boolean = false,
) {
    val isNight = LocalIsNight.current
    val density = LocalDensity.current.density

    LaunchedEffect(state, state.animationToken) {
        while (state.isAnimating) {
            val keepGoing = withFrameNanos { frameNanos ->
                state.stepFrame(frameNanos)
            }
            if (!keepGoing) break
        }
    }

    val pillPath = remember { Path() }
    val rimPath = remember { Path() }
    val domePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size -> state.trackHeightPx = size.height.toFloat() },
    ) {
        // 当挂载实时水晶凸透镜（overlayOnLens = true）时彻底跳过一切雾白填充与顶部 12dp 白拱，防止遮蔽下方折射出的导航栏顶边框！
        if (overlayOnLens || !state.initialized || size.height <= 0f || state.currentWidth <= 1f) return@Canvas

        val lift = state.beadFactor.coerceIn(0f, 1f)
        val geom = state.computeGeometry(size.width, size.height)

        buildIosContinuousRoundedRectPath(
            outPath = pillPath,
            left = geom.leftPx,
            top = geom.topPx,
            right = geom.rightPx,
            bottom = geom.bottomPx,
            topLeftRadius = geom.cornerRadiusPx,
        )

        val restAlpha = if (isNight) 0.13f else 0.07f
        val fillAlpha = lerpFloat(restAlpha, if (isNight) 0.16f else 0.18f, lift)
        val fillBaseColor = if (isNight || lift > 0.25f) Color.White else Color(0xFF0F172A)

        if (fillAlpha > 0.002f) {
            drawPath(
                path = pillPath,
                color = fillBaseColor.copy(alpha = fillAlpha),
            )
        }

        // 静止态与非 AGSL 降级态微妙顶部光泽
        clipPath(pillPath) {
            val domeInsetX = min(density * 10f, geom.widthPx * 0.18f)
            val domeTop = geom.topPx + density * 1.4f
            val domeBottom = geom.topPx + min(geom.heightPx * 0.22f, density * 12f)
            if (domeBottom > domeTop && geom.widthPx > domeInsetX * 2f) {
                val sheenAlpha = if (isNight) {
                    lerpFloat(0.08f, 0.30f, lift)
                } else {
                    lerpFloat(0.22f, 0.44f, lift)
                }
                buildIosContinuousRoundedRectPath(
                    outPath = domePath,
                    left = geom.leftPx + domeInsetX,
                    top = domeTop,
                    right = geom.rightPx - domeInsetX,
                    bottom = domeBottom,
                    topLeftRadius = geom.cornerRadiusPx * 0.65f,
                )
                drawPath(
                    path = domePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = sheenAlpha),
                            Color.Transparent,
                        ),
                        startY = domeTop,
                        endY = domeBottom,
                    ),
                )
            }
        }

        // 2. 边缘描边：静止态极度克制，浮起为放大透镜时呈现清脆高光折射边
        val rimAlpha = lerpFloat(if (isNight) 0.12f else 0.14f, 0.84f, lift)
        if (rimAlpha > 0.01f && !overlayOnLens) {
            val strokeW = density * lerpFloat(0.55f, 0.95f, lift)
            val halfStroke = strokeW * 0.5f
            buildIosContinuousRoundedRectPath(
                outPath = rimPath,
                left = geom.leftPx + halfStroke,
                top = geom.topPx + halfStroke,
                right = geom.rightPx - halfStroke,
                bottom = geom.bottomPx - halfStroke,
                topLeftRadius = (geom.cornerRadiusPx - halfStroke).coerceAtLeast(2f),
            )
            drawPath(
                path = rimPath,
                brush = Brush.linearGradient(
                    0f to Color.White.copy(alpha = rimAlpha),
                    0.5f to Color(0xFF94A3B8).copy(alpha = rimAlpha * 0.42f),
                    1f to Color.White.copy(alpha = rimAlpha * 0.78f),
                    start = Offset(geom.leftPx, geom.topPx),
                    end = Offset(geom.rightPx, geom.bottomPx),
                ),
                style = Stroke(width = strokeW, join = StrokeJoin.Round),
            )
        }
    }
}

/**
 * 完整的等宽分段液态玻璃轨道（无外框裁剪，允许浮起态 `70dp` 放大凸透镜自然越出 `58dp` 底栏上下边界）：
 * - 静止态（`liftFactor <= 0.01f`）严格不挂载 [DropletBackdropLens]，零 Glass-on-Glass；
 * - 按压、拖拽与跨页滑行期间实时挂载越界放大凸透镜，对底层海报背景及页签图标施加放大折射与微色散。
 */
@Composable
fun LiquidDropletTrack(
    itemCount: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onReselect: ((Int) -> Unit)? = null,
    state: LiquidDropletState = rememberLiquidDropletState(),
    emphasized: Boolean = false,
    horizontalPadding: Dp = 4.dp,
    slotHorizontalInset: Dp = 0.dp,
    backdrop: Backdrop = emptyBackdrop(),
    enableNestedLensRefraction: Boolean = true,
    itemContentDescriptions: ((Int) -> String?)? = null,
    itemContent: @Composable (index: Int, proximity: Float, swell: Float) -> Unit,
) {
    if (itemCount <= 0) return

    val densityObj = LocalDensity.current
    val glassTier = LocalGlassRenderTier.current
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val padPx = with(densityObj) { horizontalPadding.toPx() }
    val rawSlotInsetPx = with(densityObj) { slotHorizontalInset.toPx() }.coerceAtLeast(0f)
    var trackSize by remember { mutableStateOf(IntSize.Zero) }

    SideEffect {
        state.allowOversizedLift = enableNestedLensRefraction
    }

    val currentSelectedIndex by rememberUpdatedState(selectedIndex.coerceIn(0, itemCount - 1))
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnReselect by rememberUpdatedState(onReselect)

    fun effectiveSlotInset(slotW: Float): Float {
        return rawSlotInsetPx.coerceIn(0f, (slotW * 0.24f).coerceAtLeast(0f))
    }

    fun visualSlotIndex(logicalIndex: Int): Int {
        return if (isRtl) (itemCount - 1 - logicalIndex) else logicalIndex
    }

    fun logicalSlotIndex(visualIndex: Int): Int {
        return if (isRtl) (itemCount - 1 - visualIndex) else visualIndex
    }

    fun settleBackToCurrentSlot() {
        val totalW = trackSize.width.toFloat()
        val contentW = (totalW - padPx * 2f).coerceAtLeast(0f)
        if (contentW <= 0f) {
            state.cancelInteractionToRest()
            return
        }
        val slotW = contentW / itemCount.toFloat()
        val inset = effectiveSlotInset(slotW)
        val visualIdx = visualSlotIndex(currentSelectedIndex)
        val curLeft = padPx + slotW * visualIdx + inset
        val curRight = padPx + slotW * (visualIdx + 1) - inset
        state.cancelToSlot(curLeft, curRight)
    }

    fun triggerSlotSelection(targetIndex: Int) {
        val totalW = trackSize.width.toFloat()
        val contentW = (totalW - padPx * 2f).coerceAtLeast(0f)
        if (contentW > 0f) {
            val slotW = contentW / itemCount.toFloat()
            val inset = effectiveSlotInset(slotW)
            val visualIdx = visualSlotIndex(targetIndex)
            val left = padPx + slotW * visualIdx + inset
            val right = padPx + slotW * (visualIdx + 1) - inset
            state.animateTo(left, right)
        }
        if (targetIndex == currentSelectedIndex) {
            currentOnReselect?.invoke(targetIndex)
        } else {
            currentOnSelect(targetIndex)
        }
    }

    var lastSyncedSelectedIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(trackSize.width, currentSelectedIndex, itemCount, rawSlotInsetPx, isRtl) {
        val totalW = trackSize.width.toFloat()
        val contentW = (totalW - padPx * 2f).coerceAtLeast(0f)
        if (contentW <= 0f) return@LaunchedEffect
        val slotW = contentW / itemCount.toFloat()
        val inset = effectiveSlotInset(slotW)
        val visualIdx = visualSlotIndex(currentSelectedIndex)
        val left = padPx + slotW * visualIdx + inset
        val right = padPx + slotW * (visualIdx + 1) - inset
        val indexChanged = lastSyncedSelectedIndex != currentSelectedIndex
        if (!state.initialized || lastSyncedSelectedIndex < 0) {
            state.snapTo(left, right)
        } else if (indexChanged) {
            if (!state.isDragging && !state.isPressing) {
                state.animateTo(left, right)
            }
        } else {
            // 仅容器宽度或槽位几何变化（如切换「设置」时底栏向右伸展隐藏搜索球）：
            // 原地更新目标边界而不重置正在进行的透明水滴浮起/沉降曲线
            state.retargetBounds(left, right)
        }
        lastSyncedSelectedIndex = currentSelectedIndex
    }

    val isClearHighlight = LiquidPlayerTheme.isClearGlassHighlight
    // 严格遵守 Avoid Glass-on-Glass：静止态（liftFactor <= 0.01f）绝不挂载二层折射透镜；
    // 浮起态将晶莹越界透镜置于独立兄弟毛玻璃底栏之上、锐利页签图标文字 Row 之下，彻底消除重影与彩虹色散边缘！
    val isActivelyLifted = state.beadFactor > 0.01f
    val useDropletLens = isActivelyLifted &&
        enableNestedLensRefraction &&
        !a11y.reduceTransparency &&
        (!emphasized || isClearHighlight) &&
        glassTier.usesLensRefraction &&
        backdrop !== emptyBackdrop()

    Box(
        modifier = modifier
            .onSizeChanged {
                trackSize = it
                state.trackHeightPx = it.height.toFloat()
            }
            .pointerInput(itemCount, padPx, rawSlotInsetPx, isRtl) {
                val touchSlop = viewConfiguration.touchSlop
                val dragLockThresholdPx = 4.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val totalW = size.width.toFloat()
                    val contentW = (totalW - padPx * 2f).coerceAtLeast(1f)
                    val slotW = contentW / itemCount.toFloat()
                    val inset = effectiveSlotInset(slotW)
                    val pillRestW = (slotW - inset * 2f).coerceAtLeast(1f)

                    val downX = down.position.x
                    val downY = down.position.y
                    var dragging = false
                    var lastX = downX
                    var settled = false

                    // 按下任意槽位（已选中或未选中）立刻将晶莹大水滴滑至指尖下方并膨胀至完整 1.0f 越界尺寸
                    val pressedVisualIdx = ((downX.coerceIn(padPx, padPx + contentW) - padPx) / slotW)
                        .toInt()
                        .coerceIn(0, itemCount - 1)
                    val pressedLeft = padPx + slotW * pressedVisualIdx + inset
                    val pressedRight = padPx + slotW * (pressedVisualIdx + 1) - inset
                    state.pressAt(pressedLeft, pressedRight)

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                val systemCancelled = !dragging && change.isConsumed
                                change.consume()
                                if (systemCancelled) {
                                    settleBackToCurrentSlot()
                                } else {
                                    val clampedX = lastX.coerceIn(padPx, padPx + contentW)
                                    val visualIndex = ((clampedX - padPx) / slotW)
                                        .toInt()
                                        .coerceIn(0, itemCount - 1)
                                    triggerSlotSelection(logicalSlotIndex(visualIndex))
                                }
                                settled = true
                                break
                            }

                            if (!dragging && change.isConsumed) {
                                settleBackToCurrentSlot()
                                settled = true
                                break
                            }

                            val currentX = change.position.x
                            val currentY = change.position.y
                            val dx = abs(currentX - downX)
                            val dy = abs(currentY - downY)

                            if (!dragging && dy > touchSlop && dy > dx * 1.15f) {
                                settleBackToCurrentSlot()
                                settled = true
                                break
                            }

                            lastX = currentX
                            if (!dragging && dx > dragLockThresholdPx && dx >= dy * 0.75f) {
                                dragging = true
                            }
                            if (dragging) {
                                change.consume()
                                val clampedX = lastX.coerceIn(padPx + inset, padPx + contentW - inset)
                                state.dragTo(
                                    centerX = clampedX,
                                    slotWidth = pillRestW,
                                    minLeft = padPx + inset,
                                    maxRight = padPx + contentW - inset,
                                )
                            }
                        }
                    } finally {
                        if (!settled) {
                            settleBackToCurrentSlot()
                        }
                    }
                }
            },
    ) {
        // 1. 指示器 / 越界晶莹水滴透镜层（严格置于页签图标与文字 Row 下方，单槽位稳定挂载 LiquidDropletIndicator 驱动帧循环且零白雾遮挡）
        val activeLensMounted = useDropletLens && state.initialized && trackSize.height > 0
        val isSplitClipActive = state.beadFactor > 0.01f &&
            state.initialized &&
            trackSize.height > 0 &&
            !a11y.reduceMotion
        val outsideClipPath = remember { Path() }
        val insideClipPath = remember { Path() }

        if (activeLensMounted) {
            DropletBackdropLens(
                state = state,
                trackSize = trackSize,
                backdrop = backdrop,
                isNight = isNight,
            )
        }
        LiquidDropletIndicator(
            state = state,
            emphasized = emphasized,
            overlayOnLens = activeLensMounted,
        )

        // 2. 基础页签层（静止态单层渲染；水滴浮起横越时用 ClipOp.Difference 挖去透镜覆盖区域，呈未选中暗态）
        Row(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (!isSplitClipActive) {
                        drawContent()
                    } else {
                        val geom = state.computeGeometry(size.width, size.height)
                        buildIosContinuousRoundedRectPath(
                            outPath = outsideClipPath,
                            left = geom.leftPx,
                            top = geom.topPx,
                            right = geom.rightPx,
                            bottom = geom.bottomPx,
                            topLeftRadius = geom.cornerRadiusPx,
                        )
                        clipPath(outsideClipPath, clipOp = ClipOp.Difference) {
                            this@drawWithContent.drawContent()
                        }
                    }
                }
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val totalW = trackSize.width.toFloat()
            val contentW = (totalW - padPx * 2f).coerceAtLeast(1f)
            val slotW = contentW / itemCount.toFloat()
            val focusRingColor = colors.primary.copy(alpha = if (isNight) 0.88f else 0.80f)

            for (index in 0 until itemCount) {
                val visualIdx = visualSlotIndex(index)
                val slotLeft = padPx + slotW * visualIdx
                val slotRight = slotLeft + slotW
                val slotSelected = index == currentSelectedIndex
                val slotDescription = itemContentDescriptions?.invoke(index)
                val slotInteraction = remember(index) { MutableInteractionSource() }
                val slotFocused by slotInteraction.collectIsFocusedAsState()

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .focusable(interactionSource = slotInteraction)
                        .drawWithCache {
                            val insetPx = 3.dp.toPx()
                            val strokePx = 1.75.dp.toPx()
                            val rectW = (size.width - insetPx * 2f).coerceAtLeast(1f)
                            val rectH = (size.height - insetPx * 2f).coerceAtLeast(1f)
                            val ringRadius = min(rectH * 0.5f, 18.dp.toPx())
                            val ringStroke = Stroke(width = strokePx)
                            val ringPath = Path().also { path ->
                                buildIosContinuousRoundedRectPath(
                                    outPath = path,
                                    left = insetPx,
                                    top = insetPx,
                                    right = insetPx + rectW,
                                    bottom = insetPx + rectH,
                                    topLeftRadius = ringRadius,
                                )
                            }
                            onDrawWithContent {
                                drawContent()
                                if (slotFocused) {
                                    drawPath(
                                        path = ringPath,
                                        color = focusRingColor,
                                        style = ringStroke,
                                    )
                                }
                            }
                        }
                        .onKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyUp &&
                                (keyEvent.key == Key.DirectionCenter ||
                                    keyEvent.key == Key.Enter ||
                                    keyEvent.key == Key.NumPadEnter)
                            ) {
                                triggerSlotSelection(index)
                                true
                            } else {
                                false
                            }
                        }
                        .semantics(mergeDescendants = true) {
                            role = Role.Tab
                            selected = slotSelected
                            if (!slotDescription.isNullOrBlank()) {
                                contentDescription = slotDescription
                            }
                            onClick {
                                triggerSlotSelection(index)
                                true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSplitClipActive) {
                        itemContent(index, 0f, 0f)
                    } else {
                        DropletSlotContent(
                            index = index,
                            selected = slotSelected,
                            slotLeft = slotLeft,
                            slotRight = slotRight,
                            state = state,
                            itemContent = itemContent,
                        )
                    }
                }
            }
        }

        // 3. iOS 26 透镜内光学分色与放大覆盖层：严格沿水滴连续曲率边界 ClipOp.Intersect 裁切，
        // 水滴划过两枚相邻页签时，边沿内外即时呈现“黑/蓝分色裁切 + 中心轻微凸透镜放大”，零二次离屏模糊
        if (isSplitClipActive) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics {}
                    .drawWithContent {
                        val lift = state.beadFactor.coerceIn(0f, 1f)
                        val geom = state.computeGeometry(size.width, size.height)
                        buildIosContinuousRoundedRectPath(
                            outPath = insideClipPath,
                            left = geom.leftPx,
                            top = geom.topPx,
                            right = geom.rightPx,
                            bottom = geom.bottomPx,
                            topLeftRadius = geom.cornerRadiusPx,
                        )
                        val lensCenter = Offset(
                            x = geom.leftPx + geom.widthPx * 0.5f,
                            y = geom.topPx + geom.heightPx * 0.5f,
                        )
                        val lensMag = 1f + 0.04f * lift
                        clipPath(insideClipPath, clipOp = ClipOp.Intersect) {
                            scale(
                                scaleX = lensMag,
                                scaleY = lensMag,
                                pivot = lensCenter,
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                    .padding(horizontal = horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (index in 0 until itemCount) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        itemContent(index, 1f, state.beadFactor)
                    }
                }
            }
        }
    }
}

@Composable
private fun DropletSlotContent(
    index: Int,
    selected: Boolean,
    slotLeft: Float,
    slotRight: Float,
    state: LiquidDropletState,
    itemContent: @Composable (index: Int, proximity: Float, swell: Float) -> Unit,
) {
    val proximity = if (state.initialized) {
        state.proximityForSlot(slotLeft, slotRight)
    } else if (selected) {
        1f
    } else {
        0f
    }
    val swell = if (proximity > 0.001f) state.beadFactor else 0f
    itemContent(index, proximity, swell)
}

@Composable
private fun DropletBackdropLens(
    state: LiquidDropletState,
    trackSize: IntSize,
    backdrop: Backdrop,
    isNight: Boolean,
) {
    if (backdrop === emptyBackdrop()) return
    val w = trackSize.width.toFloat()
    val h = trackSize.height.toFloat()

    Box(
        modifier = Modifier
            .layout { measurable, _ ->
                // 显式读取动态状态，驱动越界水滴随指尖零重组平滑移动
                val curCenter = state.currentCenterX
                val curWidth = state.currentWidth
                val curLift = state.beadFactor
                if (!state.initialized || h <= 0f || curWidth <= 2f || curLift <= 0.001f || curCenter.isNaN()) {
                    return@layout layout(trackSize.width, trackSize.height) {}
                }
                val geom = state.computeGeometry(w, h)
                val pillW = geom.widthPx.coerceAtLeast(4f).roundToInt()
                val pillH = geom.heightPx.coerceAtLeast(4f).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(pillW, pillH))
                layout(trackSize.width, trackSize.height) {
                    placeable.place(geom.leftPx.roundToInt(), geom.topPx.roundToInt())
                }
            }
            .drawBackdrop(
                backdrop = backdrop,
                shape = {
                    val geom = state.computeGeometry(w, h)
                    ContinuousRoundedCornerShape(geom.cornerRadiusPx)
                },
                effects = {
                    // 纯净单次曲面折射（13.5dp x 10.5dp）+ 独立棱镜微色散：
                    // 外部底栏已关闭色散，仅水滴透镜开启色散以 1:1 还原 iOS 26 晶莹水滴外弧微彩虹折光边，
                    // 同时 min(s_sample) ≈ 6.9dp << 9-10dp 保证底栏边框在水滴内清晰内弯可见。
                    val curLift = state.beadFactor.coerceIn(0f, 1f)
                    lens(
                        refractionHeight = (DROPLET_LENS_REFRACTION_HEIGHT_DP.dp * curLift).toPx(),
                        refractionAmount = (DROPLET_LENS_REFRACTION_AMOUNT_DP.dp * curLift).toPx(),
                        depthEffect = true,
                        chromaticAberration = true,
                    )
                },
                highlight = {
                    val curLift = state.beadFactor.coerceIn(0f, 1f)
                    Highlight(
                        width = 1.05.dp,
                        blurRadius = 0.6.dp,
                        alpha = 0.92f * curLift,
                        style = HighlightStyle.Default(
                            intensity = 0.96f,
                            angle = 45f,
                            falloff = 1.40f,
                        ),
                    )
                },
                innerShadow = {
                    val curLift = state.beadFactor.coerceIn(0f, 1f)
                    InnerShadow(
                        radius = 3.5.dp,
                        offset = DpOffset(0.dp, 0.5.dp),
                        color = Color.Black.copy(alpha = (if (isNight) 0.28f else 0.12f) * curLift),
                    )
                },
                shadow = {
                    val curLift = state.beadFactor.coerceIn(0f, 1f)
                    Shadow(
                        radius = 14.dp,
                        offset = DpOffset(0.dp, 4.dp),
                        color = Color.Black.copy(alpha = (if (isNight) 0.38f else 0.16f) * curLift),
                    )
                },
                onDrawSurface = {
                    // 关键：显式读取 currentCenterX / currentWidth / beadFactor 强制横向拖拽逐像素重录图层，
                    // 同时保持 0.012f 水晶级全透明底衬，绝不雾化遮盖下方折射出的导航栏边框！
                    val curCenter = state.currentCenterX
                    val curWidth = state.currentWidth
                    val curLift = state.beadFactor.coerceIn(0f, 1f)
                    val normPos = if (w > 1f) (curCenter / w).coerceIn(0f, 1f) else 0.5f
                    val crystalAlpha = (0.012f +
                        0.001f * normPos +
                        (if (curWidth > 0f) 0.0005f else 0f)) * curLift
                    drawRect(color = Color.White.copy(alpha = crystalAlpha))
                },
            ),
    )
}

private fun lerpFloat(start: Float, end: Float, fraction: Float): Float {
    return start + (end - start) * fraction
}

internal fun evaluateCubicBezierY(x: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val clampedX = x.coerceIn(0f, 1f)
    if (clampedX <= 0f) return 0f
    if (clampedX >= 1f) return 1f

    val cx = 3f * x1
    val bx = 3f * (x2 - x1) - cx
    val ax = 1f - cx - bx

    val cy = 3f * y1
    val by = 3f * (y2 - y1) - cy
    val ay = 1f - cy - by

    var u = clampedX
    for (i in 0 until 6) {
        val currentX = ((ax * u + bx) * u + cx) * u - clampedX
        if (abs(currentX) < 1e-5f) break
        val derivative = (3f * ax * u + 2f * bx) * u + cx
        if (abs(derivative) < 1e-5f) break
        u = (u - currentX / derivative).coerceIn(0f, 1f)
    }
    return ((ay * u + by) * u + cy) * u
}
