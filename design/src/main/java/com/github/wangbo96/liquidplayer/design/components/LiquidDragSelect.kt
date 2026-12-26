package com.github.wangbo96.liquidplayer.design.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * 计算拖动多选后的目标选中键集合（基于拖动起点快照与连续区间 `[anchorIndex..currentIndex]`）：
 * - `selectRange = true` 时将区间内条目并入初始快照；
 * - `selectRange = false` 时将区间内条目从初始快照中移除；
 * - 手指回滑缩短区间时，退出区间的条目会自动恢复到本次拖动前的选中状态。
 */
fun computeDragSelectionKeys(
    orderedKeys: List<String>,
    initialSelectedKeys: Set<String>,
    anchorIndex: Int,
    currentIndex: Int,
    selectRange: Boolean,
): Set<String> {
    if (orderedKeys.isEmpty()) return initialSelectedKeys
    val start = minOf(anchorIndex, currentIndex).coerceIn(0, orderedKeys.lastIndex)
    val end = maxOf(anchorIndex, currentIndex).coerceIn(0, orderedKeys.lastIndex)
    val result = LinkedHashSet(initialSelectedKeys)
    for (index in start..end) {
        val key = orderedKeys[index]
        if (selectRange) {
            result.add(key)
        } else {
            result.remove(key)
        }
    }
    return result
}

/**
 * 根据手指纵坐标相对可视区域上下边缘的位置，计算帧率无关的边缘自动滚动速度（px/s）。
 * 返回负值表示向上滚动，正值表示向下滚动，0f 表示位于中间安全区不触发自动滚动。
 */
fun computeEdgeAutoScrollVelocity(
    pointerY: Float,
    viewportHeight: Float,
    topThresholdPx: Float,
    bottomThresholdPx: Float,
    minSpeedPxPerSec: Float,
    maxSpeedPxPerSec: Float,
): Float {
    if (viewportHeight <= 0f) return 0f
    val clampedTop = topThresholdPx.coerceIn(0f, viewportHeight * 0.30f)
    val clampedBottom = bottomThresholdPx.coerceIn(0f, viewportHeight * 0.30f)
    return when {
        clampedTop > 0f && pointerY < clampedTop -> {
            val factor = ((clampedTop - pointerY) / clampedTop).coerceIn(0f, 1f)
            -(minSpeedPxPerSec + (maxSpeedPxPerSec - minSpeedPxPerSec) * factor)
        }
        clampedBottom > 0f && pointerY > viewportHeight - clampedBottom -> {
            val factor = ((pointerY - (viewportHeight - clampedBottom)) / clampedBottom).coerceIn(0f, 1f)
            minSpeedPxPerSec + (maxSpeedPxPerSec - minSpeedPxPerSec) * factor
        }
        else -> 0f
    }
}

