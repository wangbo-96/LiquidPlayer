package com.github.wangbo96.liquidplayer.design.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpec
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * 液态玻璃警告对话框交互结果。
 */
enum class LiquidAlertResult {
    Confirmed,
    Dismissed,
    Neutral,
    Cancelled,
}

/**
 * 液态玻璃文本输入对话框交互结果。
 */
sealed interface LiquidTextInputResult {
    @Immutable
    data class Confirmed(val value: String) : LiquidTextInputResult
    data object Reset : LiquidTextInputResult
    data object Dismissed : LiquidTextInputResult
}

/**
 * 液态玻璃进度对话框实时状态。
 */
@Immutable
data class LiquidProgressState(
    val title: String = "",
    val message: String = "",
    val progress: Float? = null,
    val cancellable: Boolean = false,
    val cancelLabel: String? = null,
)

/**
 * 树内液态玻璃模态浮层请求（挂载在根容器 Layer 3，采样底层 Backdrop 呈现 RegularThick 柔散射与折射）。
 */
sealed interface LiquidModalRequest {
    val id: Long
    val dismissOnBackPress: Boolean
    val dismissOnClickOutside: Boolean

    data class Alert(
        override val id: Long,
        val title: String,
        val message: String,
        val confirmLabel: String,
        val dismissLabel: String? = null,
        val neutralLabel: String? = null,
        val destructiveConfirm: Boolean = false,
        override val dismissOnBackPress: Boolean = true,
        override val dismissOnClickOutside: Boolean = true,
        val onResult: (LiquidAlertResult) -> Unit,
    ) : LiquidModalRequest

    data class TextInput(
        override val id: Long,
        val title: String,
        val initialValue: String = "",
        val label: String? = null,
        val placeholder: String? = null,
        val hint: String? = null,
        val singleLine: Boolean = true,
        val confirmLabel: String,
        val dismissLabel: String,
        val resetLabel: String? = null,
        val validator: (String) -> String? = { null },
        override val dismissOnBackPress: Boolean = true,
        override val dismissOnClickOutside: Boolean = true,
        val maxLines: Int = if (singleLine) 1 else 4,
        val keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
        val showPasteButton: Boolean = false,
        val delayErrorUntilInteracted: Boolean = true,
        val onResult: (LiquidTextInputResult) -> Unit,
    ) : LiquidModalRequest

    data class Progress(
        override val id: Long,
        val stateFlow: StateFlow<LiquidProgressState>,
        override val dismissOnBackPress: Boolean = false,
        override val dismissOnClickOutside: Boolean = false,
        val onCancel: (() -> Unit)? = null,
    ) : LiquidModalRequest

    data class BottomSheet(
        override val id: Long,
        val title: String? = null,
        val subtitle: String? = null,
        override val dismissOnBackPress: Boolean = true,
        override val dismissOnClickOutside: Boolean = true,
        val onDismissed: () -> Unit = {},
        val content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
    ) : LiquidModalRequest

    data class Custom(
        override val id: Long,
        override val dismissOnBackPress: Boolean = true,
        override val dismissOnClickOutside: Boolean = true,
        val onDismissed: () -> Unit = {},
        val content: @Composable (backdrop: Backdrop, dismiss: () -> Unit) -> Unit,
    ) : LiquidModalRequest
}

/**
 * 全局树内液态玻璃模态宿主状态控制器。
 */
@Stable
class LiquidModalHostState {
    private val idGenerator = AtomicLong(1L)
    private val modalStack = mutableStateListOf<LiquidModalRequest>()

    val currentModal: LiquidModalRequest?
        get() = modalStack.lastOrNull()

    val modals: List<LiquidModalRequest>
        get() = modalStack

    val modalCount: Int
        get() = modalStack.size

    private fun removeById(id: Long) {
        val index = modalStack.indexOfLast { it.id == id }
        if (index >= 0) {
            modalStack.removeAt(index)
        }
    }

    suspend fun showAlert(
        title: String,
        message: String,
        confirmLabel: String,
        dismissLabel: String? = null,
        neutralLabel: String? = null,
        cancellable: Boolean = true,
        destructiveConfirm: Boolean = false,
    ): LiquidAlertResult {
        val deferred = CompletableDeferred<LiquidAlertResult>()
        val id = idGenerator.getAndIncrement()
        modalStack.add(
            LiquidModalRequest.Alert(
                id = id,
                title = title,
                message = message,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                neutralLabel = neutralLabel,
                destructiveConfirm = destructiveConfirm,
                dismissOnBackPress = cancellable,
                dismissOnClickOutside = cancellable,
                onResult = { result ->
                    removeById(id)
                    deferred.complete(result)
                },
            )
        )
        return try {
            deferred.await()
        } finally {
            removeById(id)
            if (!deferred.isCompleted) {
                deferred.complete(LiquidAlertResult.Cancelled)
            }
        }
    }

