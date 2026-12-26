package com.github.wangbo96.liquidplayer.design.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.evaluateCubicBezierY
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidProximityRimGlow
import com.github.wangbo96.liquidplayer.design.glass.thinOverlayFill
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidPalette
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

private val LiquidAnchoredMenuRowShape = ContinuousRoundedCornerShape(12.dp)
private val LiquidAnchoredMenuFinalShape = ContinuousRoundedCornerShape(22.dp)
private const val MENU_START_SCALE = 0.12f
private const val MENU_EXPAND_DURATION_MS = 320
private const val MENU_COLLAPSE_DURATION_MS = 185
private val MenuCollapseBezierEasing = CubicBezierEasing(0.36f, 0.00f, 0.80f, 0.20f)

/**
 * 稳定持有的触点状态容器：触摸滑动时仅通知边缘追光覆盖层更新，不触发整棵菜单树重组。
 */
@Stable
private class AnchoredMenuTouchState {
    var touchRoot by mutableStateOf<Offset?>(null)
}

/**
 * 稳定持有的对角展开枢轴点容器：在首次测量时写入点击按钮相对于菜单盒子的归一化坐标，供 `layerBlock` 零重组读取。
 */
@Stable
private class AnchoredMenuPivotState {
    var origin: TransformOrigin = TransformOrigin(1f, 0f)
}

/**
 * iOS 26 锚定菜单对角展开/收起的三次贝塞尔缩放与显影快照（纯函数计算，便于 JVM 单元测试校验）：
 * - **从点击按钮向对角线展开**：`scale` 从 `0.12f` 起步，经三次贝塞尔曲线 `cubic-bezier(0.34, 1.42, 0.48, 1.06)`
 *   在中段（`t ≈ 0.55`）清晰超过终态尺寸至 **`1.074x`**，再执行一次干脆柔和的收缩落回 `1.00x`；
 * - **单调收起**：关闭时 `isCollapsing = true` 走单调三次贝塞尔平滑缩回点击按钮，不出现反向鼓胀。
 */
@Immutable
internal data class AnchoredMenuMorphMetrics(
    val scale: Float,
    val alpha: Float,
)

internal fun computeAnchoredMenuMorphMetrics(
    progress: Float,
    reduceMotion: Boolean = false,
    isCollapsing: Boolean = false,
): AnchoredMenuMorphMetrics {
    val t = progress.coerceIn(0f, 1f)
    if (reduceMotion) {
        val alpha = evaluateCubicBezierY(t, 0.25f, 0.10f, 0.25f, 1.00f).coerceIn(0f, 1f)
        return AnchoredMenuMorphMetrics(scale = 1f, alpha = alpha)
    }

    val scaleProgress = if (isCollapsing) {
        evaluateCubicBezierY(t, 0.25f, 0.10f, 0.25f, 1.00f)
    } else {
        // 展开超调再收缩：t=0.55 时达到峰值 ~1.074x，随后单次平滑收缩至 1.00x
        evaluateCubicBezierY(t, 0.34f, 1.42f, 0.48f, 1.06f)
    }
    val scale = (MENU_START_SCALE + (1f - MENU_START_SCALE) * scaleProgress).coerceAtLeast(MENU_START_SCALE)

    // 展开首段（前 16%）快速达到完全不透明，确保人眼完整看到从按钮处向对角线展开与超调收缩全过程
    val alphaPhase = if (isCollapsing) {
        (t / 0.55f).coerceIn(0f, 1f)
    } else {
        (t / 0.16f).coerceIn(0f, 1f)
    }
    val alpha = evaluateCubicBezierY(alphaPhase, 0.20f, 0.00f, 0.25f, 1.00f).coerceIn(0f, 1f)

    return AnchoredMenuMorphMetrics(
        scale = scale,
        alpha = alpha,
    )
}

/**
 * 计算点击锚点按钮中心在菜单终态矩形内的归一化 `TransformOrigin`，
 * 使整张菜单精确以按钮处为原点向对角线方向展开、超调与回缩。
 */
