package com.github.wangbo96.liquidplayer.design.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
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
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.LiquidMotionSpecs
import com.github.wangbo96.liquidplayer.design.glass.LocalChromeOpticalState
import com.github.wangbo96.liquidplayer.design.glass.computeAdaptiveTintedGlassColors
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.thinOverlayFill
import com.github.wangbo96.liquidplayer.design.glass.toClipPath
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop

private val SplitTopBarButtonSize = 40.dp
private val SplitTopBarHeight = 46.dp

/**
 * iOS 26 呼吸感无框大标题顶栏（配合 [com.github.wangbo96.liquidplayer.design.glass.LiquidScrollEdgeEffect] 使用）：
 * - 静止态（[collapseFraction] = 0f）：无背景灰罩，左侧呈现 `30sp Bold` 无框大标题（完整保留静默长按唤醒私密保险箱），
 *   右上仅悬浮一枚紧凑 `40dp` `RegularThin` 液态玻璃胶囊；
 * - 滚动折叠态（[collapseFraction] -> 1f）：大标题平滑上收为 `18sp SemiBold` 内联顶栏标题，
 *   右上胶囊与返回圆球随底层滚入缩略图动态加深浮空阴影。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidLargeTitleTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    collapseFraction: Float = 0f,
    onTitleLongClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    val colors = LiquidPlayerTheme.colors
    val haptic = LocalHapticFeedback.current
    val topOptical = LocalChromeOpticalState.current?.topSample
    val clampedCollapse = collapseFraction.coerceIn(0f, 1f)
    val effectiveOverlap = maxOf(clampedCollapse, topOptical?.contentOverlapFraction ?: 0f)
    val topShadowTint = topOptical?.ambientShadowTint ?: Color.Unspecified
    val topBgLum = topOptical?.backdropLuminance ?: Float.NaN
    val inlineAlpha = ((clampedCollapse - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val expandedAlpha = (1f - clampedCollapse * 1.45f).coerceIn(0f, 1f)
    val expandedHeightFactor = (1f - clampedCollapse).coerceIn(0f, 1f)

    val titleClickModifier = if (onTitleLongClick != null) {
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
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
    ) {
        // 第一行：左侧返回圆球（可选） + 折叠态内联标题 / 静止态无返回键时的紧凑留白 + 右上悬浮胶囊
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SplitTopBarHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBackClick != null) {
                LiquidIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = liquidText("返回", "Back"),
                    onClick = onBackClick,
                    size = SplitTopBarButtonSize,
                    iconSize = 20.dp,
                    useGlassBackground = true,
                    backdrop = backdrop,
                    variant = LiquidGlassVariant.RegularThin,
                    contentOverlapFraction = effectiveOverlap,
                    ambientShadowTint = topShadowTint,
                    backdropLuminance = topBgLum,
                )
                Spacer(modifier = Modifier.width(10.dp))
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (onBackClick != null || inlineAlpha > 0.01f) {
                    val effectiveAlpha = if (onBackClick != null) 1f else inlineAlpha
                    Column(
                        modifier = titleClickModifier.graphicsLayer {
                            alpha = effectiveAlpha
                            translationY = (1f - effectiveAlpha) * 6.dp.toPx()
                        },
                    ) {
                        Text(
                            text = title,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                letterSpacing = (-0.2).sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            SplitTopBarActionsGroup(
                backdrop = backdrop,
                spec = LiquidGlassSpecs.RegularThin,
                variant = LiquidGlassVariant.RegularThin,
                contentOverlapFraction = effectiveOverlap,
                ambientShadowTint = topShadowTint,
                backdropLuminance = topBgLum,
                contentColor = colors.textPrimary,
                actions = actions,
            )
        }

        // 第二行：仅在一级无返回键页面展示呼吸感无框 30sp 大标题，随滚动平滑折叠消隐
        if (onBackClick == null && expandedHeightFactor > 0.02f) {
            val maxBlockHeight = if (!subtitle.isNullOrBlank()) 56.dp else 42.dp
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(maxBlockHeight * expandedHeightFactor)
                    .padding(start = 2.dp, top = 2.dp)
                    .graphicsLayer {
                        alpha = expandedAlpha
                        val scale = 0.94f + 0.06f * expandedHeightFactor
                        scaleX = scale
                        scaleY = scale
                        translationY = -(1f - expandedHeightFactor) * 10.dp.toPx()
                    }
                    .then(titleClickModifier),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        letterSpacing = (-0.6).sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 兼容版分离式悬浮液态玻璃顶栏（用于子页面、多选顶栏及内联标题场景）。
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
    scrimAlpha: Float = 0f,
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
    scrimAlpha: Float = 0f,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off
    val clampedScrimAlpha = scrimAlpha.coerceIn(0f, 1f)

    val topScrimBase = colors.windowBackground
    val topScrimBrush = remember(topScrimBase, isGlassOff, isNight) {
        Brush.verticalGradient(
            0f to topScrimBase.copy(alpha = if (isGlassOff) 0.90f else 0.64f),
            0.56f to topScrimBase.copy(alpha = if (isGlassOff) 0.68f else 0.34f),
            1f to Color.Transparent,
        )
    }

    val outerPadding = if (floatingCapsule) {
        PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
    } else {
        PaddingValues(start = 8.dp, top = 4.dp, end = 8.dp, bottom = 6.dp)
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
                        modifier = Modifier.size(SplitTopBarButtonSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 独立背景玻璃层：避免 DrawBackdropNode 内部 clip 裁掉导航图标按钮焦散溢光
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .liquidGlass(
                                    shape = CircleShape,
                                    backdrop = backdrop,
                                    spec = spec,
                                    variant = LiquidGlassVariant.RegularThin,
                                ),
                        )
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
                        variant = LiquidGlassVariant.RegularThin,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                else -> {
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }

            if (wrapTitleInCapsule) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SplitTopBarButtonSize),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    // 独立背景玻璃层：避免 DrawBackdropNode 内部 clip 裁掉标题胶囊右侧按钮焦散溢光
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .liquidGlass(
                                shape = ContinuousRoundedCornerShape(50),
                                backdrop = backdrop,
                                spec = LiquidGlassSpecs.RegularThin,
                                variant = LiquidGlassVariant.RegularThin,
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SplitTopBarButtonSize)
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
                    variant = LiquidGlassVariant.RegularThin,
                    contentOverlapFraction = clampedScrimAlpha,
                    ambientShadowTint = Color.Unspecified,
                    backdropLuminance = Float.NaN,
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
    variant: LiquidGlassVariant?,
    contentOverlapFraction: Float,
    ambientShadowTint: Color,
    backdropLuminance: Float,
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
                    variant = variant,
                    contentOverlapFraction = contentOverlapFraction,
                    ambientShadowTint = ambientShadowTint,
                    backdropLuminance = backdropLuminance,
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
 * 圆形液态玻璃图标按钮：
 * - 升级为 iOS 26 流体按压微膨胀（`1.06x`）+ 指尖径向追光（[liquidTouchFeedback]）；
 * - 支持传入 [variant]（如全屏播放页锁屏球 `LiquidGlassVariant.Clear`）与 [opticalReveal] 光学显影。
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
    pressExpandScale: Float = 1.06f,
    tint: Color = LiquidPlayerTheme.colors.textPrimary,
    useGlassBackground: Boolean = true,
    forceDarkGlass: Boolean = false,
    backdrop: Backdrop = LocalContentBackdrop.current,
    spec: LiquidGlassSpec = LiquidGlassSpecs.FloatingButton,
    tier: GlassRenderTier? = null,
    variant: LiquidGlassVariant? = null,
    opticalReveal: Float = 1f,
    contentOverlapFraction: Float = 0f,
    ambientShadowTint: Color = Color.Unspecified,
    backdropLuminance: Float = Float.NaN,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val focusRingColor = (if (forceDarkGlass) Color.White else colors.primary).copy(
        alpha = if (isNight) 0.90f else 0.85f,
    )
    val animatedEnabledAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.42f,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonSmoothFadeSpec,
        label = "liquid_icon_btn_enabled_alpha",
    )
    val animatedTint by animateColorAsState(
        targetValue = tint,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonStateColorSpec,
        label = "liquid_icon_btn_tint",
    )

    val glassModifier = if (useGlassBackground) {
        Modifier.liquidGlass(
            shape = CircleShape,
            backdrop = backdrop,
            tier = tier,
            spec = spec,
            forceDarkGlass = forceDarkGlass,
            variant = variant ?: if (forceDarkGlass) LiquidGlassVariant.Clear else LiquidGlassVariant.RegularThin,
            opticalReveal = opticalReveal,
            contentOverlapFraction = contentOverlapFraction,
            ambientShadowTint = ambientShadowTint,
            backdropLuminance = backdropLuminance,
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
                    alpha = animatedEnabledAlpha
                }
                .liquidTouchFeedback(
                    enabled = enabled,
                    expandScale = pressExpandScale,
                    interactionSource = interactionSource,
                )
                .then(glassModifier)
                .then(focusRingModifier),
            contentAlignment = Alignment.Center,
        ) {
            if (a11y.reduceMotion) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = animatedTint,
                    modifier = Modifier.size(iconSize),
                )
            } else {
                AnimatedContent(
                    targetState = icon,
                    transitionSpec = {
                        (scaleIn(
                            initialScale = 0.72f,
                            animationSpec = LiquidMotionSpecs.ButtonBounceSpring,
                        ) + fadeIn(animationSpec = tween(durationMillis = 120))) togetherWith
                            (scaleOut(
                                targetScale = 0.76f,
                                animationSpec = tween(durationMillis = 95),
                            ) + fadeOut(animationSpec = tween(durationMillis = 90)))
                    },
                    contentAlignment = Alignment.Center,
                    label = "liquid_icon_btn_morph",
                ) { targetIcon ->
                    Icon(
                        imageVector = targetIcon,
                        contentDescription = contentDescription,
                        tint = animatedTint,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}

/**
 * 紧凑型液态玻璃胶囊操作按钮：
 * - [tintVariant]：传入 `LiquidGlassVariant.Tinted(IceBlue / DangerRed)` 渲染单一主操作或破坏性确认着色液态玻璃；
 * - [useThinOverlayOnly]：位于 `RegularThick` 弹窗/抽屉内部的次级按钮设为 `true`，改用极薄半透明填充层（彻底消除 Glass-on-Glass！）。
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
    tintVariant: LiquidGlassVariant.Tinted? = null,
    useThinOverlayOnly: Boolean = false,
    opticalReveal: Float = 1f,
) {
    val context = LocalContext.current
    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val effectiveTier = (tier ?: LocalGlassRenderTier.current).resolve(context)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val resolvedTintVariant = tintVariant ?: if (emphasized && !useThinOverlayOnly) {
        LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.IceBlue)
    } else {
        null
    }

    val tintedColors = if (resolvedTintVariant != null && !useThinOverlayOnly) {
        remember(resolvedTintVariant, isNight, a11y.increaseContrast, a11y.reduceTransparency, effectiveTier) {
            computeAdaptiveTintedGlassColors(
                seedColor = resolvedTintVariant.seedColor,
                backgroundLuminance = resolvedTintVariant.backgroundLuminanceHint,
                isNight = isNight,
                increaseContrast = a11y.increaseContrast,
                reduceTransparency = a11y.reduceTransparency || effectiveTier == GlassRenderTier.Off,
            )
        }
    } else {
        null
    }

    val normalTextColor = if (forceDarkGlass) Color(0xFFF1F5F9) else colors.textPrimary
    val targetContentColor = when {
        tintedColors != null -> tintedColors.onTintContent
        useThinOverlayOnly && emphasized -> if (isNight) Color.White else colors.primary
        emphasized -> if (forceDarkGlass) Color(0xFF0F172A) else colors.onPrimary
        else -> normalTextColor
    }
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonStateColorSpec,
        label = "liquid_capsule_content_color",
    )
    val animatedEnabledAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.45f,
        animationSpec = if (a11y.reduceMotion) tween(0) else LiquidMotionSpecs.ButtonSmoothFadeSpec,
        label = "liquid_capsule_enabled_alpha",
    )
    // 按钮选中/强调态或色调变化时触发一次轻盈的弹性回弹缩放脉冲
    val stateBounceScale = remember { Animatable(1f) }
    var hasInitializedStateBounce by remember { mutableStateOf(false) }
    LaunchedEffect(emphasized, tintVariant?.seedColor, a11y.reduceMotion) {
        if (!hasInitializedStateBounce) {
            hasInitializedStateBounce = true
            return@LaunchedEffect
        }
        if (a11y.reduceMotion) {
            stateBounceScale.snapTo(1f)
            return@LaunchedEffect
        }
        stateBounceScale.snapTo(if (emphasized) 0.92f else 0.96f)
        stateBounceScale.animateTo(
            targetValue = 1f,
            animationSpec = LiquidMotionSpecs.ButtonElasticSpring,
        )
    }
    val focusRingColor = (tintedColors?.onTintContent ?: colors.primary).copy(alpha = 0.88f)

    val surfaceModifier = if (useThinOverlayOnly) {
        Modifier.thinOverlayFill(
            shape = ContinuousCapsuleShape,
            selected = emphasized,
            pressed = pressed && enabled,
            danger = tintVariant?.seedColor == LiquidGlassVariant.Tinted.DangerRed,
            forceDarkGlass = forceDarkGlass,
        )
    } else {
        Modifier.liquidGlass(
            shape = ContinuousCapsuleShape,
            backdrop = backdrop,
            tier = tier,
            forceDarkGlass = forceDarkGlass,
            variant = resolvedTintVariant ?: if (forceDarkGlass) {
                LiquidGlassVariant.Clear
            } else {
                LiquidGlassVariant.RegularThin
            },
            opticalReveal = opticalReveal,
        )
    }

    val focusModifier = if (focused && enabled) {
        Modifier.drawWithCache {
            val outline = ContinuousCapsuleShape.createOutline(size, layoutDirection, this)
            val clipBoundary = outline.toClipPath()
            val stroke = Stroke(width = 1.75.dp.toPx() * 2f)
            onDrawWithContent {
                drawContent()
                clipPath(clipBoundary) {
                    drawOutline(outline = outline, color = focusRingColor, style = stroke)
                }
            }
        }
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
            .graphicsLayer {
                alpha = animatedEnabledAlpha
                val s = stateBounceScale.value
                scaleX = s
                scaleY = s
            }
            .liquidTouchFeedback(
                enabled = enabled,
                expandScale = 1.05f,
                interactionSource = interactionSource,
            )
            .then(surfaceModifier)
            .then(focusModifier)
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
                fontSize = 13.5.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
