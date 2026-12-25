package com.github.wangbo96.liquidplayer.design.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpec
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.toClipPath
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import kotlin.math.min

private val SplitTopBarButtonSize = 40.dp
private val SplitTopBarHeight = 48.dp

/**
 * 仿 iOS 26 分离式悬浮液态玻璃顶栏：
 * - 左侧返回按钮呈独立圆形液态玻璃球；
 * - 中间标题轻盈浮空，支持传入 [onTitleLongClick] 实现隐藏私密保险箱长按唤醒；
 * - 右侧操作区按按钮数量自动呈现独立圆球（1 项）或紧凑玻璃胶囊（多项），零操作时不渲染空壳。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onTitleLongClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingCapsule: Boolean = true,
    backdrop: Backdrop = LocalContentBackdrop.current,
    spec: LiquidGlassSpec = LiquidGlassSpecs.FloatingButton,
    scrimAlpha: Float = 1f,
) {
    val haptic = LocalHapticFeedback.current
    LiquidTopBar(
        titleContent = {
            val titleModifier = if (onTitleLongClick != null) {
                Modifier.combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTitleLongClick()
                    },
                )
            } else {
                Modifier
            }
            Column(
                modifier = titleModifier,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    color = LiquidPlayerTheme.colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        letterSpacing = (-0.2).sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = LiquidPlayerTheme.colors.textSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        modifier = modifier,
        onBackClick = onBackClick,
        navigationIcon = navigationIcon,
        actions = actions,
        floatingCapsule = floatingCapsule,
        wrapTitleInCapsule = false,
        backdrop = backdrop,
        spec = spec,
        scrimAlpha = scrimAlpha,
    )
}

/**
 * 支持自定义标题内容（如内联液态玻璃搜索框）的分离式悬浮顶栏重载。
 */
@Composable
fun LiquidTopBar(
    titleContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingCapsule: Boolean = true,
    wrapTitleInCapsule: Boolean = false,
    backdrop: Backdrop = LocalContentBackdrop.current,
    spec: LiquidGlassSpec = LiquidGlassSpecs.FloatingButton,
    scrimAlpha: Float = 1f,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off
    val clampedScrimAlpha = scrimAlpha.coerceIn(0f, 1f)

    val topScrimBase = if (isNight) Color(0xFF151B26) else Color(0xFFF1F4F8)
    val topScrimBrush = remember(topScrimBase, isGlassOff) {
        if (isGlassOff) {
            Brush.verticalGradient(
                0f to topScrimBase.copy(alpha = 0.88f),
                0.62f to topScrimBase.copy(alpha = 0.72f),
                0.88f to topScrimBase.copy(alpha = 0.24f),
                1f to Color.Transparent,
            )
        } else {
            Brush.verticalGradient(
                0f to topScrimBase.copy(alpha = 0.60f),
                0.48f to topScrimBase.copy(alpha = 0.38f),
                0.78f to topScrimBase.copy(alpha = 0.14f),
                1f to Color.Transparent,
            )
        }
    }

    val outerPadding = if (floatingCapsule) {
        PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 10.dp)
    } else {
        PaddingValues(start = 8.dp, top = 4.dp, end = 8.dp, bottom = 8.dp)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (clampedScrimAlpha > 0.001f) {
                    drawRect(brush = topScrimBrush, alpha = clampedScrimAlpha)
                }
            }
            .statusBarsPadding()
            .padding(outerPadding),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SplitTopBarHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                navigationIcon != null -> {
                    Box(
                        modifier = Modifier
                            .size(SplitTopBarButtonSize)
                            .liquidGlass(
                                shape = CircleShape,
                                backdrop = backdrop,
                                spec = spec,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides colors.textPrimary) {
                            navigationIcon()
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }

                onBackClick != null -> {
                    LiquidIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = liquidText("返回", "Back"),
                        onClick = onBackClick,
                        size = SplitTopBarButtonSize,
                        iconSize = 20.dp,
                        useGlassBackground = true,
                        backdrop = backdrop,
                        spec = spec,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                else -> {
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }

            if (wrapTitleInCapsule) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SplitTopBarButtonSize)
                        .liquidGlass(
                            shape = ContinuousRoundedCornerShape(50),
                            backdrop = backdrop,
                            spec = LiquidGlassSpecs.ClearLiquidBar,
                        )
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        titleContent()
                    }
                    CompositionLocalProvider(LocalContentColor provides colors.textPrimary) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            content = actions,
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    titleContent()
                }

                SplitTopBarActionsGroup(
                    backdrop = backdrop,
                    spec = spec,
                    contentColor = colors.textPrimary,
                    actions = actions,
                )
            }
        }
    }
}