internal fun computeAnchoredMenuPivotOrigin(
    anchorBoundsInRoot: Rect?,
    menuX: Float,
    menuY: Float,
    fullW: Float,
    fullH: Float,
    anchorRight: Boolean,
    openedUpward: Boolean,
): TransformOrigin {
    val valid = anchorBoundsInRoot?.takeIf { !it.isEmpty }
    if (valid == null || fullW <= 1f || fullH <= 1f) {
        return TransformOrigin(
            pivotFractionX = if (anchorRight) 1f else 0f,
            pivotFractionY = if (openedUpward) 1f else 0f,
        )
    }
    val px = ((valid.center.x - menuX) / fullW).coerceIn(0f, 1f)
    val py = ((valid.center.y - menuY) / fullH).coerceIn(0f, 1f)
    return TransformOrigin(pivotFractionX = px, pivotFractionY = py)
}

/**
 * 1:1 iOS 26 原地对角展开液态玻璃菜单（单一统一容器 + `drawBackdrop` 原生 `layerBlock` 120Hz 三次贝塞尔管线）：
 * - **按钮原点对角展开 → 超调 → 一次收缩**：整张 `RegularThick` 液态玻璃菜单（壳体、高光、投影与菜单项统一在同一图层）
 *   通过 `Modifier.liquidGlass(layerBlock = ...)` 围绕点击按钮中心作为 `TransformOrigin` 向对角线方向展开至约 `1.074x` 后收缩落位，
 *   同时触发 `kyant.backdrop` 内置 `InverseLayerScope` 逆变换保证缩放全程背景折射像素级精准不偏移；
 * - **零重组、零纹理重建**：终态尺寸仅测量一次，展开/收起全周期 0 次 Compose 重组、0 次离屏纹理重分配；
 * - **边缘指尖追光 + 长菜单上下渐隐滚动遮罩**。
 */
@Composable
fun LiquidAnchoredMenuOverlay(
    expanded: Boolean,
    anchorBounds: Rect?,
    onDismiss: () -> Unit,
    minWidth: Dp = 220.dp,
    maxWidth: Dp = 276.dp,
    maxHeight: Dp = 540.dp,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val modalHostState = LocalLiquidModalHostState.current
    val anchorBoundsState = rememberUpdatedState(anchorBounds)
    val onDismissState = rememberUpdatedState(onDismiss)
    val contentState = rememberUpdatedState(content)

    DisposableEffect(expanded, modalHostState) {
        if (!expanded) {
            return@DisposableEffect onDispose {}
        }

        val removeModal = modalHostState.showCustom(
            cancellable = true,
            onDismissed = { onDismissState.value.invoke() },
        ) { modalBackdrop, dismiss ->
            var lastAnchorBounds by remember { mutableStateOf<Rect?>(null) }
            val latestAnchor = anchorBoundsState.value
            if (latestAnchor != null && !latestAnchor.isEmpty) {
                lastAnchorBounds = latestAnchor
            }
            var initialContainerSize by remember { mutableStateOf<IntSize?>(null) }

            AnchoredMenuPanelHost(
                anchorBoundsInRoot = lastAnchorBounds,
                backdrop = modalBackdrop,
                minWidth = minWidth,
                maxWidth = maxWidth,
                maxHeight = maxHeight,
                onContainerSizeChanged = { size ->
                    if (size.width <= 0 || size.height <= 0) return@AnchoredMenuPanelHost
                    val previous = initialContainerSize
                    if (previous == null) {
                        initialContainerSize = size
                    } else if (previous != size) {
                        dismiss()
                    }
                },
                onDismissComplete = dismiss,
                content = contentState.value,
            )
        }

        onDispose { removeModal() }
    }
}

