package com.github.wangbo96.liquidplayer.design.components

import android.content.ClipboardManager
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
import com.github.wangbo96.liquidplayer.design.icons.rounded.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.glass.scaleAlpha
import com.github.wangbo96.liquidplayer.design.glass.toClipPath
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidPalette
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import kotlin.math.min

private val LiquidTextFieldShape = ContinuousRoundedCornerShape(16.dp)

@Composable
private fun resolveLiquidDividerColor(forceDarkGlass: Boolean = false): Color {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val glassTier = LocalGlassRenderTier.current
    return when {
        glassTier == GlassRenderTier.Off && !forceDarkGlass -> colors.cardBorder
        isNight -> Color.White.copy(alpha = 0.11f)
        else -> Color(0xFF0F172A).copy(alpha = 0.08f)
    }
}

/**
 * 液态玻璃水平发丝分割线（纯轻量绘制，120Hz 列表零开销）。
 */
@Composable
fun LiquidGlassDivider(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    thickness: Dp = 0.75.dp,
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
    thickness: Dp = 0.75.dp,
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
 * 仿 iOS 26 液态玻璃胶囊开关。
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    animate: Boolean = true,
    forceDarkGlass: Boolean = false,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off && !forceDarkGlass
    val primaryColor = if (forceDarkGlass) Color(0xFFE2E8F0) else colors.primary
    val onPrimaryColor = if (forceDarkGlass) Color(0xFF0F172A) else colors.onPrimary

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val thumbFractionAnimatable = remember { Animatable(if (checked) 1f else 0f) }
    var hasInitializedOnce by remember { mutableStateOf(animate) }
    LaunchedEffect(checked, animate) {
        val target = if (checked) 1f else 0f
        if (!animate || !hasInitializedOnce) {
            thumbFractionAnimatable.snapTo(target)
            if (animate) hasInitializedOnce = true
        } else {
            thumbFractionAnimatable.animateTo(
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.70f, stiffness = 540f),
            )
        }
    }
    val pressStretchState = animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "liquid_switch_stretch",
    )

    val interactiveModifier = if (onCheckedChange != null) {
        Modifier
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
            .then(interactiveModifier)
            .size(width = 50.dp, height = 30.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(width = 50.dp, height = 30.dp)) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val thumbFraction = if (!animate || !hasInitializedOnce) {
                if (checked) 1f else 0f
            } else {
                thumbFractionAnimatable.value
            }
            val pressStretch = pressStretchState.value
            val isRtl = layoutDirection == LayoutDirection.Rtl
            val trackRadius = h * 0.5f
            val cornerRadius = CornerRadius(trackRadius, trackRadius)
            val thumbInset = 3.dp.toPx()
            val baseThumbDiameter = (h - thumbInset * 2f).coerceAtLeast(4f)
            val thumbWidth = baseThumbDiameter + 3.5.dp.toPx() * pressStretch
            val travel = (w - thumbInset * 2f - thumbWidth).coerceAtLeast(0f)
            val horizontalProgress = if (isRtl) (1f - thumbFraction) else thumbFraction
            val thumbLeft = thumbInset + travel * horizontalProgress
            val thumbTop = thumbInset
            val thumbRadius = baseThumbDiameter * 0.5f

            if (isGlassOff) {
                val trackFill = lerp(colors.surfaceVariant, primaryColor, thumbFraction)
                drawRoundRect(color = trackFill, cornerRadius = cornerRadius)
                if (thumbFraction < 0.99f) {
                    val strokePx = 1.dp.toPx()
                    drawRoundRect(
                        color = colors.cardBorder.copy(alpha = 1f - thumbFraction),
                        topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                        size = Size(w - strokePx, h - strokePx),
                        cornerRadius = CornerRadius(
                            (trackRadius - strokePx * 0.5f).coerceAtLeast(1f),
                            (trackRadius - strokePx * 0.5f).coerceAtLeast(1f),
                        ),
                        style = Stroke(width = strokePx),
                    )
                }
                val thumbColor = lerp(colors.textSecondary, onPrimaryColor, thumbFraction)
                drawRoundRect(
                    color = thumbColor,
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbWidth, baseThumbDiameter),
                    cornerRadius = CornerRadius(thumbRadius, thumbRadius),
                )
                return@Canvas
            }

            val uncheckedTop = if (isNight) Color(0xFF0A101C).copy(alpha = 0.54f) else Color(0xFF64748B).copy(alpha = 0.24f)
            val uncheckedBottom = if (isNight) Color(0xFF1E293B).copy(alpha = 0.42f) else Color(0xFF94A3B8).copy(alpha = 0.18f)
            val checkedTop = if (isNight) lerp(primaryColor, Color.White, 0.12f).copy(alpha = 0.78f) else primaryColor.copy(alpha = 0.80f)
            val checkedBottom = if (isNight) primaryColor.copy(alpha = 0.62f) else lerp(primaryColor, Color(0xFF334155), 0.30f).copy(alpha = 0.72f)

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lerp(uncheckedTop, checkedTop, thumbFraction),
                        lerp(uncheckedBottom, checkedBottom, thumbFraction),
                    )
                ),
                cornerRadius = cornerRadius,
            )

            val sheenH = h * 0.42f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isNight) 0.14f else 0.22f),
                        Color.Transparent,
                    ),
                    startY = 1.dp.toPx(),
                    endY = 1.dp.toPx() + sheenH,
                ),
                topLeft = Offset(2.dp.toPx(), 1.dp.toPx()),
                size = Size((w - 4.dp.toPx()).coerceAtLeast(1f), sheenH),
                cornerRadius = CornerRadius(sheenH * 0.5f, sheenH * 0.5f),
            )

            val rimPx = if (focused) 1.35.dp.toPx() else 0.75.dp.toPx()
            val halfRim = rimPx * 0.5f
            val trackRimBrush = if (focused) {
                SolidColor(primaryColor.copy(alpha = 0.85f))
            } else {
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = if (isNight) 0.34f else 0.68f),
                    0.5f to Color(0xFF94A3B8).copy(alpha = if (isNight) 0.18f else 0.28f),
                    1f to Color.White.copy(alpha = if (isNight) 0.26f else 0.50f),
                    start = Offset.Zero,
                    end = Offset(w, h),
                )
            }
            drawRoundRect(
                brush = trackRimBrush,
                topLeft = Offset(halfRim, halfRim),
                size = Size(w - rimPx, h - rimPx),
                cornerRadius = CornerRadius(
                    (trackRadius - halfRim).coerceAtLeast(1f),
                    (trackRadius - halfRim).coerceAtLeast(1f),
                ),
                style = Stroke(width = rimPx),
            )

            // 滑块投影与晶体滑块
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isNight) 0.26f else 0.16f),
                topLeft = Offset(thumbLeft, thumbTop + 1.dp.toPx()),
                size = Size(thumbWidth, baseThumbDiameter),
                cornerRadius = CornerRadius(thumbRadius, thumbRadius),
            )
            val thumbTopColor = if (isNight) {
                lerp(Color(0xFFF8FAFC).copy(alpha = 0.94f), Color(0xFF1E293B).copy(alpha = 0.95f), thumbFraction)
            } else {
                Color.White.copy(alpha = 0.96f)
            }
            val thumbBottomColor = if (isNight) {
                lerp(Color(0xFFCBD5E1).copy(alpha = 0.88f), Color(0xFF0F172A).copy(alpha = 0.94f), thumbFraction)
            } else {
                Color(0xFFF1F5F9).copy(alpha = 0.92f)
            }
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(thumbTopColor, thumbBottomColor),
                    startY = thumbTop,
                    endY = thumbTop + baseThumbDiameter,
                ),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbWidth, baseThumbDiameter),
                cornerRadius = CornerRadius(thumbRadius, thumbRadius),
            )

            val thumbGlossH = baseThumbDiameter * 0.44f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isNight) 0.42f else 0.85f),
                        Color.Transparent,
                    ),
                    startY = thumbTop + 0.8.dp.toPx(),
                    endY = thumbTop + thumbGlossH,
                ),
                topLeft = Offset(thumbLeft + 2.dp.toPx(), thumbTop + 0.8.dp.toPx()),
                size = Size((thumbWidth - 4.dp.toPx()).coerceAtLeast(1f), thumbGlossH),
                cornerRadius = CornerRadius(thumbGlossH * 0.5f, thumbGlossH * 0.5f),
            )
        }
    }
}

