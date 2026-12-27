package com.github.wangbo96.liquidplayer.design.components

import android.content.ClipboardManager
import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.LiquidMotionSpecs
import com.github.wangbo96.liquidplayer.design.glass.buildIosContinuousRoundedRectPath
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.toClipPath
import com.github.wangbo96.liquidplayer.design.icons.rounded.ContentPaste
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tanh

private val LiquidTextFieldShape = ContinuousRoundedCornerShape(16.dp)

@Composable
private fun resolveLiquidDividerColor(forceDarkGlass: Boolean = false): Color {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val glassTier = LocalGlassRenderTier.current
    val increaseContrast = LocalLiquidAccessibility.current.increaseContrast
    return when {
        glassTier == GlassRenderTier.Off && !forceDarkGlass -> colors.cardBorder
        isNight -> Color.White.copy(alpha = if (increaseContrast) 0.22f else 0.09f)
        else -> Color(0xFF0F172A).copy(alpha = if (increaseContrast) 0.18f else 0.07f)
    }
}

/**
 * 液态玻璃水平发丝分割线（纯轻量绘制，120Hz 列表零开销）。
 */
@Composable
fun LiquidGlassDivider(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    thickness: Dp = 0.6.dp,
    forceDarkGlass: Boolean = false,
) {
    val dividerColor = resolveLiquidDividerColor(forceDarkGlass)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .height(thickness)
            .background(dividerColor),
    )
}

/**
 * 液态玻璃垂直发丝分割线。
 */
@Composable
fun LiquidGlassVerticalDivider(
    modifier: Modifier = Modifier,
    height: Dp = 26.dp,
    thickness: Dp = 0.6.dp,
    forceDarkGlass: Boolean = false,
) {
    val dividerColor = resolveLiquidDividerColor(forceDarkGlass)
    Box(
        modifier = modifier
            .width(thickness)
            .height(height)
            .background(dividerColor),
    )
}

/**
 * iOS 26 `LiquidGlassSwitch` 几何与光学状态快照（纯函数计算结果，供渲染与 JVM 单元测试共用）：
 * - 布局占位：`64dp × 32dp`（无裁剪）；轨道胶囊：`64dp × 28dp`（垂直居中于 `y = 2dp..30dp`）；
 * - 静止态滑块（`liftProgress = 0f`）：宽扁纯白胶囊 **`39dp × 24dp`**（`2dp` 内边距，占轨道宽度约 `61%`）；
 * - 浮起液态玻璃态（`liftProgress = 1f`）：膨胀为 **`50dp × 38dp`** 透明凸透镜胶囊，上下各越出 `28dp` 轨道 **`5dp`**，
 *   左右终点越出轨道端头 **`4dp`**，中心白色消融至 **`0.02f`**，跨越卡片底板与翠绿轨道边界折射出标志性绿环弯月面；
 * - 翠绿内芯舌片（Inner Green Tongue）：随 `p` 锚定激活侧平滑伸缩，中段（`p = 0.5f`）高度约 `14.4dp`、宽度 `44dp`，
 *   透过凸透镜形成肉眼可见的中心放大效应，并在 `p > 0.7f` 铺满 `28dp` 轨道折射出饱满翠绿玻璃边缘。
 */
@Immutable
internal data class LiquidSwitchVisualMetrics(
    val containerWidthDp: Float,
    val containerHeightDp: Float,
    val trackWidthDp: Float,
    val trackHeightDp: Float,
    val trackTopDp: Float,
    val thumbWidthDp: Float,
    val thumbHeightDp: Float,
    val thumbLeftDp: Float,
    val thumbTopDp: Float,
    val greenLeftDp: Float,
    val greenTopDp: Float,
    val greenWidthDp: Float,
    val greenHeightDp: Float,
    val greenAlpha: Float,
    val whiteFillAlpha: Float,
) {
    val thumbRightDp: Float get() = thumbLeftDp + thumbWidthDp
    val thumbBottomDp: Float get() = thumbTopDp + thumbHeightDp
    val trackBottomDp: Float get() = trackTopDp + trackHeightDp
}

internal fun computeLiquidSwitchVisualMetrics(
    fraction: Float,
    liftProgress: Float,
    isRtl: Boolean = false,
): LiquidSwitchVisualMetrics {
    val p = fraction.coerceIn(0f, 1f)
    val lift = liftProgress.coerceIn(0f, 1f)

    val containerW = 64f
    val containerH = 32f
    val trackW = 64f
    val trackH = 28f
    val trackTop = (containerH - trackH) * 0.5f // 2dp

    // 静止态 39x24dp 宽扁纯白胶囊 -> 浮起态 50x38dp 越界液态玻璃凸透镜
    val thumbW = lerpFloatVal(39f, 50f, lift)
    val thumbH = lerpFloatVal(24f, 38f, lift)
    val minLeft = lerpFloatVal(2f, -4f, lift)
    val maxLeft = containerW - minLeft - thumbW // 静止态 23dp，浮起态 18dp（右端 68dp 越出轨道 4dp）
    val horizontalProgress = if (isRtl) (1f - p) else p
    val thumbLeft = lerpFloatVal(minLeft, maxLeft, horizontalProgress)
    val thumbTop = (containerH - thumbH) * 0.5f // 静止态 4dp，浮起态 -3dp（上下各越出轨道 5dp）

    // 翠绿内芯舌片过渡几何：锚定激活端，中段保持 ~14.4dp 半高内芯供凸透镜放大，p > 0.7f 饱满撑满 28dp 轨道
    val heightT = ((p - 0.44f) / 0.46f).coerceIn(0f, 1f)
    val heightEase = heightT * heightT * (3f - 2f * heightT)
    val greenH = lerpFloatVal(14f, trackH, heightEase)
    val greenW = lerpFloatVal(24f, trackW, p)
    val sideAnchorInset = 3f * (1f - p) * (1f - heightEase * 0.5f)
    val greenLeft = if (isRtl) {
        sideAnchorInset
    } else {
        (trackW - sideAnchorInset - greenW).coerceAtLeast(0f)
    }
    val greenTop = trackTop + (trackH - greenH) * 0.5f
    val greenAlpha = (p / 0.26f).coerceIn(0f, 1f)

    // 中心实心白底从 0.98f 彻底融化至 0.02f 清澈水晶透镜
    val whiteFillAlpha = lerpFloatVal(0.98f, 0.02f, lift)

    return LiquidSwitchVisualMetrics(
        containerWidthDp = containerW,
        containerHeightDp = containerH,
        trackWidthDp = trackW,
        trackHeightDp = trackH,
        trackTopDp = trackTop,
        thumbWidthDp = thumbW,
        thumbHeightDp = thumbH,
        thumbLeftDp = thumbLeft,
        thumbTopDp = thumbTop,
        greenLeftDp = greenLeft,
        greenTopDp = greenTop,
        greenWidthDp = greenW,
        greenHeightDp = greenH,
        greenAlpha = greenAlpha,
        whiteFillAlpha = whiteFillAlpha,
    )
}

/**
 * iOS 26 `LiquidGlassSlider` 滑块几何与光学状态快照（对照参考视频 `02:27-02:31` 逐帧校准）：
 * - 静止态（`liftProgress = 0f`）：干净宽扁纯白胶囊 **`28dp × 18dp`**（纵横比 `1.56`），与轨道严格垂直居中；
 * - 浮起驻停态（`liftProgress = 1f, jellyStretch = 0f`）：饱满通透水晶透镜 **`43.5dp × 31.5dp`**（高度约为轨道 `5dp` 的 `6.3×`），
 *   严格垂直居中（`liftOffsetYDp = 0f`），中心纯白填充彻底消融至 **`0f`**，透出清晰无遮挡的进度条尖端；
 * - 粘弹性液态果冻形变（`jellyStretch ∈ [-1f, +1f]`，面积近似守恒）：
 *   - 高速横向拖动（`jellyStretch > 0`）：沿拖动方向拉长变扁（最高约 **`51dp × 27.4dp`**，纵横比约 `1.86`）；
 *   - 急停、折返或松手瞬间（`jellyStretch < 0`）：惯性向内挤压膨高（最高约 **`39.2dp × 35dp`**，纵横比约 `1.12`），
 *     配合中心微滞后惯性偏移 `centerLagXDp`（`±4dp`），呈现真实液滴拖动与回弹质感；
 * - 光学折射参数按透镜最小边比例缩放（`refractionHeight = 0.34 × minDim`、`refractionAmount = 0.50 × minDim`），
 *   彻底杜绝折射量大于半高导致的底部糊成一团问题，在左侧曲面边沿精确形成锐利彩色弯月面折射环。
 */
@Immutable
internal data class LiquidSliderVisualMetrics(
    val thumbWidthDp: Float,
    val thumbHeightDp: Float,
    val liftOffsetYDp: Float,
    val centerLagXDp: Float,
    val whiteFillAlpha: Float,
    val refractionHeightDp: Float,
    val refractionAmountDp: Float,
)

internal fun computeLiquidSliderVisualMetrics(
    liftProgress: Float,
    jellyStretch: Float = 0f,
    centerLagXDp: Float = 0f,
): LiquidSliderVisualMetrics {
    val rawLift = liftProgress.coerceIn(-0.08f, 1.15f)
    val opticLift = rawLift.coerceIn(0f, 1f)

    // 允许起落弹簧产生细微过冲与回落收缩，与 iOS 26 实拍释放曲线一致
    val baseW = lerpFloatVal(28f, 43.5f, rawLift).coerceAtLeast(24f)
    val baseH = lerpFloatVal(18f, 31.5f, rawLift).coerceAtLeast(15f)

    // 面积近似守恒的粘弹性拉伸/挤压形变（仅在浮起液态玻璃态激活）
    val s = jellyStretch.coerceIn(-1f, 1f) * opticLift
    val scaleX: Float
    val scaleY: Float
    if (s >= 0f) {
        scaleX = 1f + 0.17f * s
        scaleY = 1f / (1f + 0.15f * s)
    } else {
        val c = -s
        scaleX = 1f - 0.10f * c
        scaleY = 1f + 0.11f * c
    }

    val thumbW = (baseW * scaleX).coerceAtLeast(24f)
    val thumbH = (baseH * scaleY).coerceAtLeast(15f)

    // 快速消融 / 晚段凝结：抬起至 72% 以上即达到 0.00f 全透水晶中心，松手尾段平滑凝结回纯白实心胶囊
    val meltT = (opticLift / 0.72f).coerceIn(0f, 1f)
    val whiteFillAlpha = (1f - meltT) * (1f - meltT)

    // 透镜折射深度与位移严格按当前实时最小边比例缩放，保证任何拉伸/挤压姿态下边缘弯月面清晰且中央不糊
    val minDim = min(thumbW, thumbH)
    val refractionHeight = (minDim * 0.34f).coerceIn(4f, 12.5f) * opticLift
    val refractionAmount = (minDim * 0.50f).coerceIn(6f, 17.5f) * opticLift

    return LiquidSliderVisualMetrics(
        thumbWidthDp = thumbW,
        thumbHeightDp = thumbH,
        liftOffsetYDp = 0f,
        centerLagXDp = centerLagXDp.coerceIn(-4.2f, 4.2f) * opticLift,
        whiteFillAlpha = whiteFillAlpha,
        refractionHeightDp = refractionHeight,
        refractionAmountDp = refractionAmount,
    )
}

