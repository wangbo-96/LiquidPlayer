package com.github.wangbo96.liquidplayer.player

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.Window
import com.github.wangbo96.liquidplayer.design.model.PlayerGestureHintUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 播放页左右两侧上下滑动手势动作。
 */
enum class VerticalSwipeActionMode {
    /** 关闭该侧上下滑动手势 */
    NONE,
    /** 调节屏幕亮度 */
    BRIGHTNESS,
    /** 调节系统媒体音量 */
    VOLUME,
}

/**
 * 播放页双击手势行为模式。
 */
enum class DoubleTapActionMode {
    /** 关闭双击手势 */
    DISABLED,
    /** 任意区域双击切换暂停/播放 */
    PLAY_PAUSE,
    /** 左区双击快退、右区双击快进 */
    SEEK,
    /** 左区快退、中区暂停/播放、右区快进 */
    SEEK_AND_PLAY_PAUSE,
}

/**
 * 播放页手势分项配置，严格对应用户设置页中的各项开关与步长。
 */
data class PlayerGestureConfig(
    val leftVerticalSwipeAction: VerticalSwipeActionMode = VerticalSwipeActionMode.BRIGHTNESS,
    val rightVerticalSwipeAction: VerticalSwipeActionMode = VerticalSwipeActionMode.VOLUME,
    val seekEnabled: Boolean = true,
    val doubleTapMode: DoubleTapActionMode = DoubleTapActionMode.SEEK_AND_PLAY_PAUSE,
    val seekStepSeconds: Int = 10,
    val longPress2xEnabled: Boolean = true,
    val longPressSpeed: Float = 2.0f,
    val pinchZoomEnabled: Boolean = true,
    /** 顶部与底部边缘防误触高度（像素），避免拉系统通知栏或导航手势误调亮度/音量 */
    val edgeExclusionPx: Float = 48f,
)

/**
 * 视频画面几何变换状态（双指缩放、平移与水平镜像翻转）。
 */
data class VideoTransformState(
    val scale: Float = 1.0f,
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val isMirrored: Boolean = false,
) {
    /** 是否存在非默认几何变换（用于决定视频渲染容器是否切换至 TextureView）。 */
    val hasActiveTransform: Boolean
        get() = isMirrored ||
            abs(scale - 1.0f) > 0.001f ||
            abs(translationX) > 0.5f ||
            abs(translationY) > 0.5f
}

/**
 * 双击即时反馈类型。
 */
enum class DoubleTapFeedbackType {
    PLAY_PAUSE,
    SEEK_BACKWARD,
    SEEK_FORWARD,
}

/**
 * 播放页中央手势提示胶囊状态。
 */
sealed interface GestureIndicator {
    data object None : GestureIndicator

    /** 左侧滑动调节屏幕亮度（0.01 - 1.0） */
    data class Brightness(val fraction: Float) : GestureIndicator {
        val percent: Int
            get() = (fraction.coerceIn(0.01f, 1.0f) * 100f).roundToInt()
    }

    /** 右侧滑动调节系统媒体音量 */
    data class Volume(
        val fraction: Float,
        val currentLevel: Int,
        val maxLevel: Int,
    ) : GestureIndicator {
        val percent: Int
            get() = (fraction.coerceIn(0f, 1f) * 100f).roundToInt()
        val isMuted: Boolean
            get() = currentLevel <= 0
    }

    /** 横向滑动快进/快退预览气泡 */
    data class SeekPreview(
        val targetPositionMs: Long,
        val deltaMs: Long,
        val durationMs: Long,
    ) : GestureIndicator {
        val formattedTarget: String
            get() = formatPlayerTime(targetPositionMs)
        val formattedDelta: String
            get() = formatSignedSeekDelta(deltaMs)
        val formattedDuration: String
            get() = formatPlayerTime(durationMs)
    }

    /** 长按临时倍速提示（含下滑锁定状态与进度） */
    data class LongPressSpeed(
        val speed: Float,
        val isLockReady: Boolean = false,
        val dragProgress: Float = 0f,
    ) : GestureIndicator

    /** 长按下滑成功锁定倍速后的瞬态确认提示 */
    data class LongPressSpeedLocked(val speed: Float) : GestureIndicator

    /** 锁定倍速状态下再次长按解除锁定后的瞬态提示 */
    data class LongPressSpeedUnlocked(val restoredSpeed: Float) : GestureIndicator

