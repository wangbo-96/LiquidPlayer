package com.github.wangbo96.liquidplayer.design.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.buildIosContinuousRoundedRectPath
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpec
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.LiquidMotionSpecs
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.scaleAlpha
import com.github.wangbo96.liquidplayer.design.glass.toClipPath
import com.github.wangbo96.liquidplayer.design.theme.LiquidGlassPalette
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.kyant.backdrop.Backdrop
import kotlin.math.max
import kotlin.math.min

/**
 * iOS 26 纯净内嵌分组卡片（Inset Grouped Section Card）：
 * - 专用于【设置】分组与【私密保险箱】提示分组；
 * - 严格剥离伪玻璃反光弧面（`domeBrush`）与双层菲涅尔白边，采用纯净日夜分组底板（浅色 `#FFFFFF` / 暗夜 `#131720`）
 *   配发丝级细轮廓边，120Hz 滚动零离屏开销且不再与顶/底悬浮真液态玻璃争夺视觉焦点。
 */
@Composable
fun InsetGroupedSectionCard(
    modifier: Modifier = Modifier,
    shape: Shape = ContinuousRoundedCornerShape(18.dp),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val a11y = LocalLiquidAccessibility.current
    val strokeWidth = if (a11y.increaseContrast) 1.0.dp else 0.6.dp

    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                val clipBoundary = outline.toClipPath()
                val stroke = Stroke(width = strokeWidth.toPx() * 2f)
                onDrawWithContent {
                    drawContent()
                    clipPath(clipBoundary) {
                        drawOutline(
                            outline = outline,
                            color = colors.cardBorder,
                            style = stroke,
                        )
                    }
                }
            }
            .padding(contentPadding),
        content = content,
    )
}

/**
 * 完整光学折射液态玻璃卡片（仅用于极少数浮层状态面板，严禁用于长列表内容卡片）。
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = ContinuousRoundedCornerShape(22.dp),
    backdrop: Backdrop = LocalWallBackdrop.current,
    spec: LiquidGlassSpec = LiquidGlassSpecs.Card,
    forceDarkGlass: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val glassTier = LocalGlassRenderTier.current
    if (glassTier == GlassRenderTier.Off && !forceDarkGlass) {
        LightweightGlassCard(
            modifier = modifier,
            shape = shape,
            forceSolidSurface = true,
            contentPadding = contentPadding,
            enabled = enabled,
            onClick = onClick,
            content = content,
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val showFocusRing = onClick != null && enabled && focused
    val focusRingColor = LiquidPlayerTheme.colors.primary.copy(
        alpha = if (LocalIsNight.current || forceDarkGlass) 0.90f else 0.85f,
    )

    val pressFeedbackModifier = if (onClick != null) {
        Modifier.liquidTouchFeedback(enabled = enabled, expandScale = 1.02f, interactionSource = interactionSource)
    } else {
        Modifier
    }
    val clickModifier = if (onClick != null) {
        Modifier
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(pressFeedbackModifier)
            .liquidGlass(
                shape = shape,
                backdrop = backdrop,
                spec = spec,
                forceDarkGlass = forceDarkGlass,
                variant = if (forceDarkGlass) LiquidGlassVariant.Clear else LiquidGlassVariant.RegularThin,
            )
            .cardFocusRing(
                focused = showFocusRing,
                shape = shape,
                color = focusRingColor,
            )
            .then(clickModifier)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * 核心高亮状态大卡（兼容保留）。
 */