/**
 * `LiquidGlassSlider` 耦合三弹簧粘弹性物理状态机（纯数值引擎，支持 60Hz-144Hz 帧率无关步进与 JVM 单元测试）：
 * 1. `lift` 弹簧：控制按压浮起过冲、轻触最小浮起脉冲（`105ms`）与释放轻微欠冲凝结；
 * 2. `jellyStretch` 阻尼振子：高速滑动横向拉长变扁，折返/急停/松手受惯性反冲向内挤压膨高并弹性回振；
 * 3. `centerLagXDp` 惯性滞后弹簧：高速滑动时玻璃本体相对进度尖端产生 `1.5-4dp` 轻柔滞后，停手后迅速追平；
 * 4. 静止或按住不动完全收敛后自动休眠（`isRunning = false`），闲置 CPU/GPU 零开销。
 */
@Stable
internal class LiquidSliderPhysicsState {
    var lift by mutableFloatStateOf(0f)
        private set
    var jellyStretch by mutableFloatStateOf(0f)
        private set
    var centerLagXDp by mutableFloatStateOf(0f)
        private set
    var isRunning by mutableStateOf(false)
        private set
    var runToken by mutableStateOf(0)
        private set

    private var liftVelocity: Float = 0f
    private var jellyVelocity: Float = 0f
    private var centerLagVelocity: Float = 0f

    private var isInteractionActive: Boolean = false
    private var minTapHoldRemainingSec: Float = 0f
    private var smoothedSignedVelDpPerSec: Float = 0f
    private var peakRecentSpeedDpPerSec: Float = 0f
    private var movedThisFrame: Boolean = false

    fun setActive(active: Boolean, reduceMotion: Boolean = false) {
        if (reduceMotion) {
            snapToRest()
            return
        }
        val wasActive = isInteractionActive
        isInteractionActive = active
        if (active && !wasActive) {
            // 轻触短点也保留至少 105ms 的浮起窗口，确保快速点击轨道也能看到完整的液态玻璃轻弹
            minTapHoldRemainingSec = 0.105f
            wakeUp()
        } else if (!active && wasActive) {
            // 脱手瞬间给予轻微纵向膨起回弹脉冲（对应视频 2:29.80 停顿凝结前的饱满回弹）
            val speedNorm = tanh((abs(smoothedSignedVelDpPerSec) / 380.0)).toFloat()
            jellyVelocity -= (3.0f + speedNorm * 4.2f)
            wakeUp()
        }
    }

    fun onPositionMoved(deltaXDp: Float, dtSec: Float, reduceMotion: Boolean = false) {
        if (reduceMotion || abs(deltaXDp) < 0.001f) return
        val safeDt = dtSec.coerceIn(0.004f, 0.050f)
        val instVel = (deltaXDp / safeDt).coerceIn(-2200f, 2200f)
        val prevSignedVel = smoothedSignedVelDpPerSec

        // 方向折返检测：速度符号反转且存在有效动量时注入液态挤压脉冲
        if (prevSignedVel * instVel < 0f && max(abs(prevSignedVel), abs(instVel)) > 90f) {
            val reversalMagnitude = (abs(prevSignedVel) + abs(instVel)).coerceAtMost(1800f)
            val impulse = (reversalMagnitude / 150f).coerceIn(2.6f, 11.2f)
            jellyVelocity -= impulse
            peakRecentSpeedDpPerSec *= 0.45f
        }

        val alpha = (safeDt / 0.030f).coerceIn(0.20f, 0.72f)
        smoothedSignedVelDpPerSec += (instVel - smoothedSignedVelDpPerSec) * alpha
        peakRecentSpeedDpPerSec = max(peakRecentSpeedDpPerSec, abs(smoothedSignedVelDpPerSec))

        // 玻璃质量相对进度尖端产生轻柔惯性滞后（向右拖时滞后为负值，尖端略领先于透镜中心）
        centerLagXDp = (centerLagXDp - deltaXDp * 0.14f).coerceIn(-4.2f, 4.2f)
        movedThisFrame = true
        wakeUp()
    }

    fun snapToRest() {
        isInteractionActive = false
        minTapHoldRemainingSec = 0f
        lift = 0f
        liftVelocity = 0f
        jellyStretch = 0f
        jellyVelocity = 0f
        centerLagXDp = 0f
        centerLagVelocity = 0f
        smoothedSignedVelDpPerSec = 0f
        peakRecentSpeedDpPerSec = 0f
        movedThisFrame = false
        isRunning = false
    }

    /**
     * 推进一步物理帧，返回 `true` 表示需要继续逐帧驱动，`false` 表示已完全收敛并进入休眠。
     */
    fun step(dtSec: Float): Boolean {
        val clampedDt = dtSec.coerceIn(0.001f, 0.032f)
        val subSteps = if (clampedDt > 0.012f) 2 else 1
        val h = clampedDt / subSteps.toFloat()

        val hadMove = movedThisFrame
        movedThisFrame = false

        repeat(subSteps) { stepIdx ->
            if (minTapHoldRemainingSec > 0f) {
                minTapHoldRemainingSec = (minTapHoldRemainingSec - h).coerceAtLeast(0f)
            }
            val effectivelyActive = isInteractionActive || minTapHoldRemainingSec > 0f

            // 无指针移动时指数衰减速度；peakRecentSpeed 衰减更慢，形成自然的急停惯性差
            if (!hadMove || stepIdx > 0) {
                smoothedSignedVelDpPerSec /= (1f + h * 24f)
                if (abs(smoothedSignedVelDpPerSec) < 0.5f) smoothedSignedVelDpPerSec = 0f
            }
            val absVel = abs(smoothedSignedVelDpPerSec)
            if (absVel > peakRecentSpeedDpPerSec) {
                peakRecentSpeedDpPerSec = absVel
            } else {
                peakRecentSpeedDpPerSec /= (1f + h * 6.5f)
                if (peakRecentSpeedDpPerSec < 0.5f) peakRecentSpeedDpPerSec = 0f
            }

            // 1. Lift 浮起/回落弹簧（起落均带克制的物理阻尼弹性）
            val liftTarget = if (effectivelyActive) 1f else 0f
            val liftStiffness = if (effectivelyActive) 520f else 460f
            val liftDamping = if (effectivelyActive) 27.5f else 29.0f
            val liftAcc = (liftTarget - lift) * liftStiffness - liftVelocity * liftDamping
            liftVelocity += liftAcc * h
            lift = (lift + liftVelocity * h).coerceIn(-0.08f, 1.15f)

            // 2. 粘弹性果冻形变振子：匀速/加速滑动 -> 正值拉长；急停/减速 -> 负值向内挤压膨高
            val speedNorm = tanh((absVel / 380.0)).toFloat()
            val decelGap = (peakRecentSpeedDpPerSec - absVel).coerceAtLeast(0f)
            val decelNorm = tanh((decelGap / 340.0)).toFloat()
            val stretchTarget = if (effectivelyActive) {
                (speedNorm * 0.94f - decelNorm * 0.74f).coerceIn(-0.85f, 0.95f)
            } else {
                0f
            }
            val jellyAcc = (stretchTarget - jellyStretch) * 280f - jellyVelocity * 14.5f
            jellyVelocity += jellyAcc * h
            jellyStretch = (jellyStretch + jellyVelocity * h).coerceIn(-1.05f, 1.05f)

            // 3. 透镜中心惯性滞后复位弹簧
            val lagAcc = -centerLagXDp * 460f - centerLagVelocity * 26.0f
            centerLagVelocity += lagAcc * h
            centerLagXDp = (centerLagXDp + centerLagVelocity * h).coerceIn(-4.2f, 4.2f)
        }

        val effectivelyActive = isInteractionActive || minTapHoldRemainingSec > 0f
        val liftTarget = if (effectivelyActive) 1f else 0f
        val settled = abs(lift - liftTarget) < 0.002f &&
            abs(liftVelocity) < 0.01f &&
            abs(jellyStretch) < 0.003f &&
            abs(jellyVelocity) < 0.02f &&
            abs(centerLagXDp) < 0.02f &&
            abs(centerLagVelocity) < 0.1f &&
            abs(smoothedSignedVelDpPerSec) < 1f &&
            peakRecentSpeedDpPerSec < 1f &&
            minTapHoldRemainingSec <= 0f

        if (settled) {
            lift = liftTarget
            liftVelocity = 0f
            jellyStretch = 0f
            jellyVelocity = 0f
            centerLagXDp = 0f
            centerLagVelocity = 0f
            smoothedSignedVelDpPerSec = 0f
            peakRecentSpeedDpPerSec = 0f
            isRunning = false
            return false
        }
        return true
    }

    private fun wakeUp() {
        if (!isRunning) {
            isRunning = true
            runToken++
        }
    }
}

private fun lerpFloatVal(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction
}

internal enum class SwitchPointerMoveDecision {
    Undecided,
    LockHorizontalDrag,
    YieldToVerticalScroll,
}

/**
 * `LiquidGlassSwitch` 指针移动无死角方向判定（供 UI 手势与单元测试共享）：
 * - 当父容器已在 Initial 阶段消费事件时，立刻让渡纵向滚动；
 * - 当水平位移越过 `2dp` 且处于单手自然斜划扇区（`abs(dx) >= abs(dy) * 0.55f`，约 `0°..61.2°`）时立刻锁定横向拖拽；
 * - 当陡峭纵向滑动越过 `0.80 * touchSlop`（早于 `LazyColumn` 的 `1.0 * touchSlop`）且 `abs(dy) > abs(dx) * 1.25f` 时主动让渡，
 *   彻底消除斜向拖拽死区。
 */
internal fun classifySwitchPointerMove(
    dx: Float,
    dy: Float,
    dragStartThresholdPx: Float,
    touchSlopPx: Float,
    isChangeConsumed: Boolean,
): SwitchPointerMoveDecision {
    if (isChangeConsumed) {
        return SwitchPointerMoveDecision.YieldToVerticalScroll
    }
    if (abs(dx) > dragStartThresholdPx && abs(dx) >= abs(dy) * 0.55f) {
        return SwitchPointerMoveDecision.LockHorizontalDrag
    }
    if (abs(dy) > touchSlopPx * 0.80f && abs(dy) > abs(dx) * 1.25f) {
        return SwitchPointerMoveDecision.YieldToVerticalScroll
    }
    return SwitchPointerMoveDecision.Undecided
}

/**
 * 执行 `LiquidGlassSwitch` 三段液态玻璃浮起、滑行与凝结回落协程编排（提取为 `internal suspend` 供 UI 与单元测试共同验证）：
 * - 在进入 Stage 3 `liftAnimatable.animateTo(0f)` 前严格 `cancelAndJoin()` 所有浮起子任务，并在已拖至终点边缘（无需横向弹簧）时
 *   直接进入 Stage 3 回落，彻底根绝未等待子协程在下一调度帧反向抢占 `MutatorMutex` 导致开关永久卡在 `50x38dp` 透明玻璃态。
 */