@Composable
private fun AnchoredMenuPanelHost(
    anchorBoundsInRoot: Rect?,
    backdrop: Backdrop,
    minWidth: Dp,
    maxWidth: Dp,
    maxHeight: Dp,
    onContainerSizeChanged: (IntSize) -> Unit,
    onDismissComplete: () -> Unit,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val a11y = LocalLiquidAccessibility.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val touchState = remember { AnchoredMenuTouchState() }
    val pivotState = remember { AnchoredMenuPivotState() }

    val safeDrawing = WindowInsets.safeDrawing
    val statusBars = WindowInsets.statusBars
    val navigationBars = WindowInsets.navigationBars

    val safeLeftPx = safeDrawing.getLeft(density, layoutDirection)
    val safeRightPx = safeDrawing.getRight(density, layoutDirection)
    val safeTopPx = maxOf(statusBars.getTop(density), safeDrawing.getTop(density))
    val safeBottomPx = maxOf(navigationBars.getBottom(density), safeDrawing.getBottom(density))

    val edgeMarginPx = with(density) { 12.dp.roundToPx() }
    val fallbackTopPx = with(density) { 52.dp.roundToPx() }
    val fallbackEndPx = with(density) { 16.dp.roundToPx() }
    val maxMenuHeightPx = with(density) { maxHeight.roundToPx() }

    // 全周期不在 Composition 与 Measure 中读取 morphProgress.value，
    // 仅在 drawBackdrop 的原生 layerBlock GPU 图层阶段读取，彻底避免重组与离屏纹理重建。
    val morphProgress = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(a11y.reduceMotion) {
        // 等待首帧完成菜单布局与枢轴点计算，确保第 1 帧直接从点击按钮中心丝滑起步
        withFrameNanos { }
        morphProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (a11y.reduceMotion) 110 else MENU_EXPAND_DURATION_MS,
                easing = LinearEasing,
            ),
        )
    }

    val requestAnimatedDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            touchState.touchRoot = null
            coroutineScope.launch {
                try {
                    morphProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = if (a11y.reduceMotion) 90 else MENU_COLLAPSE_DURATION_MS,
                            easing = MenuCollapseBezierEasing,
                        ),
                    )
                } finally {
                    onDismissComplete()
                }
            }
        }
    }

    BackHandler(enabled = !isDismissing) {
        requestAnimatedDismiss()
    }

    val reduceMotionState = rememberUpdatedState(a11y.reduceMotion)
    val isDismissingState = rememberUpdatedState(isDismissing)
    val menuLayerBlock: GraphicsLayerScope.() -> Unit = remember(morphProgress, pivotState) {
        {
            val progress = morphProgress.value
            val dismissing = isDismissingState.value
            val reduceMotion = reduceMotionState.value
            transformOrigin = pivotState.origin
            if (!dismissing && progress >= 0.999f) {
                scaleX = 1f
                scaleY = 1f
                alpha = 1f
            } else {
                val metrics = computeAnchoredMenuMorphMetrics(
                    progress = progress,
                    reduceMotion = reduceMotion,
                    isCollapsing = dismissing,
                )
                scaleX = metrics.scale
                scaleY = metrics.scale
                alpha = metrics.alpha
            }
        }
    }

    var hostRootOffset by remember { mutableStateOf(Offset.Zero) }
    val hasScrollFade = scrollState.maxValue > 0 &&
        (scrollState.canScrollBackward || scrollState.canScrollForward)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (!coords.isAttached) return@onGloballyPositioned
                hostRootOffset = coords.positionInRoot()
                onContainerSizeChanged(coords.size)
            }
            .clickable(
                enabled = !isDismissing,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = requestAnimatedDismiss,
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressedChange = event.changes.firstOrNull { it.pressed }
                        touchState.touchRoot = if (pressedChange != null && !isDismissing) {
                            hostRootOffset + pressedChange.position
                        } else {
                            null
                        }
                    }
                }
            },
    ) {
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                // 单一统一 RegularThick 液态玻璃菜单容器：外壳、追光、阴影与文字项共处同一 layerBlock，
                // 严格绕点击按钮中心向对角线展开/超调/收缩，并触发 drawBackdrop 逆变换精准采样背景。
                AnchoredMenuUnifiedSurface(
                    backdrop = backdrop,
                    layerBlock = menuLayerBlock,
                    touchState = touchState,
                ) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (hasScrollFade) {
                                    Modifier
                                        .graphicsLayer {
                                            compositingStrategy = CompositingStrategy.Offscreen
                                        }
                                        .drawWithContent {
                                            drawContent()
                                            val fadeH = min(20.dp.toPx(), size.height * 0.16f)
                                            if (fadeH > 1f && scrollState.canScrollBackward) {
                                                drawRect(
                                                    brush = Brush.verticalGradient(
                                                        0f to Color.Black,
                                                        1f to Color.Transparent,
                                                        startY = 0f,
                                                        endY = fadeH,
                                                    ),
                                                    topLeft = Offset.Zero,
                                                    size = Size(size.width, fadeH),
                                                    blendMode = BlendMode.DstOut,
                                                )
                                            }
                                            if (fadeH > 1f && scrollState.canScrollForward) {
                                                drawRect(
                                                    brush = Brush.verticalGradient(
                                                        0f to Color.Transparent,
                                                        1f to Color.Black,
                                                        startY = size.height - fadeH,
                                                        endY = size.height,
                                                    ),
                                                    topLeft = Offset(0f, size.height - fadeH),
                                                    size = Size(size.width, fadeH),
                                                    blendMode = BlendMode.DstOut,
                                                )
                                            }
                                        }
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(min = minWidth, max = maxWidth)
                                .heightIn(max = maxHeight)
                                .verticalScroll(scrollState)
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            content(requestAnimatedDismiss)
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val containerW = constraints.maxWidth
            val containerH = constraints.maxHeight
            val menuMeasurable = measurables.firstOrNull()
                ?: return@Layout layout(containerW, containerH) {}

            val minX = safeLeftPx + edgeMarginPx
            val maxRightX = (containerW - safeRightPx - edgeMarginPx).coerceAtLeast(minX + 1)
            val availableWidth = (maxRightX - minX).coerceAtLeast(1)

            val minY = safeTopPx + edgeMarginPx
            val maxBottomY = (containerH - safeBottomPx - edgeMarginPx).coerceAtLeast(minY + 1)
            val availableHeight = (maxBottomY - minY).coerceAtLeast(1)

            val naturalConstraints = Constraints(
                minWidth = 0,
                maxWidth = availableWidth,
                minHeight = 0,
                maxHeight = minOf(maxMenuHeightPx, availableHeight),
            )
            val menuPlaceable = menuMeasurable.measure(naturalConstraints)
            val fullW = menuPlaceable.width.coerceAtLeast(1)
            val fullH = menuPlaceable.height.coerceAtLeast(1)

            val maxStartX = (maxRightX - fullW).coerceAtLeast(minX)
            val maxStartY = (maxBottomY - fullH).coerceAtLeast(minY)

            val menuX: Int
            val menuY: Int
            val openedUpward: Boolean

            val validAnchor = anchorBoundsInRoot?.takeIf { !it.isEmpty }
            if (validAnchor == null) {
                val fallbackX = if (isRtl) {
                    safeLeftPx + fallbackEndPx
                } else {
                    containerW - safeRightPx - fallbackEndPx - fullW
                }
                menuX = fallbackX.coerceIn(minX, maxStartX)
                menuY = (safeTopPx + fallbackTopPx).coerceIn(minY, maxStartY)
                openedUpward = false
            } else {
                val desiredX = if (isRtl) {
                    validAnchor.left.roundToInt()
                } else {
                    validAnchor.right.roundToInt() - fullW
                }
                menuX = desiredX.coerceIn(minX, maxStartX)

                val inPlaceTop = validAnchor.top.roundToInt()
                val inPlaceBottom = validAnchor.bottom.roundToInt()
                val spaceFromTop = (maxBottomY - inPlaceTop).coerceAtLeast(0)
                val spaceToBottom = (inPlaceBottom - minY).coerceAtLeast(0)

                when {
                    fullH <= spaceFromTop -> {
                        menuY = inPlaceTop.coerceIn(minY, maxStartY)
                        openedUpward = false
                    }
                    fullH <= spaceToBottom -> {
                        menuY = (inPlaceBottom - fullH).coerceIn(minY, maxStartY)
                        openedUpward = true
                    }
                    spaceToBottom > spaceFromTop -> {
                        menuY = (inPlaceBottom - fullH).coerceIn(minY, maxStartY)
                        openedUpward = true
                    }
                    else -> {
                        menuY = inPlaceTop.coerceIn(minY, maxStartY)
                        openedUpward = false
                    }
                }
            }

            pivotState.origin = computeAnchoredMenuPivotOrigin(
                anchorBoundsInRoot = validAnchor,
                menuX = menuX.toFloat(),
                menuY = menuY.toFloat(),
                fullW = fullW.toFloat(),
                fullH = fullH.toFloat(),
                anchorRight = !isRtl,
                openedUpward = openedUpward,
            )

            layout(containerW, containerH) {
                menuPlaceable.place(x = menuX, y = menuY)
            }
        }
    }
}