private data class DragSelectHit(
    val index: Int,
    val key: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

private const val SELECTION_MODE_HOLD_TIMEOUT_MS = 220L
private const val HORIZONTAL_DRAG_RATIO = 0.72f

/**
 * 为 `LazyColumn` 提供随手指滑动快速多选与边缘自动滚动能力：
 * - 普通模式下长按任意可选条目进入多选，不松手直接滑动即可连续选中；
 * - 多选模式下长按任意可选条目（不拖动）退出多选；
 * - 多选模式下沿左侧复选框区域任意方向滑动、卡片内横向/斜向起滑，或长按后拖动均可快速连选；
 * - 多选模式下在卡片右侧内容区纵向滑动时自动让位给原生滚动，确保长列表自由浏览不卡顿。
 */
fun Modifier.lazyListDragSelect(
    listState: LazyListState,
    orderedKeys: List<String>,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    onEnterSelectionMode: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
    onExitSelectionMode: (() -> Unit)? = null,
    horizontalContentPadding: Dp = 16.dp,
    topAutoScrollThreshold: Dp = 136.dp,
    bottomAutoScrollThreshold: Dp = 148.dp,
): Modifier = composed {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val keyToIndex = remember(orderedKeys) {
        HashMap<String, Int>(orderedKeys.size * 2).apply {
            orderedKeys.forEachIndexed { index, key -> put(key, index) }
        }
    }

    val latestKeys by rememberUpdatedState(orderedKeys)
    val latestKeyToIndex by rememberUpdatedState(keyToIndex)
    val latestSelectionMode by rememberUpdatedState(selectionMode)
    val latestSelectedKeys by rememberUpdatedState(selectedKeys)
    val latestOnEnterSelection by rememberUpdatedState(onEnterSelectionMode)
    val latestOnExitSelection by rememberUpdatedState(onExitSelectionMode)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)

    val horizontalPadPx = with(density) { horizontalContentPadding.toPx() }
    val checkboxHotspotWidthPx = with(density) { 68.dp.toPx() }
    val topThresholdPx by rememberUpdatedState(with(density) { topAutoScrollThreshold.toPx() })
    val bottomThresholdPx by rememberUpdatedState(with(density) { bottomAutoScrollThreshold.toPx() })
    val minScrollSpeedPx = with(density) { 220.dp.toPx() }
    val maxScrollSpeedPx = with(density) { 960.dp.toPx() }

    fun hitTest(position: Offset, allowNearest: Boolean): DragSelectHit? {
        val layoutInfo = listState.layoutInfo
        val viewportStart = layoutInfo.viewportStartOffset
        val containerWidth = layoutInfo.viewportSize.width.toFloat()
        val left = horizontalPadPx
        val right = (containerWidth - horizontalPadPx).coerceAtLeast(left)
        val indexMap = latestKeyToIndex

        var nearestHit: DragSelectHit? = null
        var nearestDist = Float.MAX_VALUE

        for (item in layoutInfo.visibleItemsInfo) {
            val key = item.key as? String ?: continue
            val index = indexMap[key] ?: continue
            val top = (item.offset - viewportStart).toFloat()
            val bottom = top + item.size.toFloat()
            if (position.y in top..bottom) {
                return DragSelectHit(index, key, left, top, right, bottom)
            }
            if (allowNearest) {
                val centerY = (top + bottom) * 0.5f
                val dist = abs(position.y - centerY)
                if (dist < nearestDist) {
                    nearestDist = dist
                    nearestHit = DragSelectHit(index, key, left, top, right, bottom)
                }
            }
        }
        return if (allowNearest) nearestHit else null
    }

    // 仅以稳定的 listState 为 key，避免普通模式长按切入多选模式时重置手势中断连续拖动
    pointerInput(listState) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (latestKeys.isEmpty()) return@awaitEachGesture
            val startHit = hitTest(down.position, allowNearest = false) ?: return@awaitEachGesture

            val startedInSelection = latestSelectionMode
            val onCheckboxRail = startedInSelection && down.position.x <= startHit.left + checkboxHotspotWidthPx
            val touchSlop = viewConfiguration.touchSlop
            val holdTimeoutMs = if (startedInSelection && latestOnExitSelection == null) {
                SELECTION_MODE_HOLD_TIMEOUT_MS
            } else {
                viewConfiguration.longPressTimeoutMillis
            }

            val startNanos = System.nanoTime()
            var dragEngaged = false
            var engagedByHold = false
            var cancelled = false
            var currentPos = down.position

            while (!dragEngaged && !cancelled) {
                val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                val remainingMs = (holdTimeoutMs - elapsedMs).coerceAtLeast(1L)
                val event = withTimeoutOrNull(remainingMs) {
                    awaitPointerEvent(PointerEventPass.Initial)
                }
                if (event == null) {
                    dragEngaged = true
                    engagedByHold = true
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed || event.changes.count { it.pressed } > 1) {
                    cancelled = true
                    break
                }
                currentPos = change.position
                val dx = abs(currentPos.x - down.position.x)
                val dy = abs(currentPos.y - down.position.y)
                if (hypot(dx, dy) >= touchSlop) {
                    if (startedInSelection && (onCheckboxRail || dx >= dy * HORIZONTAL_DRAG_RATIO)) {
                        dragEngaged = true
                        change.consume()
                    } else {
                        cancelled = true
                    }
                }
            }

            if (!dragEngaged) return@awaitEachGesture

            val exitOnReleaseIfNoMove = startedInSelection && engagedByHold && latestOnExitSelection != null
            if (!startedInSelection) {
                latestOnEnterSelection()
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)

            val initialSelection = if (startedInSelection) latestSelectedKeys else emptySet()
            val selectRange = !startedInSelection || startHit.key !in initialSelection
            val anchorIndex = startHit.index
            var lastActiveIndex = anchorIndex
            val engageOrigin = currentPos
            // 长按触发时需手指实际移动超出 touchSlop 才开始扫选其他项，防止顶栏/最近播放收起导致位移误选
            var rangeSweepActive = !engagedByHold
            var releasedNormally = false

            fun applyToIndex(targetIndex: Int, emitStepHaptic: Boolean) {
                val updated = computeDragSelectionKeys(
                    orderedKeys = latestKeys,
                    initialSelectedKeys = initialSelection,
                    anchorIndex = anchorIndex,
                    currentIndex = targetIndex,
                    selectRange = selectRange,
                )
                latestOnSelectionChange(updated)
                if (emitStepHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }

            if (!exitOnReleaseIfNoMove) {
                val initialTarget = if (rangeSweepActive) {
                    hitTest(currentPos, allowNearest = true)?.index ?: anchorIndex
                } else {
                    anchorIndex
                }
                lastActiveIndex = initialTarget
                applyToIndex(initialTarget, emitStepHaptic = false)
            }

            val autoScrollJob = coroutineScope.launch {
                var prevFrameNanos = withFrameNanos { it }
                while (isActive) {
                    val frameNanos = withFrameNanos { it }
                    val dtSec = ((frameNanos - prevFrameNanos).coerceIn(4_000_000L, 50_000_000L)) / 1_000_000_000f
                    prevFrameNanos = frameNanos
                    if (!rangeSweepActive) continue

                    val viewportHeight = listState.layoutInfo.viewportSize.height.toFloat()
                    val velocity = computeEdgeAutoScrollVelocity(
                        pointerY = currentPos.y,
                        viewportHeight = viewportHeight,
                        topThresholdPx = topThresholdPx,
                        bottomThresholdPx = bottomThresholdPx,
                        minSpeedPxPerSec = minScrollSpeedPx,
                        maxSpeedPxPerSec = maxScrollSpeedPx,
                    )
                    if (velocity != 0f) {
                        val scrolled = listState.scrollBy(velocity * dtSec)
                        if (abs(scrolled) > 0.1f) {
                            val hovered = hitTest(currentPos, allowNearest = true)
                            if (hovered != null && hovered.index != lastActiveIndex) {
                                lastActiveIndex = hovered.index
                                applyToIndex(hovered.index, emitStepHaptic = true)
                            }
                        }
                    }
                }
            }

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) {
                        releasedNormally = true
                        break
                    }
                    currentPos = change.position
                    if (!rangeSweepActive) {
                        val moveDist = hypot(currentPos.x - engageOrigin.x, currentPos.y - engageOrigin.y)
                        if (moveDist < touchSlop) continue
                        rangeSweepActive = true
                        if (exitOnReleaseIfNoMove) {
                            val target = hitTest(currentPos, allowNearest = true)?.index ?: anchorIndex
                            lastActiveIndex = target
                            applyToIndex(target, emitStepHaptic = true)
                            continue
                        }
                    }
                    val hovered = hitTest(currentPos, allowNearest = true)
                    if (hovered != null && hovered.index != lastActiveIndex) {
                        lastActiveIndex = hovered.index
                        applyToIndex(hovered.index, emitStepHaptic = true)
                    }
                }
            } finally {
                autoScrollJob.cancel()
            }

            if (releasedNormally && exitOnReleaseIfNoMove && !rangeSweepActive) {
                latestOnExitSelection?.invoke()
            }
        }
    }
}