internal suspend fun executeLiquidSwitchChoreography(
    thumbFractionAnimatable: Animatable<Float, *>,
    liftAnimatable: Animatable<Float, *>,
    onClearDragFraction: () -> Unit,
    isPointerHeldProvider: () -> Boolean,
    targetChecked: Boolean,
    handoffFraction: Float = Float.NaN,
    currentDragFraction: Float = Float.NaN,
    wasDragged: Boolean = false,
    initialFracVelocity: Float = 0f,
    animate: Boolean = true,
    reduceMotion: Boolean = false,
    isGlassOff: Boolean = false,
    awaitFrame: suspend () -> Unit = { withFrameNanos { } },
) = coroutineScope {
    val targetFrac = if (targetChecked) 1f else 0f

    // 1. 原子接管同步拖拽进度，消除切换至物理弹簧时的单帧跳变
    val snapSource = when {
        !handoffFraction.isNaN() -> handoffFraction
        !currentDragFraction.isNaN() -> currentDragFraction
        else -> Float.NaN
    }
    if (!snapSource.isNaN()) {
        thumbFractionAnimatable.snapTo(snapSource.coerceIn(0f, 1f))
        onClearDragFraction()
    }

    // 2. 减弱动态效果或关闭动画/离线降级分支
    if (!animate || reduceMotion || isGlassOff) {
        liftAnimatable.snapTo(0f)
        if (!animate || reduceMotion) {
            thumbFractionAnimatable.snapTo(targetFrac)
        } else {
            thumbFractionAnimatable.animateTo(targetFrac, tween(durationMillis = 150))
        }
        return@coroutineScope
    }

    // 3. 全光学三段编排
    if (wasDragged) {
        val needsHorizontalSpring =
            abs(thumbFractionAnimatable.value - targetFrac) > 0.004f || abs(initialFracVelocity) > 0.05f
        if (needsHorizontalSpring) {
            val holdLiftJob: Job? = if (liftAnimatable.value < 0.99f) {
                launch {
                    liftAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 900f),
                    )
                }
            } else {
                null
            }
            try {
                thumbFractionAnimatable.animateTo(
                    targetValue = targetFrac,
                    initialVelocity = initialFracVelocity,
                    animationSpec = spring(
                        dampingRatio = 0.62f,
                        stiffness = 460f,
                        visibilityThreshold = 0.008f,
                    ),
                )
            } finally {
                holdLiftJob?.cancelAndJoin()
            }
        } else {
            // 已拖至终点边缘（0f 或 1f）：不启动任何浮起子任务，直接进入 Stage 3 凝结回落
            thumbFractionAnimatable.snapTo(targetFrac)
        }
    } else {
        val hasHorizontalTravel = abs(thumbFractionAnimatable.value - targetFrac) > 0.005f
        if (hasHorizontalTravel) {
            // 点击/整行翻转三段编排：Stage 1 Lift & Melt -> Stage 2 Glass Glide -> Stage 3 Settle & Solidify
            val liftUpJob: Job? = if (liftAnimatable.value < 0.99f) {
                launch {
                    liftAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = 940f,
                            visibilityThreshold = 0.015f,
                        ),
                    )
                }
            } else {
                null
            }
            try {
                if (liftUpJob != null) {
                    while (liftAnimatable.value < 0.82f && liftUpJob.isActive) {
                        awaitFrame()
                    }
                }
                thumbFractionAnimatable.animateTo(
                    targetValue = targetFrac,
                    animationSpec = spring(
                        dampingRatio = 0.62f,
                        stiffness = 420f,
                        visibilityThreshold = 0.015f,
                    ),
                )
            } finally {
                liftUpJob?.cancelAndJoin()
            }
        } else {
            // 原位取消或纵向滚动让渡：无需抬升，直接对齐并进入 Stage 3 平滑沉降归零
            thumbFractionAnimatable.snapTo(targetFrac)
        }
    }

    // Stage 3：Settle & Solidify（约 150ms 从 50x38dp 清透玻璃收缩凝结回 39x24dp 实心纯白扁胶囊）
    if (!isPointerHeldProvider()) {
        liftAnimatable.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = 0.64f,
                stiffness = 520f,
                visibilityThreshold = 0.005f,
            ),
        )
        if (liftAnimatable.value != 0f) {
            liftAnimatable.snapTo(0f)
        }
    }
}

