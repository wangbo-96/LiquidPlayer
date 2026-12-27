package com.github.wangbo96.liquidplayer.design.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassPillBadge
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassRadioIndicator
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSlider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSwitch
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpec
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.thinOverlayFill
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.VolumeUp
import com.github.wangbo96.liquidplayer.design.icons.rounded.AspectRatio
import com.github.wangbo96.liquidplayer.design.icons.rounded.BatteryChargingFull
import com.github.wangbo96.liquidplayer.design.icons.rounded.BatteryStd
import com.github.wangbo96.liquidplayer.design.icons.rounded.Bedtime
import com.github.wangbo96.liquidplayer.design.icons.rounded.Brightness6
import com.github.wangbo96.liquidplayer.design.icons.rounded.CameraAlt
import com.github.wangbo96.liquidplayer.design.icons.rounded.Cast
import com.github.wangbo96.liquidplayer.design.icons.rounded.CastConnected
import com.github.wangbo96.liquidplayer.design.icons.rounded.Equalizer
import com.github.wangbo96.liquidplayer.design.icons.rounded.ExpandMore
import com.github.wangbo96.liquidplayer.design.icons.rounded.FastForward
import com.github.wangbo96.liquidplayer.design.icons.rounded.Flip
import com.github.wangbo96.liquidplayer.design.icons.rounded.Headphones
import com.github.wangbo96.liquidplayer.design.icons.rounded.LockOpen
import com.github.wangbo96.liquidplayer.design.icons.rounded.Pause
import com.github.wangbo96.liquidplayer.design.icons.rounded.PictureInPictureAlt
import com.github.wangbo96.liquidplayer.design.icons.rounded.Repeat
import com.github.wangbo96.liquidplayer.design.icons.rounded.RepeatOne
import com.github.wangbo96.liquidplayer.design.icons.rounded.ScreenRotation
import com.github.wangbo96.liquidplayer.design.icons.rounded.SkipNext
import com.github.wangbo96.liquidplayer.design.icons.rounded.SkipPrevious
import com.github.wangbo96.liquidplayer.design.icons.rounded.Subtitles
import com.github.wangbo96.liquidplayer.design.icons.rounded.ZoomIn
import com.github.wangbo96.liquidplayer.design.model.AspectRatioMode
import com.github.wangbo96.liquidplayer.design.model.AudioEffectUi
import com.github.wangbo96.liquidplayer.design.model.DecoderMode
import com.github.wangbo96.liquidplayer.design.model.OrientationLockMode
import com.github.wangbo96.liquidplayer.design.model.PlayerGestureHintUi
import com.github.wangbo96.liquidplayer.design.model.PlayerHudUiState
import com.github.wangbo96.liquidplayer.design.model.PlayerStatusHintIcon
import com.github.wangbo96.liquidplayer.design.model.SleepTimerMode
import com.github.wangbo96.liquidplayer.design.model.formatDeltaMs
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * 播放页底部播控胶囊原地共面生长展开的高级控制面板枚举。
 */
private enum class PlayerToolPanel {
    None,
    Speed,
    AspectRatio,
    AbRepeat,
    SleepTimer,
    Tracks,
    AudioFx,
}

/**
 * 全屏液态玻璃播放控制浮层回调集合。
 */
data class PlayerHudCallbacks(
    val onBackClick: () -> Unit = {},
    val onTogglePlayPause: () -> Unit = {},
    val onSeekTo: (Long) -> Unit = {},
    val onScrubStart: () -> Unit = {},
    val onScrubUpdate: (Long) -> Unit = {},
    val onScrubEnd: ((targetPositionMs: Long, commit: Boolean) -> Unit)? = null,
    val onSeekRelative: (Long) -> Unit = {},
    val onPreviousVideo: () -> Unit = {},
    val onNextVideo: () -> Unit = {},
    val onToggleDecoder: () -> Unit = {},
    val onOpenDlnaCast: () -> Unit = {},
    val onEnterPip: () -> Unit = {},
    val onSwitchBackgroundAudio: () -> Unit = {},
    val onToggleScreenLock: () -> Unit = {},
    val onChangePlaybackSpeed: (Float) -> Unit = {},
    val onUnlockLockedSpeed: () -> Unit = {},
    val onChangeAspectRatio: (AspectRatioMode) -> Unit = {},
    val onToggleMirror: () -> Unit = {},
    val onResetZoom: () -> Unit = {},
    val onToggleOrientation: () -> Unit = {},
    val onSetAbPointA: () -> Unit = {},
    val onSetAbPointB: () -> Unit = {},
    val onClearAbRepeat: () -> Unit = {},
    val onSelectSleepTimer: (mode: SleepTimerMode, minutes: Int) -> Unit = { _, _ -> },
    val onSelectAudioTrack: (trackId: String) -> Unit = {},
    val onToggleSubtitles: (Boolean) -> Unit = {},
    val onSelectSubtitleTrack: (trackId: String) -> Unit = {},
    val onImportExternalSubtitle: () -> Unit = {},
    val onOpenSubtitleStyleSheet: () -> Unit = {},
    val onToggleAudioEffect: (Boolean) -> Unit = {},
    val onSelectAudioPreset: (Int) -> Unit = {},
    val onChangeAudioBandLevel: (bandIndex: Int, levelDb: Float) -> Unit = { _, _ -> },
    val onChangeBassBoost: (Int) -> Unit = {},
    val onChangeVirtualizer: (Int) -> Unit = {},
    val onToggleRepeatOne: () -> Unit = {},
    val onSubtitlePositionDragFinished: (Float) -> Unit = {},
    val onInteractionTick: () -> Unit = {},
    val onCaptureScreenshot: () -> Unit = {},
)

/**
 * iOS 26 `Clear` 全屏液态玻璃视频播放控制浮层（Player HUD）：
 * 1. 保持**中央无遮挡纯净画布 + 底部一体化 `Clear` 面板**拓扑；
 * 2. 双级轻柔压暗策略（Two-Tier `Clear` Dimming）：稀疏态（锁屏单球、隐藏态横滑瞬态进度条、单手势提示气泡）
 *    严格仅使用控件局部柔光晕（零全屏纱罩）；完整 HUD 或共面抽屉展示时叠加极轻柔的边缘至中心余弦羽化柔光纱
 *    （底部峰值 `0.18f * bottomChromeReveal`、顶部峰值 `0.14f * topChromeReveal`，中央观影区归零），保障极亮白场可读性；
 * 3. 显隐过渡采用真实光线弯曲 `opticalReveal`（`220ms` 显影 / `260ms` 消融），不覆盖 `liquidGlass` 底层的折射曲率生长透明度，
 *    完全隐藏（`reveal <= 0.005f`）时整棵子树移出组合，沉浸观影期 GPU Backdrop 开销为 0%；
 * 4. 底部一体化面板点击工具按钮原地共面展开为抽屉，展开态支持**拖动顶部抓手/标题栏 1:1 弹性伸缩/收起与超拉橡皮筋回弹（`tanh` 阻尼最高 `+24.dp`）**：
 *    可 1:1 连续调制面板可见高度与玻璃厚度（`blurRadius: 0.dp <-> 20.dp`、`backingAlpha: 0.14f <-> 0.26f`），并联动字幕实时避让；
 *    收起态播控面板不响应上滑拉出工具抽屉，避免误触弹出倍速等设置面板。
 */