@Composable
fun LiquidJewelCard(
    modifier: Modifier = Modifier,
    startColor: Color = LiquidPlayerTheme.colors.heroStart,
    endColor: Color = LiquidPlayerTheme.colors.heroEnd,
    shape: CornerBasedShape = ContinuousRoundedCornerShape(24.dp),
    backdrop: Backdrop = LocalWallBackdrop.current,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isNight = LocalIsNight.current
    val glassTier = LocalGlassRenderTier.current
    val isClearHighlight = LiquidPlayerTheme.isClearGlassHighlight
    val isGlassStyle = glassTier != GlassRenderTier.Off

    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val showFocusRing = onClick != null && enabled && focused

    val pressFeedbackModifier = if (onClick != null) {
        Modifier.liquidTouchFeedback(enabled = enabled, expandScale = 1.02f, interactionSource = interactionSource)
    } else {
        Modifier
    }
    val clickModifier = if (onClick != null) {
        Modifier
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    if (isClearHighlight) {
        val focusRingColor = LiquidPlayerTheme.colors.primary.copy(
            alpha = if (isNight) 0.90f else 0.85f,
        )
        val highlightPalette = remember(isNight) { LiquidGlassPalette.clearHighlight(isNight) }

        Box(
            modifier = modifier
                .then(pressFeedbackModifier)
                .liquidGlass(
                    shape = shape,
                    backdrop = backdrop,
                    palette = highlightPalette,
                    variant = LiquidGlassVariant.RegularThin,
                )
                .cardFocusRing(
                    focused = showFocusRing,
                    shape = shape,
                    color = focusRingColor,
                )
                .then(clickModifier)
                .padding(contentPadding),
            content = content,
        )
        return
    }

    val jewelFocusRingColor = Color.White.copy(alpha = 0.92f)

    Box(
        modifier = modifier
            .then(pressFeedbackModifier)
            .clip(shape)
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val outline = shape.createOutline(size, layoutDirection, this)
                val clipBoundary = outline.toClipPath()
                val focusStroke = Stroke(width = 2.dp.toPx() * 2f)

                val topTint = if (isGlassStyle) {
                    lerp(startColor, Color.White, 0.14f)
                        .copy(alpha = (if (isNight) 224f else 232f) / 255f)
                } else {
                    startColor
                }
                val bottomTint = if (isGlassStyle) {
                    endColor.copy(alpha = (if (isNight) 216f else 224f) / 255f)
                } else {
                    endColor
                }
                val bodyBrush = Brush.linearGradient(
                    colors = listOf(topTint, bottomTint),
                    start = Offset.Zero,
                    end = Offset(w, h),
                )
                val spotBrush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isNight) 58f else 82f) / 255f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.22f, h * 0.18f),
                    radius = max(w * 0.56f, h * 0.85f),
                )
                val domeTop = 1.4.dp.toPx()
                val domeHeight = min(h * 0.45f, 38.dp.toPx())
                val domeInsetX = 6.dp.toPx()
                val domeBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isNight) 64f else 94f) / 255f),
                        Color.Transparent,
                    ),
                    startY = domeTop,
                    endY = domeTop + domeHeight,
                )
                val domePath = if (isGlassStyle && w > domeInsetX * 2f && domeHeight > 1f) {
                    Path().also { path ->
                        buildIosContinuousRoundedRectPath(
                            outPath = path,
                            left = domeInsetX,
                            top = domeTop,
                            right = w - domeInsetX,
                            bottom = domeTop + domeHeight,
                            topLeftRadius = 18.dp.toPx(),
                        )
                    }
                } else {
                    null
                }

                onDrawWithContent {
                    drawRect(brush = bodyBrush)
                    if (isGlassStyle) {
                        drawRect(brush = spotBrush)
                        if (domePath != null) {
                            drawPath(
                                path = domePath,
                                brush = domeBrush,
                            )
                        }
                    }
                    drawContent()
                    if (showFocusRing) {
                        clipPath(clipBoundary) {
                            drawOutline(
                                outline = outline,
                                color = jewelFocusRingColor,
                                style = focusStroke,
                            )
                        }
                    }
                }
            }
            .then(clickModifier)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * 兼容保留的 120Hz 纯绘制卡片（已剥离虚假高反光弧面与双层亮白框，退回克制的纯净分组表面）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LightweightGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = ContinuousRoundedCornerShape(16.dp),
    selected: Boolean = false,
    forceSolidSurface: Boolean = false,
    borderWidth: Dp = 0.5.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val isInteractive = onClick != null || onLongClick != null
    val showFocusRing = isInteractive && enabled && focused
    val focusRingColor = LiquidGlassVariant.Tinted.IceBlue.copy(alpha = 0.88f)
    val scale by animateFloatAsState(
        targetValue = if (isInteractive && pressed && enabled && !a11y.reduceMotion) 0.985f else 1f,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonElasticSpring,
        label = "lightweight_card_scale",
    )

    val clickModifier = when {
        onLongClick != null -> Modifier
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = { onClick?.invoke() },
                onLongClick = onLongClick,
            )

        onClick != null -> Modifier
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )

        else -> Modifier
    }

    val fillColor = when {
        selected -> LiquidGlassVariant.Tinted.IceBlue.copy(alpha = if (isNight) 0.16f else 0.10f)
        forceSolidSurface -> colors.surface
        else -> colors.surface
    }
    val effectiveBorderColor = when {
        selected -> LiquidGlassVariant.Tinted.IceBlue.copy(alpha = if (isNight) 0.52f else 0.40f)
        else -> colors.cardBorder
    }
    val effectiveBorderWidth = if (a11y.increaseContrast) maxOf(borderWidth, 1.dp) else borderWidth

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(fillColor)
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                val clipBoundary = outline.toClipPath()
                val borderStroke = if (effectiveBorderWidth > 0.dp) {
                    Stroke(width = effectiveBorderWidth.toPx() * 2f)
                } else {
                    null
                }
                val focusStroke = Stroke(width = 2.dp.toPx() * 2f)
                onDrawWithContent {
                    drawContent()
                    clipPath(clipBoundary) {
                        if (borderStroke != null) {
                            drawOutline(
                                outline = outline,
                                color = effectiveBorderColor,
                                style = borderStroke,
                            )
                        }
                        if (showFocusRing) {
                            drawOutline(
                                outline = outline,
                                color = focusRingColor,
                                style = focusStroke,
                            )
                        }
                    }
                }
            }
            .then(clickModifier)
            .padding(contentPadding),
        content = content,
    )
}

private fun Modifier.cardFocusRing(
    focused: Boolean,
    shape: Shape,
    color: Color,
): Modifier {
    if (!focused) return this
    return this.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val clipBoundary = outline.toClipPath()
        val focusStroke = Stroke(width = 2.dp.toPx() * 2f)
        onDrawWithContent {
            drawContent()
            clipPath(clipBoundary) {
                drawOutline(
                    outline = outline,
                    color = color,
                    style = focusStroke,
                )
            }
        }
    }
}