/**
 * 1:1 iOS 26 **Lift-to-Glass** 液态玻璃胶囊开关：
 * - 几何还原：`64dp × 28dp` 跑道轨道 + `39dp × 24dp` 静止宽扁白胶囊；浮起时膨胀为 `50dp × 38dp` 越界透明折射胶囊，
 *   上下各越出轨道 `5dp`，结合卡片表面虚拟 Backdrop 折射出标志性翠绿玻璃弯月面边环；
 * - 完整三段点击编排（无论直接点击开关、拖拽开关，还是点击整行 `SettingsSwitchRow` 触发外部 `checked` 翻转）：
 *   1. **Lift & Melt（约 75ms 快速弹簧）**：白胶囊融化膨胀为 `50×38dp` 清透液态玻璃透镜；
 *   2. **Glass Glide（约 230ms 弹簧滑行）**：保持 `100%` 透明玻璃透镜形态横越翠绿内芯与灰底轨道；
 *   3. **Settle & Solidify（约 150ms 凝结回落）**：抵达终点后平滑收缩凝结回 `39×24dp` 实心纯白胶囊。
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    animate: Boolean = true,
    forceDarkGlass: Boolean = false,
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    val context = LocalContext.current
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val resolvedTier = LocalGlassRenderTier.current.resolve(context)
    val isGlassOff = resolvedTier == GlassRenderTier.Off && !forceDarkGlass
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val coroutineScope = rememberCoroutineScope()

    val uncheckedTrackColor = if (isNight) Color(0xFF323846) else Color(0xFFE3E6EC)
    val checkedTrackColor = if (isNight) Color(0xFF30D158) else Color(0xFF34C759)

    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val thumbFractionAnimatable = remember { Animatable(if (checked) 1f else 0f) }
    val liftAnimatable = remember { Animatable(0f) }
    // 拖拽期间采用同步 FloatState 直写（零协程启动、零 MutatorMutex 抢占），脱手时原子移交回 thumbFractionAnimatable
    var dragFraction by remember { mutableFloatStateOf(Float.NaN) }
    var hasInitializedOnce by remember { mutableStateOf(false) }
    var displayedTarget by remember { mutableStateOf(checked) }
    var isPointerHeld by remember { mutableStateOf(false) }
    var isDraggingThumb by remember { mutableStateOf(false) }
    var choreographyJob by remember { mutableStateOf<Job?>(null) }

    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val currentChecked by rememberUpdatedState(checked)
    val currentAnimate by rememberUpdatedState(animate)
    val currentReduceMotion by rememberUpdatedState(a11y.reduceMotion)

    // 供 Layout 阶段、轨道 Canvas 与 DrawBackdropNode.onDrawSurface 直接读取，确保横向拖拽每一像素实时重录折射图层
    fun readLiveFraction(): Float {
        val animFrac = thumbFractionAnimatable.value
        val liveDrag = dragFraction
        if (!hasInitializedOnce) return if (currentChecked) 1f else 0f
        return (if (!liveDrag.isNaN()) liveDrag else animFrac).coerceIn(0f, 1f)
    }

    fun readLiftProgress(): Float {
        val rawLift = liftAnimatable.value
        return if (currentReduceMotion || isGlassOff) {
            0f
        } else {
            rawLift.coerceIn(0f, 1f)
        }
    }

    fun runThreeStageTransition(
        targetChecked: Boolean,
        handoffFraction: Float = Float.NaN,
        wasDragged: Boolean = false,
        initialFracVelocity: Float = 0f,
    ) {
        displayedTarget = targetChecked
        choreographyJob?.cancel()
        choreographyJob = coroutineScope.launch {
            executeLiquidSwitchChoreography(
                thumbFractionAnimatable = thumbFractionAnimatable,
                liftAnimatable = liftAnimatable,
                onClearDragFraction = { dragFraction = Float.NaN },
                isPointerHeldProvider = { isPointerHeld },
                targetChecked = targetChecked,
                handoffFraction = handoffFraction,
                currentDragFraction = dragFraction,
                wasDragged = wasDragged,
                initialFracVelocity = initialFracVelocity,
                animate = currentAnimate,
                reduceMotion = currentReduceMotion,
                isGlassOff = isGlassOff,
            )
        }
    }

    fun settleReleaseToTarget(
        targetChecked: Boolean,
        emitCallback: Boolean,
        handoffFraction: Float = Float.NaN,
        wasDragged: Boolean = false,
        initialFracVelocity: Float = 0f,
    ) {
        val previousTarget = displayedTarget
        displayedTarget = targetChecked
        if (emitCallback && (targetChecked != currentChecked || targetChecked != previousTarget)) {
            currentOnCheckedChange?.invoke(targetChecked)
        }
        runThreeStageTransition(
            targetChecked = targetChecked,
            handoffFraction = handoffFraction,
            wasDragged = wasDragged,
            initialFracVelocity = initialFracVelocity,
        )
    }

    // 首次挂载直接对齐初始值（避免 LazyColumn 滚动入屏时误触发动画）；外部点击整行改变 checked 时完整执行三段液态玻璃编排
    LaunchedEffect(checked) {
        if (!hasInitializedOnce) {
            hasInitializedOnce = true
            displayedTarget = checked
            dragFraction = Float.NaN
            thumbFractionAnimatable.snapTo(if (checked) 1f else 0f)
            liftAnimatable.snapTo(0f)
            return@LaunchedEffect
        }
        if (checked != displayedTarget && !isDraggingThumb && !isPointerHeld && dragFraction.isNaN()) {
            runThreeStageTransition(checked)
        }
    }

    // 若调用方拒绝了乐观状态变更，380ms 后平滑回退至真实 checked 状态
    LaunchedEffect(checked, displayedTarget, isPointerHeld) {
        if (hasInitializedOnce && !isPointerHeld && !isDraggingThumb && checked != displayedTarget) {
            delay(380L)
            if (!isPointerHeld && !isDraggingThumb && dragFraction.isNaN() && checked != displayedTarget) {
                runThreeStageTransition(checked)
            }
        }
    }

    val unifiedGestureModifier = if (onCheckedChange != null) {
        Modifier
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .onKeyEvent { keyEvent ->
                if (enabled &&
                    keyEvent.type == KeyEventType.KeyUp &&
                    (keyEvent.key == Key.DirectionCenter ||
                        keyEvent.key == Key.Enter ||
                        keyEvent.key == Key.NumPadEnter ||
                        keyEvent.key == Key.Spacebar)
                ) {
                    settleReleaseToTarget(targetChecked = !displayedTarget, emitCallback = true)
                    true
                } else {
                    false
                }
            }
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                if (!enabled) {
                    disabled()
                }
                onClick {
                    if (enabled) {
                        settleReleaseToTarget(targetChecked = !displayedTarget, emitCallback = true)
                        true
                    } else {
                        false
                    }
                }
            }
            .pointerInput(enabled, isRtl) {
                if (!enabled) return@pointerInput
                val touchSlop = viewConfiguration.touchSlop
                val dragStartThresholdPx = 2.dp.toPx()
                val travelPx = 34.dp.toPx().coerceAtLeast(1f)
                val flickVelocityThresholdPx = 300.dp.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // 消费 down 以阻止父级 SettingsSwitchRow.clickable 重复触发二次翻转
                    down.consume()
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    val startFrac = readLiveFraction()
                    // 无条件取消上一轮残余协程并同步锚定当前进度，杜绝 MutatorMutex 竞争卡顿
                    choreographyJob?.cancel()
                    dragFraction = startFrac
                    isPointerHeld = true
                    isDraggingThumb = false

                    var dragging = false
                    var dragOriginX = down.position.x
                    var maxMoveDist = 0f
                    var cancelledByVerticalScroll = false
                    var settled = false

                    if (!currentReduceMotion && !isGlassOff) {
                        choreographyJob = coroutineScope.launch {
                            liftAnimatable.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 920f),
                            )
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                val systemCancelledTap = !dragging && change.isConsumed
                                change.consume()
                                val releaseFrac = readLiveFraction()
                                isPointerHeld = false
                                isDraggingThumb = false
                                settled = true

                                if (cancelledByVerticalScroll || systemCancelledTap) {
                                    settleReleaseToTarget(
                                        targetChecked = displayedTarget,
                                        emitCallback = false,
                                        handoffFraction = releaseFrac,
                                        wasDragged = dragging,
                                    )
                                } else if (dragging) {
                                    val rawVx = velocityTracker.calculateVelocity().x
                                    val signedVx = if (isRtl) -rawVx else rawVx
                                    val fracVelocity = (signedVx / travelPx).coerceIn(-18f, 18f)
                                    val nextChecked = when {
                                        signedVx > flickVelocityThresholdPx && releaseFrac > 0.10f -> true
                                        signedVx < -flickVelocityThresholdPx && releaseFrac < 0.90f -> false
                                        else -> releaseFrac >= 0.5f
                                    }
                                    settleReleaseToTarget(
                                        targetChecked = nextChecked,
                                        emitCallback = true,
                                        handoffFraction = releaseFrac,
                                        wasDragged = true,
                                        initialFracVelocity = fracVelocity,
                                    )
                                } else if (maxMoveDist < touchSlop) {
                                    // 原位轻触单击开关：基于 displayedTarget 翻转（支持 DataStore 异步回写前连续快速连点）
                                    settleReleaseToTarget(
                                        targetChecked = !displayedTarget,
                                        emitCallback = true,
                                        handoffFraction = releaseFrac,
                                        wasDragged = false,
                                    )
                                } else {
                                    // 发生超过 touchSlop 的大幅偏移但未构成横向拖拽：安全归位不误触翻转
                                    settleReleaseToTarget(
                                        targetChecked = displayedTarget,
                                        emitCallback = false,
                                        handoffFraction = releaseFrac,
                                        wasDragged = false,
                                    )
                                }
                                break
                            }

                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            maxMoveDist = max(maxMoveDist, hypot(dx, dy))

                            if (!dragging) {
                                when (
                                    classifySwitchPointerMove(
                                        dx = dx,
                                        dy = dy,
                                        dragStartThresholdPx = dragStartThresholdPx,
                                        touchSlopPx = touchSlop,
                                        isChangeConsumed = change.isConsumed,
                                    )
                                ) {
                                    SwitchPointerMoveDecision.YieldToVerticalScroll -> {
                                        cancelledByVerticalScroll = true
                                        val releaseFrac = readLiveFraction()
                                        isPointerHeld = false
                                        isDraggingThumb = false
                                        settled = true
                                        settleReleaseToTarget(
                                            targetChecked = displayedTarget,
                                            emitCallback = false,
                                            handoffFraction = releaseFrac,
                                            wasDragged = false,
                                        )
                                        break
                                    }

                                    SwitchPointerMoveDecision.LockHorizontalDrag -> {
                                        dragging = true
                                        isDraggingThumb = true
                                        dragOriginX = change.position.x
                                    }

                                    SwitchPointerMoveDecision.Undecided -> Unit
                                }
                            }

                            if (dragging) {
                                change.consume()
                                val dragDx = change.position.x - dragOriginX
                                val signedDelta = if (isRtl) -dragDx else dragDx
                                dragFraction = (startFrac + signedDelta / travelPx).coerceIn(0f, 1f)
                            }
                        }
                    } finally {
                        if (!settled && (isPointerHeld || isDraggingThumb || !dragFraction.isNaN())) {
                            val fallbackFrac = readLiveFraction()
                            isPointerHeld = false
                            isDraggingThumb = false
                            settleReleaseToTarget(
                                targetChecked = displayedTarget,
                                emitCallback = false,
                                handoffFraction = fallbackFrac,
                                wasDragged = dragging,
                            )
                        }
                    }
                }
            }
    } else {
        Modifier
    }

    // 持久稳定分配 LayerBackdrop 与卡片底色虚拟 Backdrop，避免按压瞬间动态挂载 Modifier.Node 导致丢帧与首帧空坐标
    val trackLayerBackdrop = if (resolvedTier.usesLensRefraction) rememberLayerBackdrop() else null
    val cardSurfaceColor = colors.surface
    val cardSurfaceBackdrop = if (resolvedTier.usesLensRefraction && !forceDarkGlass) {
        rememberCanvasBackdrop {
            drawRect(color = cardSurfaceColor)
        }
    } else {
        null
    }
    val combinedLensBackdrop: Backdrop = when {
        trackLayerBackdrop != null && !forceDarkGlass && cardSurfaceBackdrop != null ->
            rememberCombinedBackdrop(cardSurfaceBackdrop, trackLayerBackdrop)
        trackLayerBackdrop != null && backdrop !== emptyBackdrop() ->
            rememberCombinedBackdrop(backdrop, trackLayerBackdrop)
        trackLayerBackdrop != null -> trackLayerBackdrop
        else -> emptyBackdrop()
    }
    val canUseRealtimeLens = resolvedTier.usesLensRefraction &&
        !isGlassOff &&
        !a11y.reduceTransparency &&
        !a11y.reduceMotion &&
        combinedLensBackdrop !== emptyBackdrop()
    val showRealtimeLensBox by remember(canUseRealtimeLens) {
        derivedStateOf {
            canUseRealtimeLens && liftAnimatable.value > 0.005f
        }
    }
    val switchShapePath = remember { Path() }

    // 外层严格保持 64dp x 32dp 紧凑占位且不加 .clip()，允许 50dp x 38dp 液态玻璃透镜与柔影自然上下越界悬浮
    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
            .then(unifiedGestureModifier)
            .size(width = 64.dp, height = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        // 1. 轨道层（在实时折射档位下四周持久外扩 12dp 录制进 trackLayerBackdrop，防止 50x38dp 越界透镜边缘采样越界裁切）
        Canvas(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val padPx = 12.dp.roundToPx()
                    val expandedW = constraints.maxWidth + padPx * 2
                    val expandedH = constraints.maxHeight + padPx * 2
                    val placeable = measurable.measure(Constraints.fixed(expandedW, expandedH))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(-padPx, -padPx)
                    }
                }
                .then(if (trackLayerBackdrop != null) Modifier.layerBackdrop(trackLayerBackdrop) else Modifier),
        ) {
            val curFraction = readLiveFraction()
            val curLift = readLiftProgress()
            val curMetrics = computeLiquidSwitchVisualMetrics(
                fraction = curFraction,
                liftProgress = curLift,
                isRtl = isRtl,
            )
            val drawingRealtimeLens = canUseRealtimeLens && curLift > 0.005f

            val padPx = 12.dp.toPx()
            translate(left = padPx, top = padPx) {
                val trackW = curMetrics.trackWidthDp.dp.toPx()
                val trackH = curMetrics.trackHeightDp.dp.toPx()
                val trackTop = curMetrics.trackTopDp.dp.toPx()
                val trackRadius = trackH * 0.5f

                // 底层全尺寸 64x28dp 中性灰轨道胶囊（静止态无任何虚假白边）
                buildIosContinuousRoundedRectPath(
                    outPath = switchShapePath,
                    left = 0f,
                    top = trackTop,
                    right = trackW,
                    bottom = trackTop + trackH,
                    topLeftRadius = trackRadius,
                )
                drawPath(
                    path = switchShapePath,
                    color = uncheckedTrackColor,
                )

                // 翠绿激活内芯胶囊：中段呈约 14dp 高内舌供凸透镜放大，抵达终点铺满 64x28dp 折射出饱满绿环
                if (curMetrics.greenAlpha > 0.005f) {
                    val greenH = curMetrics.greenHeightDp.dp.toPx()
                    val greenW = curMetrics.greenWidthDp.dp.toPx()
                    val greenLeft = curMetrics.greenLeftDp.dp.toPx()
                    val greenTop = curMetrics.greenTopDp.dp.toPx()
                    val greenRadius = greenH * 0.5f
                    buildIosContinuousRoundedRectPath(
                        outPath = switchShapePath,
                        left = greenLeft,
                        top = greenTop,
                        right = greenLeft + greenW,
                        bottom = greenTop + greenH,
                        topLeftRadius = greenRadius,
                    )
                    drawPath(
                        path = switchShapePath,
                        color = checkedTrackColor.copy(alpha = curMetrics.greenAlpha),
                    )
                }

                // 仅在键盘聚焦或开启「增强对比度」时绘制无障碍辅助描边
                if (focused || a11y.increaseContrast) {
                    val rimPx = 1.2.dp.toPx()
                    val halfRim = rimPx * 0.5f
                    val rimColor = if (focused) {
                        LiquidGlassVariant.Tinted.IceBlue.copy(alpha = 0.88f)
                    } else if (isNight) {
                        Color.White.copy(alpha = 0.50f)
                    } else {
                        Color(0xFF1E293B).copy(alpha = 0.38f)
                    }
                    buildIosContinuousRoundedRectPath(
                        outPath = switchShapePath,
                        left = halfRim,
                        top = trackTop + halfRim,
                        right = trackW - halfRim,
                        bottom = trackTop + trackH - halfRim,
                        topLeftRadius = (trackRadius - halfRim).coerceAtLeast(0f),
                    )
                    drawPath(
                        path = switchShapePath,
                        color = rimColor,
                        style = Stroke(width = rimPx),
                    )
                }

                // 静止态或非 AGSL 降级态下直接绘制 39x24dp 实心纯白扁胶囊（或 Lightweight 空心绿环透镜）
                if (!drawingRealtimeLens) {
                    val thumbW = curMetrics.thumbWidthDp.dp.toPx()
                    val thumbH = curMetrics.thumbHeightDp.dp.toPx()
                    val thumbLeft = curMetrics.thumbLeftDp.dp.toPx()
                    val thumbTop = curMetrics.thumbTopDp.dp.toPx()
                    val thumbRadius = thumbH * 0.5f

                    val shadowOffsetY = 1.2.dp.toPx()
                    buildIosContinuousRoundedRectPath(
                        outPath = switchShapePath,
                        left = thumbLeft,
                        top = thumbTop + shadowOffsetY,
                        right = thumbLeft + thumbW,
                        bottom = thumbTop + shadowOffsetY + thumbH,
                        topLeftRadius = thumbRadius,
                    )
                    drawPath(
                        path = switchShapePath,
                        color = Color.Black.copy(alpha = if (isNight) 0.28f else 0.14f),
                    )
                    val whiteAlpha = if (isGlassOff || a11y.reduceTransparency) {
                        1f
                    } else {
                        curMetrics.whiteFillAlpha.coerceAtLeast(0.08f)
                    }
                    buildIosContinuousRoundedRectPath(
                        outPath = switchShapePath,
                        left = thumbLeft,
                        top = thumbTop,
                        right = thumbLeft + thumbW,
                        bottom = thumbTop + thumbH,
                        topLeftRadius = thumbRadius,
                    )
                    drawPath(
                        path = switchShapePath,
                        color = Color.White.copy(alpha = whiteAlpha),
                    )
                    if (curLift > 0.05f && !isGlassOff && !a11y.reduceTransparency) {
                        val rimTint = lerp(Color.White, checkedTrackColor, curMetrics.greenAlpha * 0.45f)
                        val inset = 0.6.dp.toPx()
                        buildIosContinuousRoundedRectPath(
                            outPath = switchShapePath,
                            left = thumbLeft + inset,
                            top = thumbTop + inset,
                            right = thumbLeft + thumbW - inset,
                            bottom = thumbTop + thumbH - inset,
                            topLeftRadius = (thumbRadius - inset).coerceAtLeast(0f),
                        )
                        drawPath(
                            path = switchShapePath,
                            color = rimTint.copy(alpha = 0.90f),
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                    }
                }
            }
        }

        // 2. Lift-to-Glass 激活态：50dp x 38dp 越界全透明 AGSL 凸透镜胶囊
        if (showRealtimeLensBox) {
            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val curFraction = readLiveFraction()
                        val curLift = readLiftProgress()
                        val curMetrics = computeLiquidSwitchVisualMetrics(
                            fraction = curFraction,
                            liftProgress = curLift,
                            isRtl = isRtl,
                        )
                        val curW = curMetrics.thumbWidthDp.dp.roundToPx().coerceAtLeast(8)
                        val curH = curMetrics.thumbHeightDp.dp.roundToPx().coerceAtLeast(8)
                        val leftPx = curMetrics.thumbLeftDp.dp.roundToPx()
                        val topPx = curMetrics.thumbTopDp.dp.roundToPx()
                        val placeable = measurable.measure(Constraints.fixed(curW, curH))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(leftPx, topPx)
                        }
                    }
                    .drawBackdrop(
                        backdrop = combinedLensBackdrop,
                        shape = { ContinuousCapsuleShape },
                        effects = {
                            val curLift = readLiftProgress()
                            lens(
                                refractionHeight = (12.dp * curLift).toPx(),
                                refractionAmount = (24.dp * curLift).toPx(),
                                depthEffect = true,
                                chromaticAberration = true,
                            )
                        },
                        highlight = {
                            val curLift = readLiftProgress()
                            Highlight(
                                width = 1.0.dp,
                                blurRadius = 0.9.dp,
                                alpha = 0.90f * curLift,
                                style = HighlightStyle.Default(
                                    intensity = 0.95f,
                                    angle = 45f,
                                    falloff = 1.45f,
                                ),
                            )
                        },
                        shadow = {
                            val curLift = readLiftProgress()
                            Shadow(
                                radius = 10.dp,
                                offset = DpOffset(0.dp, 3.dp),
                                color = Color.Black.copy(
                                    alpha = (if (isNight) 0.34f else 0.18f) * (0.4f + 0.6f * curLift),
                                ),
                            )
                        },
                        onDrawSurface = {
                            // 关键：DrawBackdropNode.shouldAutoInvalidate 为 false 且位移不触发坐标状态变更；
                            // 在 Draw 阶段直接读取 readLiveFraction() 与 readLiftProgress()，强制每一像素横向移动实时重采样 trackLayerBackdrop！
                            val curFraction = readLiveFraction()
                            val curLift = readLiftProgress()
                            val curMetrics = computeLiquidSwitchVisualMetrics(
                                fraction = curFraction,
                                liftProgress = curLift,
                                isRtl = isRtl,
                            )
                            val subtleGreenTint = curMetrics.greenAlpha * 0.012f * curLift
                            drawRect(color = Color.White.copy(alpha = curMetrics.whiteFillAlpha))
                            if (subtleGreenTint > 0f) {
                                drawRect(color = checkedTrackColor.copy(alpha = subtleGreenTint))
                            }
                        },
                    ),
            )
        }
    }
}

/**
 * 1:1 iOS 26 **Lift-to-Glass** 粘弹性液态玻璃交互滑块（对照视频 `02:27-02:31` 校准，全屏播放进度条、封面选帧、字幕/音效共用）：
 * - 静止态：干净纯白胶囊滑块（**`28dp × 18dp`**）配柔和扩散投影，零离屏开销；
 * - 按压拖拽态（Lift-to-Glass）：在轨道正中膨胀消融为 **`43.5dp × 31.5dp` 全透水晶凸透镜**（中心 `whiteFillAlpha -> 0f`），
 *   轨道高度保持稳定，让你透过饱满的透明透镜精确观察下方进度尖端与琥珀色 `#F59E0B` AB 标记；
 * - 粘弹性果冻物理：拖动加速时顺着方向拉长变扁（最高约 `51dp × 27.4dp`），急停/折返/脱手瞬间向内挤压膨高回弹（约 `39.2dp × 35dp`）
 *   并伴随玻璃质心微滞后惯性，同时按透镜实时尺寸比例调制 AGSL 曲面折射与微色散，在左沿呈现出标志性的锐利彩色弯月面折射弧。
 */