    suspend fun requestTextInput(
        title: String,
        confirmLabel: String,
        dismissLabel: String,
        initialValue: String = "",
        label: String? = null,
        placeholder: String? = null,
        hint: String? = null,
        resetLabel: String? = null,
        singleLine: Boolean = true,
        validator: (String) -> String? = { null },
        maxLines: Int = if (singleLine) 1 else 4,
        keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
        showPasteButton: Boolean = false,
        delayErrorUntilInteracted: Boolean = true,
    ): LiquidTextInputResult {
        val deferred = CompletableDeferred<LiquidTextInputResult>()
        val id = idGenerator.getAndIncrement()
        modalStack.add(
            LiquidModalRequest.TextInput(
                id = id,
                title = title,
                initialValue = initialValue,
                label = label,
                placeholder = placeholder,
                hint = hint,
                singleLine = singleLine,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                resetLabel = resetLabel,
                validator = validator,
                maxLines = maxLines,
                keyboardOptions = keyboardOptions,
                showPasteButton = showPasteButton,
                delayErrorUntilInteracted = delayErrorUntilInteracted,
                onResult = { value ->
                    removeById(id)
                    deferred.complete(value)
                },
            )
        )
        return try {
            deferred.await()
        } finally {
            removeById(id)
            if (!deferred.isCompleted) {
                deferred.complete(LiquidTextInputResult.Dismissed)
            }
        }
    }

    suspend fun <T> withProgress(
        initialState: LiquidProgressState,
        onCancel: (() -> Unit)? = null,
        block: suspend (update: (LiquidProgressState) -> Unit) -> T,
    ): T {
        val id = idGenerator.getAndIncrement()
        val flow = MutableStateFlow(initialState)
        modalStack.add(
            LiquidModalRequest.Progress(
                id = id,
                stateFlow = flow.asStateFlow(),
                dismissOnBackPress = initialState.cancellable,
                dismissOnClickOutside = false,
                onCancel = onCancel,
            )
        )
        return try {
            block { next -> flow.value = next }
        } finally {
            removeById(id)
        }
    }

    fun showBottomSheet(
        title: String? = null,
        subtitle: String? = null,
        cancellable: Boolean = true,
        onDismissed: () -> Unit = {},
        content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
    ): () -> Unit {
        val id = idGenerator.getAndIncrement()
        modalStack.add(
            LiquidModalRequest.BottomSheet(
                id = id,
                title = title,
                subtitle = subtitle,
                dismissOnBackPress = cancellable,
                dismissOnClickOutside = cancellable,
                onDismissed = {
                    removeById(id)
                    onDismissed()
                },
                content = content,
            )
        )
        return { removeById(id) }
    }

    fun showCustom(
        cancellable: Boolean = true,
        onDismissed: () -> Unit = {},
        content: @Composable (backdrop: Backdrop, dismiss: () -> Unit) -> Unit,
    ): () -> Unit {
        val id = idGenerator.getAndIncrement()
        modalStack.add(
            LiquidModalRequest.Custom(
                id = id,
                dismissOnBackPress = cancellable,
                dismissOnClickOutside = cancellable,
                onDismissed = {
                    removeById(id)
                    onDismissed()
                },
                content = content,
            )
        )
        return { removeById(id) }
    }

    fun dismiss() {
        when (val active = modalStack.lastOrNull()) {
            is LiquidModalRequest.Alert -> active.onResult(LiquidAlertResult.Cancelled)
            is LiquidModalRequest.TextInput -> active.onResult(LiquidTextInputResult.Dismissed)
            is LiquidModalRequest.Progress -> {
                if (active.stateFlow.value.cancellable) {
                    removeById(active.id)
                    active.onCancel?.invoke()
                }
            }
            is LiquidModalRequest.BottomSheet -> active.onDismissed()
            is LiquidModalRequest.Custom -> active.onDismissed()
            null -> Unit
        }
    }
}

val LocalLiquidModalHostState: ProvidableCompositionLocal<LiquidModalHostState> =
    compositionLocalOf { LiquidModalHostState() }