@Composable
fun PlayerHudOverlay(
    state: PlayerHudUiState,
    callbacks: PlayerHudCallbacks,
    modifier: Modifier = Modifier,
    playerBackdrop: Backdrop = LocalContentBackdrop.current,
) {
    val a11y = LocalLiquidAccessibility.current
    val reduceMotion = a11y.reduceMotion
    val increaseContrast = a11y.increaseContrast

    var activePanel by remember { mutableStateOf(PlayerToolPanel.None) }
    var isFingerDraggingDrawer by remember { mutableStateOf(false) }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubStartPositionMs by remember { mutableLongStateOf(0L) }
    var scrubbingFraction by remember { mutableFloatStateOf(0f) }

    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var bottomChromeOuterHeightPx by remember { mutableIntStateOf(0) }

    // 锁屏激活时自动收起已展开的工具抽屉
    LaunchedEffect(state.isScreenLocked) {
        if (state.isScreenLocked && activePanel != PlayerToolPanel.None) {
            activePanel = PlayerToolPanel.None
        }
    }

    // 展开底部共面抽屉期间按系统返回键优先平滑收起回播控胶囊
    BackHandler(enabled = activePanel != PlayerToolPanel.None && !state.isScreenLocked) {
        callbacks.onInteractionTick()
        activePanel = PlayerToolPanel.None
    }

    // 屏幕横向滑动调节进度时，底部进度条与左右时间戳实时跟随手势预览值，避免松手才跳变
    val gestureSeekPreview = state.gestureHint as? PlayerGestureHintUi.SeekDelta
    val durationMs = if (state.durationMs > 0L) {
        state.durationMs
    } else {
        gestureSeekPreview?.durationMs?.coerceAtLeast(0L) ?: 0L
    }
    val displayPositionMs = when {
        isScrubbing && durationMs > 0L -> (durationMs * scrubbingFraction.coerceIn(0f, 1f)).toLong()
        gestureSeekPreview != null && durationMs > 0L -> gestureSeekPreview.targetPositionMs.coerceIn(0L, durationMs)
        durationMs > 0L -> state.positionMs.coerceIn(0L, durationMs)
        else -> state.positionMs.coerceAtLeast(0L)
    }
    val sliderFraction = when {
        durationMs <= 0L -> 0f
        isScrubbing -> scrubbingFraction.coerceIn(0f, 1f)
        else -> (displayPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }
    val isGestureSeeking = !isScrubbing && gestureSeekPreview != null
    // 本地视频播放器的 ExoPlayer bufferedPosition 仅反映内存预读区，不额外绘制缓冲段以免视觉干扰
    val bufferedFraction: Float? = null

    val abMarkerFractions = remember(state.abRepeatStartMs, state.abRepeatEndMs, durationMs) {
        if (durationMs <= 0L) {
            emptyList()
        } else {
            buildList {
                state.abRepeatStartMs?.let { add((it.toFloat() / durationMs).coerceIn(0f, 1f)) }
                state.abRepeatEndMs?.let { add((it.toFloat() / durationMs).coerceIn(0f, 1f)) }
            }
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val useSingleTopRow = isLandscape || configuration.screenWidthDp >= 520
    val density = LocalDensity.current
    val topSafeInsets = WindowInsets.displayCutout.union(WindowInsets.statusBars)
    val bottomSafeInsets = WindowInsets.displayCutout.union(WindowInsets.navigationBars)
    val topSafeInsetPx = topSafeInsets.getTop(density).toFloat()

    // 防止拖动进度条期间控制层意外销毁导致底层遗留在 ScrubbingMode
    val latestCallbacks by rememberUpdatedState(callbacks)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestScrubbingFraction by rememberUpdatedState(scrubbingFraction)
    DisposableEffect(Unit) {
        onDispose {
            if (isScrubbing && latestDurationMs > 0L) {
                val finalTargetMs = (latestDurationMs * latestScrubbingFraction.coerceIn(0f, 1f)).toLong()
                isScrubbing = false
                val endHandler = latestCallbacks.onScrubEnd
                if (endHandler != null) {
                    endHandler(finalTargetMs, true)
                } else {
                    latestCallbacks.onSeekTo(finalTargetMs)
                }
            }
        }
    }

    // 各悬浮玻璃单元独立的光学显影/消融因子（完全消隐时跳过子树组合，实现 0% 闲置 GPU 开销）
    val showLockOrb = state.isScreenLocked && state.controlsVisible
    val lockOrbReveal = rememberOpticalReveal(
        visible = showLockOrb,
        reduceMotion = reduceMotion,
        label = "player_lock_orb_reveal",
    )

    val isDrawerExpanded = activePanel != PlayerToolPanel.None && !state.isScreenLocked
    val showTopChrome = !state.isScreenLocked && state.controlsVisible && !isDrawerExpanded && !isFingerDraggingDrawer
    val topChromeReveal = rememberOpticalReveal(
        visible = showTopChrome,
        reduceMotion = reduceMotion,
        label = "player_top_chrome_reveal",
    )

    val showBottomChrome = !state.isScreenLocked && (state.controlsVisible || isDrawerExpanded || isFingerDraggingDrawer)
    val bottomChromeReveal = rememberOpticalReveal(
        visible = showBottomChrome,
        reduceMotion = reduceMotion,
        label = "player_bottom_chrome_reveal",
    )

    val showTransientSeekBar = shouldShowTransientSeekBar(
        isScreenLocked = state.isScreenLocked,
        controlsVisible = state.controlsVisible,
        hasActiveToolPanel = activePanel != PlayerToolPanel.None || isFingerDraggingDrawer,
        isGestureSeeking = isGestureSeeking,
        durationMs = durationMs,
    )
    val transientSeekReveal = rememberOpticalReveal(
        visible = showTransientSeekBar,
        reduceMotion = reduceMotion,
        label = "player_transient_seek_reveal",
    )

    // 计算可拖拽字幕的智能上移避让偏移：跟手拖拽或弹开抽屉时实时避让面板上沿，收起后恢复用户原高度占比
    val subtitleBreathingGapPx = with(density) { 10.dp.toPx() }
    val targetSubtitleLiftPx = remember(
        viewportHeightPx,
        bottomChromeOuterHeightPx,
        showBottomChrome,
        state.subtitleStyle.bottomPositionFraction,
        subtitleBreathingGapPx,
    ) {
        if (!showBottomChrome || viewportHeightPx <= 0 || bottomChromeOuterHeightPx <= 0) {
            0f
        } else {
            val userFraction = state.subtitleStyle.bottomPositionFraction.coerceIn(0.02f, 0.75f)
            val userBottomPx = viewportHeightPx * userFraction
            val requiredClearancePx = bottomChromeOuterHeightPx + subtitleBreathingGapPx
            if (userBottomPx < requiredClearancePx) {
                val maxLiftPx = (viewportHeightPx * 0.78f - userBottomPx).coerceAtLeast(0f)
                (requiredClearancePx - userBottomPx).coerceIn(0f, maxLiftPx)
            } else {
                0f
            }
        }
    }
    val animatedSubtitleLiftPx by animateFloatAsState(
        targetValue = targetSubtitleLiftPx,
        animationSpec = when {
            reduceMotion -> tween(durationMillis = 140, easing = FastOutSlowInEasing)
            isFingerDraggingDrawer -> spring(dampingRatio = 0.92f, stiffness = 1500f)
            else -> spring(dampingRatio = 0.84f, stiffness = 480f)
        },
        label = "player_subtitle_avoidance_lift",
    )

    // 向整棵 HUD 子树注入 playerBackdrop，使内部 LiquidGlassSlider / LiquidGlassSwitch 自动启用 Lift-to-Glass 实时折射透镜
    CompositionLocalProvider(LocalContentBackdrop provides playerBackdrop) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onSizeChanged { viewportHeightPx = it.height },
        ) {
            // 0. 双级余弦羽化轻柔环境纱罩（仅在完整 HUD 或共面抽屉展示时激活；锁屏球/瞬态进度条/单手势提示严格保持 0 纱罩）
            if (topChromeReveal > 0.004f || bottomChromeReveal > 0.004f) {
                PlayerTwoTierCosineDimmingVeil(
                    topChromeReveal = topChromeReveal,
                    bottomChromeReveal = bottomChromeReveal,
                    isLandscape = isLandscape,
                    topSafeInsetPx = topSafeInsetPx,
                    bottomChromeOuterHeightPx = bottomChromeOuterHeightPx,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // 1. 可上下拖拽位置的自定义字幕层（锁屏或展开工具抽屉时暂停拖拽以免手势冲突，且自动上移避让底部舱/抽屉）
            if (state.subtitlesEnabled && state.currentSubtitleText.isNotBlank()) {
                DraggableSubtitleOverlay(
                    text = state.currentSubtitleText,
                    style = state.subtitleStyle,
                    dragEnabled = !state.isScreenLocked && !isDrawerExpanded && !isFingerDraggingDrawer,
                    onPositionChangeFinished = callbacks.onSubtitlePositionDragFinished,
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(x = 0, y = -animatedSubtitleLiftPx.roundToInt()) },
                )
            }

            // 2. 屏幕锁定模式：仅渲染单枚 48.dp 左侧 Clear 解锁玻璃球 + 局部柔光暗晕（无任何全屏压暗纱罩）
            if (showLockOrb || lockOrbReveal > 0.005f) {
                ScreenLockedUnlockOrb(
                    reveal = lockOrbReveal,
                    reduceMotion = reduceMotion,
                    backdrop = playerBackdrop,
                    onUnlockClick = {
                        callbacks.onInteractionTick()
                        callbacks.onToggleScreenLock()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .windowInsetsPadding(bottomSafeInsets.only(WindowInsetsSides.Start))
                        .padding(start = 12.dp),
                )
            }

            // 3. 顶部精简双端 Clear 悬浮控制层（左上返回球 + 自适应宽标题胶囊，右上单行紧凑工具胶囊）
            if (showTopChrome || topChromeReveal > 0.005f) {
                PlayerTopFloatingChrome(
                    state = state,
                    useSingleRow = useSingleTopRow,
                    reveal = topChromeReveal,
                    reduceMotion = reduceMotion,
                    increaseContrast = increaseContrast,
                    backdrop = playerBackdrop,
                    onBackClick = callbacks.onBackClick,
                    onToggleDecoder = {
                        callbacks.onInteractionTick()
                        callbacks.onToggleDecoder()
                    },
                    onToggleOrientation = {
                        callbacks.onInteractionTick()
                        callbacks.onToggleOrientation()
                    },
                    onOpenAudioEffects = {
                        callbacks.onInteractionTick()
                        activePanel = PlayerToolPanel.AudioFx
                    },
                    onOpenDlnaCast = {
                        callbacks.onInteractionTick()
                        callbacks.onOpenDlnaCast()
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            // 4. 底部共面抽屉展开时的全屏透明空白点击收起热区（零硬黑遮罩，不破坏画面纯净度）
            if (isDrawerExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                callbacks.onInteractionTick()
                                activePanel = PlayerToolPanel.None
                            },
                        ),
                )
            }

            // 5. 底部共面一体化 Clear 播控胶囊 <-> 跟手 1:1 弹性拖拽 RegularThick 高级控制抽屉
            if (showBottomChrome || bottomChromeReveal > 0.005f) {
                val maxDrawerBodyHeight = (
                    configuration.screenHeightDp.dp * if (isLandscape) 0.58f else 0.50f
                ).coerceAtLeast(172.dp)

                PlayerCoplanarBottomChrome(
                    state = state,
                    callbacks = callbacks,
                    activePanel = activePanel,
                    isLandscape = isLandscape,
                    reveal = bottomChromeReveal,
                    reduceMotion = reduceMotion,
                    increaseContrast = increaseContrast,
                    maxDrawerBodyHeight = maxDrawerBodyHeight,
                    displayPositionMs = displayPositionMs,
                    durationMs = durationMs,
                    sliderFraction = sliderFraction,
                    isGestureSeeking = isGestureSeeking,
                    bufferedFraction = bufferedFraction,
                    abMarkerFractions = abMarkerFractions,
                    backdrop = playerBackdrop,
                    onOuterHeightMeasured = { bottomChromeOuterHeightPx = it },
                    onFingerDraggingChange = { isFingerDraggingDrawer = it },
                    onSliderChange = { frac ->
                        val clampedFrac = frac.coerceIn(0f, 1f)
                        val targetMs = if (durationMs > 0L) {
                            (durationMs * clampedFrac).toLong()
                        } else {
                            0L
                        }
                        if (!isScrubbing) {
                            isScrubbing = true
                            scrubStartPositionMs = state.positionMs.coerceAtLeast(0L)
                            callbacks.onInteractionTick()
                            if (durationMs > 0L) {
                                callbacks.onScrubStart()
                            }
                        }
                        scrubbingFraction = clampedFrac
                        if (durationMs > 0L) {
                            callbacks.onScrubUpdate(targetMs)
                        }
                    },
                    onSliderChangeFinished = {
                        val wasScrubbing = isScrubbing
                        val finalTargetMs = if (durationMs > 0L) {
                            (durationMs * scrubbingFraction.coerceIn(0f, 1f)).toLong()
                        } else {
                            0L
                        }
                        isScrubbing = false
                        if (wasScrubbing && durationMs > 0L) {
                            val endHandler = callbacks.onScrubEnd
                            if (endHandler != null) {
                                endHandler(finalTargetMs, true)
                            } else {
                                callbacks.onSeekTo(finalTargetMs)
                            }
                        }
                    },
                    onCommitPanel = { targetPanel ->
                        callbacks.onInteractionTick()
                        activePanel = targetPanel
                    },
                    onTogglePanel = { targetPanel ->
                        callbacks.onInteractionTick()
                        activePanel = if (activePanel == targetPanel) {
                            PlayerToolPanel.None
                        } else {
                            targetPanel
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 6. 控制栏隐藏期间横向滑动调进度：底部光学显影浮现极简 Clear 瞬态进度胶囊（仅局部光晕，零全屏纱罩）
            if (showTransientSeekBar || transientSeekReveal > 0.005f) {
                PlayerTransientSeekBarPanel(
                    state = state,
                    isLandscape = isLandscape,
                    reveal = transientSeekReveal,
                    reduceMotion = reduceMotion,
                    increaseContrast = increaseContrast,
                    displayPositionMs = displayPositionMs,
                    durationMs = durationMs,
                    sliderFraction = sliderFraction,
                    isGestureSeeking = isGestureSeeking,
                    bufferedFraction = bufferedFraction,
                    abMarkerFractions = abMarkerFractions,
                    backdrop = playerBackdrop,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 7. 顶部手势与拖动提示胶囊（亮度 / 音量 / 进度差 / 2x 长按及下滑锁定 / AB 点 / 缩放）
            val sliderScrubHint = if (isScrubbing && durationMs > 0L) {
                PlayerGestureHintUi.SeekDelta(
                    targetPositionMs = displayPositionMs,
                    durationMs = durationMs,
                    deltaMs = displayPositionMs - scrubStartPositionMs,
                )
            } else {
                PlayerGestureHintUi.None
            }
            val effectiveHint = when {
                state.gestureHint !is PlayerGestureHintUi.None -> state.gestureHint
                sliderScrubHint !is PlayerGestureHintUi.None -> sliderScrubHint
                state.isLongPressSpeedActive -> PlayerGestureHintUi.Speed2x(2.0f)
                else -> PlayerGestureHintUi.None
            }
            val hintTopPadding = if (useSingleTopRow) 64.dp else 104.dp

            var displayedHint by remember { mutableStateOf<PlayerGestureHintUi>(PlayerGestureHintUi.None) }
            val hasActiveHint = effectiveHint !is PlayerGestureHintUi.None
            if (hasActiveHint) {
                displayedHint = effectiveHint
            }
            val hintReveal = rememberOpticalReveal(
                visible = hasActiveHint,
                reduceMotion = reduceMotion,
                label = "player_gesture_hint_reveal",
            )
            val hintToRender = if (hasActiveHint) effectiveHint else displayedHint
            if ((hasActiveHint || hintReveal > 0.005f) && hintToRender !is PlayerGestureHintUi.None) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(topSafeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(top = hintTopPadding),
                ) {
                    PlayerGestureHintCapsule(
                        hint = hintToRender,
                        reveal = hintReveal,
                        reduceMotion = reduceMotion,
                        backdrop = playerBackdrop,
                    )
                }
            }

            // 7b. 手势锁定倍速后，在控制层显示且无其他提示胶囊时浮现一键恢复原倍速 Clear 胶囊
            val showLockedSpeedBanner = state.isSpeedLocked &&
                state.controlsVisible &&
                !state.isScreenLocked &&
                activePanel == PlayerToolPanel.None &&
                !isFingerDraggingDrawer &&
                !hasActiveHint
            val lockedBannerReveal = rememberOpticalReveal(
                visible = showLockedSpeedBanner,
                reduceMotion = reduceMotion,
                label = "player_locked_speed_banner_reveal",
            )
            if (showLockedSpeedBanner || lockedBannerReveal > 0.005f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(topSafeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(top = hintTopPadding),
                ) {
                    LockedSpeedBannerCapsule(
                        lockedSpeed = state.playbackSpeed,
                        restoreSpeed = state.lockedSpeedRestoreTarget ?: 1.0f,
                        reveal = lockedBannerReveal,
                        reduceMotion = reduceMotion,
                        backdrop = playerBackdrop,
                        onUnlockClick = {
                            callbacks.onInteractionTick()
                            callbacks.onUnlockLockedSpeed()
                        },
                    )
                }
            }

            // 8. 缓冲指示（控制栏隐藏或锁屏时在画面中央光学显影加载玻璃球）
            val showCenterBuffering = state.isBuffering && (!state.controlsVisible || state.isScreenLocked)
            val bufferingReveal = rememberOpticalReveal(
                visible = showCenterBuffering,
                reduceMotion = reduceMotion,
                label = "player_center_buffering_reveal",
            )
            if (showCenterBuffering || bufferingReveal > 0.005f) {
                val contentAlpha = easeOutCubic(bufferingReveal)
                val scale = opticalScale(bufferingReveal, reduceMotion)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(56.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            backdrop = playerBackdrop,
                            forceDarkGlass = true,
                            variant = LiquidGlassVariant.Clear,
                            opticalReveal = bufferingReveal,
                            layerBlock = {
                                scaleX = scale
                                scaleY = scale
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier
                            .size(26.dp)
                            .graphicsLayer { alpha = contentAlpha },
                    )
                }
            }
        }
    }
}

/**
 * 判断是否应在控制栏隐藏期间临时展示底部手势进度条（仅未锁屏、控制栏隐藏、无展开面板且处于横向滑动调进度时显示）。
 */
fun shouldShowTransientSeekBar(
    isScreenLocked: Boolean,
    controlsVisible: Boolean,
    hasActiveToolPanel: Boolean,
    isGestureSeeking: Boolean,
    durationMs: Long,
): Boolean {
    return !isScreenLocked &&
        !controlsVisible &&
        !hasActiveToolPanel &&
        isGestureSeeking &&
        durationMs > 0L
}

/**
 * 统一光学显影/消融动画因子（`0f..1f`）：
 * - 常规模式：显影 `220ms` / 消融 `260ms`；
 * - 减弱动态效果（Reduce Motion）：`140ms` 快速临界定位过渡。
 */
@Composable
private fun rememberOpticalReveal(
    visible: Boolean,
    reduceMotion: Boolean,
    label: String,
): Float {
    val durationMs = when {
        reduceMotion -> 140
        visible -> 220
        else -> 260
    }
    val reveal by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        label = label,
    )
    return reveal
}

private fun easeOutCubic(t: Float): Float {
    val clamped = t.coerceIn(0f, 1f)
    val inv = 1f - clamped
    return 1f - inv * inv * inv
}

private fun opticalScale(reveal: Float, reduceMotion: Boolean): Float {
    return if (reduceMotion) 1f else (0.965f + 0.035f * reveal.coerceIn(0f, 1f))
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction.coerceIn(0f, 1f)
}

/**
 * 双级余弦边缘轻柔压暗纱罩（Refined Two-Tier `Clear` Dimming Veil）：
 * - 仅在完整 HUD 或展开抽屉可见时激活，采用 7 节点余弦平滑衰减曲线（首尾导数均为 0，彻底杜绝线性渐变马赫带横纹）；
 * - 顶部峰值 `0.14f * topChromeReveal`，底部峰值 `0.18f * bottomChromeReveal`，向中央无遮挡观影区自然羽化至 `0f`，
 *   确保雪地、爆炸高光白场下 `Clear` 纯白图标与时间戳 100% 清晰，同时保留通透影院观感。
 */
@Composable
private fun PlayerTwoTierCosineDimmingVeil(
    topChromeReveal: Float,
    bottomChromeReveal: Float,
    isLandscape: Boolean,
    topSafeInsetPx: Float,
    bottomChromeOuterHeightPx: Int,
    modifier: Modifier = Modifier,
) {
    val topPeakAlpha = (0.14f * topChromeReveal.coerceIn(0f, 1f)).coerceIn(0f, 0.14f)
    val bottomPeakAlpha = (0.18f * bottomChromeReveal.coerceIn(0f, 1f)).coerceIn(0f, 0.18f)

    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f) {
                return@drawWithCache onDrawBehind {}
            }

            val topVeilHeight = min(
                h * 0.32f,
                (if (isLandscape) 124.dp else 164.dp).toPx() + topSafeInsetPx,
            ).coerceAtLeast(1f)
            val preferredBottomSpan = if (bottomChromeOuterHeightPx > 0) {
                bottomChromeOuterHeightPx.toFloat() + 64.dp.toPx()
            } else {
                (if (isLandscape) 188.dp else 224.dp).toPx()
            }
            val bottomVeilHeight = min(
                h * 0.56f,
                max(h * 0.34f, preferredBottomSpan),
            ).coerceAtLeast(1f)
            val bottomVeilTopY = (h - bottomVeilHeight).coerceAtLeast(0f)

            val cosineStops = FloatArray(7) { idx ->
                val u = idx / 6f
                (0.5 * (1.0 + cos(PI * u))).toFloat().coerceIn(0f, 1f)
            }
            val topCosineBrush = Brush.verticalGradient(
                0.00f to Color.Black.copy(alpha = cosineStops[0]),
                0.17f to Color.Black.copy(alpha = cosineStops[1]),
                0.33f to Color.Black.copy(alpha = cosineStops[2]),
                0.50f to Color.Black.copy(alpha = cosineStops[3]),
                0.67f to Color.Black.copy(alpha = cosineStops[4]),
                0.83f to Color.Black.copy(alpha = cosineStops[5]),
                1.00f to Color.Transparent,
                startY = 0f,
                endY = topVeilHeight,
            )
            val bottomCosineBrush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.17f to Color.Black.copy(alpha = cosineStops[5]),
                0.33f to Color.Black.copy(alpha = cosineStops[4]),
                0.50f to Color.Black.copy(alpha = cosineStops[3]),
                0.67f to Color.Black.copy(alpha = cosineStops[2]),
                0.83f to Color.Black.copy(alpha = cosineStops[1]),
                1.00f to Color.Black.copy(alpha = cosineStops[0]),
                startY = bottomVeilTopY,
                endY = h,
            )

            onDrawBehind {
                if (topPeakAlpha > 0.002f) {
                    drawRect(
                        brush = topCosineBrush,
                        topLeft = Offset.Zero,
                        size = Size(w, topVeilHeight),
                        alpha = topPeakAlpha,
                    )
                }
                if (bottomPeakAlpha > 0.002f) {
                    drawRect(
                        brush = bottomCosineBrush,
                        topLeft = Offset(0f, bottomVeilTopY),
                        size = Size(w, bottomVeilHeight),
                        alpha = bottomPeakAlpha,
                    )
                }
            }
        },
    )
}

/**
 * 根据展开进度 `t (0f..1f)` 在 `Clear`（`blur = 0.dp, backingAlpha = 0.14f`）与暗色 `RegularThick`
 * （`blur = 20.dp, backingAlpha = 0.26f`）之间连续插值光学参数，使跟手拖拽面板时玻璃厚度实时物理渐变。
 */
private fun interpolateClearToRegularThickSpec(fraction: Float): LiquidGlassSpec {
    val t = fraction.coerceIn(0f, 1f)
    return LiquidGlassSpecs.Clear.copy(
        blurRadius = lerpFloat(0f, 20f, t).dp,
        backingAlpha = lerpFloat(0.14f, 0.26f, t),
        refractionHeight = lerpFloat(14f, 20f, t).dp,
        refractionAmount = lerpFloat(32f, 40f, t).dp,
        surfaceAlphaScale = lerpFloat(0.18f, 0.22f, t),
        highlightWidth = lerpFloat(0.85f, 0.90f, t).dp,
        highlightAlpha = lerpFloat(0.66f, 0.68f, t),
        highlightBlurRadius = lerpFloat(1.0f, 1.2f, t).dp,
        specularIntensity = lerpFloat(0.86f, 0.88f, t),
        specularFalloff = lerpFloat(1.65f, 1.55f, t),
        shadowRadius = 0.dp,
        shadowOffsetY = 0.dp,
        shadowAlpha = 0f,
        contrastScale = lerpFloat(1.02f, 1.05f, t),
        saturationScale = lerpFloat(1.10f, 1.28f, t),
        innerShadowRadius = lerpFloat(2.5f, 4.0f, t).dp,
        innerShadowAlpha = lerpFloat(0.22f, 0.24f, t),
        localizedHaloAlpha = 0f,
        allowMotionSpecular = false,
    )
}

/**
 * 锁屏防误触态专用的左侧 `48.dp` `Clear` 液态玻璃解锁球：
 * 仅依赖 `Clear` 变体局部高斯径向暗晕（零全屏压暗纱罩），保持其余 98% 画面完全纯净通透。
 */
@Composable
private fun ScreenLockedUnlockOrb(
    reveal: Float,
    reduceMotion: Boolean,
    backdrop: Backdrop,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val contentAlpha = easeOutCubic(reveal)
    val scale = opticalScale(reveal, reduceMotion)

    Box(
        modifier = modifier.padding(start = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .liquidTouchFeedback(
                    enabled = reveal > 0.2f,
                    expandScale = 1.08f,
                    interactionSource = interactionSource,
                )
                .liquidGlass(
                    shape = CircleShape,
                    backdrop = backdrop,
                    forceDarkGlass = true,
                    variant = LiquidGlassVariant.Clear,
                    opticalReveal = reveal,
                    layerBlock = {
                        scaleX = scale
                        scaleY = scale
                    },
                )
                .clip(CircleShape)
                .clickable(
                    enabled = reveal > 0.2f,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onUnlockClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = liquidText("解除防误触锁屏", "Unlock Screen"),
                tint = Color.White,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { alpha = contentAlpha },
            )
        }
    }
}

/**
 * 播放页顶部精简悬浮层（严格避让 `displayCutout.union(statusBars)`）：
 * - 左上：`40.dp` 正圆 `Clear` 返回球 + `8.dp` 间距 + 自适应宽度 `Clear` 标题胶囊（`widthIn(max = 460.dp)`）；
 * - 右上：紧凑单行 `Clear` 工具胶囊 `[HW/SW 硬软解切换 | 屏幕旋转 | 音效 EQ | DLNA 投屏]`，内部零二层玻璃嵌套。
 */
@Composable
private fun PlayerTopFloatingChrome(
    state: PlayerHudUiState,
    useSingleRow: Boolean,
    reveal: Float,
    reduceMotion: Boolean,
    increaseContrast: Boolean,
    backdrop: Backdrop,
    onBackClick: () -> Unit,
    onToggleDecoder: () -> Unit,
    onToggleOrientation: () -> Unit,
    onOpenAudioEffects: () -> Unit,
    onOpenDlnaCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeModifier = modifier
        .fillMaxWidth()
        .windowInsetsPadding(
            WindowInsets.displayCutout
                .union(WindowInsets.statusBars)
                .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        )
        .padding(horizontal = 14.dp, vertical = 8.dp)

    if (useSingleRow) {
        Row(
            modifier = safeModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            PlayerTopStartBackAndTitleCluster(
                state = state,
                reveal = reveal,
                reduceMotion = reduceMotion,
                increaseContrast = increaseContrast,
                backdrop = backdrop,
                onBackClick = onBackClick,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = 10.dp),
            )

            PlayerTopEndToolsCapsule(
                state = state,
                reveal = reveal,
                reduceMotion = reduceMotion,
                backdrop = backdrop,
                onToggleDecoder = onToggleDecoder,
                onToggleOrientation = onToggleOrientation,
                onOpenAudioEffects = onOpenAudioEffects,
                onOpenDlnaCast = onOpenDlnaCast,
            )
        }
        return
    }

    // 窄竖屏：首行左对齐放置返回球与自适应标题胶囊，次行右对齐放置紧凑单行工具胶囊
    Column(
        modifier = safeModifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerTopStartBackAndTitleCluster(
                state = state,
                reveal = reveal,
                reduceMotion = reduceMotion,
                increaseContrast = increaseContrast,
                backdrop = backdrop,
                onBackClick = onBackClick,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerTopEndToolsCapsule(
                state = state,
                reveal = reveal,
                reduceMotion = reduceMotion,
                backdrop = backdrop,
                onToggleDecoder = onToggleDecoder,
                onToggleOrientation = onToggleOrientation,
                onOpenAudioEffects = onOpenAudioEffects,
                onOpenDlnaCast = onOpenDlnaCast,
            )
        }
    }
}

/**
 * 左上返回玻璃球（`40.dp`）+ `8.dp` 间距 + 自适应宽度标题与状态胶囊（`max = 460.dp`）。
 */
@Composable
private fun PlayerTopStartBackAndTitleCluster(
    state: PlayerHudUiState,
    reveal: Float,
    reduceMotion: Boolean,
    increaseContrast: Boolean,
    backdrop: Backdrop,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backInteraction = remember { MutableInteractionSource() }
    val titleNoopInteraction = remember { MutableInteractionSource() }
    val titleCapsuleShape = remember { ContinuousRoundedCornerShape(20.dp) }
    val contentAlpha = easeOutCubic(reveal)
    val scale = opticalScale(reveal, reduceMotion)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidTouchFeedback(
                    enabled = reveal > 0.2f,
                    expandScale = 1.06f,
                    interactionSource = backInteraction,
                )
                .liquidGlass(
                    shape = CircleShape,
                    backdrop = backdrop,
                    forceDarkGlass = true,
                    variant = LiquidGlassVariant.Clear,
                    opticalReveal = reveal,
                    layerBlock = {
                        scaleX = scale
                        scaleY = scale
                    },
                )
                .clip(CircleShape)
                .clickable(
                    enabled = reveal > 0.2f,
                    role = Role.Button,
                    interactionSource = backInteraction,
                    indication = null,
                    onClick = onBackClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = liquidText("返回", "Back"),
                tint = Color.White,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { alpha = contentAlpha },
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .heightIn(min = 40.dp)
                .liquidTouchFeedback(
                    enabled = reveal > 0.2f,
                    expandScale = 1.03f,
                    interactionSource = titleNoopInteraction,
                )
                .liquidGlass(
                    shape = titleCapsuleShape,
                    backdrop = backdrop,
                    forceDarkGlass = true,
                    variant = LiquidGlassVariant.Clear,
                    opticalReveal = reveal,
                    layerBlock = {
                        scaleX = scale
                        scaleY = scale
                    },
                )
                .clip(titleCapsuleShape)
                .clickable(
                    interactionSource = titleNoopInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .graphicsLayer { alpha = contentAlpha },
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = state.title.ifBlank { "Liquid Player" },
                color = Color.White.copy(alpha = 0.96f),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PlayerStatusMetaRow(
                state = state,
                increaseContrast = increaseContrast,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

/**
 * 标题胶囊内的可选状态元数据行（系统时钟 / 电池电量 / 翠绿色 DLNA 投屏角标）。
 */
@Composable
private fun PlayerStatusMetaRow(
    state: PlayerHudUiState,
    increaseContrast: Boolean,
    modifier: Modifier = Modifier,
) {
    val hasClock = state.showClock && state.currentClockText.isNotBlank()
    val hasStatusInfo = hasClock || state.showBattery || state.isDlnaCasting
    if (!hasStatusInfo) return

    val metaColor = Color.White.copy(alpha = if (increaseContrast) 0.92f else 0.76f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (hasClock) {
            Text(
                text = state.currentClockText,
                color = metaColor,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        if (state.showBattery) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = null,
                    tint = metaColor,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "${state.batteryPercent}%",
                    color = metaColor,
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }
        if (state.isDlnaCasting) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34D399)),
                )
                val deviceLabel = state.dlnaDeviceName?.takeIf { it.isNotBlank() }
                Text(
                    text = if (deviceLabel != null) "DLNA · $deviceLabel" else "DLNA",
                    color = Color(0xFF34D399),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 右上紧凑单行 `Clear` 工具胶囊：`[HW/SW 硬软解切换 | 屏幕旋转 | 音效 EQ | DLNA 投屏]`，
 * 内部子按钮使用按需 `thinOverlayFill` + `liquidTouchFeedback`，严禁二层玻璃嵌套。
 */
@Composable
private fun PlayerTopEndToolsCapsule(
    state: PlayerHudUiState,
    reveal: Float,
    reduceMotion: Boolean,
    backdrop: Backdrop,
    onToggleDecoder: () -> Unit,
    onToggleOrientation: () -> Unit,
    onOpenAudioEffects: () -> Unit,
    onOpenDlnaCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val noopInteraction = remember { MutableInteractionSource() }
    val contentAlpha = easeOutCubic(reveal)
    val scale = opticalScale(reveal, reduceMotion)
    val buttonSize = 36.dp

    Box(
        modifier = modifier.heightIn(min = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        // 独立背景玻璃层：避免 DrawBackdropNode 内部 layoutLayerBlock(clip = true) 裁掉子按钮焦散溢光与凝胶位移
        Box(
            modifier = Modifier
                .matchParentSize()
                .liquidGlass(
                    shape = ContinuousCapsuleShape,
                    backdrop = backdrop,
                    forceDarkGlass = true,
                    variant = LiquidGlassVariant.Clear,
                    opticalReveal = reveal,
                    layerBlock = {
                        scaleX = scale
                        scaleY = scale
                    },
                ),
        )
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = contentAlpha
                }
                .clickable(
                    interactionSource = noopInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            DecoderModePanelButton(
                decoderMode = state.decoderMode,
                enabled = reveal > 0.2f,
                height = buttonSize,
                onClick = onToggleDecoder,
            )
            PlayerHudInnerIconButton(
                icon = Icons.Rounded.ScreenRotation,
                contentDescription = liquidText("旋转屏幕", "Rotate Screen"),
                enabled = reveal > 0.2f,
                active = state.orientationLock != OrientationLockMode.Sensor,
                buttonSize = buttonSize,
                onClick = onToggleOrientation,
            )
            PlayerHudInnerIconButton(
                icon = Icons.Rounded.Equalizer,
                contentDescription = liquidText("均衡器与音效", "Audio Effects"),
                enabled = reveal > 0.2f,
                active = state.audioEffect.enabled,
                buttonSize = buttonSize,
                onClick = onOpenAudioEffects,
            )
            PlayerHudInnerIconButton(
                icon = if (state.isDlnaCasting) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                contentDescription = liquidText("DLNA 无线投屏", "Cast via DLNA"),
                enabled = reveal > 0.2f,
                active = state.isDlnaCasting,
                activeTint = Color(0xFF34D399),
                buttonSize = buttonSize,
                onClick = onOpenDlnaCast,
            )
        }
    }
}

/**
 * 工具胶囊内部的硬/软解（HW/SW）切换按钮（零玻璃嵌套，使用按需 `thinOverlayFill` 与流体按压反馈）。
 */
@Composable
private fun DecoderModePanelButton(
    decoderMode: DecoderMode,
    enabled: Boolean,
    height: Dp,
    onClick: () -> Unit,
) {
    val isSoftware = decoderMode == DecoderMode.Software
    val increaseContrast = LocalLiquidAccessibility.current.increaseContrast
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val showThinFill = isSoftware || pressed || increaseContrast

    Box(
        modifier = Modifier
            .height(height)
            .widthIn(min = height)
            .liquidTouchFeedback(
                enabled = enabled,
                expandScale = 1.06f,
                interactionSource = interactionSource,
            )
            .then(
                if (showThinFill) {
                    Modifier.thinOverlayFill(
                        shape = ContinuousCapsuleShape,
                        selected = isSoftware,
                        pressed = pressed,
                        forceDarkGlass = true,
                    )
                } else {
                    Modifier
                }
            )
            .clip(ContinuousCapsuleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (isSoftware) "SW" else "HW",
            color = if (isSoftware) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.95f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/**
 * 底部共面一体化液态玻璃容器（点击工具按钮展开抽屉，展开态支持拖动抓手 1:1 弹性伸缩/收起 + 超拉 `tanh` 橡皮筋弹性过冲 `+24.dp`）：
 * - 内容按 `1:1` 真实比例无压缩排版，外层玻璃外壳高度在 `collapsedHeightPx` 与 `expandedHeightPx` 之间随展开进度连续拉伸；
 * - 玻璃厚度（`blurRadius: 0.dp <-> 20.dp`、`backingAlpha: 0.14f <-> 0.26f`）与圆角（`26.dp <-> 28.dp`）随 `morphProgress` 实时插值；
 * - 在展开态抽屉顶部抓手/标题栏上下拖拽可 1:1 调整高度，向上超拉触发最高 `+24.dp` 橡皮筋拉伸，松手按速度与阈值弹簧落位。
 */
@Composable
private fun PlayerCoplanarBottomChrome(
    state: PlayerHudUiState,
    callbacks: PlayerHudCallbacks,
    activePanel: PlayerToolPanel,
    isLandscape: Boolean,
    reveal: Float,
    reduceMotion: Boolean,
    increaseContrast: Boolean,
    maxDrawerBodyHeight: Dp,
    displayPositionMs: Long,
    durationMs: Long,
    sliderFraction: Float,
    isGestureSeeking: Boolean,
    bufferedFraction: Float?,
    abMarkerFractions: List<Float>,
    backdrop: Backdrop,
    onOuterHeightMeasured: (Int) -> Unit,
    onFingerDraggingChange: (Boolean) -> Unit,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    onCommitPanel: (PlayerToolPanel) -> Unit,
    onTogglePanel: (PlayerToolPanel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxOvershootPx = with(density) { 24.dp.toPx() }
    val overshootDampingRangePx = with(density) { 68.dp.toPx() }
    val defaultCollapsedEstimatePx = with(density) { (if (isLandscape) 124.dp else 140.dp).roundToPx() }
    val defaultExpandedEstimatePx = with(density) { (if (isLandscape) 248.dp else 286.dp).roundToPx() }

    // 保留当前正在渲染/拖拽中的目标面板，避免收起动画中途内容瞬间消失
    var retainedDrawerPanel by remember {
        mutableStateOf(if (activePanel != PlayerToolPanel.None) activePanel else PlayerToolPanel.Speed)
    }
    if (activePanel != PlayerToolPanel.None) {
        retainedDrawerPanel = activePanel
    }

    val expansionAnim = remember { Animatable(if (activePanel != PlayerToolPanel.None) 1f else 0f) }
    val overshootPxAnim = remember { Animatable(0f) }
    var isDraggingDrawer by remember { mutableStateOf(false) }

    // 使用非状态整型缓存记录最新实测收起/展开高度，避免在 SubcomposeLayout 测量阶段触发额外快照重组
    val heightCache = remember {
        intArrayOf(defaultCollapsedEstimatePx, defaultExpandedEstimatePx)
    }
    var dragVirtualHeightPx by remember { mutableFloatStateOf(0f) }

    fun computeProgressAndOvershoot(
        virtualHeightPx: Float,
        collapsedH: Int,
        expandedH: Int,
    ): Pair<Float, Float> {
        val cH = collapsedH.coerceAtLeast(1).toFloat()
        val eH = max(expandedH, collapsedH + 1).toFloat()
        val span = (eH - cH).coerceAtLeast(1f)
        return if (virtualHeightPx <= eH) {
            val progress = ((virtualHeightPx - cH) / span).coerceIn(0f, 1f)
            progress to 0f
        } else {
            val overPull = virtualHeightPx - eH
            val overshoot = if (reduceMotion) {
                0f
            } else {
                tanh((overPull / overshootDampingRangePx).toDouble()).toFloat() * maxOvershootPx
            }
            1f to overshoot
        }
    }

    // 非手势拖拽期间，响应按钮点击或系统返回键驱动弹簧展开/收起
    LaunchedEffect(activePanel, isDraggingDrawer, reduceMotion) {
        if (isDraggingDrawer) return@LaunchedEffect
        val target = if (activePanel != PlayerToolPanel.None) 1f else 0f
        launch {
            overshootPxAnim.animateTo(
                targetValue = 0f,
                animationSpec = if (reduceMotion) {
                    tween(durationMillis = 120)
                } else {
                    spring(dampingRatio = 0.62f, stiffness = 520f)
                },
            )
        }
        expansionAnim.animateTo(
            targetValue = target,
            animationSpec = if (reduceMotion) {
                tween(durationMillis = 140, easing = FastOutSlowInEasing)
            } else {
                spring(
                    dampingRatio = if (target > 0.5f) 0.78f else 0.84f,
                    stiffness = 460f,
                )
            },
        )
    }

    fun beginDrawerFingerDrag(targetPanel: PlayerToolPanel) {
        callbacks.onInteractionTick()
        retainedDrawerPanel = targetPanel
        val collapsedH = heightCache[0].coerceAtLeast(1).toFloat()
        val expandedH = max(heightCache[1], heightCache[0] + 1).toFloat()
        dragVirtualHeightPx = lerpFloat(collapsedH, expandedH, expansionAnim.value) + overshootPxAnim.value
        isDraggingDrawer = true
        onFingerDraggingChange(true)
    }

    fun updateDrawerFingerDrag(deltaYRootPx: Float) {
        callbacks.onInteractionTick()
        // 屏幕根坐标系下手指向上滑 deltaYRootPx < 0 -> 面板高度 1:1 增大；向下滑 deltaYRootPx > 0 -> 面板高度 1:1 减小
        val minFloor = heightCache[0].coerceAtLeast(1) * 0.90f
        dragVirtualHeightPx = (dragVirtualHeightPx - deltaYRootPx).coerceAtLeast(minFloor)
    }

    fun finishDrawerFingerDrag(velocityYPxPerSec: Float) {
        callbacks.onInteractionTick()
        val (releaseProgress, releaseOvershoot) = computeProgressAndOvershoot(
            virtualHeightPx = dragVirtualHeightPx,
            collapsedH = heightCache[0],
            expandedH = heightCache[1],
        )
        isDraggingDrawer = false
        onFingerDraggingChange(false)

        val shouldSettleOpen = when {
            velocityYPxPerSec < -520f -> true
            velocityYPxPerSec > 580f -> false
            else -> releaseProgress >= 0.56f
        }
        val settledPanel = if (shouldSettleOpen) retainedDrawerPanel else PlayerToolPanel.None
        onCommitPanel(settledPanel)

        val targetExpansion = if (shouldSettleOpen) 1f else 0f
        coroutineScope.launch {
            expansionAnim.snapTo(releaseProgress)
            overshootPxAnim.snapTo(releaseOvershoot)
            launch {
                overshootPxAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = if (reduceMotion) {
                        tween(durationMillis = 120)
                    } else {
                        spring(dampingRatio = 0.56f, stiffness = 520f)
                    },
                )
            }
            expansionAnim.animateTo(
                targetValue = targetExpansion,
                animationSpec = if (reduceMotion) {
                    tween(durationMillis = 140, easing = FastOutSlowInEasing)
                } else {
                    spring(
                        dampingRatio = if (shouldSettleOpen) 0.76f else 0.84f,
                        stiffness = 460f,
                    )
                },
            )
        }
    }

    val (liveDragProgress, liveDragOvershoot) = if (isDraggingDrawer) {
        computeProgressAndOvershoot(
            virtualHeightPx = dragVirtualHeightPx,
            collapsedH = heightCache[0],
            expandedH = heightCache[1],
        )
    } else {
        expansionAnim.value.coerceIn(0f, 1f) to overshootPxAnim.value.coerceAtLeast(0f)
    }

    val morphProgress = liveDragProgress.coerceIn(0f, 1f)
    val overshootPx = liveDragOvershoot.coerceAtLeast(0f)
    val cornerRadiusDp = lerpFloat(26f, 28f, morphProgress).dp
    val containerShape = remember(cornerRadiusDp) { ContinuousRoundedCornerShape(cornerRadiusDp) }
    // 保持播放页底部面板在收起（Clear）与展开（厚磨砂抽屉）全过程均无外围黑影
    val resolvedVariant: LiquidGlassVariant? = if (morphProgress <= 0.002f) {
        LiquidGlassVariant.Clear
    } else {
        null
    }
    val interpolatedGlassSpec = remember(morphProgress) {
        interpolateClearToRegularThickSpec(morphProgress)
    }
    val contentRevealAlpha = easeOutCubic(reveal)
    val scale = opticalScale(reveal, reduceMotion)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onOuterHeightMeasured(it.height) }
            .windowInsetsPadding(
                WindowInsets.displayCutout
                    .union(WindowInsets.navigationBars)
                    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            )
            .padding(
                start = 14.dp,
                end = 14.dp,
                bottom = if (isLandscape) 10.dp else 14.dp,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(),
        ) {
            // 独立背景玻璃层：脱离前景 SubcomposeLayout，避免 DrawBackdropNode 硬编码 clip 裁掉收起态按钮焦散溢光
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .liquidGlass(
                        shape = containerShape,
                        backdrop = backdrop,
                        spec = interpolatedGlassSpec,
                        forceDarkGlass = true,
                        variant = resolvedVariant,
                        opticalReveal = reveal,
                        layerBlock = {
                            scaleX = scale
                            scaleY = scale
                        },
                    ),
            )
            SubcomposeLayout(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    // 仅在抽屉展开/拖拽过渡期间裁剪内容高度；收起态静止时不裁剪，避免切掉播控按钮的焦散溢光
                    .then(
                        if (isDraggingDrawer || morphProgress > 0.005f || activePanel != PlayerToolPanel.None) {
                            Modifier.clip(containerShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) { constraints ->
            val childConstraints = constraints.copy(
                minHeight = 0,
                maxHeight = Constraints.Infinity,
            )

            val needCollapsed = morphProgress < 0.995f || isDraggingDrawer || activePanel == PlayerToolPanel.None
            val needExpanded = morphProgress > 0.002f || isDraggingDrawer || activePanel != PlayerToolPanel.None

            val collapsedAlpha = (1f - morphProgress / 0.44f).coerceIn(0f, 1f) * contentRevealAlpha
            val expandedAlpha = ((morphProgress - 0.16f) / 0.56f).coerceIn(0f, 1f) * contentRevealAlpha

            val collapsedPlaceable = if (needCollapsed) {
                subcompose("collapsed_playback_capsule") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 14.dp,
                                vertical = if (isLandscape) 7.dp else 10.dp,
                            )
                            .graphicsLayer { alpha = collapsedAlpha },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PlayerPlaybackCapsuleBody(
                            state = state,
                            callbacks = callbacks,
                            isLandscape = isLandscape,
                            interactive = reveal > 0.2f && morphProgress < 0.15f && !isDraggingDrawer,
                            increaseContrast = increaseContrast,
                            displayPositionMs = displayPositionMs,
                            durationMs = durationMs,
                            sliderFraction = sliderFraction,
                            isGestureSeeking = isGestureSeeking,
                            bufferedFraction = bufferedFraction,
                            abMarkerFractions = abMarkerFractions,
                            onSliderChange = onSliderChange,
                            onSliderChangeFinished = onSliderChangeFinished,
                            onOpenPanel = onTogglePanel,
                        )
                    }
                }.firstOrNull()?.measure(childConstraints)
            } else {
                null
            }

            val expandedPlaceable = if (needExpanded) {
                val panelToCompose = retainedDrawerPanel.takeIf { it != PlayerToolPanel.None }
                    ?: PlayerToolPanel.Speed
                subcompose("expanded_coplanar_drawer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                            .graphicsLayer { alpha = expandedAlpha },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CoplanarToolDrawerBody(
                            panel = panelToCompose,
                            state = state,
                            callbacks = callbacks,
                            maxBodyHeight = maxDrawerBodyHeight,
                            overshootStretchPx = overshootPx,
                            onHeaderDragStart = { beginDrawerFingerDrag(panelToCompose) },
                            onHeaderDragDelta = ::updateDrawerFingerDrag,
                            onHeaderDragEnd = ::finishDrawerFingerDrag,
                            onCollapse = { onCommitPanel(PlayerToolPanel.None) },
                        )
                    }
                }.firstOrNull()?.measure(childConstraints)
            } else {
                null
            }

            if (collapsedPlaceable != null && collapsedPlaceable.height > 0) {
                heightCache[0] = collapsedPlaceable.height
            }
            if (expandedPlaceable != null && expandedPlaceable.height > 0) {
                heightCache[1] = expandedPlaceable.height
            }

            val cH = (collapsedPlaceable?.height ?: heightCache[0]).coerceAtLeast(1)
            val eH = max(expandedPlaceable?.height ?: heightCache[1], cH)
            val (frameProgress, frameOvershootPx) = if (isDraggingDrawer) {
                computeProgressAndOvershoot(
                    virtualHeightPx = dragVirtualHeightPx,
                    collapsedH = cH,
                    expandedH = eH,
                )
            } else {
                morphProgress to overshootPx
            }

            val shellWidth = maxOf(
                collapsedPlaceable?.width ?: 0,
                expandedPlaceable?.width ?: 0,
                constraints.minWidth,
            ).coerceAtMost(constraints.maxWidth)
            val interpolatedBaseH = lerpFloat(cH.toFloat(), eH.toFloat(), frameProgress)
            val shellHeight = (interpolatedBaseH + frameOvershootPx)
                .roundToInt()
                .coerceIn(1, constraints.maxHeight)

            layout(shellWidth, shellHeight) {
                if (collapsedPlaceable != null && collapsedAlpha > 0.004f) {
                    // 收起态播控行锚定在底边，向上拉开时底端传输键稳固不跳动
                    collapsedPlaceable.placeRelative(0, shellHeight - collapsedPlaceable.height)
                }
                if (expandedPlaceable != null && expandedAlpha > 0.004f) {
                    // 展开态抽屉锚定在上升的玻璃顶边（y = 0），使顶部抓手与手指 1:1 严丝合缝同步升降
                    expandedPlaceable.placeRelative(0, 0)
                }
            }
            }
        }
    }
}

/**
 * 常态底部 `Clear` 播控舱内部三层布局：
 * 1. 快捷工具行：`音轨/字幕 · 倍速 · A-B 复读 · 画面比例 · 后台听音 · 画中画 · 单集循环 · 睡眠定时`；
 * 2. Lift-to-Glass 进度与等宽时间行；
 * 3. 核心主控行：左 `防误触锁屏` ｜ 中 `上一集 · 播放/暂停 (1.08x 膨胀) · 下一集` ｜ 右 `快速截图`。
 */
@Composable
private fun PlayerPlaybackCapsuleBody(
    state: PlayerHudUiState,
    callbacks: PlayerHudCallbacks,
    isLandscape: Boolean,
    interactive: Boolean,
    increaseContrast: Boolean,
    displayPositionMs: Long,
    durationMs: Long,
    sliderFraction: Float,
    isGestureSeeking: Boolean,
    bufferedFraction: Float?,
    abMarkerFractions: List<Float>,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    onOpenPanel: (PlayerToolPanel) -> Unit,
) {
    val quickButtonSize = 36.dp
    val subtitlesActive = state.subtitlesEnabled && state.subtitleTracks.any { it.isSelected }
    val speedModified = abs(state.playbackSpeed - 1.0f) > 0.01f
    val hasZoomOrMirror = abs(state.zoomScale - 1.0f) > 0.005f || state.isMirrored
    val aspectModified = state.aspectRatioMode != AspectRatioMode.Fit || hasZoomOrMirror
    val dividerAlpha = if (increaseContrast) 0.30f else 0.15f

    var quickRowScrollOffsetPx by remember { mutableFloatStateOf(0f) }
    var quickRowMaxScrollPx by remember { mutableIntStateOf(0) }
    val quickScrollState = rememberScrollableState { delta ->
        val maxScroll = quickRowMaxScrollPx.toFloat()
        if (maxScroll <= 0f) {
            0f
        } else {
            val prev = quickRowScrollOffsetPx
            val next = (prev - delta).coerceIn(0f, maxScroll)
            quickRowScrollOffsetPx = next
            prev - next
        }
    }

    // 第 1 层：快捷工具行（放得下时完全不挂载滚动与裁剪，360° 释放按钮焦散溢光；极窄屏溢出时才启用横向滚动且垂直方向不裁剪）
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (quickRowMaxScrollPx > 0) {
                        Modifier
                            .drawWithContent {
                                // 极窄屏横向滚动仅裁剪左右边界，垂直方向留出充足余量以免切掉焦散光晕
                                val verticalBleedPx = 120.dp.toPx()
                                clipRect(
                                    left = 0f,
                                    top = -verticalBleedPx,
                                    right = size.width,
                                    bottom = size.height + verticalBleedPx,
                                ) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                            .scrollable(
                                state = quickScrollState,
                                orientation = Orientation.Horizontal,
                                enabled = interactive,
                            )
                    } else {
                        Modifier
                    }
                ),
            content = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerHudInnerIconButton(
                        icon = Icons.Rounded.Subtitles,
                        contentDescription = liquidText("音轨与字幕", "Audio & Subtitles"),
                        enabled = interactive,
                        active = subtitlesActive,
                        buttonSize = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.Tracks) },
                    )
                    PlayerHudInnerTextChip(
                        text = formatCompactSpeed(state.playbackSpeed),
                        enabled = interactive,
                        active = speedModified,
                        buttonHeight = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.Speed) },
                    )
                    PlayerHudInnerTextChip(
                        text = "A-B",
                        enabled = interactive,
                        active = state.abRepeatStartMs != null,
                        activeTint = Color(0xFFFBBF24),
                        buttonHeight = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.AbRepeat) },
                    )
                    PlayerHudInnerIconButton(
                        icon = Icons.Rounded.AspectRatio,
                        contentDescription = liquidText("画面比例与镜像", "Aspect Ratio"),
                        enabled = interactive,
                        active = aspectModified,
                        buttonSize = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.AspectRatio) },
                    )
                    PlayerHudInnerIconButton(
                        icon = Icons.Rounded.Headphones,
                        contentDescription = liquidText("后台听音", "Background Audio"),
                        enabled = interactive,
                        buttonSize = quickButtonSize,
                        onClick = {
                            callbacks.onInteractionTick()
                            callbacks.onSwitchBackgroundAudio()
                        },
                    )
                    if (state.isPipSupported) {
                        PlayerHudInnerIconButton(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = liquidText("画中画", "Picture-in-Picture"),
                            enabled = interactive,
                            buttonSize = quickButtonSize,
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onEnterPip()
                            },
                        )
                    }
                    PlayerHudInnerIconButton(
                        icon = if (state.isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = if (state.isRepeatOne) {
                            liquidText("单集循环", "Loop One")
                        } else {
                            liquidText("顺序播放", "Play In Order")
                        },
                        enabled = interactive,
                        active = state.isRepeatOne,
                        buttonSize = quickButtonSize,
                        onClick = {
                            callbacks.onInteractionTick()
                            callbacks.onToggleRepeatOne()
                        },
                    )
                    PlayerHudInnerIconButton(
                        icon = Icons.Rounded.Bedtime,
                        contentDescription = liquidText("睡眠定时", "Sleep Timer"),
                        enabled = interactive,
                        active = state.sleepTimerMode != SleepTimerMode.Off,
                        activeTint = Color(0xFF7DD3FC),
                        buttonSize = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.SleepTimer) },
                    )
                }
            },
        ) { measurables, constraints ->
            val placeable = measurables.first().measure(
                constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity),
            )
            val viewportWidth = if (constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                placeable.width
            }
            val maxScroll = (placeable.width - viewportWidth).coerceAtLeast(0)
            if (quickRowMaxScrollPx != maxScroll) {
                quickRowMaxScrollPx = maxScroll
                if (quickRowScrollOffsetPx > maxScroll.toFloat()) {
                    quickRowScrollOffsetPx = maxScroll.toFloat()
                }
            }
            layout(viewportWidth, placeable.height) {
                val x = if (maxScroll > 0) {
                    -quickRowScrollOffsetPx.roundToInt()
                } else {
                    (viewportWidth - placeable.width) / 2
                }
                placeable.placeRelative(x, 0)
            }
        }
    }

    // 第 2 层：Lift-to-Glass 进度滑块与等宽时间戳行（独立保留给水平拖帧，不绑定上滑抽屉）
    PlayerProgressBarSection(
        state = state,
        displayPositionMs = displayPositionMs,
        durationMs = durationMs,
        sliderFraction = sliderFraction,
        isGestureSeeking = isGestureSeeking,
        bufferedFraction = bufferedFraction,
        abMarkerFractions = abMarkerFractions,
        interactive = interactive,
        increaseContrast = increaseContrast,
        onSliderChange = onSliderChange,
        onSliderChangeFinished = onSliderChangeFinished,
        onAbBadgeClick = { onOpenPanel(PlayerToolPanel.AbRepeat) },
        onTimerBadgeClick = { onOpenPanel(PlayerToolPanel.SleepTimer) },
    )

    // 分割区与第 3 层主控行
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 6.dp))
        LiquidGlassDivider(
            horizontalPadding = 2.dp,
            forceDarkGlass = true,
        )
        Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 42.dp else 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左侧：防误触锁屏
            Box(
                modifier = Modifier.width(56.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                PlayerHudInnerIconButton(
                    icon = Icons.Rounded.LockOpen,
                    contentDescription = liquidText("锁定屏幕", "Lock Screen"),
                    enabled = interactive,
                    buttonSize = 42.dp,
                    onClick = {
                        callbacks.onInteractionTick()
                        callbacks.onToggleScreenLock()
                    },
                )
            }

            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .fillMaxHeight(0.54f)
                    .background(Color.White.copy(alpha = dividerAlpha)),
            )

            // 中央核心传输簇：上一集 · 播放/暂停 (1.08f 流体按压膨胀) · 下一集
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val prevInteraction = remember { MutableInteractionSource() }
                val prevPressed by prevInteraction.collectIsPressedAsState()
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .liquidTouchFeedback(
                            enabled = interactive && state.hasPrevious,
                            expandScale = 1.06f,
                            interactionSource = prevInteraction,
                        )
                        .then(
                            if ((prevPressed && state.hasPrevious) || increaseContrast) {
                                Modifier.thinOverlayFill(
                                    shape = CircleShape,
                                    pressed = prevPressed && state.hasPrevious,
                                    forceDarkGlass = true,
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clip(CircleShape)
                        .clickable(
                            enabled = interactive && state.hasPrevious,
                            role = Role.Button,
                            interactionSource = prevInteraction,
                            indication = null,
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onPreviousVideo()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = liquidText("上一集", "Previous"),
                        tint = Color.White.copy(alpha = if (state.hasPrevious) 0.96f else 0.32f),
                        modifier = Modifier.size(26.dp),
                    )
                }

                val playPauseInteraction = remember { MutableInteractionSource() }
                val playPausePressed by playPauseInteraction.collectIsPressedAsState()
                Box(
                    modifier = Modifier
                        .size(if (isLandscape) 46.dp else 50.dp)
                        .liquidTouchFeedback(
                            enabled = interactive,
                            expandScale = 1.08f,
                            interactionSource = playPauseInteraction,
                        )
                        .then(
                            if (playPausePressed || increaseContrast) {
                                Modifier.thinOverlayFill(
                                    shape = CircleShape,
                                    pressed = playPausePressed,
                                    forceDarkGlass = true,
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clip(CircleShape)
                        .clickable(
                            enabled = interactive,
                            role = Role.Button,
                            interactionSource = playPauseInteraction,
                            indication = null,
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onTogglePlayPause()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) {
                                liquidText("暂停", "Pause")
                            } else {
                                liquidText("播放", "Play")
                            },
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                val nextInteraction = remember { MutableInteractionSource() }
                val nextPressed by nextInteraction.collectIsPressedAsState()
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .liquidTouchFeedback(
                            enabled = interactive && state.hasNext,
                            expandScale = 1.06f,
                            interactionSource = nextInteraction,
                        )
                        .then(
                            if ((nextPressed && state.hasNext) || increaseContrast) {
                                Modifier.thinOverlayFill(
                                    shape = CircleShape,
                                    pressed = nextPressed && state.hasNext,
                                    forceDarkGlass = true,
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clip(CircleShape)
                        .clickable(
                            enabled = interactive && state.hasNext,
                            role = Role.Button,
                            interactionSource = nextInteraction,
                            indication = null,
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onNextVideo()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = liquidText("下一集", "Next"),
                        tint = Color.White.copy(alpha = if (state.hasNext) 0.96f else 0.32f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .fillMaxHeight(0.54f)
                    .background(Color.White.copy(alpha = dividerAlpha)),
            )

            // 右侧：快速截图（对称平衡左栏宽度）
            Box(
                modifier = Modifier.width(56.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                PlayerHudInnerIconButton(
                    icon = Icons.Rounded.CameraAlt,
                    contentDescription = liquidText("快速截图", "Capture Screenshot"),
                    enabled = interactive,
                    buttonSize = 42.dp,
                    iconSize = 20.dp,
                    onClick = {
                        callbacks.onInteractionTick()
                        callbacks.onCaptureScreenshot()
                    },
                )
            }
        }
    }
}

/**
 * 播放进度条（Lift-to-Glass 透明折射透镜）与等宽时间戳复用块：
 * 供底部共面播控舱与隐藏态横滑瞬态进度胶囊共用。
 */
@Composable
private fun PlayerProgressBarSection(
    state: PlayerHudUiState,
    displayPositionMs: Long,
    durationMs: Long,
    sliderFraction: Float,
    isGestureSeeking: Boolean,
    bufferedFraction: Float?,
    abMarkerFractions: List<Float>,
    interactive: Boolean,
    increaseContrast: Boolean,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    onAbBadgeClick: (() -> Unit)? = null,
    onTimerBadgeClick: (() -> Unit)? = null,
) {
    LiquidGlassSlider(
        value = sliderFraction,
        onValueChange = onSliderChange,
        onValueChangeFinished = onSliderChangeFinished,
        bufferedFraction = bufferedFraction,
        markerFractions = abMarkerFractions,
        interactive = interactive,
        isExternallyDragging = isGestureSeeking,
        forceDarkGlass = true,
        trackHeight = 5.dp,
        thumbSize = 18.dp,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatDurationMs(displayPositionMs),
            color = Color.White.copy(alpha = if (increaseContrast) 0.98f else 0.90f),
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
        if (state.abRepeatStartMs != null) {
            Spacer(modifier = Modifier.width(8.dp))
            val abText = if (state.abRepeatEndMs != null) "A-B 循环" else "已设 A 点"
            val badgeMod = if (interactive && onAbBadgeClick != null) {
                Modifier
                    .clip(ContinuousCapsuleShape)
                    .clickable(onClick = onAbBadgeClick)
            } else {
                Modifier
            }
            LiquidGlassPillBadge(
                text = abText,
                tintColor = Color(0xFFF59E0B),
                contentColor = Color(0xFFFDE68A),
                forceDarkGlass = true,
                modifier = badgeMod,
            )
        }
        if (state.sleepTimerMode != SleepTimerMode.Off) {
            Spacer(modifier = Modifier.width(6.dp))
            val timerText = if (state.sleepTimerMode == SleepTimerMode.EndOfCurrentVideo) {
                liquidText("播完即停", "Stop at end")
            } else {
                formatDurationMs(state.sleepTimerRemainingMs)
            }
            val badgeMod = if (interactive && onTimerBadgeClick != null) {
                Modifier
                    .clip(ContinuousCapsuleShape)
                    .clickable(onClick = onTimerBadgeClick)
            } else {
                Modifier
            }
            LiquidGlassPillBadge(
                text = timerText,
                tintColor = Color(0xFF38BDF8),
                contentColor = Color(0xFFBAE6FD),
                forceDarkGlass = true,
                modifier = badgeMod,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        val rightTimeText = if (state.showRemainingTime && durationMs > 0L) {
            "-${formatDurationMs((durationMs - displayPositionMs).coerceAtLeast(0L))}"
        } else {
            formatDurationMs(durationMs)
        }
        Text(
            text = rightTimeText,
            color = Color.White.copy(alpha = if (increaseContrast) 0.96f else 0.84f),
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

/**
 * 控制栏隐藏期间横向滑动调进度浮现的极简 `Clear` 瞬态进度胶囊（仅局部光晕，零全屏压暗纱罩）。
 */
@Composable
private fun PlayerTransientSeekBarPanel(
    state: PlayerHudUiState,
    isLandscape: Boolean,
    reveal: Float,
    reduceMotion: Boolean,
    increaseContrast: Boolean,
    displayPositionMs: Long,
    durationMs: Long,
    sliderFraction: Float,
    isGestureSeeking: Boolean,
    bufferedFraction: Float?,
    abMarkerFractions: List<Float>,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val panelShape = remember { ContinuousRoundedCornerShape(22.dp) }
    val contentAlpha = easeOutCubic(reveal)
    val scale = opticalScale(reveal, reduceMotion)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.displayCutout
                    .union(WindowInsets.navigationBars)
                    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            )
            .padding(
                start = 14.dp,
                end = 14.dp,
                bottom = if (isLandscape) 10.dp else 14.dp,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .liquidGlass(
                    shape = panelShape,
                    backdrop = backdrop,
                    forceDarkGlass = true,
                    variant = LiquidGlassVariant.Clear,
                    opticalReveal = reveal,
                    layerBlock = {
                        scaleX = scale
                        scaleY = scale
                    },
                )
                .clip(panelShape)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .graphicsLayer { alpha = contentAlpha },
        ) {
            PlayerProgressBarSection(
                state = state,
                displayPositionMs = displayPositionMs,
                durationMs = durationMs,
                sliderFraction = sliderFraction,
                isGestureSeeking = isGestureSeeking,
                bufferedFraction = bufferedFraction,
                abMarkerFractions = abMarkerFractions,
                interactive = false,
                increaseContrast = increaseContrast,
                onSliderChange = {},
                onSliderChangeFinished = {},
            )
        }
    }
}

/**
 * 底部共面向上展开的 `RegularThick` 抽屉内容体：
 * - 顶部抓手与标题栏支持 **1:1 跟手纵向拖拽伸缩与向上超拉橡皮筋回弹（`+24.dp`）**，松手按速度与位置弹簧落位或收起；
 * - 内部所有操作项严格使用 `thinOverlayFill` / `useThinOverlayOnly = true`，零二层玻璃嵌套。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoplanarToolDrawerBody(
    panel: PlayerToolPanel,
    state: PlayerHudUiState,
    callbacks: PlayerHudCallbacks,
    maxBodyHeight: Dp,
    overshootStretchPx: Float,
    onHeaderDragStart: () -> Unit,
    onHeaderDragDelta: (Float) -> Unit,
    onHeaderDragEnd: (velocityYPxPerSec: Float) -> Unit,
    onCollapse: () -> Unit,
) {
    val currentOnStart by rememberUpdatedState(onHeaderDragStart)
    val currentOnDelta by rememberUpdatedState(onHeaderDragDelta)
    val currentOnEnd by rememberUpdatedState(onHeaderDragEnd)
    val touchSlop = LocalViewConfiguration.current.touchSlop
    var headerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // 抽屉顶部 1:1 弹性拖拽抓手与收起箭头标题栏（基于屏幕根坐标解算位移与速度，彻底避免抽屉跟随移动引发局部坐标反馈抖动）
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { headerCoords = it }
            .pointerInput(panel, touchSlop) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val coords = headerCoords
                    val startRoot = if (coords != null && coords.isAttached) {
                        coords.localToRoot(down.position)
                    } else {
                        down.position
                    }
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, startRoot)

                    var isHeaderDragging = false
                    var lastRootY = startRoot.y

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            val liveCoords = headerCoords
                            val currentRoot = if (liveCoords != null && liveCoords.isAttached) {
                                liveCoords.localToRoot(change.position)
                            } else {
                                change.position
                            }

                            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                if (isHeaderDragging) {
                                    change.consume()
                                    val vy = velocityTracker.calculateVelocity().y
                                    isHeaderDragging = false
                                    currentOnEnd(vy)
                                }
                                break
                            }

                            velocityTracker.addPosition(change.uptimeMillis, currentRoot)

                            if (!isHeaderDragging) {
                                val totalDx = currentRoot.x - startRoot.x
                                val totalDy = currentRoot.y - startRoot.y
                                if (abs(totalDy) > touchSlop && abs(totalDy) >= abs(totalDx)) {
                                    isHeaderDragging = true
                                    lastRootY = currentRoot.y
                                    currentOnStart()
                                    val initialDelta = if (totalDy > 0f) {
                                        totalDy - touchSlop
                                    } else {
                                        totalDy + touchSlop
                                    }
                                    if (abs(initialDelta) > 0.1f) {
                                        currentOnDelta(initialDelta)
                                    }
                                    change.consume()
                                }
                            } else {
                                val dyRoot = currentRoot.y - lastRootY
                                lastRootY = currentRoot.y
                                change.consume()
                                if (abs(dyRoot) > 0.1f) {
                                    currentOnDelta(dyRoot)
                                }
                            }
                        }
                    } finally {
                        if (isHeaderDragging) {
                            currentOnEnd(0f)
                        }
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(ContinuousCapsuleShape)
                .background(Color.White.copy(alpha = 0.32f)),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val panelTitle = when (panel) {
                PlayerToolPanel.Speed -> liquidText("播放倍速 (0.25x - 4.0x)", "Playback Speed")
                PlayerToolPanel.AspectRatio -> liquidText("画面比例、缩放与镜像", "Aspect Ratio & Mirror")
                PlayerToolPanel.AbRepeat -> liquidText("AB 区间循环复读", "A-B Repeat")
                PlayerToolPanel.SleepTimer -> liquidText("睡眠定时器", "Sleep Timer")
                PlayerToolPanel.Tracks -> liquidText("音轨与字幕", "Audio & Subtitles")
                PlayerToolPanel.AudioFx -> liquidText("均衡器与音效", "Equalizer & Audio Effects")
                PlayerToolPanel.None -> ""
            }
            Text(
                text = panelTitle,
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            PlayerHudInnerIconButton(
                icon = Icons.Rounded.ExpandMore,
                contentDescription = liquidText("收起面板", "Collapse Panel"),
                buttonSize = 34.dp,
                iconSize = 21.dp,
                onClick = onCollapse,
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxBodyHeight)
            .graphicsLayer {
                // 向上超拉触发橡皮筋弹性拉伸时，抽屉主体呈现柔和的胶体跟手拉伸位移
                translationY = overshootStretchPx * 0.32f
            }
            .verticalScroll(rememberScrollState()),
    ) {
        when (panel) {
            PlayerToolPanel.Speed -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = String.format(Locale.US, "当前倍速：%.2fx", state.playbackSpeed),
                        color = Color.White.copy(alpha = 0.88f),
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (abs(state.playbackSpeed - 1.0f) >= 0.03f) {
                        LiquidCapsuleButton(
                            text = liquidText("恢复 1.0x", "Reset 1.0x"),
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onChangePlaybackSpeed(1.0f)
                            },
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                    }
                }
                LiquidGlassSlider(
                    value = state.playbackSpeed,
                    valueRange = 0.25f..4.0f,
                    onValueChange = { raw ->
                        val snapped = (raw * 20f).roundToInt() / 20f
                        callbacks.onInteractionTick()
                        callbacks.onChangePlaybackSpeed(snapped.coerceIn(0.25f, 4.0f))
                    },
                    forceDarkGlass = true,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { speed ->
                        LiquidCapsuleButton(
                            text = formatCompactSpeed(speed),
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onChangePlaybackSpeed(speed)
                            },
                            emphasized = abs(state.playbackSpeed - speed) < 0.03f,
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                    }
                }
            }

            PlayerToolPanel.AspectRatio -> {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AspectRatioMode.entries.forEach { mode ->
                        LiquidCapsuleButton(
                            text = aspectRatioFullLabel(mode),
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onChangeAspectRatio(mode)
                            },
                            emphasized = state.aspectRatioMode == mode,
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = true)
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flip,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = liquidText("画面水平镜像翻转", "Horizontal Mirror"),
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassSwitch(
                        checked = state.isMirrored,
                        onCheckedChange = {
                            callbacks.onInteractionTick()
                            callbacks.onToggleMirror()
                        },
                        forceDarkGlass = true,
                    )
                }
                if (abs(state.zoomScale - 1f) > 0.005f) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = liquidText(
                                "当前双指缩放：${(state.zoomScale * 100).roundToInt()}%",
                                "Zoom: ${(state.zoomScale * 100).roundToInt()}%",
                            ),
                            color = Color.White.copy(alpha = 0.84f),
                            style = TextStyle(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f),
                        )
                        LiquidCapsuleButton(
                            text = liquidText("重置缩放", "Reset Zoom"),
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onResetZoom()
                            },
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                    }
                }
            }

            PlayerToolPanel.AbRepeat -> {
                val aLabel = state.abRepeatStartMs?.let { formatDurationMs(it) } ?: liquidText("未设置", "Not set")
                val bLabel = state.abRepeatEndMs?.let { formatDurationMs(it) } ?: liquidText("未设置", "Not set")
                Text(
                    text = "A 点：$aLabel    |    B 点：$bLabel",
                    color = Color.White.copy(alpha = 0.88f),
                    style = TextStyle(fontSize = 13.5.sp, fontFeatureSettings = "tnum"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidCapsuleButton(
                        text = liquidText("将当前时刻设为 A 点", "Set Point A"),
                        onClick = {
                            callbacks.onInteractionTick()
                            callbacks.onSetAbPointA()
                        },
                        emphasized = state.abRepeatStartMs == null,
                        forceDarkGlass = true,
                        useThinOverlayOnly = true,
                    )
                    LiquidCapsuleButton(
                        text = liquidText("将当前时刻设为 B 点", "Set Point B"),
                        onClick = {
                            callbacks.onInteractionTick()
                            callbacks.onSetAbPointB()
                        },
                        enabled = state.abRepeatStartMs != null,
                        emphasized = state.abRepeatStartMs != null && state.abRepeatEndMs == null,
                        forceDarkGlass = true,
                        useThinOverlayOnly = true,
                    )
                    if (state.abRepeatStartMs != null) {
                        LiquidCapsuleButton(
                            text = liquidText("清除 AB 循环", "Clear A-B"),
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onClearAbRepeat()
                            },
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                    }
                }
            }

            PlayerToolPanel.SleepTimer -> {
                if (state.sleepTimerMode != SleepTimerMode.Off) {
                    val activeStatus = if (state.sleepTimerMode == SleepTimerMode.EndOfCurrentVideo) {
                        liquidText("当前生效：播完当前视频后自动停止", "Active: Stop after current video")
                    } else {
                        liquidText(
                            "倒计时剩余：${formatDurationMs(state.sleepTimerRemainingMs)}",
                            "Remaining: ${formatDurationMs(state.sleepTimerRemainingMs)}",
                        )
                    }
                    Text(
                        text = activeStatus,
                        color = Color(0xFF7DD3FC),
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidCapsuleButton(
                        text = liquidText("关闭", "Off"),
                        onClick = {
                            callbacks.onInteractionTick()
                            callbacks.onSelectSleepTimer(SleepTimerMode.Off, 0)
                        },
                        emphasized = state.sleepTimerMode == SleepTimerMode.Off,
                        forceDarkGlass = true,
                        useThinOverlayOnly = true,
                    )
                    listOf(15, 30, 45, 60, 90).forEach { mins ->
                        LiquidCapsuleButton(
                            text = liquidText("${mins} 分钟", "${mins}m"),
                            onClick = {
                                callbacks.onInteractionTick()
                                callbacks.onSelectSleepTimer(SleepTimerMode.Minutes, mins)
                            },
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                    }
                    LiquidCapsuleButton(
                        text = liquidText("播完当前视频后停止", "Stop After Current Video"),
                        onClick = {
                            callbacks.onInteractionTick()
                            callbacks.onSelectSleepTimer(SleepTimerMode.EndOfCurrentVideo, 0)
                        },
                        emphasized = state.sleepTimerMode == SleepTimerMode.EndOfCurrentVideo,
                        forceDarkGlass = true,
                        useThinOverlayOnly = true,
                    )
                }
            }

            PlayerToolPanel.Tracks -> {
                Text(
                    text = liquidText("音轨选择", "Audio Tracks"),
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (state.audioTracks.isEmpty()) {
                    Text(
                        text = liquidText("仅包含默认音轨", "Default audio track only"),
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 13.sp,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.audioTracks.forEach { track ->
                            ThinOverlaySelectableTrackRow(
                                label = track.label,
                                selected = track.isSelected,
                                onClick = {
                                    callbacks.onInteractionTick()
                                    callbacks.onSelectAudioTrack(track.id)
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = true)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = liquidText("显示字幕", "Enable Subtitles"),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassSwitch(
                        checked = state.subtitlesEnabled,
                        onCheckedChange = { enabled ->
                            callbacks.onInteractionTick()
                            callbacks.onToggleSubtitles(enabled)
                        },
                        forceDarkGlass = true,
                    )
                }
                if (state.subtitleTracks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.subtitleTracks.forEach { track ->
                            ThinOverlaySelectableTrackRow(
                                label = if (track.isExternal) "${track.label}（外挂）" else track.label,
                                selected = track.isSelected,
                                onClick = {
                                    callbacks.onInteractionTick()
                                    callbacks.onSelectSubtitleTrack(track.id)
                                },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidCapsuleButton(
                        text = liquidText("导入本地字幕 (.srt/.ass/.vtt)", "Import Subtitle"),
                        onClick = {
                            onCollapse()
                            callbacks.onImportExternalSubtitle()
                        },
                        forceDarkGlass = true,
                        useThinOverlayOnly = true,
                    )
                    LiquidCapsuleButton(
                        text = liquidText("字幕样式与时间同步", "Subtitle Style & Sync"),
                        onClick = {
                            onCollapse()
                            callbacks.onOpenSubtitleStyleSheet()
                        },
                        emphasized = true,
                        forceDarkGlass = true,
                        useThinOverlayOnly = true,
                    )
                }
            }

            PlayerToolPanel.AudioFx -> {
                AudioEffectPanelBody(
                    audioEffect = state.audioEffect,
                    onToggleEnabled = { enabled ->
                        callbacks.onInteractionTick()
                        callbacks.onToggleAudioEffect(enabled)
                    },
                    onSelectPreset = { idx ->
                        callbacks.onInteractionTick()
                        callbacks.onSelectAudioPreset(idx)
                    },
                    onChangeBand = { bandIdx, db ->
                        callbacks.onInteractionTick()
                        callbacks.onChangeAudioBandLevel(bandIdx, db)
                    },
                    onChangeBass = { bass ->
                        callbacks.onInteractionTick()
                        callbacks.onChangeBassBoost(bass)
                    },
                    onChangeVirtualizer = { virt ->
                        callbacks.onInteractionTick()
                        callbacks.onChangeVirtualizer(virt)
                    },
                )
            }

            PlayerToolPanel.None -> Unit
        }
    }
}

/**
 * 抽屉内音轨/字幕单选行：使用 `thinOverlayFill` 零嵌套折射填充底衬。
 */
@Composable
private fun ThinOverlaySelectableTrackRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val rowShape = remember { ContinuousRoundedCornerShape(12.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .thinOverlayFill(
                shape = rowShape,
                selected = selected,
                pressed = pressed,
                forceDarkGlass = true,
            )
            .clip(rowShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        LiquidGlassRadioIndicator(selected = selected, forceDarkGlass = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioEffectPanelBody(
    audioEffect: AudioEffectUi,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onChangeBand: (Int, Float) -> Unit,
    onChangeBass: (Int) -> Unit,
    onChangeVirtualizer: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = liquidText("启用均衡器与音效增强", "Enable Audio Effects"),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        LiquidGlassSwitch(
            checked = audioEffect.enabled,
            onCheckedChange = onToggleEnabled,
            enabled = audioEffect.equalizerSupported,
            forceDarkGlass = true,
        )
    }

    if (!audioEffect.equalizerSupported) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = liquidText("当前设备音频驱动不支持原生硬件均衡器", "Hardware equalizer not supported on this device"),
            color = Color(0xFFFCA5A5),
            fontSize = 12.5.sp,
        )
        return
    }

    Spacer(modifier = Modifier.height(10.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        audioEffect.presetNames.forEachIndexed { idx, name ->
            LiquidCapsuleButton(
                text = name,
                onClick = { onSelectPreset(idx) },
                enabled = audioEffect.enabled,
                emphasized = idx == audioEffect.presetIndex,
                forceDarkGlass = true,
                useThinOverlayOnly = true,
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    audioEffect.bandLabels.forEachIndexed { index, label ->
        val db = audioEffect.bandLevelsDb.getOrElse(index) { 0f }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 12.sp,
                modifier = Modifier.width(50.dp),
            )
            LiquidGlassSlider(
                value = db,
                valueRange = audioEffect.minBandLevelDb..audioEffect.maxBandLevelDb,
                onValueChange = { onChangeBand(index, it) },
                enabled = audioEffect.enabled,
                forceDarkGlass = true,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = String.format(Locale.US, "%+.0fdB", db),
                color = Color.White.copy(alpha = 0.82f),
                style = TextStyle(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                textAlign = TextAlign.End,
                modifier = Modifier.width(46.dp),
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = true)
    Spacer(modifier = Modifier.height(8.dp))

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = liquidText("低音增强", "Bass"),
            color = Color.White.copy(alpha = 0.86f),
            fontSize = 12.5.sp,
            modifier = Modifier.width(64.dp),
        )
        LiquidGlassSlider(
            value = audioEffect.bassBoostStrength.toFloat(),
            valueRange = 0f..1000f,
            onValueChange = { onChangeBass(it.roundToInt()) },
            enabled = audioEffect.enabled,
            forceDarkGlass = true,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${audioEffect.bassBoostStrength / 10}%",
            color = Color.White.copy(alpha = 0.82f),
            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = liquidText("环绕虚拟", "Surround"),
            color = Color.White.copy(alpha = 0.86f),
            fontSize = 12.5.sp,
            modifier = Modifier.width(64.dp),
        )
        LiquidGlassSlider(
            value = audioEffect.virtualizerStrength.toFloat(),
            valueRange = 0f..1000f,
            onValueChange = { onChangeVirtualizer(it.roundToInt()) },
            enabled = audioEffect.enabled,
            forceDarkGlass = true,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${audioEffect.virtualizerStrength / 10}%",
            color = Color.White.copy(alpha = 0.82f),
            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
    }
}

/**
 * 悬浮玻璃胶囊内部的无嵌套图标按钮（仅在激活、按压或高对比度模式下叠加 `thinOverlayFill`）。
 */
@Composable
private fun PlayerHudInnerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
    activeTint: Color = Color(0xFF7DD3FC),
    buttonSize: Dp = 38.dp,
    iconSize: Dp = 21.dp,
) {
    val increaseContrast = LocalLiquidAccessibility.current.increaseContrast
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val tintColor = if (active) activeTint else Color.White.copy(alpha = 0.94f)
    val showThinFill = active || pressed || increaseContrast

    Box(
        modifier = Modifier
            .size(buttonSize)
            .liquidTouchFeedback(
                enabled = enabled,
                expandScale = 1.06f,
                interactionSource = interactionSource,
            )
            .then(
                if (showThinFill) {
                    Modifier.thinOverlayFill(
                        shape = CircleShape,
                        selected = active,
                        pressed = pressed,
                        forceDarkGlass = true,
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tintColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * 悬浮玻璃胶囊内部的无嵌套文字快捷胶囊（用于倍速如 `1x`/`1.5x` 与 `A-B` 复读入口）。
 */
@Composable
private fun PlayerHudInnerTextChip(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
    activeTint: Color = Color(0xFF7DD3FC),
    buttonHeight: Dp = 38.dp,
) {
    val increaseContrast = LocalLiquidAccessibility.current.increaseContrast
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val contentColor = if (active) activeTint else Color.White.copy(alpha = 0.94f)
    val showThinFill = active || pressed || increaseContrast

    Box(
        modifier = Modifier
            .height(buttonHeight)
            .liquidTouchFeedback(
                enabled = enabled,
                expandScale = 1.06f,
                interactionSource = interactionSource,
            )
            .then(
                if (showThinFill) {
                    Modifier.thinOverlayFill(
                        shape = ContinuousCapsuleShape,
                        selected = active,
                        pressed = pressed,
                        forceDarkGlass = true,
                    )
                } else {
                    Modifier
                }
            )
            .clip(ContinuousCapsuleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            style = TextStyle(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
    }
}

private fun formatCompactSpeed(speed: Float): String {
    val rounded = (speed * 100f).roundToInt() / 100f
    return when {
        abs(rounded - rounded.roundToInt()) < 0.01f -> "${rounded.roundToInt()}x"
        abs(rounded * 10f - (rounded * 10f).roundToInt()) < 0.01f -> String.format(Locale.US, "%.1fx", rounded)
        else -> String.format(Locale.US, "%.2fx", rounded)
    }
}

/**
 * 顶部 `Clear` 光学显影手势提示胶囊（仅局部柔光晕，零全屏压暗纱罩）。
 */
@Composable
private fun PlayerGestureHintCapsule(
    hint: PlayerGestureHintUi,
    reveal: Float,
    reduceMotion: Boolean,
    backdrop: Backdrop,
) {
    val contentAlpha = easeOutCubic(reveal)
    val scale = opticalScale(reveal, reduceMotion)

    Row(
        modifier = Modifier
            .liquidGlass(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                forceDarkGlass = true,
                variant = LiquidGlassVariant.Clear,
                opticalReveal = reveal,
                layerBlock = {
                    scaleX = scale
                    scaleY = scale
                },
            )
            .clip(ContinuousCapsuleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .graphicsLayer { alpha = contentAlpha },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (hint) {
            is PlayerGestureHintUi.Brightness -> {
                Icon(
                    imageVector = Icons.Rounded.Brightness6,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                LiquidGlassProgressBar(
                    progress = hint.percent / 100f,
                    fillColor = Color.White,
                    modifier = Modifier.width(96.dp),
                )
                Text(
                    text = "${hint.percent}%",
                    color = Color.White,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.widthIn(min = 38.dp),
                )
            }

            is PlayerGestureHintUi.Volume -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                LiquidGlassProgressBar(
                    progress = hint.percent / 100f,
                    fillColor = Color.White,
                    modifier = Modifier.width(96.dp),
                )
                Text(
                    text = "${hint.percent}%",
                    color = Color.White,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.widthIn(min = 38.dp),
                )
            }

            is PlayerGestureHintUi.SeekDelta -> {
                val minContentWidth = if (hint.durationMs >= 3_600_000L) 156.dp else 136.dp
                Column(
                    modifier = Modifier.widthIn(min = minContentWidth),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formatDeltaMs(hint.deltaMs),
                        color = Color.White,
                        style = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = "${formatDurationMs(hint.targetPositionMs)} / ${formatDurationMs(hint.durationMs)}",
                        color = Color.White.copy(alpha = 0.82f),
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            is PlayerGestureHintUi.Speed2x -> {
                val speedText = String.format(Locale.US, "%.1fx", hint.speed)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (hint.isLockReady) Icons.Rounded.Lock else Icons.Rounded.FastForward,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(if (hint.isLockReady) 18.dp else 20.dp),
                        )
                        Text(
                            text = if (hint.isLockReady) {
                                liquidText("松手锁定 $speedText", "Release to lock $speedText")
                            } else {
                                liquidText("$speedText 快进中", "$speedText Speed")
                            },
                            color = if (hint.isLockReady) Color(0xFFFDE68A) else Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!hint.isLockReady) {
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f + 0.35f * hint.dragProgress.coerceIn(0f, 1f)),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Text(
                            text = if (hint.isLockReady) {
                                liquidText("上滑取消锁定", "Swipe up to cancel")
                            } else {
                                liquidText("下滑锁定倍速", "Swipe down to lock")
                            },
                            color = Color.White.copy(
                                alpha = if (hint.isLockReady) {
                                    0.82f
                                } else {
                                    0.72f + 0.26f * hint.dragProgress.coerceIn(0f, 1f)
                                },
                            ),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            is PlayerGestureHintUi.SpeedLocked -> {
                val speedText = String.format(Locale.US, "%.1fx", hint.speed)
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = liquidText("已锁定 $speedText 倍速", "Locked at $speedText"),
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            is PlayerGestureHintUi.SpeedUnlocked -> {
                val restoredText = formatCompactSpeed(hint.restoredSpeed)
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = Color(0xFF7DD3FC),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = liquidText("已解除锁定 · 恢复 $restoredText", "Unlocked · $restoredText"),
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            is PlayerGestureHintUi.AbPoint -> {
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = hint.label,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            is PlayerGestureHintUi.ZoomScale -> {
                Icon(
                    imageVector = Icons.Rounded.ZoomIn,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "${(hint.scale * 100).roundToInt()}%",
                    color = Color.White,
                    style = TextStyle(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.widthIn(min = 48.dp),
                )
            }

            is PlayerGestureHintUi.StatusNotice -> {
                StatusNoticeIcon(icon = hint.icon)
                Text(
                    text = hint.text,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            is PlayerGestureHintUi.Message -> {
                Text(
                    text = hint.text,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            PlayerGestureHintUi.None -> Unit
        }
    }
}

/**
 * 顶部状态提示胶囊内的白色小图标（硬/软解采用与顶栏一致的紧凑 `HW` / `SW` 徽标）。
 */
@Composable
private fun StatusNoticeIcon(icon: PlayerStatusHintIcon) {
    when (icon) {
        PlayerStatusHintIcon.RepeatOne -> Icon(
            imageVector = Icons.Rounded.RepeatOne,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        PlayerStatusHintIcon.Repeat -> Icon(
            imageVector = Icons.Rounded.Repeat,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        PlayerStatusHintIcon.DecoderSoftware,
        PlayerStatusHintIcon.DecoderHardware,
        -> Box(
            modifier = Modifier
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.85f),
                    shape = ContinuousRoundedCornerShape(4.5.dp),
                )
                .padding(horizontal = 4.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (icon == PlayerStatusHintIcon.DecoderSoftware) "SW" else "HW",
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
        PlayerStatusHintIcon.Mirror -> Icon(
            imageVector = Icons.Rounded.Flip,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        PlayerStatusHintIcon.Orientation -> Icon(
            imageVector = Icons.Rounded.ScreenRotation,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        PlayerStatusHintIcon.SleepTimer -> Icon(
            imageVector = Icons.Rounded.Bedtime,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * 长按锁定 2x 倍速后的顶部快捷解锁 `Clear` 胶囊（随控制浮层光学显影/消融，支持流体触控反馈）。
 */
@Composable
private fun LockedSpeedBannerCapsule(
    lockedSpeed: Float,
    restoreSpeed: Float,
    reveal: Float,
    reduceMotion: Boolean,
    backdrop: Backdrop,
    onUnlockClick: () -> Unit,
) {
    val lockedLabel = String.format(Locale.US, "%.1fx", lockedSpeed)
    val restoreLabel = formatCompactSpeed(restoreSpeed)
    val interactionSource = remember { MutableInteractionSource() }
    val contentAlpha = easeOutCubic(reveal)
    val scale = opticalScale(reveal, reduceMotion)

    Row(
        modifier = Modifier
            .liquidTouchFeedback(
                enabled = reveal > 0.2f,
                expandScale = 1.06f,
                interactionSource = interactionSource,
            )
            .liquidGlass(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                forceDarkGlass = true,
                variant = LiquidGlassVariant.Clear,
                opticalReveal = reveal,
                layerBlock = {
                    scaleX = scale
                    scaleY = scale
                },
            )
            .clip(ContinuousCapsuleShape)
            .clickable(
                enabled = reveal > 0.2f,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onUnlockClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .graphicsLayer { alpha = contentAlpha },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = Color(0xFFFBBF24),
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = liquidText("已锁定 $lockedLabel", "Locked $lockedLabel"),
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(12.dp)
                .background(Color.White.copy(alpha = 0.28f)),
        )
        Text(
            text = liquidText("恢复 $restoreLabel", "Reset $restoreLabel"),
            color = Color(0xFF7DD3FC),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun aspectRatioFullLabel(mode: AspectRatioMode): String = when (mode) {
    AspectRatioMode.Fit -> liquidText("适应屏幕", "Fit Screen")
    AspectRatioMode.Fill -> liquidText("裁切填充", "Crop Fill")
    AspectRatioMode.Stretch -> liquidText("全屏拉伸", "Stretch")
    AspectRatioMode.Original -> liquidText("原始尺寸", "Original")
    AspectRatioMode.Ratio16x9 -> "16:9"
    AspectRatioMode.Ratio4x3 -> "4:3"
}