/**
 * 统一的 RegularThick 液态玻璃菜单容器：内部挂载近距边缘追光覆盖层，避免追光刷新牵连外层 Layout 重组。
 */
@Composable
private fun AnchoredMenuUnifiedSurface(
    backdrop: Backdrop,
    layerBlock: GraphicsLayerScope.() -> Unit,
    touchState: AnchoredMenuTouchState,
    content: @Composable () -> Unit,
) {
    val themePalette = LocalLiquidPalette.current
    Box(
        modifier = Modifier
            .liquidGlass(
                shape = LiquidAnchoredMenuFinalShape,
                backdrop = backdrop,
                palette = themePalette,
                variant = LiquidGlassVariant.RegularThick,
                spec = LiquidGlassSpecs.RegularThick,
                layerBlock = layerBlock,
            )
            .clip(LiquidAnchoredMenuFinalShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        content()
        AnchoredMenuRimGlowOverlay(
            touchState = touchState,
            modifier = Modifier.matchParentSize(),
        )
    }
}

@Composable
private fun AnchoredMenuRimGlowOverlay(
    touchState: AnchoredMenuTouchState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.liquidProximityRimGlow(
            globalTouchRootOffset = touchState.touchRoot,
            shape = LiquidAnchoredMenuFinalShape,
            radius = 126.dp,
            maxAlpha = 0.84f,
        ),
    )
}