@Composable
private fun SplitTopBarActionsGroup(
    backdrop: Backdrop,
    spec: LiquidGlassSpec,
    contentColor: Color,
    actions: @Composable RowScope.() -> Unit,
) {
    SubcomposeLayout { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val contentMeasurable = subcompose("actions_content") {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    content = actions,
                )
            }
        }.firstOrNull()

        val contentPlaceable = contentMeasurable?.measure(loose)
        if (contentPlaceable == null || contentPlaceable.width <= 0) {
            return@SubcomposeLayout layout(0, 0) {}
        }

        val minSizePx = SplitTopBarButtonSize.roundToPx()
        val leadGapPx = 8.dp.roundToPx()
        val isSingleCircle = contentPlaceable.width <= 52.dp.roundToPx()
        val hPadPx = if (isSingleCircle) 0 else 4.dp.roundToPx()
        val shellW = if (isSingleCircle) {
            minSizePx
        } else {
            (contentPlaceable.width + hPadPx * 2).coerceAtLeast(minSizePx)
        }
        val shellH = minSizePx
        val totalW = leadGapPx + maxOf(shellW, contentPlaceable.width)
        val totalH = maxOf(shellH, contentPlaceable.height)

        val shellPlaceable = subcompose("actions_shell") {
            Box(
                modifier = Modifier.liquidGlass(
                    shape = if (isSingleCircle) CircleShape else ContinuousRoundedCornerShape(50),
                    backdrop = backdrop,
                    spec = spec,
                )
            )
        }.first().measure(Constraints.fixed(shellW, shellH))

        layout(totalW, totalH) {
            val shellX = leadGapPx + (maxOf(shellW, contentPlaceable.width) - shellW) / 2
            val shellY = (totalH - shellH) / 2
            shellPlaceable.place(shellX, shellY)
            val contentX = leadGapPx + (maxOf(shellW, contentPlaceable.width) - contentPlaceable.width) / 2
            val contentY = (totalH - contentPlaceable.height) / 2
            contentPlaceable.place(contentX, contentY)
        }
    }
}

/**
 * 圆形液态玻璃图标按钮（支持最小 48dp 无障碍触控热区、按压弹性缩放与全屏播放器暗晶模式 [forceDarkGlass]）。
 */