@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    bufferedFraction: Float? = null,
    markerFractions: List<Float> = emptyList(),
    enabled: Boolean = true,
    interactive: Boolean = true,
    isExternallyDragging: Boolean = false,
    trackHeight: Dp = 5.dp,
    thumbSize: Dp = 18.dp,
    forceDarkGlass: Boolean = false,
    onValueChangeFinished: (() -> Unit)? = null,
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    val context = LocalContext.current
    val densityObj = LocalDensity.current
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val resolvedTier = LocalGlassRenderTier.current.resolve(context)
    val isGlassOff = resolvedTier == GlassRenderTier.Off && !forceDarkGlass
    val disableMotionEffects = a11y.reduceMotion || isGlassOff

    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val span = (maxVal - minVal).coerceAtLeast(1e-6f)
    val clampedFraction = ((value - minVal) / span).coerceIn(0f, 1f)

    // 拖拽期间采用本地同步 FloatState 零延迟直驱视觉，绕开父级大树（如 PlayerHudOverlay）重组延迟
    val liveFractionState = remember { mutableFloatStateOf(clampedFraction) }
    liveFractionState.floatValue = clampedFraction
    val dragFractionState = remember { mutableFloatStateOf(Float.NaN) }
    val trackUsableWidthDpState = remember { mutableFloatStateOf(240f) }

    var isDragging by remember { mutableStateOf(false) }
    val activeScrub = (isDragging || isExternallyDragging) && enabled

    val physicsState = remember { LiquidSliderPhysicsState() }

    fun readDisplayFraction(): Float {
        val liveDrag = dragFractionState.floatValue
        val externalFrac = liveFractionState.floatValue
        return (if (!liveDrag.isNaN()) liveDrag else externalFrac).coerceIn(0f, 1f)
    }

    // 同步激活状态与减弱动态降级到物理状态机
    LaunchedEffect(activeScrub, disableMotionEffects) {
        if (disableMotionEffects) {
            physicsState.snapToRest()
        } else {
            physicsState.setActive(activeScrub, reduceMotion = false)
        }
    }

    // 屏幕横向手势快进退（isExternallyDragging）期间同样把进度位移馈入粘弹性果冻物理引擎
    var lastExternalFraction by remember { mutableFloatStateOf(clampedFraction) }
    var lastExternalUpdateNanos by remember { mutableStateOf(0L) }
    LaunchedEffect(clampedFraction, isExternallyDragging, isDragging, disableMotionEffects) {
        val nowNanos = System.nanoTime()
        if (!isDragging && isExternallyDragging && enabled && !disableMotionEffects) {
            val deltaFrac = clampedFraction - lastExternalFraction
            if (abs(deltaFrac) > 0.0005f) {
                val dtSec = if (lastExternalUpdateNanos == 0L) {
                    1f / 60f
                } else {
                    ((nowNanos - lastExternalUpdateNanos) / 1_000_000_000f).coerceIn(0.004f, 0.050f)
                }
                val deltaXDp = deltaFrac * trackUsableWidthDpState.floatValue
                physicsState.onPositionMoved(deltaXDp = deltaXDp, dtSec = dtSec, reduceMotion = false)
            }
        }
        lastExternalFraction = clampedFraction
        lastExternalUpdateNanos = nowNanos
    }

    // 按需 120Hz 帧驱动循环：收敛后自动退出，静止期零 CPU 开销
    LaunchedEffect(physicsState, physicsState.runToken, disableMotionEffects) {
        if (disableMotionEffects) {
            physicsState.snapToRest()
            return@LaunchedEffect
        }
        var lastFrameNanos = 0L
        while (physicsState.isRunning) {
            val keepGoing = withFrameNanos { frameNanos ->
                val dtSec = if (lastFrameNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
                }
                lastFrameNanos = frameNanos
                physicsState.step(dtSec)
            }
            if (!keepGoing) break
        }
    }

    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)
    val currentDisableMotion by rememberUpdatedState(disableMotionEffects)

    val fillColor = if (forceDarkGlass) Color.White else LiquidGlassVariant.Tinted.IceBlue
    val bufferedColor = if (isNight) Color.White.copy(alpha = 0.28f) else Color(0xFF475569).copy(alpha = 0.24f)

    val trackPadDp = 22.dp
    val backdropPadXDp = 16.dp
    val backdropPadYDp = 18.dp

    val pointerModifier = if (interactive) {
        Modifier.pointerInput(enabled, minVal, maxVal) {
            if (!enabled) return@pointerInput
            val trackPadPx = trackPadDp.toPx()
            val thumbGrabRadiusPx = 18.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val usableWidth = (size.width - trackPadPx * 2f).coerceAtLeast(1f)
                val densityScale = density.coerceAtLeast(1f)
                trackUsableWidthDpState.floatValue = usableWidth / densityScale

                val startFrac = readDisplayFraction()
                val curThumbCenterX = trackPadPx + usableWidth * startFrac
                // 直接按住滑块本体时记录指尖偏心距，避免按下瞬间进度条跳变；点按轨道其他区域则立即跳转定位
                val grabOffsetX = if (abs(down.position.x - curThumbCenterX) <= thumbGrabRadiusPx) {
                    down.position.x - curThumbCenterX
                } else {
                    0f
                }

                fun emitAt(targetCenterX: Float): Float {
                    val rawFrac = ((targetCenterX - trackPadPx) / usableWidth).coerceIn(0f, 1f)
                    dragFractionState.floatValue = rawFrac
                    val r = currentRange
                    val nextVal = r.start + (r.endInclusive - r.start) * rawFrac
                    currentOnChange(nextVal)
                    return rawFrac
                }

                isDragging = true
                physicsState.setActive(active = true, reduceMotion = currentDisableMotion)
                down.consume()

                val initialTargetX = down.position.x - grabOffsetX
                val initialFrac = emitAt(initialTargetX)
                val jumpDeltaXDp = ((initialFrac - startFrac) * usableWidth) / densityScale
                if (abs(jumpDeltaXDp) > 2f) {
                    // 点击轨道远端跳转时给予克制的初速度拉伸反馈
                    physicsState.onPositionMoved(
                        deltaXDp = jumpDeltaXDp.coerceIn(-16f, 16f),
                        dtSec = 0.020f,
                        reduceMotion = currentDisableMotion,
                    )
                }

                var lastCenterX = trackPadPx + usableWidth * initialFrac
                var lastUptimeMs = down.uptimeMillis

                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break
                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                            change.consume()
                            break
                        }
                        val moved = change.positionChangedIgnoreConsumed()
                        change.consume()
                        if (moved) {
                            val nextFrac = emitAt(change.position.x - grabOffsetX)
                            val nextCenterX = trackPadPx + usableWidth * nextFrac
                            val deltaXDp = (nextCenterX - lastCenterX) / densityScale
                            val dtSec = ((change.uptimeMillis - lastUptimeMs) / 1000f).coerceIn(0.004f, 0.050f)
                            if (abs(deltaXDp) > 0.01f) {
                                physicsState.onPositionMoved(
                                    deltaXDp = deltaXDp,
                                    dtSec = dtSec,
                                    reduceMotion = currentDisableMotion,
                                )
                            }
                            lastCenterX = nextCenterX
                            lastUptimeMs = change.uptimeMillis
                        }
                    }
                } finally {
                    isDragging = false
                    physicsState.setActive(active = false, reduceMotion = currentDisableMotion)
                    currentOnFinished?.invoke()
                    dragFractionState.floatValue = Float.NaN
                }
            }
        }
    } else {
        Modifier
    }

    // 持久稳定分配 LayerBackdrop 与底衬 Backdrop：
    // - 非暗晶模式组合卡片底色 + 轨道层；
    // - 暗晶播放页模式组合视频 Backdrop + 匹配 Clear 胶囊的极薄暗底 + 轨道层（省电 SurfaceView 无视频 Backdrop 时仍有深色底衬可供清晰折射）。
    val trackLayerBackdrop = if (resolvedTier.usesLensRefraction) rememberLayerBackdrop() else null
    val cardSurfaceColorState = rememberUpdatedState(colors.surface)
    val cardSurfaceBackdrop = if (resolvedTier.usesLensRefraction && !forceDarkGlass) {
        rememberCanvasBackdrop {
            drawRect(color = cardSurfaceColorState.value)
        }
    } else {
        null
    }
    val hasExternalVideoBackdrop = backdrop !== emptyBackdrop()
    val darkTintAlphaState = rememberUpdatedState(if (hasExternalVideoBackdrop) 0.16f else 0.72f)
    val darkPanelTintBackdrop = if (resolvedTier.usesLensRefraction && forceDarkGlass) {
        rememberCanvasBackdrop {
            drawRect(color = Color(0xFF0C1018).copy(alpha = darkTintAlphaState.value))
        }
    } else {
        null
    }
    val combinedLensBackdrop: Backdrop = when {
        trackLayerBackdrop != null && !forceDarkGlass && cardSurfaceBackdrop != null ->
            rememberCombinedBackdrop(cardSurfaceBackdrop, trackLayerBackdrop)
        trackLayerBackdrop != null && forceDarkGlass && darkPanelTintBackdrop != null && hasExternalVideoBackdrop ->
            rememberCombinedBackdrop(backdrop, darkPanelTintBackdrop, trackLayerBackdrop)
        trackLayerBackdrop != null && forceDarkGlass && darkPanelTintBackdrop != null ->
            rememberCombinedBackdrop(darkPanelTintBackdrop, trackLayerBackdrop)
        trackLayerBackdrop != null && hasExternalVideoBackdrop ->
            rememberCombinedBackdrop(backdrop, trackLayerBackdrop)
        trackLayerBackdrop != null -> trackLayerBackdrop
        else -> emptyBackdrop()
    }
    val canUseRealtimeLens = resolvedTier.usesLensRefraction &&
        !isGlassOff &&
        !a11y.reduceTransparency &&
        !a11y.reduceMotion &&
        combinedLensBackdrop !== emptyBackdrop()

    // 按下瞬间即挂载实时透镜节点（首帧 lift = 0f、whiteFillAlpha = 1f，避免首帧跳闪或空坐标缺帧）；完全收敛休眠后移出节点实现 0% 闲置 GPU 开销
    val showRealtimeLensBox by remember(canUseRealtimeLens) {
        derivedStateOf {
            canUseRealtimeLens && (
                activeScrub ||
                    physicsState.lift > 0.002f ||
                    physicsState.isRunning
                )
        }
    }

    // 缓存静止态纯白胶囊柔光扩散阴影画笔（零帧内分配）
    val restShadowPaint = remember(isNight, densityObj.density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.FILL
                color = Color.Black.copy(alpha = if (isNight) 0.34f else 0.18f).toArgb()
                maskFilter = BlurMaskFilter(4.5f * densityObj.density, BlurMaskFilter.Blur.NORMAL)
            }
        } else {
            null
        }
    }

    val containerHeight = maxOf(thumbSize + 20.dp, 38.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(containerHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .then(pointerModifier),
        contentAlignment = Alignment.Center,
    ) {
            val sliderShapePath = remember { Path() }
            Canvas(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val padX = backdropPadXDp.roundToPx()
                    val padY = backdropPadYDp.roundToPx()
                    val placeable = measurable.measure(
                        Constraints.fixed(
                            constraints.maxWidth + padX * 2,
                            constraints.maxHeight + padY * 2,
                        )
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(-padX, -padY)
                    }
                }
                .then(if (trackLayerBackdrop != null) Modifier.layerBackdrop(trackLayerBackdrop) else Modifier),
        ) {
            val curFraction = readDisplayFraction()
            val curLift = if (disableMotionEffects) 0f else physicsState.lift
            val curStretch = if (disableMotionEffects) 0f else physicsState.jellyStretch
            val curLagX = if (disableMotionEffects) 0f else physicsState.centerLagXDp
            val curSliderMetrics = computeLiquidSliderVisualMetrics(
                liftProgress = curLift,
                jellyStretch = curStretch,
                centerLagXDp = curLagX,
            )
            val drawingRealtimeLens = showRealtimeLensBox

            // 使用与 Modifier.layout 完全一致的整数像素偏移，确保非整数屏幕密度下轨道与透镜 0.0px 严格对齐
            val padXPx = backdropPadXDp.roundToPx().toFloat()
            val padYPx = backdropPadYDp.roundToPx().toFloat()
            translate(left = padXPx, top = padYPx) {
                val w = (size.width - padXPx * 2f).coerceAtLeast(1f)
                val h = (size.height - padYPx * 2f).coerceAtLeast(1f)
                if (w <= 1f) return@translate

                val pad = trackPadDp.toPx()
                val trackLeft = pad
                val trackRight = (w - pad).coerceAtLeast(trackLeft + 1f)
                val trackW = trackRight - trackLeft
                trackUsableWidthDpState.floatValue = (trackW / density).coerceAtLeast(1f)

                // 与参考视频 2:27-2:31 一致：拖动期间轨道保持恒定纤细高度，不发胖挤压透明视窗
                val effectiveTrackH = trackHeight.toPx()
                val trackTop = (h - effectiveTrackH) * 0.5f
                val trackRadius = effectiveTrackH * 0.5f

                // 1. 轨道底槽
                val trackColor = when {
                    isGlassOff -> colors.surfaceVariant
                    forceDarkGlass -> Color.White.copy(alpha = if (a11y.increaseContrast) 0.38f else 0.26f)
                    isNight -> Color(0xFF323846)
                    else -> Color(0xFFE3E6EC)
                }
                buildIosContinuousRoundedRectPath(
                    outPath = sliderShapePath,
                    left = trackLeft,
                    top = trackTop,
                    right = trackLeft + trackW,
                    bottom = trackTop + effectiveTrackH,
                    topLeftRadius = trackRadius,
                )
                drawPath(
                    path = sliderShapePath,
                    color = trackColor,
                )

                // 2. 缓冲段
                if (bufferedFraction != null && bufferedFraction > 0.001f) {
                    val bufW = (trackW * bufferedFraction.coerceIn(0f, 1f)).coerceAtLeast(effectiveTrackH)
                    buildIosContinuousRoundedRectPath(
                        outPath = sliderShapePath,
                        left = trackLeft,
                        top = trackTop,
                        right = trackLeft + bufW,
                        bottom = trackTop + effectiveTrackH,
                        topLeftRadius = trackRadius,
                    )
                    drawPath(
                        path = sliderShapePath,
                        color = bufferedColor,
                    )
                }

                // 3. 已填充进度段（圆润端头精准停在进度值处，透过透明凸透镜清晰读数并在左沿折出彩色弯月弧）
                val activeW = (trackW * curFraction).coerceIn(0f, trackW)
                if (activeW > 0.5f) {
                    val drawActiveW = activeW.coerceAtLeast(effectiveTrackH * 0.5f)
                    buildIosContinuousRoundedRectPath(
                        outPath = sliderShapePath,
                        left = trackLeft,
                        top = trackTop,
                        right = trackLeft + drawActiveW,
                        bottom = trackTop + effectiveTrackH,
                        topLeftRadius = trackRadius,
                    )
                    drawPath(
                        path = sliderShapePath,
                        color = fillColor,
                    )
                }

                // 4. 琥珀色 #F59E0B A-B 区间标记点
                markerFractions.forEach { mf ->
                    val mx = trackLeft + trackW * mf.coerceIn(0f, 1f)
                    val markerR = (effectiveTrackH * 0.80f).coerceAtLeast(3.5.dp.toPx())
                    drawCircle(
                        color = Color(0xFFF59E0B),
                        radius = markerR,
                        center = Offset(mx, h * 0.5f),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.78f),
                        radius = markerR,
                        center = Offset(mx, h * 0.5f),
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                }

                // 5. 静止态 28x18dp 纯白胶囊滑块（带柔和扩散投影）或非 AGSL 降级态粘弹性透明水晶胶囊
                if (!drawingRealtimeLens) {
                    val thumbCenterX = trackLeft + trackW * curFraction + curSliderMetrics.centerLagXDp.dp.toPx()
                    val curW = curSliderMetrics.thumbWidthDp.dp.toPx()
                    val curH = curSliderMetrics.thumbHeightDp.dp.toPx()
                    val thumbLeft = thumbCenterX - curW * 0.5f
                    val thumbTop = h * 0.5f - curH * 0.5f
                    val thumbRadius = curH * 0.5f

                    // 柔和扩散投影（API 28+ 真实高斯模糊投影，避免生硬纯黑偏移块）
                    val shadowOffsetY = lerpFloatVal(1.6f, 3.6f, curLift.coerceIn(0f, 1f)).dp.toPx()
                    if (restShadowPaint != null) {
                        buildIosContinuousRoundedRectPath(
                            outPath = sliderShapePath,
                            left = thumbLeft,
                            top = thumbTop + shadowOffsetY,
                            right = thumbLeft + curW,
                            bottom = thumbTop + curH + shadowOffsetY,
                            topLeftRadius = thumbRadius,
                        )
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawPath(
                                sliderShapePath.asAndroidPath(),
                                restShadowPaint,
                            )
                        }
                    } else {
                        buildIosContinuousRoundedRectPath(
                            outPath = sliderShapePath,
                            left = thumbLeft - 1.dp.toPx(),
                            top = thumbTop + shadowOffsetY,
                            right = thumbLeft + curW + 1.dp.toPx(),
                            bottom = thumbTop + shadowOffsetY + curH + 1.dp.toPx(),
                            topLeftRadius = thumbRadius,
                        )
                        drawPath(
                            path = sliderShapePath,
                            color = Color.Black.copy(alpha = if (isNight) 0.18f else 0.09f),
                        )
                        buildIosContinuousRoundedRectPath(
                            outPath = sliderShapePath,
                            left = thumbLeft,
                            top = thumbTop + shadowOffsetY * 0.65f,
                            right = thumbLeft + curW,
                            bottom = thumbTop + shadowOffsetY * 0.65f + curH,
                            topLeftRadius = thumbRadius,
                        )
                        drawPath(
                            path = sliderShapePath,
                            color = Color.Black.copy(alpha = if (isNight) 0.22f else 0.11f),
                        )
                    }

                    val opticLift = curLift.coerceIn(0f, 1f)
                    val whiteAlpha = if (isGlassOff || a11y.reduceTransparency) {
                        1f
                    } else {
                        curSliderMetrics.whiteFillAlpha
                    }
                    if (whiteAlpha > 0.005f || (opticLift > 0.04f && !isGlassOff && !a11y.reduceTransparency)) {
                        buildIosContinuousRoundedRectPath(
                            outPath = sliderShapePath,
                            left = thumbLeft,
                            top = thumbTop,
                            right = thumbLeft + curW,
                            bottom = thumbTop + curH,
                            topLeftRadius = thumbRadius,
                        )
                    }
                    if (whiteAlpha > 0.005f) {
                        drawPath(
                            path = sliderShapePath,
                            color = Color.White.copy(alpha = whiteAlpha),
                        )
                    }

                    // 轻量降级模式浮起态：绘制 3D 穹顶玻璃深度、底部焦散反光与锐利镜面高光环
                    if (opticLift > 0.04f && !isGlassOff && !a11y.reduceTransparency) {
                        drawPath(
                            path = sliderShapePath,
                            brush = Brush.verticalGradient(
                                0.0f to (if (isNight) Color.White else Color.Black).copy(alpha = 0.06f * opticLift),
                                0.35f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1.0f to Color.White.copy(alpha = 0.18f * opticLift),
                                startY = thumbTop,
                                endY = thumbTop + curH,
                            ),
                        )
                        val strokePx = 1.15.dp.toPx()
                        val halfStroke = strokePx * 0.5f
                        buildIosContinuousRoundedRectPath(
                            outPath = sliderShapePath,
                            left = thumbLeft + halfStroke,
                            top = thumbTop + halfStroke,
                            right = thumbLeft + curW - halfStroke,
                            bottom = thumbTop + curH - halfStroke,
                            topLeftRadius = (thumbRadius - halfStroke).coerceAtLeast(1f),
                        )
                        drawPath(
                            path = sliderShapePath,
                            brush = Brush.linearGradient(
                                0f to Color.White.copy(alpha = 0.92f * opticLift),
                                0.45f to Color.White.copy(alpha = 0.42f * opticLift),
                                1f to Color.White.copy(alpha = 0.85f * opticLift),
                                start = Offset(thumbLeft, thumbTop),
                                end = Offset(thumbLeft + curW, thumbTop + curH),
                            ),
                            style = Stroke(width = strokePx),
                        )
                    }
                }
            }
        }

        // 6. 按压拖拽激活态：粘弹性全透明 AGSL 凸透镜胶囊（按实时拉伸/挤压尺寸重建真胶囊曲率与比例折射）
        if (showRealtimeLensBox) {
            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val curFraction = readDisplayFraction()
                        val curSliderMetrics = computeLiquidSliderVisualMetrics(
                            liftProgress = physicsState.lift,
                            jellyStretch = physicsState.jellyStretch,
                            centerLagXDp = physicsState.centerLagXDp,
                        )
                        val w = constraints.maxWidth.toFloat()
                        val h = constraints.maxHeight.toFloat()
                        val pad = trackPadDp.toPx()
                        val trackW = (w - pad * 2f).coerceAtLeast(1f)
                        val centerX = pad + trackW * curFraction + curSliderMetrics.centerLagXDp.dp.toPx()
                        val curW = curSliderMetrics.thumbWidthDp.dp.roundToPx().coerceAtLeast(8)
                        val curH = curSliderMetrics.thumbHeightDp.dp.roundToPx().coerceAtLeast(8)
                        val leftPx = (centerX - curW * 0.5f).roundToInt()
                        val topPx = (h * 0.5f - curH * 0.5f).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(curW, curH))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(leftPx, topPx)
                        }
                    }
                    .drawBackdrop(
                        backdrop = combinedLensBackdrop,
                        shape = { ContinuousCapsuleShape },
                        effects = {
                            val curSliderMetrics = computeLiquidSliderVisualMetrics(
                                liftProgress = physicsState.lift,
                                jellyStretch = physicsState.jellyStretch,
                                centerLagXDp = physicsState.centerLagXDp,
                            )
                            val rhPx = curSliderMetrics.refractionHeightDp.dp.toPx()
                            val raPx = curSliderMetrics.refractionAmountDp.dp.toPx()
                            if (rhPx > 0.5f && raPx > 0.5f) {
                                lens(
                                    refractionHeight = rhPx,
                                    refractionAmount = raPx,
                                    depthEffect = true,
                                    chromaticAberration = true,
                                )
                            }
                        },
                        highlight = {
                            val opticLift = physicsState.lift.coerceIn(0f, 1f)
                            if (opticLift > 0.01f) {
                                Highlight(
                                    width = 1.05.dp,
                                    blurRadius = 0.65.dp,
                                    alpha = 0.94f * opticLift,
                                    style = HighlightStyle.Default(
                                        intensity = 1.0f,
                                        angle = 45f,
                                        falloff = 1.35f,
                                    ),
                                )
                            } else {
                                null
                            }
                        },
                        innerShadow = {
                            val opticLift = physicsState.lift.coerceIn(0f, 1f)
                            if (opticLift > 0.02f) {
                                InnerShadow(
                                    radius = 3.5.dp,
                                    offset = DpOffset(0.dp, 1.5.dp),
                                    color = Color.Black.copy(
                                        alpha = (if (isNight) 0.24f else 0.11f) * opticLift,
                                    ),
                                )
                            } else {
                                null
                            }
                        },
                        shadow = {
                            val opticLift = physicsState.lift.coerceIn(0f, 1f)
                            Shadow(
                                radius = lerpFloatVal(5f, 12f, opticLift).dp,
                                offset = DpOffset(0.dp, lerpFloatVal(1.6f, 4.0f, opticLift).dp),
                                color = Color.Black.copy(
                                    alpha = (if (isNight) 0.38f else 0.17f) * (0.45f + 0.55f * opticLift),
                                ),
                            )
                        },
                        onDrawSurface = {
                            // 关键：在 Draw 阶段直接读取实时进度与全部物理状态，
                            // 强制 DrawBackdropNode (shouldAutoInvalidate = false) 在滑块每一像素位移与果冻形变帧实时重采样底层轨道！
                            val curFraction = readDisplayFraction()
                            val curLift = physicsState.lift
                            val curStretch = physicsState.jellyStretch
                            val curLagX = physicsState.centerLagXDp
                            val opticLift = curLift.coerceIn(0f, 1f)
                            val curSliderMetrics = computeLiquidSliderVisualMetrics(
                                liftProgress = curLift,
                                jellyStretch = curStretch,
                                centerLagXDp = curLagX,
                            )

                            // 1. 细腻的 3D 凸透镜穹顶厚度与下沿焦散反光（中央 30%-72% 严格全透明，零雾霾遮挡下方进度尖端）
                            if (opticLift > 0.02f) {
                                val topShadeColor = if (isNight) {
                                    Color.White.copy(alpha = 0.06f * opticLift)
                                } else {
                                    Color.Black.copy(alpha = 0.055f * opticLift)
                                }
                                val bottomCausticColor = Color.White.copy(
                                    alpha = (if (isNight) 0.13f else 0.16f) * opticLift,
                                )
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.00f to topShadeColor,
                                        0.30f to Color.Transparent,
                                        0.72f to Color.Transparent,
                                        1.00f to bottomCausticColor,
                                    ),
                                )
                            }

                            // 2. 纯白实心胶囊 -> 0.00f 全透水晶平滑消融/凝结层（利用 curFraction 极微扰动确保静态位也追踪快照依赖）
                            val whiteAlpha = curSliderMetrics.whiteFillAlpha
                            if (whiteAlpha > 0.001f || curFraction < -1f) {
                                drawRect(color = Color.White.copy(alpha = whiteAlpha.coerceIn(0f, 1f)))
                            }
                        },
                    ),
            )
        }
    }
}