/**
 * 仿 iOS 26 液态玻璃交互滑块（播放进度条、字幕样式微调、均衡器频段、DLNA 进度与音量调节共用）：
 * - 支持直接点击轨道跳转、按住流畅拖动以及可选双标记点（如视频 AB 循环区间标记）；
 * - 拖拽时水滴滑块弹性放大并触发高亮镜面反光；
 * - [forceDarkGlass] 为 true 时在全屏播放页中呈现高对比冷银暗晶轨道。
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
    trackHeight: Dp = 6.dp,
    thumbSize: Dp = 18.dp,
    forceDarkGlass: Boolean = false,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off && !forceDarkGlass

    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val span = (maxVal - minVal).coerceAtLeast(1e-6f)
    val clampedFraction = ((value - minVal) / span).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    val thumbScale by animateFloatAsState(
        targetValue = if ((isDragging || isExternallyDragging) && enabled) 1.24f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 560f),
        label = "liquid_slider_thumb_scale",
    )

    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)

    val fillColor = if (forceDarkGlass) Color(0xFFF1F5F9) else colors.primary
    val bufferedColor = if (isNight) Color.White.copy(alpha = 0.28f) else Color(0xFF475569).copy(alpha = 0.24f)

    val pointerModifier = if (interactive) {
        Modifier.pointerInput(enabled, minVal, maxVal) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pad = thumbSize.toPx() * 0.5f
                val usableWidth = (size.width - pad * 2f).coerceAtLeast(1f)

                fun emitAt(x: Float) {
                    val rawFrac = ((x - pad) / usableWidth).coerceIn(0f, 1f)
                    val r = currentRange
                    val nextVal = r.start + (r.endInclusive - r.start) * rawFrac
                    currentOnChange(nextVal)
                }

                isDragging = true
                down.consume()
                emitAt(down.position.x)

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
                        // 先判定位置变化再消费事件，避免 consume() 后 positionChanged() 恒为 false 导致滑块拖不动
                        val moved = change.positionChangedIgnoreConsumed()
                        change.consume()
                        if (moved) {
                            emitAt(change.position.x)
                        }
                    }
                } finally {
                    isDragging = false
                    currentOnFinished?.invoke()
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(maxOf(thumbSize + 14.dp, 34.dp))
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .then(pointerModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(maxOf(thumbSize + 14.dp, 34.dp))) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val pad = thumbSize.toPx() * 0.5f
            val trackLeft = pad
            val trackRight = (w - pad).coerceAtLeast(trackLeft + 1f)
            val trackW = trackRight - trackLeft
            val trackH = trackHeight.toPx()
            val trackTop = (h - trackH) * 0.5f
            val trackRadius = trackH * 0.5f
            val corner = CornerRadius(trackRadius, trackRadius)

            // 1. 轨道底槽
            val trackTopColor = when {
                isGlassOff -> colors.surfaceVariant
                isNight -> Color(0xFF0A0F1A).copy(alpha = 0.54f)
                else -> Color(0xFF64748B).copy(alpha = 0.22f)
            }
            val trackBottomColor = when {
                isGlassOff -> colors.surfaceVariant
                isNight -> Color(0xFF1E293B).copy(alpha = 0.36f)
                else -> Color(0xFF94A3B8).copy(alpha = 0.14f)
            }
            drawRoundRect(
                brush = Brush.verticalGradient(colors = listOf(trackTopColor, trackBottomColor)),
                topLeft = Offset(trackLeft, trackTop),
                size = Size(trackW, trackH),
                cornerRadius = corner,
            )

            // 2. 缓冲进度条（视频播放页使用）
            if (bufferedFraction != null && bufferedFraction > 0.001f) {
                val bufW = (trackW * bufferedFraction.coerceIn(0f, 1f)).coerceAtLeast(trackH)
                drawRoundRect(
                    color = bufferedColor,
                    topLeft = Offset(trackLeft, trackTop),
                    size = Size(bufW, trackH),
                    cornerRadius = corner,
                )
            }

            // 3. 已填充发光液态轨
            val activeW = (trackW * clampedFraction).coerceIn(0f, trackW)
            if (activeW > 0.5f) {
                val activeBrush = if (isGlassOff) {
                    SolidColor(fillColor)
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            lerp(fillColor, Color.White, 0.22f),
                            fillColor,
                            lerp(fillColor, Color.Black, 0.10f),
                        ),
                        startY = trackTop,
                        endY = trackTop + trackH,
                    )
                }
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(trackLeft, trackTop),
                    size = Size(activeW.coerceAtLeast(trackH), trackH),
                    cornerRadius = corner,
                )
            }

            // 4. 轨道发丝级玻璃描边
            if (!isGlassOff) {
                val rimPx = 0.65.dp.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = if (isNight) 0.28f else 0.62f),
                        1f to Color.White.copy(alpha = if (isNight) 0.18f else 0.42f),
                        start = Offset(trackLeft, trackTop),
                        end = Offset(trackRight, trackTop + trackH),
                    ),
                    topLeft = Offset(trackLeft, trackTop),
                    size = Size(trackW, trackH),
                    cornerRadius = corner,
                    style = Stroke(width = rimPx),
                )
            }

            // 5. 可选区间标记点（例如视频 AB 循环的 A/B 位置指示点）
            markerFractions.forEach { mf ->
                val mx = trackLeft + trackW * mf.coerceIn(0f, 1f)
                drawCircle(
                    color = Color(0xFFF59E0B),
                    radius = (trackH * 0.72f).coerceAtLeast(3.dp.toPx()),
                    center = Offset(mx, h * 0.5f),
                )
            }

            // 6. 晶莹水滴圆滑块
            val thumbCenterX = trackLeft + trackW * clampedFraction
            val thumbCenterY = h * 0.5f
            val baseR = thumbSize.toPx() * 0.5f * thumbScale

            // 接触投影
            drawCircle(
                color = Color.Black.copy(alpha = if (isNight) 0.34f else 0.18f),
                radius = baseR,
                center = Offset(thumbCenterX, thumbCenterY + 1.2.dp.toPx()),
            )
            // 滑块水晶主体
            val thumbTop = if (isNight) Color.White else Color.White
            val thumbBottom = if (isNight) Color(0xFFCBD5E1) else Color(0xFFE2E8F0)
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(thumbTop, thumbBottom),
                    startY = thumbCenterY - baseR,
                    endY = thumbCenterY + baseR,
                ),
                radius = baseR,
                center = Offset(thumbCenterX, thumbCenterY),
            )
            // 滑块细锐亮边
            drawCircle(
                color = if (isNight) Color.White.copy(alpha = 0.85f) else Color(0xFF475569).copy(alpha = 0.35f),
                radius = baseR - 0.5.dp.toPx(),
                center = Offset(thumbCenterX, thumbCenterY),
                style = Stroke(width = 0.85.dp.toPx()),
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

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val checkProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "liquid_checkbox_progress",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 600f),
        label = "liquid_checkbox_scale",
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
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.42f
            }
            .then(interactiveModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            drawGlassSelectionCircle(
                progress = checkProgress,
                isNight = isNight,
                isGlassOff = isGlassOff,
                focused = focused,
                primaryColor = colors.primary,
                onPrimaryColor = colors.onPrimary,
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
    val primaryColor = if (forceDarkGlass) Color(0xFFE2E8F0) else colors.primary
    val onPrimaryColor = if (forceDarkGlass) Color(0xFF0F172A) else colors.onPrimary

    val selectProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 560f),
        label = "liquid_radio_progress",
    )
    val checkPath = remember { Path() }

    Canvas(modifier = modifier.size(22.dp)) {
        drawGlassSelectionCircle(
            progress = selectProgress,
            isNight = isNight,
            isGlassOff = isGlassOff,
            focused = false,
            primaryColor = primaryColor,
            onPrimaryColor = onPrimaryColor,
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
    val checkedTop = lerp(primaryColor, Color.White, if (isNight) 0.10f else 0.14f)
        .copy(alpha = if (isNight) 0.90f else 0.88f)
    val checkedBottom = primaryColor.copy(alpha = if (isNight) 0.78f else 0.82f)

    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(lerp(uncheckedBg, checkedTop, clamped), lerp(uncheckedBg, checkedBottom, clamped))
        ),
        radius = radius,
        center = center,
    )

    if (clamped > 0.05f) {
        val glossH = h * 0.44f
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = (if (isNight) 0.34f else 0.44f) * clamped), Color.Transparent),
                startY = 1.dp.toPx(),
                endY = 1.dp.toPx() + glossH,
            ),
            topLeft = Offset(w * 0.16f, 1.dp.toPx()),
            size = Size(w * 0.68f, glossH),
        )
    }

    val rimPx = if (focused) 1.35.dp.toPx() else 0.95.dp.toPx()
    val topRim = lerp(
        if (isNight) Color.White.copy(alpha = 0.36f) else Color(0xFF334155).copy(alpha = 0.28f),
        Color.White.copy(alpha = if (isNight) 0.72f else 0.66f),
        clamped,
    )
    val bottomRim = lerp(
        if (isNight) Color(0xFF94A3B8).copy(alpha = 0.22f) else Color(0xFF64748B).copy(alpha = 0.22f),
        Color.White.copy(alpha = if (isNight) 0.38f else 0.36f),
        clamped,
    )
    drawCircle(
        brush = Brush.linearGradient(colors = listOf(topRim, bottomRim), start = Offset.Zero, end = Offset(w, h)),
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
 * 紧凑型液态玻璃胶囊徽章（用于分辨率、时长、HW/SW 解码、NEW、AB 循环标识）。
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
    val palette = LocalLiquidPalette.current
    val isNight = forceDarkGlass || LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off && !forceDarkGlass

    val resolvedContentColor = when {
        contentColor != Color.Unspecified -> contentColor
        tintColor != Color.Unspecified -> tintColor
        forceDarkGlass -> Color.White
        else -> colors.textPrimary
    }

    Box(
        modifier = modifier
            .clip(ContinuousCapsuleShape)
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val outline = ContinuousCapsuleShape.createOutline(size, layoutDirection, this)
                val clipBoundary = outline.toClipPath()

                if (isGlassOff) {
                    val solidFill = if (tintColor != Color.Unspecified) {
                        lerp(colors.surface, tintColor, if (isNight) 0.24f else 0.14f)
                    } else {
                        colors.surfaceVariant
                    }
                    val solidBorder = if (tintColor != Color.Unspecified) {
                        tintColor.copy(alpha = if (isNight) 0.42f else 0.34f)
                    } else {
                        colors.cardBorder
                    }
                    val strokePx = 1.dp.toPx()
                    return@drawWithCache onDrawBehind {
                        drawOutline(outline = outline, color = solidFill)
                        clipPath(clipBoundary) {
                            drawOutline(outline = outline, color = solidBorder, style = Stroke(width = strokePx * 2f))
                        }
                    }
                }

                val fillBrush = if (tintColor != Color.Unspecified) {
                    Brush.verticalGradient(
                        0f to lerp(tintColor, Color.White, if (isNight) 0.12f else 0.28f)
                            .copy(alpha = if (isNight) 0.26f else 0.18f),
                        0.55f to tintColor.copy(alpha = if (isNight) 0.16f else 0.10f),
                        1f to tintColor.copy(alpha = if (isNight) 0.22f else 0.15f),
                    )
                } else if (forceDarkGlass) {
                    Brush.verticalGradient(
                        0f to Color(0x9A161D2A),
                        1f to Color(0x880B0F18),
                    )
                } else {
                    val boost = if (isNight) 0.85f else 0.92f
                    Brush.verticalGradient(
                        0f to palette.fillTop.scaleAlpha(boost),
                        0.55f to palette.fillMid.scaleAlpha(boost),
                        1f to palette.fillBottom.scaleAlpha(boost),
                    )
                }

                val glossH = (h * 0.45f).coerceAtLeast(1f)
                val glossBrush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (isNight) 0.12f else 0.32f), Color.Transparent),
                    startY = 0f,
                    endY = glossH,
                )
                val rimBrush = if (tintColor != Color.Unspecified) {
                    Brush.linearGradient(
                        0f to lerp(tintColor, Color.White, 0.55f).copy(alpha = if (isNight) 0.44f else 0.52f),
                        0.5f to tintColor.copy(alpha = if (isNight) 0.24f else 0.26f),
                        1f to lerp(tintColor, Color.White, 0.38f).copy(alpha = if (isNight) 0.34f else 0.40f),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    )
                } else {
                    Brush.linearGradient(
                        0f to palette.rimTop,
                        0.5f to palette.rimMid,
                        1f to palette.rimBottom,
                        start = Offset.Zero,
                        end = Offset(w, h),
                    )
                }
                val rimStrokePx = 0.7.dp.toPx()

                onDrawBehind {
                    drawRect(brush = fillBrush)
                    drawRect(brush = glossBrush, size = Size(w, glossH))
                    clipPath(clipBoundary) {
                        drawOutline(outline = outline, brush = rimBrush, style = Stroke(width = rimStrokePx * 2f))
                    }
                }
            }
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
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off
    val resolvedFillColor = if (fillColor != Color.Unspecified) fillColor else colors.primary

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
                val cornerRadius = CornerRadius(radius, radius)
                val trackClipPath = Path().apply {
                    addRoundRect(RoundRect(rect = Rect(0f, 0f, w, h), cornerRadius = cornerRadius))
                }

                if (isGlassOff) {
                    return@drawWithCache onDrawBehind {
                        drawRoundRect(color = colors.surfaceVariant, cornerRadius = cornerRadius)
                        clipPath(trackClipPath) {
                            if (indeterminatePhaseState != null) {
                                val phase = indeterminatePhaseState.value
                                val segW = (w * 0.34f).coerceAtLeast(h)
                                val left = if (isRtl) w - (w + segW) * phase else -segW + (w + segW) * phase
                                drawRoundRect(color = resolvedFillColor, topLeft = Offset(left, 0f), size = Size(segW, h), cornerRadius = cornerRadius)
                            } else {
                                val fraction = determinateFractionState?.value ?: 0f
                                if (fraction > 0.001f) {
                                    val fillW = (w * fraction).coerceIn(min(h, w), w)
                                    val left = if (isRtl) (w - fillW) else 0f
                                    drawRoundRect(color = resolvedFillColor, topLeft = Offset(left, 0f), size = Size(fillW, h), cornerRadius = cornerRadius)
                                }
                            }
                        }
                    }
                }

                val trackBrush = Brush.verticalGradient(
                    colors = listOf(
                        if (isNight) Color(0xFF0A0F18).copy(alpha = 0.48f) else Color(0xFF64748B).copy(alpha = 0.18f),
                        if (isNight) Color(0xFF1E293B).copy(alpha = 0.32f) else Color(0xFF94A3B8).copy(alpha = 0.12f),
                    )
                )
                val fillBrush = Brush.verticalGradient(
                    colors = listOf(
                        lerp(resolvedFillColor, Color.White, if (isNight) 0.18f else 0.24f),
                        resolvedFillColor,
                        lerp(resolvedFillColor, Color.Black, 0.08f),
                    )
                )
                val sheenBrush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (isNight) 0.34f else 0.42f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.55f,
                )
                val rimPx = 0.65.dp.toPx()
                val halfRim = rimPx * 0.5f
                val rimBrush = Brush.linearGradient(
                    0f to Color.White.copy(alpha = if (isNight) 0.22f else 0.56f),
                    0.5f to Color(0xFF94A3B8).copy(alpha = if (isNight) 0.12f else 0.22f),
                    1f to Color.White.copy(alpha = if (isNight) 0.28f else 0.48f),
                    start = Offset.Zero,
                    end = Offset(w, h),
                )
                val rimStroke = Stroke(width = rimPx)
                val rimCorner = CornerRadius((radius - halfRim).coerceAtLeast(1f), (radius - halfRim).coerceAtLeast(1f))
                val rimSize = Size((w - rimPx).coerceAtLeast(1f), (h - rimPx).coerceAtLeast(1f))

                onDrawBehind {
                    drawRoundRect(brush = trackBrush, cornerRadius = cornerRadius)
                    clipPath(trackClipPath) {
                        if (indeterminatePhaseState != null) {
                            val phase = indeterminatePhaseState.value
                            val segW = (w * 0.34f).coerceAtLeast(h)
                            val left = if (isRtl) w - (w + segW) * phase else -segW + (w + segW) * phase
                            drawRoundRect(brush = fillBrush, topLeft = Offset(left, 0f), size = Size(segW, h), cornerRadius = cornerRadius)
                            drawRoundRect(brush = sheenBrush, topLeft = Offset(left, 0f), size = Size(segW, h * 0.55f), cornerRadius = cornerRadius)
                        } else {
                            val fraction = determinateFractionState?.value ?: 0f
                            if (fraction > 0.001f) {
                                val fillW = (w * fraction).coerceIn(min(h, w), w)
                                val left = if (isRtl) (w - fillW) else 0f
                                drawRoundRect(brush = fillBrush, topLeft = Offset(left, 0f), size = Size(fillW, h), cornerRadius = cornerRadius)
                                drawRoundRect(brush = sheenBrush, topLeft = Offset(left, 0f), size = Size(fillW, h * 0.55f), cornerRadius = cornerRadius)
                            }
                        }
                    }
                    drawRoundRect(brush = rimBrush, topLeft = Offset(halfRim, halfRim), size = rimSize, cornerRadius = rimCorner, style = rimStroke)
                }
            },
    )
}

/**
 * 轻量纯绘制圆形液态玻璃操作按钮（120Hz 列表项右侧“更多/播放”按钮专用，零离屏开销）。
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
    val palette = LocalLiquidPalette.current
    val isNight = LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 600f),
        label = "liquid_circle_action_scale",
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.42f
            }
            .drawWithCache {
                val w = this.size.width.coerceAtLeast(1f)
                val h = this.size.height.coerceAtLeast(1f)
                val radius = min(w, h) * 0.5f
                val center = Offset(w * 0.5f, h * 0.5f)

                if (isGlassOff) {
                    val bgColor = when {
                        pressed && enabled -> lerp(colors.surfaceVariant, colors.primary, 0.16f)
                        focused && enabled -> lerp(colors.surfaceVariant, colors.primary, 0.12f)
                        else -> colors.surfaceVariant
                    }
                    val borderColor = if (focused && enabled) colors.primary else colors.cardBorder
                    val strokePx = if (focused && enabled) 1.35.dp.toPx() else 1.dp.toPx()
                    return@drawWithCache onDrawBehind {
                        drawCircle(color = bgColor, radius = radius, center = center)
                        drawCircle(
                            color = borderColor,
                            radius = (radius - strokePx * 0.5f).coerceAtLeast(1f),
                            center = center,
                            style = Stroke(width = strokePx),
                        )
                    }
                }

                val fillScale = if (isNight) 0.92f else 0.96f
                val bodyBrush = Brush.verticalGradient(
                    0f to palette.fillTop.scaleAlpha(fillScale),
                    0.54f to palette.fillMid.scaleAlpha(fillScale),
                    1f to palette.fillBottom.scaleAlpha(fillScale),
                )
                val glossH = h * 0.46f
                val glossBrush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (isNight) 0.16f else 0.42f), Color.Transparent),
                    startY = 1.dp.toPx(),
                    endY = 1.dp.toPx() + glossH,
                )
                val rimPx = if (focused && enabled) 1.25.dp.toPx() else 0.75.dp.toPx()
                val rimBrush = if (focused && enabled) {
                    SolidColor(colors.primary.copy(alpha = 0.85f))
                } else {
                    Brush.linearGradient(
                        0f to palette.rimTop,
                        0.5f to palette.rimMid,
                        1f to palette.rimBottom,
                        start = Offset.Zero,
                        end = Offset(w, h),
                    )
                }

                onDrawBehind {
                    drawCircle(brush = bodyBrush, radius = radius, center = center)
                    drawOval(
                        brush = glossBrush,
                        topLeft = Offset(w * 0.16f, 1.dp.toPx()),
                        size = Size(w * 0.68f, glossH),
                    )
                    drawCircle(
                        brush = rimBrush,
                        radius = (radius - rimPx * 0.5f).coerceAtLeast(1f),
                        center = center,
                        style = Stroke(width = rimPx),
                    )
                }
            }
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
        CompositionLocalProvider(LocalContentColor provides colors.textPrimary) {
            content()
        }
    }
}

/**
 * 仿 iOS 26 内凹半透明液态玻璃文本输入框（[TextFieldValue] 主实现）。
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
        cursorBrush = SolidColor(if (effectiveError) colors.error else colors.primary),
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

/**
 * 仿 iOS 26 内凹半透明液态玻璃文本输入框（[String] 兼容重载）。
 */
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
    val palette = LocalLiquidPalette.current
    val isNight = LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off

    val focusProgress by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "liquid_textfield_focus",
    )
    val hasTrailing = onPasteClick != null || trailingContent != null

    Column(modifier = Modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = when {
                    isError -> colors.error
                    focused -> colors.primary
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
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    val outline = LiquidTextFieldShape.createOutline(size, layoutDirection, this)
                    val clipBoundary = outline.toClipPath()

                    if (isGlassOff) {
                        val borderColor = when {
                            isError -> colors.error
                            focused -> colors.primary
                            else -> colors.cardBorder
                        }
                        val strokePx = if (isError || focused) 1.5.dp.toPx() else 1.dp.toPx()
                        return@drawWithCache onDrawBehind {
                            drawOutline(outline = outline, color = colors.surfaceVariant)
                            clipPath(clipBoundary) {
                                drawOutline(outline = outline, color = borderColor, style = Stroke(width = strokePx * 2f))
                            }
                        }
                    }

                    val baseTop = if (isNight) {
                        Color(0xFF0A0F18).copy(alpha = 0.42f - 0.08f * focusProgress)
                    } else {
                        Color(0xFFDCE4EF).copy(alpha = 0.46f - 0.10f * focusProgress)
                    }
                    val baseBottom = if (isNight) {
                        Color(0xFF151E2E).copy(alpha = 0.34f - 0.04f * focusProgress)
                    } else {
                        Color.White.copy(alpha = 0.44f + 0.14f * focusProgress)
                    }
                    val wellBrush = Brush.verticalGradient(colors = listOf(baseTop, baseBottom))
                    val innerShadowH = min(h * 0.24f, 8.dp.toPx())
                    val innerShadowBrush = Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = if (isNight) 0.16f else 0.06f), Color.Transparent),
                        startY = 0f,
                        endY = innerShadowH,
                    )

                    val rimWidthPx = when {
                        isError -> 1.35.dp.toPx()
                        focused -> 1.25.dp.toPx()
                        else -> 0.85.dp.toPx()
                    }
                    val rimBrush = when {
                        isError -> Brush.linearGradient(
                            0f to colors.error.copy(alpha = 0.90f),
                            1f to colors.error.copy(alpha = 0.85f),
                            start = Offset.Zero,
                            end = Offset(w, h),
                        )
                        focused -> Brush.linearGradient(
                            0f to lerp(colors.primary, Color.White, 0.28f).copy(alpha = 0.88f),
                            1f to lerp(colors.primary, Color.White, 0.20f).copy(alpha = 0.78f),
                            start = Offset.Zero,
                            end = Offset(w, h),
                        )
                        else -> Brush.linearGradient(
                            0f to palette.rimTop.scaleAlpha(0.95f),
                            0.5f to palette.rimMid,
                            1f to palette.rimBottom.scaleAlpha(0.95f),
                            start = Offset.Zero,
                            end = Offset(w, h),
                        )
                    }

                    onDrawBehind {
                        drawRect(brush = wellBrush)
                        drawRect(brush = innerShadowBrush, size = Size(w, innerShadowH))
                        clipPath(clipBoundary) {
                            drawOutline(outline = outline, brush = rimBrush, style = Stroke(width = rimWidthPx * 2f))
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
                        tint = colors.primary,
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
 * 仿 iOS 26 柔和液态玻璃按压与焦点高亮叠加层（替代默认生硬水波纹）。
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