    /** 双指缩放比例提示 */
    data class ZoomLevel(val scale: Float) : GestureIndicator {
        val percent: Int
            get() = (scale * 100f).roundToInt()
    }

    /** 双击暂停/快进退反馈 */
    data class DoubleTap(
        val type: DoubleTapFeedbackType,
        val deltaSeconds: Int = 0,
    ) : GestureIndicator

    /** 屏幕已锁定时的轻提示，提醒用户点击解锁按钮 */
    data object ScreenLockedHint : GestureIndicator

    /** 映射为 `:design` 播放页中央手势提示胶囊状态。 */
    fun toPlayerGestureHintUi(): PlayerGestureHintUi {
        return when (this) {
            None -> PlayerGestureHintUi.None
            is Brightness -> PlayerGestureHintUi.Brightness(percent = percent)
            is Volume -> PlayerGestureHintUi.Volume(percent = percent)
            is SeekPreview -> PlayerGestureHintUi.SeekDelta(
                targetPositionMs = targetPositionMs,
                durationMs = durationMs,
                deltaMs = deltaMs,
            )
            is LongPressSpeed -> PlayerGestureHintUi.Speed2x(
                speed = speed,
                isLockReady = isLockReady,
                dragProgress = dragProgress,
            )
            is LongPressSpeedLocked -> PlayerGestureHintUi.SpeedLocked(speed = speed)
            is LongPressSpeedUnlocked -> PlayerGestureHintUi.SpeedUnlocked(restoredSpeed = restoredSpeed)
            is ZoomLevel -> PlayerGestureHintUi.ZoomScale(scale = scale)
            is DoubleTap -> when (type) {
                DoubleTapFeedbackType.PLAY_PAUSE -> PlayerGestureHintUi.Message("切换播放/暂停")
                DoubleTapFeedbackType.SEEK_BACKWARD -> PlayerGestureHintUi.Message("-${deltaSeconds}s")
                DoubleTapFeedbackType.SEEK_FORWARD -> PlayerGestureHintUi.Message("+${deltaSeconds}s")
            }
            ScreenLockedHint -> PlayerGestureHintUi.Message("屏幕已锁定")
        }
    }
}

/**
 * 播放页手势状态机对外暴露的完整状态。
 */
data class PlayerGestureState(
    val isLocked: Boolean = false,
    val isLongPressSpeedActive: Boolean = false,
    val indicator: GestureIndicator = GestureIndicator.None,
    val transform: VideoTransformState = VideoTransformState(),
)

/**
 * 手势状态机向播放器与宿主页面派发的执行回调。
 */
interface PlayerGestureCallbacks {
    fun onSingleTap()
    fun onTogglePlayPause()
    fun onSeekTo(positionMs: Long)
    fun onSeekBy(deltaMs: Long)
    fun onBrightnessChange(brightness: Float)
    fun onVolumeChange(volumeFraction: Float, volumeIndex: Int, maxVolume: Int)
    fun onLongPressSpeedStart(speed: Float)
    fun onLongPressSpeedEnd()

    /** 长按 2x 期间下滑达到锁定阈值并松手时回调，锁定目标倍速（默认空实现兼容旧调用方）。 */
    fun onLongPressSpeedLock(speed: Float) = Unit

    /** 锁定倍速状态下再次长按时回调，解除锁定并返回恢复后的播放倍速。 */
    fun onLongPressSpeedUnlock(): Float = 1.0f

    /** 当前是否已处于手势锁定倍速状态，用于支持再次长按解除锁定。 */
    fun isLongPressSpeedLocked(): Boolean = false

    fun getCurrentPositionMs(): Long
    fun getDurationMs(): Long
    fun getCurrentBrightness(): Float
    fun getCurrentVolume(): Pair<Int, Int>

    /** 横向滑动开始实时拖动预览时回调（默认空实现以兼容既有调用方）。 */
    fun onSeekScrubStart() = Unit

    /** 横向滑动过程中每次目标进度变化时回调，驱动视频画面实时刷新。 */
    fun onSeekScrubUpdate(positionMs: Long) = Unit

    /** 横向滑动结束或被取消时回调；默认在提交时回退调用 [onSeekTo]。 */
    fun onSeekScrubEnd(positionMs: Long, commit: Boolean) {
        if (commit) {
            onSeekTo(positionMs)
        }
    }
}