/**
 * 仿 iOS 26 圆形液态玻璃复选框。
 */
@Composable
fun LiquidGlassCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off

    val a11y = LocalLiquidAccessibility.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val checkProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonBounceSpring,
        label = "liquid_checkbox_progress",
    )

    val checkPath = remember { Path() }
    val interactiveModifier = if (onCheckedChange != null) {
        Modifier
            .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .liquidTouchFeedback(enabled = enabled, expandScale = 1.06f, interactionSource = interactionSource)
            .then(interactiveModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            drawGlassSelectionCircle(
                progress = checkProgress,
                isNight = isNight,
                isGlassOff = isGlassOff,
                focused = focused,
                primaryColor = LiquidGlassVariant.Tinted.IceBlue,
                onPrimaryColor = Color.White,
                uncheckedBorderColor = colors.textSecondary.copy(alpha = 0.65f),
                checkPath = checkPath,
            )
        }
    }
}

/**
 * 仿 iOS 26 圆形液态玻璃单选指示器。
 */
@Composable
fun LiquidGlassRadioIndicator(
    selected: Boolean,
    modifier: Modifier = Modifier,
    forceDarkGlass: Boolean = false,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off && !forceDarkGlass
    val a11y = LocalLiquidAccessibility.current

    val selectProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonBounceSpring,
        label = "liquid_radio_progress",
    )
    val checkPath = remember { Path() }

    Canvas(modifier = modifier.size(22.dp)) {
        drawGlassSelectionCircle(
            progress = selectProgress,
            isNight = isNight,
            isGlassOff = isGlassOff,
            focused = false,
            primaryColor = LiquidGlassVariant.Tinted.IceBlue,
            onPrimaryColor = Color.White,
            uncheckedBorderColor = colors.textSecondary.copy(alpha = 0.65f),
            checkPath = checkPath,
        )
    }
}