@Composable
fun LiquidIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 42.dp,
    touchMinSize: Dp = 48.dp,
    iconSize: Dp = 20.dp,
    tint: Color = LiquidPlayerTheme.colors.textPrimary,
    useGlassBackground: Boolean = true,
    forceDarkGlass: Boolean = false,
    backdrop: Backdrop = LocalContentBackdrop.current,
    spec: LiquidGlassSpec = LiquidGlassSpecs.FloatingButton,
    tier: GlassRenderTier? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val focusRingColor = (if (forceDarkGlass) Color.White else colors.primary).copy(
        alpha = if (isNight) 0.90f else 0.85f,
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "liquid_icon_btn_scale",
    )

    val glassModifier = if (useGlassBackground) {
        Modifier.liquidGlass(
            shape = CircleShape,
            backdrop = backdrop,
            tier = tier,
            spec = spec,
            forceDarkGlass = forceDarkGlass,
        )
    } else {
        Modifier
    }
    val focusRingModifier = if (focused && enabled) {
        Modifier.drawWithCache {
            val outline = CircleShape.createOutline(this.size, layoutDirection, this)
            val clipBoundary = outline.toClipPath()
            val focusStroke = Stroke(width = 1.75.dp.toPx() * 2f)
            onDrawWithContent {
                drawContent()
                clipPath(clipBoundary) {
                    drawOutline(
                        outline = outline,
                        color = focusRingColor,
                        style = focusStroke,
                    )
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .sizeIn(minWidth = touchMinSize, minHeight = touchMinSize)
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
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (enabled) 1f else 0.42f
                }
                .then(glassModifier)
                .then(focusRingModifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * 紧凑型液态玻璃胶囊操作按钮（支持图标 + 文案、强调态与全屏暗晶模式 [forceDarkGlass]）。
 */
@Composable
fun LiquidCapsuleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    forceDarkGlass: Boolean = false,
    backdrop: Backdrop = LocalContentBackdrop.current,
    tier: GlassRenderTier? = null,
) {
    val context = LocalContext.current
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val effectiveTier = (tier ?: LocalGlassRenderTier.current).resolve(context)
    val isGlassOff = effectiveTier == GlassRenderTier.Off
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 550f),
        label = "liquid_capsule_btn_scale",
    )
    val pressHighlightAlphaState = animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 620f),
        label = "liquid_capsule_btn_press_alpha",
    )

    val primaryColor = if (forceDarkGlass) Color(0xFFE2E8F0) else colors.primary
    val onPrimaryColor = if (forceDarkGlass) Color(0xFF0F172A) else colors.onPrimary
    val normalTextColor = if (forceDarkGlass) Color(0xFFF1F5F9) else colors.textPrimary

    val spec = remember(emphasized, primaryColor, effectiveTier, isGlassOff) {
        if (isGlassOff) {
            LiquidGlassSpecs.FloatingButton.copy(
                tintOverlay = if (emphasized) primaryColor else Color.Unspecified,
            )
        } else {
            LiquidGlassSpecs.FloatingButton.copy(
                refractionHeight = 13.dp,
                refractionAmount = 28.dp,
                depthEffect = true,
                chromaticAberration = true,
                surfaceAlphaScale = if (emphasized) 0.14f else 0.22f,
                shadowRadius = if (effectiveTier == GlassRenderTier.Lightweight) 7.dp else 11.dp,
                shadowAlpha = if (effectiveTier == GlassRenderTier.Lightweight) 0.07f else 0.11f,
                drawDomeGloss = false,
                drawInnerCaustic = false,
                drawFresnelRim = false,
                tintOverlay = Color.Unspecified,
            )
        }
    }
    val layerBlock = remember<GraphicsLayerScope.() -> Unit>(scaleState, enabled) {
        {
            val currentScale = scaleState.value
            scaleX = currentScale
            scaleY = currentScale
            alpha = if (enabled) 1f else 0.45f
        }
    }
    val contentColor = if (emphasized) onPrimaryColor else normalTextColor
    val focusRingColor = if (emphasized) {
        onPrimaryColor.copy(alpha = 0.92f)
    } else {
        primaryColor.copy(alpha = if (isNight) 0.90f else 0.85f)
    }

    val capsuleOpticsModifier = Modifier.drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }

        val outline = ContinuousCapsuleShape.createOutline(size, layoutDirection, this)
        val clipBoundary = outline.toClipPath()
        val focusStroke = if (focused && enabled) Stroke(width = 1.75.dp.toPx() * 2f) else null

        if (isGlassOff) {
            return@drawWithCache onDrawWithContent {
                drawContent()
                if (focusStroke != null) {
                    clipPath(clipBoundary) {
                        drawOutline(outline = outline, color = focusRingColor, style = focusStroke)
                    }
                }
            }
        }

        val emphasizedFillBrush = if (emphasized) {
            if (isNight) {
                Brush.verticalGradient(
                    0f to lerp(primaryColor, Color.White, 0.24f).copy(alpha = 0.72f),
                    0.52f to primaryColor.copy(alpha = 0.64f),
                    1f to lerp(primaryColor, Color(0xFF94A3B8), 0.18f).copy(alpha = 0.58f),
                )
            } else {
                Brush.verticalGradient(
                    0f to lerp(primaryColor, Color.White, 0.10f).copy(alpha = 0.60f),
                    0.52f to primaryColor.copy(alpha = 0.67f),
                    1f to lerp(primaryColor, Color.Black, 0.12f).copy(alpha = 0.75f),
                )
            }
        } else {
            null
        }

        val domeInsetX = min(6.dp.toPx(), w * 0.16f)
        val domeTop = 1.dp.toPx()
        val domeH = min(h * 0.34f, 14.dp.toPx()).coerceAtLeast(1f)
        val domeWidth = (w - domeInsetX * 2f).coerceAtLeast(0f)
        val domeCorner = CornerRadius(domeH * 0.5f, domeH * 0.5f)
        val domeTopAlpha = when {
            isNight && emphasized -> 0.44f
            isNight -> 0.22f
            emphasized -> 0.30f
            else -> 0.52f
        }
        val domeBrush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = domeTopAlpha), Color.Transparent),
            startY = domeTop,
            endY = domeTop + domeH,
        )
        val pressOverlayColor = when {
            emphasized -> Color.White.copy(alpha = if (isNight) 0.14f else 0.12f)
            isNight -> Color.White.copy(alpha = 0.10f)
            else -> Color(0xFF0F172A).copy(alpha = 0.05f)
        }

        val meniscusWidth = min(2.2.dp.toPx(), h * 0.085f)
        val meniscusStroke = Stroke(width = meniscusWidth * 2f)
        val meniscusBrush = when {
            !isNight && !emphasized -> Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.66f),
                0.44f to Color(0xFF64748B).copy(alpha = 0.14f),
                0.82f to Color(0xFF334155).copy(alpha = 0.20f),
                1f to Color.White.copy(alpha = 0.56f),
            )
            !isNight && emphasized -> Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.46f),
                0.50f to Color.White.copy(alpha = 0.08f),
                1f to Color.White.copy(alpha = 0.28f),
            )
            isNight && !emphasized -> Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.32f),
                0.46f to Color(0xFFCBD5E1).copy(alpha = 0.09f),
                1f to Color.White.copy(alpha = 0.25f),
            )
            else -> Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.50f),
                0.52f to Color(0xFF94A3B8).copy(alpha = 0.12f),
                1f to Color.White.copy(alpha = 0.32f),
            )
        }

        val rimStroke = Stroke(width = 0.85.dp.toPx() * 2f)
        val rimBrush = when {
            !isNight && !emphasized -> Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.84f),
                0.36f to Color(0xFF475569).copy(alpha = 0.28f),
                0.78f to Color(0xFF334155).copy(alpha = 0.36f),
                1f to Color(0xFF64748B).copy(alpha = 0.26f),
                start = Offset.Zero,
                end = Offset(w, h),
            )
            !isNight && emphasized -> Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.64f),
                0.50f to Color(0xFFCBD5E1).copy(alpha = 0.24f),
                1f to Color.White.copy(alpha = 0.48f),
                start = Offset.Zero,
                end = Offset(w, h),
            )
            isNight && !emphasized -> Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.56f),
                0.50f to Color(0xFFCBD5E1).copy(alpha = 0.22f),
                1f to Color.White.copy(alpha = 0.42f),
                start = Offset.Zero,
                end = Offset(w, h),
            )
            else -> Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.80f),
                0.50f to Color(0xFFCBD5E1).copy(alpha = 0.32f),
                1f to Color.White.copy(alpha = 0.60f),
                start = Offset.Zero,
                end = Offset(w, h),
            )
        }

        onDrawWithContent {
            clipPath(clipBoundary) {
                if (emphasizedFillBrush != null) {
                    drawRect(brush = emphasizedFillBrush)
                }
                val pressAlpha = pressHighlightAlphaState.value
                if (pressAlpha > 0.005f) {
                    drawRect(color = pressOverlayColor.copy(alpha = pressOverlayColor.alpha * pressAlpha))
                }
                if (domeWidth > 0f) {
                    drawRoundRect(
                        brush = domeBrush,
                        topLeft = Offset(domeInsetX, domeTop),
                        size = Size(domeWidth, domeH),
                        cornerRadius = domeCorner,
                    )
                }
            }
            drawContent()
            clipPath(clipBoundary) {
                drawOutline(outline = outline, brush = meniscusBrush, style = meniscusStroke)
                drawOutline(outline = outline, brush = rimBrush, style = rimStroke)
                if (focusStroke != null) {
                    drawOutline(outline = outline, color = focusRingColor, style = focusStroke)
                }
            }
        }
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
            .liquidGlass(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                tier = tier,
                spec = spec,
                forceDarkGlass = forceDarkGlass,
                layerBlock = layerBlock,
            )
            .then(capsuleOpticsModifier)
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