/**
 * 播放页纯手势状态机：
 * - 按用户设置分项启停左滑亮度、右滑音量、横滑快进退、双击暂停/步长快进退、长按 2x、双指缩放平移、镜像与防误触锁屏；
 * - 拖拽开始时锁定主轴方向，防止斜滑时在快进与调音量之间反复跳动；
 * - 不直接绑定具体 UI 框架，可直接被 Compose pointerInput 与 JVM 单元测试驱动。
 */
class PlayerGestureController(
    initialConfig: PlayerGestureConfig = PlayerGestureConfig(),
) {

    private enum class ActiveDragAxis {
        NONE,
        IGNORED,
        HORIZONTAL_SEEK,
        VERTICAL_BRIGHTNESS,
        VERTICAL_VOLUME,
    }

    private var config: PlayerGestureConfig = initialConfig

    private val _state = MutableStateFlow(PlayerGestureState())
    val state: StateFlow<PlayerGestureState> = _state.asStateFlow()

    // 单指拖拽会话快照
    private var activeDragAxis: ActiveDragAxis = ActiveDragAxis.NONE
    private var dragStartX: Float = 0f
    private var dragAccumulatedX: Float = 0f
    private var dragAccumulatedY: Float = 0f
    private var dragStartPositionMs: Long = 0L
    private var dragDurationMs: Long = 0L
    private var pendingSeekTargetMs: Long = 0L
    private var hasStartedSeekScrub: Boolean = false
    private var dragStartBrightness: Float = 0.5f
    private var dragStartVolumeFraction: Float = 0.5f
    private var dragMaxVolume: Int = 15

    // 长按 2x 下滑锁定 / 再次长按解锁会话快照
    private var activeLongPressSpeed: Float = 2.0f
    private var longPressLockReady: Boolean = false
    private var isLongPressUnlockSession: Boolean = false

    fun updateConfig(newConfig: PlayerGestureConfig) {
        config = newConfig
    }

    fun setLocked(locked: Boolean) {
        if (_state.value.isLocked == locked) {
            return
        }
        resetDragSession()
        resetLongPressSession()
        _state.value = _state.value.copy(
            isLocked = locked,
            isLongPressSpeedActive = false,
            indicator = GestureIndicator.None,
        )
    }

    fun toggleLocked(): Boolean {
        val next = !_state.value.isLocked
        setLocked(next)
        return next
    }

    fun toggleMirror(): Boolean {
        val nextMirrored = !_state.value.transform.isMirrored
        setMirrored(nextMirrored)
        return nextMirrored
    }

    fun setMirrored(mirrored: Boolean) {
        val current = _state.value
        _state.value = current.copy(
            transform = current.transform.copy(isMirrored = mirrored),
        )
    }

    fun resetTransform() {
        val current = _state.value
        _state.value = current.copy(
            transform = VideoTransformState(isMirrored = current.transform.isMirrored),
            indicator = GestureIndicator.None,
        )
    }

    /**
     * 按归一化偏移（相对于当前视口宽高）恢复指定视频记忆的缩放比例与画面位置。
     * 恢复时自动将比例限制在合法区间，并依据当前视口尺寸夹紧平移边界，避免旋转屏幕后画面越界。
     */
    fun applyNormalizedTransform(
        scale: Float,
        normalizedOffsetX: Float,
        normalizedOffsetY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
    ) {
        val clampedScale = scale.coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
        val nextTranslationX: Float
        val nextTranslationY: Float
        if (clampedScale <= 1.0f || viewportWidth <= 0f || viewportHeight <= 0f) {
            nextTranslationX = 0f
            nextTranslationY = 0f
        } else {
            val maxPanX = (viewportWidth * (clampedScale - 1.0f) * 0.5f).coerceAtLeast(0f)
            val maxPanY = (viewportHeight * (clampedScale - 1.0f) * 0.5f).coerceAtLeast(0f)
            nextTranslationX = (normalizedOffsetX * viewportWidth).coerceIn(-maxPanX, maxPanX)
            nextTranslationY = (normalizedOffsetY * viewportHeight).coerceIn(-maxPanY, maxPanY)
        }
        val current = _state.value
        _state.value = current.copy(
            transform = current.transform.copy(
                scale = clampedScale,
                translationX = nextTranslationX,
                translationY = nextTranslationY,
            ),
        )
    }

    /**
     * 将当前缩放比例与平移像素导出为视口无关的归一化三元组 `(scale, offsetXRatio, offsetYRatio)`。
     * 若当前视口尚未完成测量且画面处于放大状态，则返回 null 以避免覆盖已保存的偏移值。
     */
    fun exportNormalizedTransform(
        viewportWidth: Float,
        viewportHeight: Float,
    ): Triple<Float, Float, Float>? {
        val transform = _state.value.transform
        val clampedScale = transform.scale.coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
        if (clampedScale <= 1.0f) {
            return Triple(clampedScale, 0f, 0f)
        }
        if (viewportWidth <= 0f || viewportHeight <= 0f) {
            return null
        }
        val maxOffsetRatio = ((clampedScale - 1.0f) * 0.5f).coerceAtLeast(0f)
        val ratioX = (transform.translationX / viewportWidth).coerceIn(-maxOffsetRatio, maxOffsetRatio)
        val ratioY = (transform.translationY / viewportHeight).coerceIn(-maxOffsetRatio, maxOffsetRatio)
        return Triple(clampedScale, ratioX, ratioY)
    }

    fun clearIndicator() {
        if (_state.value.indicator == GestureIndicator.None) {
            return
        }
        _state.value = _state.value.copy(indicator = GestureIndicator.None)
    }

    /**
     * 处理单击事件：锁屏时仅提示解锁，未锁屏时切换控制浮层显隐。
     */
    fun onSingleTap(callbacks: PlayerGestureCallbacks) {
        if (_state.value.isLocked) {
            _state.value = _state.value.copy(indicator = GestureIndicator.ScreenLockedHint)
            return
        }
        callbacks.onSingleTap()
    }

    /**
     * 处理双击事件：按区域比例（左 1/3、中 1/3、右 1/3）和用户双击模式执行暂停或快进退。
     */
    fun onDoubleTap(
        tapX: Float,
        viewportWidth: Float,
        callbacks: PlayerGestureCallbacks,
    ) {
        if (_state.value.isLocked) {
            _state.value = _state.value.copy(indicator = GestureIndicator.ScreenLockedHint)
            return
        }

        if (config.doubleTapMode == DoubleTapActionMode.DISABLED) {
            return
        }

        val stepSeconds = config.seekStepSeconds.coerceAtLeast(1)
        val stepMs = stepSeconds * 1000L
        val ratio = if (viewportWidth > 0f) (tapX / viewportWidth).coerceIn(0f, 1f) else 0.5f

        when (config.doubleTapMode) {
            DoubleTapActionMode.DISABLED -> Unit
            DoubleTapActionMode.PLAY_PAUSE -> {
                callbacks.onTogglePlayPause()
                _state.value = _state.value.copy(
                    indicator = GestureIndicator.DoubleTap(DoubleTapFeedbackType.PLAY_PAUSE),
                )
            }
            DoubleTapActionMode.SEEK -> {
                if (ratio < LEFT_ZONE_RATIO) {
                    callbacks.onSeekBy(-stepMs)
                    _state.value = _state.value.copy(
                        indicator = GestureIndicator.DoubleTap(
                            type = DoubleTapFeedbackType.SEEK_BACKWARD,
                            deltaSeconds = stepSeconds,
                        ),
                    )
                } else if (ratio > RIGHT_ZONE_RATIO) {
                    callbacks.onSeekBy(stepMs)
                    _state.value = _state.value.copy(
                        indicator = GestureIndicator.DoubleTap(
                            type = DoubleTapFeedbackType.SEEK_FORWARD,
                            deltaSeconds = stepSeconds,
                        ),
                    )
                }
            }
            DoubleTapActionMode.SEEK_AND_PLAY_PAUSE -> {
                when {
                    ratio < LEFT_ZONE_RATIO -> {
                        callbacks.onSeekBy(-stepMs)
                        _state.value = _state.value.copy(
                            indicator = GestureIndicator.DoubleTap(
                                type = DoubleTapFeedbackType.SEEK_BACKWARD,
                                deltaSeconds = stepSeconds,
                            ),
                        )
                    }
                    ratio > RIGHT_ZONE_RATIO -> {
                        callbacks.onSeekBy(stepMs)
                        _state.value = _state.value.copy(
                            indicator = GestureIndicator.DoubleTap(
                                type = DoubleTapFeedbackType.SEEK_FORWARD,
                                deltaSeconds = stepSeconds,
                            ),
                        )
                    }
                    else -> {
                        callbacks.onTogglePlayPause()
                        _state.value = _state.value.copy(
                            indicator = GestureIndicator.DoubleTap(DoubleTapFeedbackType.PLAY_PAUSE),
                        )
                    }
                }
            }
        }
    }

    /**
     * 长按开始：
     * - 未锁定时触发临时 2x 倍速播放；
     * - 已处于手势锁定 2x 状态时，再次长按立即解除锁定并恢复原倍速。
     * @return 是否成功进入长按处理（用于决定是否触发触觉反馈）。
     */
    fun onLongPressStart(callbacks: PlayerGestureCallbacks): Boolean {
        if (_state.value.isLocked || !config.longPress2xEnabled) {
            return false
        }
        if (_state.value.isLongPressSpeedActive) {
            return false
        }
        resetDragSession()
        val speed = config.longPressSpeed.coerceIn(1.25f, 4.0f)
        activeLongPressSpeed = speed
        longPressLockReady = false

        if (callbacks.isLongPressSpeedLocked()) {
            isLongPressUnlockSession = true
            val restoredSpeed = callbacks.onLongPressSpeedUnlock()
            _state.value = _state.value.copy(
                isLongPressSpeedActive = true,
                indicator = GestureIndicator.LongPressSpeedUnlocked(restoredSpeed),
            )
            return true
        }

        isLongPressUnlockSession = false
        _state.value = _state.value.copy(
            isLongPressSpeedActive = true,
            indicator = GestureIndicator.LongPressSpeed(
                speed = speed,
                isLockReady = false,
                dragProgress = 0f,
            ),
        )
        callbacks.onLongPressSpeedStart(speed)
        return true
    }

    /**
     * 长按 2x 生效期间跟踪手指相对长按落点的垂直位移：
     * - 向下滑动超过 [lockThresholdPx] 时进入“松手锁定 2x”态；
     * - 上滑回撤至阈值回滞区间以内时取消锁定态，防止临界抖动。
     * @return 本次更新是否恰好跨入“松手锁定”状态（供 UI 触发一次触觉反馈）。
     */
    fun onLongPressMove(
        deltaYFromAnchor: Float,
        lockThresholdPx: Float,
    ): Boolean {
        if (!_state.value.isLongPressSpeedActive || isLongPressUnlockSession) {
            return false
        }
        val safeThreshold = lockThresholdPx.coerceAtLeast(1f)
        val nextLockReady = if (longPressLockReady) {
            deltaYFromAnchor > safeThreshold * LONG_PRESS_UNLOCK_HYSTERESIS
        } else {
            deltaYFromAnchor >= safeThreshold
        }
        val progress = (deltaYFromAnchor / safeThreshold).coerceIn(0f, 1f)
        val enteredLockReady = !longPressLockReady && nextLockReady
        longPressLockReady = nextLockReady

        val nextIndicator = GestureIndicator.LongPressSpeed(
            speed = activeLongPressSpeed,
            isLockReady = nextLockReady,
            dragProgress = progress,
        )
        if (_state.value.indicator != nextIndicator) {
            _state.value = _state.value.copy(indicator = nextIndicator)
        }
        return enteredLockReady
    }

    /**
     * 长按松手或手势被取消：
     * - 若本次长按用于解除 2x 锁定，则保留瞬态解锁提示（由宿主延时自动消隐）；
     * - 若 [commitLockIfReady] 为 true 且已滑动至锁定区，则锁定 2x 倍速并展示确认提示；
     * - 否则恢复长按前的正常倍速。
     */
    fun onLongPressEnd(
        callbacks: PlayerGestureCallbacks,
        commitLockIfReady: Boolean = true,
    ) {
        if (!_state.value.isLongPressSpeedActive) {
            return
        }
        val wasUnlockSession = isLongPressUnlockSession
        val shouldLock = !wasUnlockSession && commitLockIfReady && longPressLockReady
        val speed = activeLongPressSpeed
        resetLongPressSession()

        when {
            wasUnlockSession -> {
                _state.value = _state.value.copy(isLongPressSpeedActive = false)
            }
            shouldLock -> {
                _state.value = _state.value.copy(
                    isLongPressSpeedActive = false,
                    indicator = GestureIndicator.LongPressSpeedLocked(speed),
                )
                callbacks.onLongPressSpeedLock(speed)
            }
            else -> {
                _state.value = _state.value.copy(
                    isLongPressSpeedActive = false,
                    indicator = GestureIndicator.None,
                )
                callbacks.onLongPressSpeedEnd()
            }
        }
    }

    /**
     * 单指拖拽开始：检查锁屏与屏幕上下边缘防误触区，并快照初始播放进度、亮度与音量。
     */
    fun onDragStart(
        startX: Float,
        startY: Float,
        viewportHeight: Float,
        callbacks: PlayerGestureCallbacks,
    ) {
        resetDragSession()
        if (_state.value.isLocked || _state.value.isLongPressSpeedActive) {
            activeDragAxis = ActiveDragAxis.IGNORED
            return
        }

        val edge = config.edgeExclusionPx.coerceAtLeast(0f)
        if (viewportHeight > edge * 2f && (startY < edge || startY > viewportHeight - edge)) {
            activeDragAxis = ActiveDragAxis.IGNORED
            return
        }

        dragStartX = startX
        dragStartPositionMs = callbacks.getCurrentPositionMs().coerceAtLeast(0L)
        dragDurationMs = callbacks.getDurationMs().coerceAtLeast(0L)
        pendingSeekTargetMs = dragStartPositionMs
        dragStartBrightness = callbacks.getCurrentBrightness().coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)

        val (currentVolume, maxVolume) = callbacks.getCurrentVolume()
        dragMaxVolume = maxVolume.coerceAtLeast(1)
        dragStartVolumeFraction = (currentVolume.toFloat() / dragMaxVolume.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * 单指拖拽持续更新。
     */
    fun onDragUpdate(
        deltaX: Float,
        deltaY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        touchSlopPx: Float,
        callbacks: PlayerGestureCallbacks,
    ) {
        if (_state.value.isLocked || activeDragAxis == ActiveDragAxis.IGNORED) {
            return
        }

        dragAccumulatedX += deltaX
        dragAccumulatedY += deltaY

        if (activeDragAxis == ActiveDragAxis.NONE) {
            val distance = hypot(dragAccumulatedX.toDouble(), dragAccumulatedY.toDouble()).toFloat()
            if (distance < touchSlopPx) {
                return
            }

            // 根据初次滑动主方向锁定手势类型，整次拖拽期间不再切换
            activeDragAxis = when {
                abs(dragAccumulatedX) >= abs(dragAccumulatedY) -> {
                    if (config.seekEnabled && dragDurationMs > 0L) {
                        ActiveDragAxis.HORIZONTAL_SEEK
                    } else {
                        ActiveDragAxis.IGNORED
                    }
                }
                else -> {
                    val sideAction = if (dragStartX < viewportWidth * 0.5f) {
                        config.leftVerticalSwipeAction
                    } else {
                        config.rightVerticalSwipeAction
                    }
                    when (sideAction) {
                        VerticalSwipeActionMode.BRIGHTNESS -> ActiveDragAxis.VERTICAL_BRIGHTNESS
                        VerticalSwipeActionMode.VOLUME -> ActiveDragAxis.VERTICAL_VOLUME
                        VerticalSwipeActionMode.NONE -> ActiveDragAxis.IGNORED
                    }
                }
            }
        }

        when (activeDragAxis) {
            ActiveDragAxis.NONE,
            ActiveDragAxis.IGNORED,
            -> Unit

            ActiveDragAxis.HORIZONTAL_SEEK -> {
                if (viewportWidth <= 0f || dragDurationMs <= 0L) {
                    return
                }
                // 满屏横滑对应最多 180 秒（短视频则映射为完整片长），兼顾长片与短视频手感
                val fullWidthRangeMs = min(dragDurationMs, MAX_FULL_SWIPE_SEEK_MS).coerceAtLeast(1L)
                val rawDeltaMs = ((dragAccumulatedX / viewportWidth) * fullWidthRangeMs).toLong()
                val targetMs = (dragStartPositionMs + rawDeltaMs).coerceIn(0L, dragDurationMs)
                pendingSeekTargetMs = targetMs
                _state.value = _state.value.copy(
                    indicator = GestureIndicator.SeekPreview(
                        targetPositionMs = targetMs,
                        deltaMs = targetMs - dragStartPositionMs,
                        durationMs = dragDurationMs,
                    ),
                )
                if (!hasStartedSeekScrub) {
                    hasStartedSeekScrub = true
                    callbacks.onSeekScrubStart()
                }
                callbacks.onSeekScrubUpdate(targetMs)
            }

            ActiveDragAxis.VERTICAL_BRIGHTNESS -> {
                val effectiveHeight = (viewportHeight * VERTICAL_SWIPE_RATIO).coerceAtLeast(1f)
                // 向上滑 deltaY 为负，亮度应增加
                val deltaFraction = -dragAccumulatedY / effectiveHeight
                val nextBrightness = (dragStartBrightness + deltaFraction)
                    .coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
                callbacks.onBrightnessChange(nextBrightness)
                _state.value = _state.value.copy(
                    indicator = GestureIndicator.Brightness(nextBrightness),
                )
            }

            ActiveDragAxis.VERTICAL_VOLUME -> {
                val effectiveHeight = (viewportHeight * VERTICAL_SWIPE_RATIO).coerceAtLeast(1f)
                val deltaFraction = -dragAccumulatedY / effectiveHeight
                val nextFraction = (dragStartVolumeFraction + deltaFraction).coerceIn(0f, 1f)
                val nextLevel = (nextFraction * dragMaxVolume).roundToInt().coerceIn(0, dragMaxVolume)
                callbacks.onVolumeChange(nextFraction, nextLevel, dragMaxVolume)
                _state.value = _state.value.copy(
                    indicator = GestureIndicator.Volume(
                        fraction = nextFraction,
                        currentLevel = nextLevel,
                        maxLevel = dragMaxVolume,
                    ),
                )
            }
        }
    }

    /**
     * 单指拖拽结束：若处于横滑快进退状态，通知播放器退出实时拖动预览并精准定位（或取消回退）。
     */
    fun onDragEnd(
        commitSeek: Boolean = true,
        callbacks: PlayerGestureCallbacks,
    ) {
        val shouldEndScrub = activeDragAxis == ActiveDragAxis.HORIZONTAL_SEEK &&
            hasStartedSeekScrub &&
            dragDurationMs > 0L
        val targetMs = pendingSeekTargetMs
        resetDragSession()

        // 先提交目标进度再清除预览态，避免松手瞬间进度条回弹到旧位置后再跳变
        try {
            if (shouldEndScrub) {
                callbacks.onSeekScrubEnd(positionMs = targetMs, commit = commitSeek)
            }
        } finally {
            clearIndicator()
        }
    }

    /**
     * 双指缩放（0.5x - 4.0x）与放大状态下的画面平移。
     */
    fun onPinchZoomAndPan(
        zoomFactor: Float,
        panX: Float,
        panY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
    ) {
        if (_state.value.isLocked || !config.pinchZoomEnabled) {
            return
        }

        // 进入双指缩放时立即终止可能残留的单指拖拽
        resetDragSession()

        val currentTransform = _state.value.transform
        val nextScale = (currentTransform.scale * zoomFactor).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)

        val nextTranslationX: Float
        val nextTranslationY: Float
        if (nextScale <= 1.0f) {
            // 缩小或原比例时自动居中归零，避免画面飘出可视区域
            nextTranslationX = 0f
            nextTranslationY = 0f
        } else {
            val maxPanX = (viewportWidth * (nextScale - 1.0f) * 0.5f).coerceAtLeast(0f)
            val maxPanY = (viewportHeight * (nextScale - 1.0f) * 0.5f).coerceAtLeast(0f)
            nextTranslationX = (currentTransform.translationX + panX).coerceIn(-maxPanX, maxPanX)
            nextTranslationY = (currentTransform.translationY + panY).coerceIn(-maxPanY, maxPanY)
        }

        _state.value = _state.value.copy(
            transform = currentTransform.copy(
                scale = nextScale,
                translationX = nextTranslationX,
                translationY = nextTranslationY,
            ),
            indicator = GestureIndicator.ZoomLevel(nextScale),
        )
    }

    /**
     * 双指缩放结束，隐藏缩放比例提示胶囊。
     */
    fun onPinchEnd() {
        if (_state.value.indicator is GestureIndicator.ZoomLevel) {
            clearIndicator()
        }
    }

    private fun resetDragSession() {
        activeDragAxis = ActiveDragAxis.NONE
        hasStartedSeekScrub = false
        dragAccumulatedX = 0f
        dragAccumulatedY = 0f
    }

    private fun resetLongPressSession() {
        longPressLockReady = false
        isLongPressUnlockSession = false
    }

    companion object {
        const val MIN_BRIGHTNESS = 0.01f
        const val MAX_BRIGHTNESS = 1.0f
        const val MIN_ZOOM_SCALE = 0.5f
        const val MAX_ZOOM_SCALE = 4.0f

        private const val LEFT_ZONE_RATIO = 1f / 3f
        private const val RIGHT_ZONE_RATIO = 2f / 3f
        private const val VERTICAL_SWIPE_RATIO = 0.65f
        private const val MAX_FULL_SWIPE_SEEK_MS = 180_000L
        private const val LONG_PRESS_UNLOCK_HYSTERESIS = 0.65f
        private const val LONG_PRESS_LOCK_MIN_SLOP_MULTIPLIER = 2.2f
        private const val LONG_PRESS_LOCK_MAX_VIEWPORT_RATIO = 0.22f
        private const val LONG_PRESS_LOCK_REMAINING_SPACE_RATIO = 0.65f

        /**
         * 计算长按 2x 期间触发锁定的垂直下滑阈值：
         * - 常规区域优先采用 56dp（[preferredThresholdPx]）且不超过视口高度的 22%；
         * - 若手指在靠近屏幕底缘处长按，则按剩余下滑空间自适应收缩，并保留最小 touchSlop 防手抖误触发。
         */
        fun computeLongPressLockThresholdPx(
            anchorY: Float,
            viewportHeight: Float,
            preferredThresholdPx: Float,
            touchSlopPx: Float,
        ): Float {
            val minThreshold = (touchSlopPx * LONG_PRESS_LOCK_MIN_SLOP_MULTIPLIER).coerceAtLeast(1f)
            val maxByViewport = if (viewportHeight > 0f) {
                viewportHeight * LONG_PRESS_LOCK_MAX_VIEWPORT_RATIO
            } else {
                preferredThresholdPx
            }
            val baseThreshold = min(preferredThresholdPx, maxByViewport).coerceAtLeast(minThreshold)
            if (viewportHeight <= 0f) {
                return baseThreshold
            }
            val availableDownSpace = (viewportHeight - anchorY).coerceAtLeast(0f)
            val maxByRemainingSpace = availableDownSpace * LONG_PRESS_LOCK_REMAINING_SPACE_RATIO
            return min(baseThreshold, maxByRemainingSpace).coerceAtLeast(minThreshold)
        }
    }
}