private fun DrawScope.drawGlassSelectionCircle(
    progress: Float,
    isNight: Boolean,
    isGlassOff: Boolean,
    focused: Boolean,
    primaryColor: Color,
    onPrimaryColor: Color,
    uncheckedBorderColor: Color,
    checkPath: Path,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val clamped = progress.coerceIn(0f, 1f)
    val radius = min(w, h) * 0.5f
    val center = Offset(w * 0.5f, h * 0.5f)

    if (isGlassOff) {
        if (clamped > 0.01f) {
            drawCircle(color = primaryColor.copy(alpha = clamped), radius = radius, center = center)
        }
        val strokePx = 1.5.dp.toPx()
        if (clamped < 0.99f) {
            drawCircle(
                color = uncheckedBorderColor.copy(alpha = uncheckedBorderColor.alpha * (1f - clamped)),
                radius = (radius - strokePx * 0.5f).coerceAtLeast(1f),
                center = center,
                style = Stroke(width = strokePx),
            )
        }
        drawAnimatedCheckmark(clamped, onPrimaryColor, 2.dp.toPx(), checkPath)
        return
    }

    val uncheckedBg = if (isNight) Color(0xFF0F172A).copy(alpha = 0.36f) else Color(0xFF64748B).copy(alpha = 0.12f)
    val checkedTop = lerp(primaryColor, Color.White, if (isNight) 0.14f else 0.12f)
        .copy(alpha = 0.94f)
    val checkedBottom = primaryColor.copy(alpha = 0.92f)

    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(lerp(uncheckedBg, checkedTop, clamped), lerp(uncheckedBg, checkedBottom, clamped))
        ),
        radius = radius,
        center = center,
    )

    val rimPx = if (focused) 1.35.dp.toPx() else 1.dp.toPx()
    val topRim = lerp(
        if (isNight) Color.White.copy(alpha = 0.42f) else Color(0xFF334155).copy(alpha = 0.34f),
        Color.White.copy(alpha = 0.78f),
        clamped,
    )
    drawCircle(
        color = topRim,
        radius = (radius - rimPx * 0.5f).coerceAtLeast(1f),
        center = center,
        style = Stroke(width = rimPx),
    )

    drawAnimatedCheckmark(clamped, onPrimaryColor, 2.dp.toPx(), checkPath)
}