/**
 * 为 `LazyVerticalGrid` 提供随手指滑动快速多选与边缘自动滚动能力：
 * - 普通模式下长按任意视频卡片进入多选，不松手直接滑动即可跨行列连续选中；
 * - 多选模式下长按任意视频卡片（不拖动）退出多选；
 * - 多选模式下在卡片右上角复选框区域任意方向滑动、卡片内横向/斜向起滑，或长按后拖动均可快速连选；
 * - 多选模式下非复选框区域的纯纵向滑动自动让位给原生网格滚动。
 */
fun Modifier.lazyGridDragSelect(
    gridState: LazyGridState,
    orderedKeys: List<String>,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    onEnterSelectionMode: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
    onExitSelectionMode: (() -> Unit)? = null,
    horizontalContentPadding: Dp = 16.dp,
    topAutoScrollThreshold: Dp = 136.dp,
    bottomAutoScrollThreshold: Dp = 148.dp,
): Modifier = composed {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val keyToIndex = remember(orderedKeys) {
        HashMap<String, Int>(orderedKeys.size * 2).apply {
            orderedKeys.forEachIndexed { index, key -> put(key, index) }
        }
    }

    val latestKeys by rememberUpdatedState(orderedKeys)
    val latestKeyToIndex by rememberUpdatedState(keyToIndex)
    val latestSelectionMode by rememberUpdatedState(selectionMode)
    val latestSelectedKeys by rememberUpdatedState(selectedKeys)
    val latestOnEnterSelection by rememberUpdatedState(onEnterSelectionMode)
    val latestOnExitSelection by rememberUpdatedState(onExitSelectionMode)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)

    val horizontalPadPx = with(density) { horizontalContentPadding.toPx() }
    val checkboxHotspotSizePx = with(density) { 56.dp.toPx() }
    val topThresholdPx by rememberUpdatedState(with(density) { topAutoScrollThreshold.toPx() })
    val bottomThresholdPx by rememberUpdatedState(with(density) { bottomAutoScrollThreshold.toPx() })
    val minScrollSpeedPx = with(density) { 220.dp.toPx() }
    val maxScrollSpeedPx = with(density) { 960.dp.toPx() }

    fun hitTest(position: Offset, allowNearest: Boolean): DragSelectHit? {
        val layoutInfo = gridState.layoutInfo
        val viewportStart = layoutInfo.viewportStartOffset
        val indexMap = latestKeyToIndex

        // 自适应不同 Compose 版本对网格横轴 contentPadding 的偏移约定
        var minOffsetX = Int.MAX_VALUE
        for (item in layoutInfo.visibleItemsInfo) {
            val key = item.key as? String ?: continue
            if (key in indexMap && item.offset.x < minOffsetX) {
                minOffsetX = item.offset.x
            }
        }
        val xShift = if (minOffsetX == 0) horizontalPadPx else 0f

        var bestHit: DragSelectHit? = null
        var bestRowDist = Float.MAX_VALUE
        var bestColDist = Float.MAX_VALUE

        for (item in layoutInfo.visibleItemsInfo) {
            val key = item.key as? String ?: continue
            val index = indexMap[key] ?: continue
            val left = item.offset.x.toFloat() + xShift
            val right = left + item.size.width.toFloat()
            val top = (item.offset.y - viewportStart).toFloat()
            val bottom = top + item.size.height.toFloat()

            if (position.x in left..right && position.y in top..bottom) {
                return DragSelectHit(index, key, left, top, right, bottom)
            }
            if (allowNearest) {
                // 优先按行匹配再按列匹配，跨卡片间距拖动时避免意外跳行闪烁
                val rowDist = when {
                    position.y < top -> top - position.y
                    position.y > bottom -> position.y - bottom
                    else -> 0f
                }
                val colDist = when {
                    position.x < left -> left - position.x
                    position.x > right -> position.x - right
                    else -> 0f
                }
                if (rowDist < bestRowDist - 0.5f || (abs(rowDist - bestRowDist) <= 0.5f && colDist < bestColDist)) {
                    bestRowDist = rowDist
                    bestColDist = colDist
                    bestHit = DragSelectHit(index, key, left, top, right, bottom)
                }
            }
        }
        return if (allowNearest) bestHit else null
    }

    pointerInput(gridState) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (latestKeys.isEmpty()) return@awaitEachGesture
            val startHit = hitTest(down.position, allowNearest = false) ?: return@awaitEachGesture

            val startedInSelection = latestSelectionMode
            val onCheckboxCorner = startedInSelection &&
                down.position.x >= startHit.right - checkboxHotspotSizePx &&
                down.position.y <= startHit.top + checkboxHotspotSizePx
            val touchSlop = viewConfiguration.touchSlop
            val holdTimeoutMs = if (startedInSelection && latestOnExitSelection == null) {
                SELECTION_MODE_HOLD_TIMEOUT_MS
            } else {
                viewConfiguration.longPressTimeoutMillis
            }

            val startNanos = System.nanoTime()
            var dragEngaged = false
            var engagedByHold = false
            var cancelled = false
            var currentPos = down.position

            while (!dragEngaged && !cancelled) {
                val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                val remainingMs = (holdTimeoutMs - elapsedMs).coerceAtLeast(1L)
                val event = withTimeoutOrNull(remainingMs) {
                    awaitPointerEvent(PointerEventPass.Initial)
                }
                if (event == null) {
                    dragEngaged = true
                    engagedByHold = true
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed || event.changes.count { it.pressed } > 1) {
                    cancelled = true
                    break
                }
                currentPos = change.position
                val dx = abs(currentPos.x - down.position.x)
                val dy = abs(currentPos.y - down.position.y)
                if (hypot(dx, dy) >= touchSlop) {
                    if (startedInSelection && (onCheckboxCorner || dx >= dy * HORIZONTAL_DRAG_RATIO)) {
                        dragEngaged = true
                        change.consume()
                    } else {
                        cancelled = true
                    }
                }
            }

            if (!dragEngaged) return@awaitEachGesture

            val exitOnReleaseIfNoMove = startedInSelection && engagedByHold && latestOnExitSelection != null
            if (!startedInSelection) {
                latestOnEnterSelection()
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)

            val initialSelection = if (startedInSelection) latestSelectedKeys else emptySet()
            val selectRange = !startedInSelection || startHit.key !in initialSelection
            val anchorIndex = startHit.index
            var lastActiveIndex = anchorIndex
            val engageOrigin = currentPos
            var rangeSweepActive = !engagedByHold
            var releasedNormally = false

            fun applyToIndex(targetIndex: Int, emitStepHaptic: Boolean) {
                val updated = computeDragSelectionKeys(
                    orderedKeys = latestKeys,
                    initialSelectedKeys = initialSelection,
                    anchorIndex = anchorIndex,
                    currentIndex = targetIndex,
                    selectRange = selectRange,
                )
                latestOnSelectionChange(updated)
                if (emitStepHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }

            if (!exitOnReleaseIfNoMove) {
                val initialTarget = if (rangeSweepActive) {
                    hitTest(currentPos, allowNearest = true)?.index ?: anchorIndex
                } else {
                    anchorIndex
                }
                lastActiveIndex = initialTarget
                applyToIndex(initialTarget, emitStepHaptic = false)
            }

            val autoScrollJob = coroutineScope.launch {
                var prevFrameNanos = withFrameNanos { it }
                while (isActive) {
                    val frameNanos = withFrameNanos { it }
                    val dtSec = ((frameNanos - prevFrameNanos).coerceIn(4_000_000L, 50_000_000L)) / 1_000_000_000f
                    prevFrameNanos = frameNanos
                    if (!rangeSweepActive) continue

                    val viewportHeight = gridState.layoutInfo.viewportSize.height.toFloat()
                    val velocity = computeEdgeAutoScrollVelocity(
                        pointerY = currentPos.y,
                        viewportHeight = viewportHeight,
                        topThresholdPx = topThresholdPx,
                        bottomThresholdPx = bottomThresholdPx,
                        minSpeedPxPerSec = minScrollSpeedPx,
                        maxSpeedPxPerSec = maxScrollSpeedPx,
                    )
                    if (velocity != 0f) {
                        val scrolled = gridState.scrollBy(velocity * dtSec)
                        if (abs(scrolled) > 0.1f) {
                            val hovered = hitTest(currentPos, allowNearest = true)
                            if (hovered != null && hovered.index != lastActiveIndex) {
                                lastActiveIndex = hovered.index
                                applyToIndex(hovered.index, emitStepHaptic = true)
                            }
                        }
                    }
                }
            }

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) {
                        releasedNormally = true
                        break
                    }
                    currentPos = change.position
                    if (!rangeSweepActive) {
                        val moveDist = hypot(currentPos.x - engageOrigin.x, currentPos.y - engageOrigin.y)
                        if (moveDist < touchSlop) continue
                        rangeSweepActive = true
                        if (exitOnReleaseIfNoMove) {
                            val target = hitTest(currentPos, allowNearest = true)?.index ?: anchorIndex
                            lastActiveIndex = target
                            applyToIndex(target, emitStepHaptic = true)
                            continue
                        }
                    }
                    val hovered = hitTest(currentPos, allowNearest = true)
                    if (hovered != null && hovered.index != lastActiveIndex) {
                        lastActiveIndex = hovered.index
                        applyToIndex(hovered.index, emitStepHaptic = true)
                    }
                }
            } finally {
                autoScrollJob.cancel()
            }

            if (releasedNormally && exitOnReleaseIfNoMove && !rangeSweepActive) {
                latestOnExitSelection?.invoke()
            }
        }
    }
}