/**
 * 系统屏幕亮度与媒体音量读写桥接工具，供 PlayerActivity 直接配合手势状态机使用。
 */
class SystemBrightnessVolumeHelper(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /**
     * 读取当前窗口亮度；若窗口尚未单独覆写，则回退读取系统当前亮度。
     */
    fun getCurrentBrightness(window: Window?): Float {
        val windowBrightness = window?.attributes?.screenBrightness ?: -1f
        if (windowBrightness > 0f) {
            return windowBrightness.coerceIn(
                PlayerGestureController.MIN_BRIGHTNESS,
                PlayerGestureController.MAX_BRIGHTNESS,
            )
        }

        val systemValue = runCatching {
            Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)
        return (systemValue / 255f).coerceIn(
            PlayerGestureController.MIN_BRIGHTNESS,
            PlayerGestureController.MAX_BRIGHTNESS,
        )
    }

    /**
     * 设置当前播放窗口屏幕亮度（0.01 - 1.0），不修改全局系统亮度设置。
     */
    fun applyWindowBrightness(window: Window?, brightness: Float) {
        val targetWindow = window ?: return
        val clamped = brightness.coerceIn(
            PlayerGestureController.MIN_BRIGHTNESS,
            PlayerGestureController.MAX_BRIGHTNESS,
        )
        val params = targetWindow.attributes
        params.screenBrightness = clamped
        targetWindow.attributes = params
    }

    /**
     * 读取当前系统媒体音量与最大音量格数。
     */
    fun getMediaVolume(): Pair<Int, Int> {
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
        return currentVolume to maxVolume
    }

    /**
     * 静默设置系统媒体音量，避免弹出系统原生音量条遮挡液态玻璃提示胶囊。
     */
    fun setMediaVolume(volumeIndex: Int) {
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = volumeIndex.coerceIn(0, maxVolume)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }
}

/**
 * 将毫秒时长格式化为 `HH:mm:ss` 或 `mm:ss`。
 */
fun formatPlayerTime(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * 将快进/快退差值格式化为带正负号的时间文本（例如 `+00:15`、`-01:05`）。
 */
fun formatSignedSeekDelta(deltaMs: Long): String {
    val sign = if (deltaMs >= 0L) "+" else "-"
    return sign + formatPlayerTime(abs(deltaMs))
}