private fun DrawScope.drawAnimatedCheckmark(
    progress: Float,
    color: Color,
    strokeWidth: Float,
    outPath: Path,
) {
    if (progress <= 0.02f) return
    val w = size.width
    val h = size.height
    val p0x = w * 0.28f
    val p0y = h * 0.52f
    val p1x = w * 0.44f
    val p1y = h * 0.67f
    val p2x = w * 0.73f
    val p2y = h * 0.35f

    outPath.reset()
    outPath.moveTo(p0x, p0y)
    val split = 0.36f
    if (progress <= split) {
        val t = (progress / split).coerceIn(0f, 1f)
        outPath.lineTo(p0x + (p1x - p0x) * t, p0y + (p1y - p0y) * t)
    } else {
        outPath.lineTo(p1x, p1y)
        val t = ((progress - split) / (1f - split)).coerceIn(0f, 1f)
        outPath.lineTo(p1x + (p2x - p1x) * t, p1y + (p2y - p1y) * t)
    }

    drawPath(
        path = outPath,
        color = color.copy(alpha = (progress * 1.4f).coerceIn(0f, 1f)),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/**
 * 紧凑型胶囊徽章（用于分辨率、时长、HW/SW 解码、NEW、AB 循环标识，零离屏开销）。
 */
@Composable
fun LiquidGlassPillBadge(
    text: String,
    modifier: Modifier = Modifier,
    tintColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    fontFamily: FontFamily? = null,
    forceDarkGlass: Boolean = false,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current

    val resolvedContentColor = when {
        contentColor != Color.Unspecified -> contentColor
        tintColor != Color.Unspecified -> tintColor
        forceDarkGlass -> Color.White
        else -> colors.textPrimary
    }

    val fillColor = when {
        tintColor != Color.Unspecified -> tintColor.copy(alpha = if (isNight) 0.22f else 0.14f)
        forceDarkGlass -> Color(0x990D121C)
        isNight -> Color.White.copy(alpha = 0.10f)
        else -> Color(0xFF0F172A).copy(alpha = 0.06f)
    }

    Box(
        modifier = modifier
            .clip(ContinuousCapsuleShape)
            .background(fillColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = resolvedContentColor,
            fontFamily = fontFamily,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 13.5.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 液态玻璃进度条（支持确定进度 `0f..1f` 与不确定流动进度 `null`）。
 */
@Composable
fun LiquidGlassProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    fillColor: Color = Color.Unspecified,
) {
    val isNight = LocalIsNight.current
    val resolvedFillColor = if (fillColor != Color.Unspecified) fillColor else LiquidGlassVariant.Tinted.IceBlue

    val determinateFractionState: State<Float>? = if (progress != null) {
        animateFloatAsState(
            targetValue = progress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 160),
            label = "liquid_progress_fraction",
        )
    } else {
        null
    }

    val indeterminatePhaseState: State<Float>? = if (progress == null) {
        val transition = rememberInfiniteTransition(label = "liquid_progress_indeterminate")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "liquid_progress_phase",
        )
    } else {
        null
    }

    val progressSemantics = if (progress != null) {
        ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
    } else {
        ProgressBarRangeInfo.Indeterminate
    }

    Spacer(
        modifier = modifier
            .semantics(mergeDescendants = true) { progressBarRangeInfo = progressSemantics }
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@drawWithCache onDrawBehind {}

                val isRtl = layoutDirection == LayoutDirection.Rtl
                val radius = h * 0.5f
                val trackClipPath = Path().apply {
                    buildIosContinuousRoundedRectPath(
                        outPath = this,
                        left = 0f,
                        top = 0f,
                        right = w,
                        bottom = h,
                        topLeftRadius = radius,
                    )
                }
                val fillPath = Path()
                val trackColor = if (isNight) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    Color(0xFF64748B).copy(alpha = 0.18f)
                }

                onDrawBehind {
                    drawPath(path = trackClipPath, color = trackColor)
                    clipPath(trackClipPath) {
                        if (indeterminatePhaseState != null) {
                            val phase = indeterminatePhaseState.value
                            val segW = (w * 0.34f).coerceAtLeast(h)
                            val left = if (isRtl) w - (w + segW) * phase else -segW + (w + segW) * phase
                            buildIosContinuousRoundedRectPath(
                                outPath = fillPath,
                                left = left,
                                top = 0f,
                                right = left + segW,
                                bottom = h,
                                topLeftRadius = radius,
                            )
                            drawPath(
                                path = fillPath,
                                color = resolvedFillColor,
                            )
                        } else {
                            val fraction = determinateFractionState?.value ?: 0f
                            if (fraction > 0.001f) {
                                val fillW = (w * fraction).coerceIn(min(h, w), w)
                                val left = if (isRtl) (w - fillW) else 0f
                                buildIosContinuousRoundedRectPath(
                                    outPath = fillPath,
                                    left = left,
                                    top = 0f,
                                    right = left + fillW,
                                    bottom = h,
                                    topLeftRadius = radius,
                                )
                                drawPath(
                                    path = fillPath,
                                    color = resolvedFillColor,
                                )
                            }
                        }
                    }
                }
            },
    )
}

/**
 * 轻量无框/极薄圆按钮（120Hz 列表项右侧“更多/播放”按钮专用，零离屏开销、无伪玻璃白边）。
 */
@Composable
fun LiquidGlassCircleActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 36.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pressBgAlpha by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonSmoothFadeSpec,
        label = "liquid_circle_action_press",
    )
    val enabledAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.42f,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonSmoothFadeSpec,
        label = "liquid_circle_action_enabled",
    )
    val maxBgAlpha = if (isNight) 0.14f else 0.08f
    val bgBaseColor = if (isNight) Color.White else Color(0xFF0F172A)

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { alpha = enabledAlpha }
            .liquidTouchFeedback(enabled = enabled, expandScale = 1.06f, interactionSource = interactionSource)
            .clip(ContinuousCapsuleShape)
            .background(bgBaseColor.copy(alpha = maxBgAlpha * pressBgAlpha))
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.textSecondary) {
            content()
        }
    }
}

/**
 * 仿 iOS 26 极薄半透明填充文本输入框（无嵌套玻璃折射，适配弹窗内部零 Glass-on-Glass）。
 */
@Composable
fun LiquidGlassTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    readOnly: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    showPasteButton: Boolean = false,
    delayErrorUntilInteracted: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var hasInteracted by remember { mutableStateOf(value.text.isNotEmpty()) }
    val effectiveError = isError && (!delayErrorUntilInteracted || hasInteracted)
    val resolvedMinLines = if (singleLine) 1 else minLines.coerceAtLeast(1)
    val resolvedMaxLines = if (singleLine) 1 else maxLines.coerceAtLeast(resolvedMinLines)

    val onPasteClick: (() -> Unit)? = if (showPasteButton && !readOnly) {
        {
            val clipboard = context.getSystemService<ClipboardManager>()
            val raw = runCatching {
                clipboard?.primaryClip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.coerceToText(context)
                    ?.toString()
            }.getOrNull()
            if (!raw.isNullOrEmpty()) {
                val stripNewlines = singleLine || keyboardOptions.keyboardType == KeyboardType.Uri
                val normalized = if (stripNewlines) raw.replace("\r", "").replace("\n", "").trim() else raw
                if (normalized.isNotEmpty()) {
                    hasInteracted = true
                    onValueChange(TextFieldValue(text = normalized, selection = TextRange(normalized.length)))
                }
            }
        }
    } else {
        null
    }

    BasicTextField(
        value = value,
        onValueChange = { updated ->
            if (updated.text != value.text) hasInteracted = true
            onValueChange(updated)
        },
        modifier = modifier,
        readOnly = readOnly,
        singleLine = singleLine,
        minLines = resolvedMinLines,
        maxLines = resolvedMaxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interactionSource,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = colors.textPrimary,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        ),
        cursorBrush = SolidColor(if (effectiveError) colors.error else LiquidGlassVariant.Tinted.IceBlue),
        decorationBox = { innerTextField ->
            LiquidGlassTextFieldFrame(
                isEmpty = value.text.isEmpty(),
                focused = focused,
                isError = effectiveError,
                label = label,
                placeholder = placeholder,
                supportingText = supportingText,
                onPasteClick = onPasteClick,
                trailingContent = trailingContent,
                innerTextField = innerTextField,
            )
        },
    )
}

@Composable
fun LiquidGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    readOnly: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    showPasteButton: Boolean = false,
    delayErrorUntilInteracted: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    var textFieldValueState by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }
    val textFieldValue = if (textFieldValueState.text == value) {
        textFieldValueState
    } else {
        textFieldValueState.copy(
            text = value,
            selection = TextRange(
                textFieldValueState.selection.start.coerceIn(0, value.length),
                textFieldValueState.selection.end.coerceIn(0, value.length),
            ),
            composition = null,
        )
    }
    var lastTextValue by remember(value) { mutableStateOf(value) }

    LiquidGlassTextField(
        value = textFieldValue,
        onValueChange = { updated ->
            textFieldValueState = updated
            val changed = lastTextValue != updated.text
            lastTextValue = updated.text
            if (changed) onValueChange(updated.text)
        },
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        supportingText = supportingText,
        isError = isError,
        singleLine = singleLine,
        readOnly = readOnly,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        showPasteButton = showPasteButton,
        delayErrorUntilInteracted = delayErrorUntilInteracted,
        trailingContent = trailingContent,
    )
}

@Composable
private fun LiquidGlassTextFieldFrame(
    isEmpty: Boolean,
    focused: Boolean,
    isError: Boolean,
    label: String?,
    placeholder: String?,
    supportingText: String?,
    onPasteClick: (() -> Unit)?,
    trailingContent: (@Composable () -> Unit)?,
    innerTextField: @Composable () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val hasTrailing = onPasteClick != null || trailingContent != null

    val fillColor = if (isNight) {
        Color.White.copy(alpha = if (focused) 0.12f else 0.08f)
    } else {
        Color(0xFF0F172A).copy(alpha = if (focused) 0.07f else 0.05f)
    }
    val borderColor = when {
        isError -> colors.error
        focused -> LiquidGlassVariant.Tinted.IceBlue
        a11y.increaseContrast -> if (isNight) Color.White.copy(alpha = 0.36f) else Color(0xFF0F172A).copy(alpha = 0.28f)
        else -> if (isNight) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.10f)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = when {
                    isError -> colors.error
                    focused -> LiquidGlassVariant.Tinted.IceBlue
                    else -> colors.textSecondary
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.5.sp),
                modifier = Modifier.padding(start = 4.dp, bottom = 5.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(LiquidTextFieldShape)
                .drawWithCache {
                    val outline = LiquidTextFieldShape.createOutline(size, layoutDirection, this)
                    val clipBoundary = outline.toClipPath()
                    val strokePx = if (isError || focused) 1.35.dp.toPx() else 0.85.dp.toPx()
                    onDrawBehind {
                        drawOutline(outline = outline, color = fillColor)
                        clipPath(clipBoundary) {
                            drawOutline(outline = outline, color = borderColor, style = Stroke(width = strokePx * 2f))
                        }
                    }
                }
                .padding(
                    start = 14.dp,
                    end = if (hasTrailing) 6.dp else 14.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (isEmpty && !placeholder.isNullOrBlank()) {
                    Text(
                        text = placeholder,
                        color = colors.textSecondary.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp),
                    )
                }
                innerTextField()
            }

            if (onPasteClick != null) {
                val pasteInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(ContinuousCapsuleShape)
                        .liquidPressHighlight(pasteInteraction, ContinuousCapsuleShape)
                        .focusable(interactionSource = pasteInteraction)
                        .clickable(
                            role = Role.Button,
                            interactionSource = pasteInteraction,
                            indication = null,
                            onClick = onPasteClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = liquidText("粘贴", "Paste"),
                        tint = LiquidGlassVariant.Tinted.IceBlue,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (trailingContent != null) {
                trailingContent()
            }
        }

        if (!supportingText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = supportingText,
                color = if (isError) colors.error else colors.textSecondary,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/**
 * 仿 iOS 26 柔和按压与焦点高亮叠加层（替代默认生硬水波纹）。
 */
fun Modifier.liquidPressHighlight(
    interactionSource: MutableInteractionSource,
    shape: Shape = RectangleShape,
    forceDarkGlass: Boolean = false,
): Modifier = composed {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off && !forceDarkGlass

    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val overlayAlphaState = animateFloatAsState(
        targetValue = when {
            pressed -> 1f
            focused -> 0.78f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 95),
        label = "liquid_press_highlight_alpha",
    )

    val baseOverlayColor = when {
        isGlassOff -> colors.primary.copy(alpha = if (isNight) 0.12f else 0.08f)
        isNight -> Color.White.copy(alpha = 0.10f)
        else -> Color(0xFF0F172A).copy(alpha = 0.065f)
    }
    val focusStrokeColor = colors.primary.copy(alpha = if (isNight) 0.65f else 0.55f)

    this.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val clipBoundary = outline.toClipPath()
        val focusStroke = Stroke(width = 2.dp.toPx() * 2f)
        onDrawWithContent {
            val overlayAlpha = overlayAlphaState.value
            if (overlayAlpha > 0.005f) {
                drawOutline(
                    outline = outline,
                    color = baseOverlayColor.copy(alpha = baseOverlayColor.alpha * overlayAlpha),
                )
            }
            drawContent()
            if (focused && !pressed) {
                clipPath(clipBoundary) {
                    drawOutline(outline = outline, color = focusStrokeColor, style = focusStroke)
                }
            }
        }
    }
}