@Composable
fun rememberLiquidModalHostState(): LiquidModalHostState = remember { LiquidModalHostState() }

private class ModalEntryState(
    val modal: LiquidModalRequest,
    val transitionState: MutableTransitionState<Boolean>,
    val enterDelayMs: Int = 0,
)

private const val BOTTOM_SHEET_ENTER_DURATION_MS = 340
private const val BOTTOM_SHEET_EXIT_DURATION_MS = 210
private val BottomSheetEnterEasing = CubicBezierEasing(0.34f, 1.38f, 0.48f, 1.06f)
private val BottomSheetExitEasing = CubicBezierEasing(0.36f, 0.0f, 0.80f, 0.20f)
private val BottomSheetOvershootBleed = 48.dp

/**
 * 树内液态玻璃模态弹窗宿主（Layer 3）：
 * 采用轻盈低雾度遮罩以让底层鲜艳色彩穿透 `RegularThick` 弹窗边缘折射，原地展开菜单（[LiquidModalRequest.Custom]）保持无遮罩通透。
 */
@Composable
fun LiquidModalHost(
    hostState: LiquidModalHostState = LocalLiquidModalHostState.current,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalContentBackdrop.current,
    bottomSheetEnterDelayMs: Int = 0,
    onBottomSheetVisibilityChange: ((Boolean) -> Unit)? = null,
) {
    val activeModal = hostState.currentModal
    val activeModals = hostState.modals
    val isNight = LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val usesRealtimeBackdrop = LocalGlassRenderTier.current.usesRealtimeBackdrop
    val scrimColor = if (isNight) {
        Color(0xFF03060C).copy(alpha = 0.34f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.18f)
    }

    val entries = remember { mutableStateListOf<ModalEntryState>() }

    // 同步当前模态栈与带退场动画的渲染队列：
    // 新弹窗立即入队并启动进入动画；已移除的弹窗仅置 targetState = false，播放完退场动画后再销毁，
    // 确保单层或叠层关闭 BottomSheet 时都能完整向下收起，且不阻塞新弹窗弹出与返回键响应。
    val activeIds = remember(activeModals.toList()) { activeModals.map { it.id }.toSet() }
    activeModals.forEach { modal ->
        val existing = entries.firstOrNull { it.modal.id == modal.id }
        if (existing == null) {
            val isFirstBottomSheet = modal is LiquidModalRequest.BottomSheet &&
                entries.none { it.modal is LiquidModalRequest.BottomSheet }
            val enterDelay = if (isFirstBottomSheet) bottomSheetEnterDelayMs.coerceAtLeast(0) else 0
            entries.add(
                ModalEntryState(
                    modal = modal,
                    transitionState = MutableTransitionState(false).apply {
                        targetState = true
                    },
                    enterDelayMs = enterDelay,
                )
            )
        } else if (!existing.transitionState.targetState) {
            existing.transitionState.targetState = true
        }
    }
    entries.forEach { entry ->
        if (entry.modal.id !in activeIds && entry.transitionState.targetState) {
            entry.transitionState.targetState = false
        }
    }

    // 清理已经完成退场动画的条目
    val finishedIds = entries
        .filter { !it.transitionState.targetState && it.transitionState.isIdle && !it.transitionState.currentState }
        .map { it.modal.id }
    LaunchedEffect(finishedIds) {
        if (finishedIds.isNotEmpty()) {
            val finishedSet = finishedIds.toSet()
            entries.removeAll { it.modal.id in finishedSet }
        }
    }

    val hasBottomSheetEntry = entries.any { it.modal is LiquidModalRequest.BottomSheet }
    val currentOnBottomSheetVisibilityChange by rememberUpdatedState(onBottomSheetVisibilityChange)
    LaunchedEffect(hasBottomSheetEntry) {
        currentOnBottomSheetVisibilityChange?.invoke(hasBottomSheetEntry)
    }
    DisposableEffect(Unit) {
        onDispose {
            currentOnBottomSheetVisibilityChange?.invoke(false)
        }
    }

    val activeProgressCancellable = if (activeModal is LiquidModalRequest.Progress) {
        activeModal.stateFlow.collectAsState().value.cancellable
    } else {
        activeModal?.dismissOnBackPress == true
    }

    if (activeModal != null) {
        key(activeModal.id) {
            BackHandler(enabled = true) {
                if (activeProgressCancellable) {
                    hostState.dismiss()
                }
            }
        }
    }

    if (entries.isEmpty()) return

    Box(modifier = modifier.fillMaxSize()) {
        var accumulatedBackdrop: Backdrop = backdrop

        entries.forEachIndexed { index, entry ->
            val modal = entry.modal
            val isTopActive = activeModal?.id == modal.id
            val hasUpperModal = index < entries.lastIndex
            val modalInteractive = isTopActive && entry.transitionState.targetState
            val alignment = if (modal is LiquidModalRequest.BottomSheet) {
                Alignment.BottomCenter
            } else {
                Alignment.Center
            }

            // Custom 类型（如右上角零间距原地共面展开菜单）不叠加全屏灰暗遮罩，保持画布清澈
            val layerScrimColor = when {
                modal is LiquidModalRequest.Custom -> Color.Transparent
                index == 0 -> scrimColor
                else -> scrimColor.copy(alpha = scrimColor.alpha * 0.65f)
            }

            key(modal.id) {
                val isCustom = modal is LiquidModalRequest.Custom
                val isBottomSheet = modal is LiquidModalRequest.BottomSheet
                // 固定 rememberLayerBackdrop 槽位：仅随同一 modal.id 恒定的 usesRealtimeBackdrop/isCustom/isBottomSheet 决定，
                // 避免在弹窗退场与新弹窗同帧入栈导致 hasUpperModal 由 false 变为 true 时触发 Compose 槽位错位崩溃。
                // BottomSheet 与悬浮锚定菜单一样不将全屏暗色 scrim 合成进自身 backdrop，确保底部弹出菜单保持清澈通透。
                val needScrimBackdrop = usesRealtimeBackdrop && !isCustom && !isBottomSheet
                val layerScrimBackdrop = if (needScrimBackdrop) rememberLayerBackdrop() else null
                val lowerModalBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null

                val enterDelayMs = entry.enterDelayMs
                val scrimEnter = when {
                    isCustom -> EnterTransition.None
                    a11y.reduceMotion -> fadeIn(animationSpec = tween(110, delayMillis = enterDelayMs))
                    isBottomSheet -> fadeIn(animationSpec = tween(200, delayMillis = enterDelayMs))
                    else -> fadeIn(animationSpec = tween(180))
                }
                val scrimExit = when {
                    isCustom -> ExitTransition.None
                    a11y.reduceMotion -> fadeOut(animationSpec = tween(90))
                    isBottomSheet -> fadeOut(animationSpec = tween(220))
                    else -> fadeOut(animationSpec = tween(150))
                }

                val panelEnter = when {
                    isCustom -> EnterTransition.None
                    a11y.reduceMotion -> fadeIn(animationSpec = tween(110, delayMillis = enterDelayMs))
                    isBottomSheet -> slideInVertically(
                        animationSpec = tween(
                            durationMillis = BOTTOM_SHEET_ENTER_DURATION_MS,
                            delayMillis = enterDelayMs,
                            easing = BottomSheetEnterEasing,
                        ),
                        initialOffsetY = { it },
                    )
                    else -> fadeIn(animationSpec = tween(180)) + scaleIn(
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 460f),
                        initialScale = 0.94f,
                    )
                }
                val panelExit = when {
                    isCustom -> ExitTransition.None
                    a11y.reduceMotion -> fadeOut(animationSpec = tween(90))
                    isBottomSheet -> slideOutVertically(
                        animationSpec = tween(
                            durationMillis = BOTTOM_SHEET_EXIT_DURATION_MS,
                            easing = BottomSheetExitEasing,
                        ),
                        targetOffsetY = { it },
                    )
                    else -> fadeOut(animationSpec = tween(140)) + scaleOut(
                        animationSpec = tween(140),
                        targetScale = 0.96f,
                    )
                }

                val currentModalBackdrop: Backdrop = if (layerScrimBackdrop != null) {
                    rememberCombinedBackdrop(accumulatedBackdrop, layerScrimBackdrop)
                } else {
                    accumulatedBackdrop
                }

                val modalInsetsModifier = if (isBottomSheet || isCustom) {
                    Modifier.imePadding()
                } else {
                    Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .systemBarsPadding()
                        .imePadding()
                }
                val modalPaneTitle = if (isBottomSheet) {
                    liquidText("底部面板", "Bottom Sheet")
                } else {
                    liquidText("对话框", "Dialog")
                }

                AnimatedVisibility(
                    visibleState = entry.transitionState,
                    enter = EnterTransition.None,
                    exit = ExitTransition.None,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .animateEnterExit(
                                    enter = scrimEnter,
                                    exit = scrimExit,
                                )
                                .then(
                                    if (layerScrimBackdrop != null) {
                                        Modifier.layerBackdrop(layerScrimBackdrop)
                                    } else {
                                        Modifier
                                    }
                                )
                                .background(layerScrimColor)
                                .clearAndSetSemantics {}
                                .clickable(
                                    enabled = modalInteractive,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    if (modal.dismissOnClickOutside) {
                                        hostState.dismiss()
                                    }
                                },
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (hasUpperModal && lowerModalBackdrop != null) {
                                        Modifier.layerBackdrop(lowerModalBackdrop)
                                    } else {
                                        Modifier
                                    }
                                )
                                .then(modalInsetsModifier)
                                .semantics {
                                    isTraversalGroup = true
                                    paneTitle = modalPaneTitle
                                },
                            contentAlignment = alignment,
                        ) {
                            val panelModifier = Modifier.animateEnterExit(
                                enter = panelEnter,
                                exit = panelExit,
                            )
                            CompositionLocalProvider(LocalContentBackdrop provides currentModalBackdrop) {
                                when (modal) {
                                    is LiquidModalRequest.Alert -> {
                                        LiquidAlertDialogSurface(
                                            title = modal.title,
                                            message = modal.message,
                                            confirmLabel = modal.confirmLabel,
                                            dismissLabel = modal.dismissLabel,
                                            neutralLabel = modal.neutralLabel,
                                            destructiveConfirm = modal.destructiveConfirm,
                                            onConfirm = { if (modalInteractive) modal.onResult(LiquidAlertResult.Confirmed) },
                                            onDismiss = { if (modalInteractive) modal.onResult(LiquidAlertResult.Dismissed) },
                                            onNeutral = { if (modalInteractive) modal.onResult(LiquidAlertResult.Neutral) },
                                            modifier = panelModifier,
                                            backdrop = currentModalBackdrop,
                                        )
                                    }

                                    is LiquidModalRequest.TextInput -> {
                                        LiquidTextInputDialogSurface(
                                            title = modal.title,
                                            initialValue = modal.initialValue,
                                            label = modal.label,
                                            placeholder = modal.placeholder,
                                            hint = modal.hint,
                                            singleLine = modal.singleLine,
                                            maxLines = modal.maxLines,
                                            keyboardOptions = modal.keyboardOptions,
                                            showPasteButton = modal.showPasteButton,
                                            delayErrorUntilInteracted = modal.delayErrorUntilInteracted,
                                            confirmLabel = modal.confirmLabel,
                                            dismissLabel = modal.dismissLabel,
                                            resetLabel = modal.resetLabel,
                                            validator = modal.validator,
                                            onConfirm = { value ->
                                                if (modalInteractive) modal.onResult(LiquidTextInputResult.Confirmed(value))
                                            },
                                            onReset = {
                                                if (modalInteractive) modal.onResult(LiquidTextInputResult.Reset)
                                            },
                                            onDismiss = {
                                                if (modalInteractive) modal.onResult(LiquidTextInputResult.Dismissed)
                                            },
                                            modifier = panelModifier,
                                            backdrop = currentModalBackdrop,
                                        )
                                    }

                                    is LiquidModalRequest.Progress -> {
                                        val progressState by modal.stateFlow.collectAsState()
                                        LiquidProgressDialogSurface(
                                            state = progressState,
                                            onCancel = modal.onCancel?.let { cancelAction ->
                                                { if (modalInteractive) cancelAction() }
                                            },
                                            modifier = panelModifier,
                                            backdrop = currentModalBackdrop,
                                        )
                                    }

                                    is LiquidModalRequest.BottomSheet -> {
                                        LiquidBottomSheetSurface(
                                            title = modal.title,
                                            subtitle = modal.subtitle,
                                            modifier = panelModifier,
                                            backdrop = currentModalBackdrop,
                                            onDismiss = if (modal.dismissOnClickOutside && modalInteractive) {
                                                { modal.onDismissed() }
                                            } else {
                                                null
                                            },
                                            content = {
                                                modal.content(this) {
                                                    if (modalInteractive) modal.onDismissed()
                                                }
                                            },
                                        )
                                    }

                                    is LiquidModalRequest.Custom -> {
                                        Box(
                                            modifier = panelModifier.pointerInput(Unit) {
                                                detectTapGestures {}
                                            }
                                        ) {
                                            modal.content(currentModalBackdrop) {
                                                if (modalInteractive) modal.onDismissed()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                accumulatedBackdrop = if (lowerModalBackdrop != null) {
                    rememberCombinedBackdrop(currentModalBackdrop, lowerModalBackdrop)
                } else {
                    currentModalBackdrop
                }
            }
        }
    }
}

/**
 * iOS 26 `RegularThick` 液态玻璃弹窗面板容器：
 * 彻底移除旧版 `modalSurfaceBackdrop` 二次离屏导出，内部次级控件统一采用 `useThinOverlayOnly = true`
 * 极薄半透明填充层，唯一主操作采用 `Tinted` 着色玻璃，从根源上消灭 Glass-on-Glass 浑浊与双倍离屏开销。
 */
@Composable
fun LiquidModalGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = ContinuousRoundedCornerShape(28.dp),
    backdrop: Backdrop = LocalContentBackdrop.current,
    spec: LiquidGlassSpec = LiquidGlassSpecs.RegularThick,
    forceDarkGlass: Boolean = false,
    contentModifier: Modifier = Modifier,
    content: @Composable ColumnScope.(surfaceBackdrop: Backdrop) -> Unit,
) {
    Box(
        modifier = modifier,
        propagateMinConstraints = true,
    ) {
        // 独立背景玻璃层：避免 DrawBackdropNode 内部 layoutLayerBlock(clip = true) 裁掉弹窗内操作按钮的焦散溢光
        Box(
            modifier = Modifier
                .matchParentSize()
                .liquidGlass(
                    shape = shape,
                    backdrop = backdrop,
                    spec = spec,
                    forceDarkGlass = forceDarkGlass,
                    variant = LiquidGlassVariant.RegularThick,
                ),
        )
        Column(modifier = contentModifier) {
            content(backdrop)
        }
    }
}

/**
 * 声明式液态玻璃警告对话框面板（单一主操作采用 `#0A84FF` 冰晶蓝或 `#FF453A` 警示红 Tinted 玻璃，取消按钮采用 ThinOverlay）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiquidAlertDialogSurface(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String? = null,
    onDismiss: (() -> Unit)? = null,
    neutralLabel: String? = null,
    onNeutral: (() -> Unit)? = null,
    destructiveConfirm: Boolean = false,
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    val colors = LiquidPlayerTheme.colors
    val confirmTint = remember(destructiveConfirm) {
        LiquidGlassVariant.Tinted(
            if (destructiveConfirm) {
                LiquidGlassVariant.Tinted.DangerRed
            } else {
                LiquidGlassVariant.Tinted.IceBlue
            }
        )
    }

    LiquidModalGlassPanel(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .widthIn(min = 280.dp, max = 420.dp)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures {} },
        shape = ContinuousRoundedCornerShape(28.dp),
        backdrop = backdrop,
        spec = LiquidGlassSpecs.RegularThick,
        contentModifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
    ) { surfaceBackdrop ->
        if (title.isNotBlank()) {
            Text(
                text = title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                ),
            )
        }
        if (message.isNotBlank()) {
            if (title.isNotBlank()) Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = message,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!neutralLabel.isNullOrBlank() && onNeutral != null) {
                LiquidCapsuleButton(
                    text = neutralLabel,
                    onClick = onNeutral,
                    emphasized = false,
                    useThinOverlayOnly = true,
                    backdrop = surfaceBackdrop,
                )
            }
            if (!dismissLabel.isNullOrBlank() && onDismiss != null) {
                LiquidCapsuleButton(
                    text = dismissLabel,
                    onClick = onDismiss,
                    emphasized = false,
                    useThinOverlayOnly = true,
                    backdrop = surfaceBackdrop,
                )
            }
            LiquidCapsuleButton(
                text = confirmLabel,
                onClick = onConfirm,
                emphasized = true,
                tintVariant = confirmTint,
                backdrop = surfaceBackdrop,
            )
        }
    }
}

/**
 * 声明式液态玻璃文本输入对话框面板。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiquidTextInputDialogSurface(
    title: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    initialValue: String = "",
    label: String? = null,
    placeholder: String? = null,
    hint: String? = null,
    resetLabel: String? = null,
    onReset: (() -> Unit)? = null,
    singleLine: Boolean = true,
    validator: (String) -> String? = { null },
    backdrop: Backdrop = LocalContentBackdrop.current,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    showPasteButton: Boolean = false,
    delayErrorUntilInteracted: Boolean = true,
) {
    val colors = LiquidPlayerTheme.colors
    var fieldValue by remember(initialValue) {
        mutableStateOf(TextFieldValue(text = initialValue, selection = TextRange(0, initialValue.length)))
    }
    var hasInteracted by remember(initialValue) { mutableStateOf(initialValue.isNotEmpty()) }
    var attemptedSubmit by remember(initialValue) { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val errorText = remember(fieldValue.text, validator) { validator(fieldValue.text) }
    val isValid = errorText == null
    val showError = !isValid && (!delayErrorUntilInteracted || hasInteracted || attemptedSubmit)

    val resolvedKeyboardOptions = remember(keyboardOptions, singleLine) {
        if (keyboardOptions.imeAction == ImeAction.Unspecified && singleLine) {
            keyboardOptions.copy(imeAction = ImeAction.Done)
        } else {
            keyboardOptions
        }
    }
    val submitAction = {
        attemptedSubmit = true
        if (isValid) onConfirm(fieldValue.text)
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LiquidModalGlassPanel(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .widthIn(min = 280.dp, max = 420.dp)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures {} },
        shape = ContinuousRoundedCornerShape(28.dp),
        backdrop = backdrop,
        spec = LiquidGlassSpecs.RegularThick,
        contentModifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
    ) { surfaceBackdrop ->
        if (title.isNotBlank()) {
            Text(
                text = title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                ),
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            LiquidGlassTextField(
                value = fieldValue,
                onValueChange = { updated ->
                    if (updated.text != fieldValue.text) hasInteracted = true
                    fieldValue = updated
                },
                label = label,
                placeholder = placeholder,
                supportingText = if (showError) errorText?.takeIf { it.isNotEmpty() } ?: hint else hint,
                isError = showError,
                singleLine = singleLine,
                maxLines = maxLines,
                keyboardOptions = resolvedKeyboardOptions,
                keyboardActions = KeyboardActions(onDone = { submitAction() }),
                showPasteButton = showPasteButton,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!resetLabel.isNullOrBlank()) {
                LiquidCapsuleButton(
                    text = resetLabel,
                    onClick = { onReset?.invoke() ?: onConfirm("") },
                    emphasized = false,
                    useThinOverlayOnly = true,
                    backdrop = surfaceBackdrop,
                )
            }
            LiquidCapsuleButton(
                text = dismissLabel,
                onClick = onDismiss,
                emphasized = false,
                useThinOverlayOnly = true,
                backdrop = surfaceBackdrop,
            )
            LiquidCapsuleButton(
                text = confirmLabel,
                onClick = submitAction,
                enabled = isValid || !showError,
                emphasized = true,
                tintVariant = remember { LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.IceBlue) },
                backdrop = surfaceBackdrop,
            )
        }
    }
}

/**
 * 声明式液态玻璃进度对话框面板。
 */
@Composable
fun LiquidProgressDialogSurface(
    state: LiquidProgressState,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    val colors = LiquidPlayerTheme.colors
    LiquidModalGlassPanel(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .widthIn(min = 280.dp, max = 400.dp)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures {} },
        shape = ContinuousRoundedCornerShape(28.dp),
        backdrop = backdrop,
        spec = LiquidGlassSpecs.RegularThick,
        contentModifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
    ) { surfaceBackdrop ->
        if (state.title.isNotBlank()) {
            Text(
                text = state.title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                ),
            )
        }
        if (state.message.isNotBlank()) {
            if (state.title.isNotBlank()) Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = state.message,
                color = if (state.title.isNotBlank()) colors.textSecondary else colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        LiquidGlassProgressBar(
            progress = state.progress,
            height = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!state.cancelLabel.isNullOrBlank() && onCancel != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                LiquidCapsuleButton(
                    text = state.cancelLabel,
                    onClick = onCancel,
                    emphasized = false,
                    useThinOverlayOnly = true,
                    backdrop = surfaceBackdrop,
                )
            }
        }
    }
}

/**
 * 声明式液态玻璃底部抽屉面板（RegularThick 柔散射 + 支持顶部指示条与跟手下滑关闭）。
 */
@Composable
fun LiquidBottomSheetSurface(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    backdrop: Backdrop = LocalContentBackdrop.current,
    forceDarkGlass: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val titleColor = if (forceDarkGlass) Color(0xFFF1F5F9) else colors.textPrimary
    val subtitleColor = if (forceDarkGlass) Color(0xFF94A3B8) else colors.textSecondary
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val sheetShape = ContinuousRoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    val dragOffsetY = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var dismissing by remember { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    fun settleSheetDrag(velocityY: Float) {
        val dismissCallback = currentOnDismiss
        if (dismissCallback == null || dismissing) {
            if (dragOffsetY.targetValue != 0f) {
                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    dragOffsetY.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 520f))
                }
            }
            return
        }

        val minThresholdPx = with(density) { 72.dp.toPx() }
        val maxThresholdPx = with(density) { 140.dp.toPx() }
        val dismissDistancePx = (sheetHeightPx * 0.28f).coerceIn(minThresholdPx, maxThresholdPx)
        val dismissVelocityPx = with(density) { 900.dp.toPx() }
        val minVelocityDragPx = with(density) { 16.dp.toPx() }
        val shouldDismiss = dragOffsetY.value >= dismissDistancePx ||
            (velocityY >= dismissVelocityPx && dragOffsetY.value > minVelocityDragPx)

        if (shouldDismiss) {
            dismissing = true
            dismissCallback()
        } else if (dragOffsetY.targetValue != 0f) {
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                dragOffsetY.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 520f))
            }
        }
    }

    val scrollableState = rememberScrollableState { delta ->
        if (currentOnDismiss == null || dismissing) return@rememberScrollableState 0f
        val current = dragOffsetY.value
        val next = (current + delta).coerceAtLeast(0f)
        val consumed = next - current
        if (consumed != 0f) {
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                dragOffsetY.snapTo(next)
            }
        }
        consumed
    }

    val sheetFlingBehavior = remember {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                if (dragOffsetY.value > 0f && !dismissing) {
                    settleSheetDrag(initialVelocity)
                }
                return 0f
            }
        }
    }

    val blockChildFlingScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                return if (source != NestedScrollSource.UserInput && available.y > 0f) {
                    Offset(0f, available.y)
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity {
                return if (available.y > 0f) {
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
        }
    }

    val nestedScrollConnection = remember(density) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (currentOnDismiss == null || dismissing) return Offset.Zero
                val deltaY = available.y
                if (deltaY < 0f && dragOffsetY.value > 0f) {
                    val current = dragOffsetY.value
                    val next = (current + deltaY).coerceAtLeast(0f)
                    coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        dragOffsetY.snapTo(next)
                    }
                    return Offset(0f, next - current)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (currentOnDismiss == null || dismissing) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    val next = (dragOffsetY.value + available.y).coerceAtLeast(0f)
                    coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        dragOffsetY.snapTo(next)
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (currentOnDismiss == null || dismissing) return Velocity.Zero
                if (dragOffsetY.value > 0f) {
                    settleSheetDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (currentOnDismiss == null || dismissing) return Velocity.Zero
                if (dragOffsetY.value > 0f) settleSheetDrag(available.y)
                return Velocity.Zero
            }
        }
    }

    LiquidModalGlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .statusBarsPadding()
            .layout { measurable, constraints ->
                // 底部保留 48dp 出血高度藏在屏幕外，打开贝塞尔超调回弹时底边依然严丝合缝不露底
                val bleedPx = BottomSheetOvershootBleed.roundToPx()
                val expandedConstraints = if (constraints.hasBoundedHeight) {
                    constraints.copy(maxHeight = constraints.maxHeight + bleedPx)
                } else {
                    constraints
                }
                val placeable = measurable.measure(expandedConstraints)
                val layoutHeight = (placeable.height - bleedPx).coerceAtLeast(0)
                layout(placeable.width, layoutHeight) {
                    placeable.placeRelative(0, 0)
                }
            }
            .onSizeChanged { sheetHeightPx = it.height.toFloat() }
            .graphicsLayer { translationY = dragOffsetY.value.coerceAtLeast(0f) }
            .nestedScroll(nestedScrollConnection)
            .scrollable(
                state = scrollableState,
                orientation = Orientation.Vertical,
                enabled = onDismiss != null && !dismissing,
                reverseDirection = false,
                flingBehavior = sheetFlingBehavior,
            )
            .pointerInput(Unit) { detectTapGestures {} },
        shape = sheetShape,
        backdrop = backdrop,
        spec = LiquidGlassSpecs.RegularThick,
        forceDarkGlass = forceDarkGlass,
        contentModifier = Modifier
            .nestedScroll(blockChildFlingScrollConnection)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 32.dp + BottomSheetOvershootBleed),
    ) { _ ->
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(38.dp)
                .height(4.dp)
                .clip(ContinuousRoundedCornerShape(50))
                .background(subtitleColor.copy(alpha = 0.35f)),
        )

        if (!title.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                color = titleColor,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                ),
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = subtitleColor,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}