@Composable
fun LiquidAnchoredMenuHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val colors = LiquidPlayerTheme.colors
    if (subtitle.isNullOrBlank()) {
        Text(
            text = title,
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 11.dp, end = 11.dp, top = 4.dp, bottom = 3.dp),
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 11.dp, end = 11.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LiquidAnchoredMenuDivider(modifier: Modifier = Modifier) {
    LiquidGlassDivider(
        horizontalPadding = 10.dp,
        modifier = modifier.padding(vertical = 4.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidAnchoredMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    danger: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    leadingIcon: (@Composable (tint: Color) -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val accentColor = if (isNight) Color(0xFF409CFF) else LiquidGlassVariant.Tinted.IceBlue
    val dangerColor = LiquidGlassVariant.Tinted.DangerRed

    val contentAlpha = if (enabled) 1f else 0.45f
    val textColor = when {
        danger -> dangerColor.copy(alpha = contentAlpha)
        selected -> accentColor.copy(alpha = contentAlpha)
        else -> colors.textPrimary.copy(alpha = contentAlpha)
    }
    val iconTint = when {
        danger -> dangerColor.copy(alpha = contentAlpha)
        selected -> accentColor.copy(alpha = contentAlpha)
        else -> colors.textSecondary.copy(alpha = contentAlpha)
    }

    val highlightModifier = if (enabled && (pressed || selected)) {
        Modifier.thinOverlayFill(
            shape = LiquidAnchoredMenuRowShape,
            selected = selected,
            pressed = pressed,
            danger = danger,
        )
    } else {
        Modifier.clip(LiquidAnchoredMenuRowShape)
    }

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            enabled = enabled,
            role = Role.Button,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            enabled = enabled,
            role = Role.Button,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .then(highlightModifier)
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .then(clickModifier)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                leadingIcon(iconTint)
            }
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            color = textColor,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
