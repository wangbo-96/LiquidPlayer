package com.github.wangbo96.liquidplayer.design.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.VolumeUp
import com.github.wangbo96.liquidplayer.design.icons.rounded.AspectRatio
import com.github.wangbo96.liquidplayer.design.icons.rounded.BatteryChargingFull
import com.github.wangbo96.liquidplayer.design.icons.rounded.BatteryStd
import com.github.wangbo96.liquidplayer.design.icons.rounded.Bedtime
import com.github.wangbo96.liquidplayer.design.icons.rounded.Brightness6
import com.github.wangbo96.liquidplayer.design.icons.rounded.Cast
import com.github.wangbo96.liquidplayer.design.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import com.github.wangbo96.liquidplayer.design.icons.rounded.Equalizer
import com.github.wangbo96.liquidplayer.design.icons.rounded.ExpandMore
import com.github.wangbo96.liquidplayer.design.icons.rounded.FastForward
import com.github.wangbo96.liquidplayer.design.icons.rounded.Flip
import com.github.wangbo96.liquidplayer.design.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import com.github.wangbo96.liquidplayer.design.icons.rounded.LockOpen
import com.github.wangbo96.liquidplayer.design.icons.rounded.Pause
import com.github.wangbo96.liquidplayer.design.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import com.github.wangbo96.liquidplayer.design.icons.rounded.Repeat
import com.github.wangbo96.liquidplayer.design.icons.rounded.RepeatOne
import com.github.wangbo96.liquidplayer.design.icons.rounded.ScreenRotation
import com.github.wangbo96.liquidplayer.design.icons.rounded.SkipNext
import com.github.wangbo96.liquidplayer.design.icons.rounded.SkipPrevious
import com.github.wangbo96.liquidplayer.design.icons.rounded.Subtitles
import com.github.wangbo96.liquidplayer.design.icons.rounded.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassPillBadge
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassRadioIndicator
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSlider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSwitch
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.components.LiquidModalGlassPanel
import com.github.wangbo96.liquidplayer.design.components.liquidPressHighlight
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.model.AspectRatioMode
import com.github.wangbo96.liquidplayer.design.model.AudioEffectUi
import com.github.wangbo96.liquidplayer.design.model.DecoderMode
import com.github.wangbo96.liquidplayer.design.model.PlayerGestureHintUi
import com.github.wangbo96.liquidplayer.design.model.PlayerHudUiState
import com.github.wangbo96.liquidplayer.design.model.SleepTimerMode
import com.github.wangbo96.liquidplayer.design.model.formatDeltaMs
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 播放页底部展开的高级控制面板枚举。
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
)

/**
 * 全屏液态玻璃视频控制浮层（Player HUD）：
 * - 参考 Arc Player 极简通透播放布局并融合暗晶液态玻璃材质（`forceDarkGlass = true` + [LiquidGlassSpecs.PlayerHud]）；
 * - 顶部返回键与文件名（含可选时钟/电量/投屏状态）收拢于同一块暗晶玻璃面板，右上竖排工具含软硬解切换（横屏自动合并单行），严格避开挖孔屏与状态栏安全区；
 * - 画面中央保持纯净无按钮遮挡；底部快捷图标、全宽进度条与主控按钮统一收拢在一块暗晶液态玻璃面板中；
 * - 控制栏隐藏状态下横向滑动调节进度时，底部临时浮现紧凑玻璃进度条并在滑动结束后自动隐藏。
 */
@Composable
fun PlayerHudOverlay(
    state: PlayerHudUiState,
    callbacks: PlayerHudCallbacks,
    modifier: Modifier = Modifier,
    playerBackdrop: Backdrop = LocalContentBackdrop.current,
) {
    var activePanel by remember { mutableStateOf(PlayerToolPanel.None) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubStartPositionMs by remember { mutableLongStateOf(0L) }
    var scrubbingFraction by remember { mutableFloatStateOf(0f) }

    // 屏幕横向滑动调节进度时，底部进度条与左右时间戳需实时跟随手势预览值，避免松手才跳变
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
    // 本地视频播放器的 ExoPlayer bufferedPosition 仅反映内存 15-30s 预读区而非网络缓冲，
    // 拖动进度条时会停留在旧缓冲位置或超出圆点右侧，因此本地播放进度条不额外绘制缓冲段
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

    // 沉浸全屏隐藏系统栏时 statusBars / navigationBars 会归零，需并集 displayCutout 避让竖屏顶部与横屏侧边挖孔
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val density = LocalDensity.current
    val topSafeInsets = WindowInsets.displayCutout.union(WindowInsets.statusBars)
    val bottomSafeInsets = WindowInsets.displayCutout.union(WindowInsets.navigationBars)
    val fullSafeInsets = WindowInsets.displayCutout.union(WindowInsets.systemBars)
    val topSafeInsetDp = with(density) { topSafeInsets.getTop(density).toDp() }
    val bottomSafeInsetDp = with(density) { bottomSafeInsets.getBottom(density).toDp() }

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

    Box(modifier = modifier.fillMaxSize()) {
        // 1. 可上下直接拖拽位置的自定义字幕渲染层（锁屏时禁止拖拽但保持显示）
        if (state.subtitlesEnabled && state.currentSubtitleText.isNotBlank()) {
            DraggableSubtitleOverlay(
                text = state.currentSubtitleText,
                style = state.subtitleStyle,
                dragEnabled = !state.isScreenLocked,
                onPositionChangeFinished = callbacks.onSubtitlePositionDragFinished,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 2. 屏幕锁定模式：隐藏全部控制条，仅在点按屏幕唤醒时展示一枚暗晶解锁玻璃球
        if (state.isScreenLocked) {
            AnimatedVisibility(
                visible = state.controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(bottomSafeInsets.only(WindowInsetsSides.Start))
                    .padding(start = 20.dp),
            ) {
                LiquidIconButton(
                    icon = Icons.Rounded.Lock,
                    contentDescription = liquidText("解除防误触锁屏", "Unlock Screen"),
                    onClick = {
                        callbacks.onInteractionTick()
                        callbacks.onToggleScreenLock()
                    },
                    size = 48.dp,
                    iconSize = 22.dp,
                    tint = Color.White,
                    forceDarkGlass = true,
                    backdrop = playerBackdrop,
                    spec = LiquidGlassSpecs.PlayerHud,
                )
            }
        } else {
            // 3. 顶栏与底栏控制组（中央画面完全留白无按钮遮挡）
            AnimatedVisibility(
                visible = state.controlsVisible && activePanel == PlayerToolPanel.None,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // 顶部轻暗角衬托（保持通透以突出顶栏玻璃信息面板与右侧玻璃工具条的边缘折射）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((if (isLandscape) 96.dp else 148.dp) + topSafeInsetDp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
                                )
                            ),
                    )
                    // 底部轻暗角衬托（保持通透以突出底部一体化暗晶液态玻璃面板的实时折射轮廓）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((if (isLandscape) 172.dp else 220.dp) + bottomSafeInsetDp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                                )
                            ),
                    )

                    // 3a. 顶部标题区与右上工具区（返回键与文件名同处一块玻璃面板，竖屏工具竖排于右上；横屏收为单行）
                    PlayerTopControlArea(
                        state = state,
                        isLandscape = isLandscape,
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

                    // 3b. 底部一体化暗晶液态玻璃控制面板（快捷图标排 + 进度条与时间 + 底端三段主控按钮）
                    PlayerBottomControlArea(
                        state = state,
                        isLandscape = isLandscape,
                        displayPositionMs = displayPositionMs,
                        durationMs = durationMs,
                        sliderFraction = sliderFraction,
                        isGestureSeeking = isGestureSeeking,
                        bufferedFraction = bufferedFraction,
                        abMarkerFractions = abMarkerFractions,
                        backdrop = playerBackdrop,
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
                        onToggleScreenLock = {
                            callbacks.onInteractionTick()
                            callbacks.onToggleScreenLock()
                        },
                        onPreviousVideo = {
                            callbacks.onInteractionTick()
                            callbacks.onPreviousVideo()
                        },
                        onTogglePlayPause = {
                            callbacks.onInteractionTick()
                            callbacks.onTogglePlayPause()
                        },
                        onNextVideo = {
                            callbacks.onInteractionTick()
                            callbacks.onNextVideo()
                        },
                        onOpenPanel = { panel ->
                            callbacks.onInteractionTick()
                            activePanel = panel
                        },
                        onSwitchBackgroundAudio = {
                            callbacks.onInteractionTick()
                            callbacks.onSwitchBackgroundAudio()
                        },
                        onEnterPip = {
                            callbacks.onInteractionTick()
                            callbacks.onEnterPip()
                        },
                        onToggleRepeatOne = {
                            callbacks.onInteractionTick()
                            callbacks.onToggleRepeatOne()
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            // 3.5. 控制栏隐藏期间横向滑动调节进度：临时浮现底部玻璃进度条，滑动结束后自动隐藏
            val showTransientSeekBar = shouldShowTransientSeekBar(
                isScreenLocked = state.isScreenLocked,
                controlsVisible = state.controlsVisible,
                hasActiveToolPanel = activePanel != PlayerToolPanel.None,
                isGestureSeeking = isGestureSeeking,
                durationMs = durationMs,
            )
            AnimatedVisibility(
                visible = showTransientSeekBar,
                enter = fadeIn(tween(durationMillis = 150)) + slideInVertically(tween(durationMillis = 180)) { it / 4 },
                exit = fadeOut(tween(durationMillis = 260)) + slideOutVertically(tween(durationMillis = 260)) { it / 4 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                PlayerTransientSeekBarPanel(
                    state = state,
                    isLandscape = isLandscape,
                    displayPositionMs = displayPositionMs,
                    durationMs = durationMs,
                    sliderFraction = sliderFraction,
                    isGestureSeeking = isGestureSeeking,
                    bufferedFraction = bufferedFraction,
                    abMarkerFractions = abMarkerFractions,
                    backdrop = playerBackdrop,
                )
            }
        }

        // 4. 顶部手势与进度条拖动提示胶囊（亮度 / 音量 / 进度差气泡 / 2x 长按倍速 / AB 点 / 缩放）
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
        // 固定顶部提示胶囊垂直位置，不随控制栏显隐来回跳动，同时完整避让顶栏玻璃信息面板
        val hintTopPadding = if (isLandscape) 72.dp else 82.dp

        // 保留最后一次有效提示内容并通过 liquidGlass 的 layerBlock 单层淡入淡出，
        // 避免 AnimatedVisibility 嵌套离屏层与退场瞬拆导致矩形背景闪现
        var displayedHint by remember { mutableStateOf<PlayerGestureHintUi>(PlayerGestureHintUi.None) }
        val hasActiveHint = effectiveHint !is PlayerGestureHintUi.None
        if (hasActiveHint) {
            displayedHint = effectiveHint
        }
        val hintAlpha by animateFloatAsState(
            targetValue = if (hasActiveHint) 1f else 0f,
            animationSpec = tween(durationMillis = if (hasActiveHint) 140 else 180),
            label = "player_gesture_hint_alpha",
        )
        val hintToRender = if (hasActiveHint) effectiveHint else displayedHint
        if ((hasActiveHint || hintAlpha > 0.01f) && hintToRender !is PlayerGestureHintUi.None) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(topSafeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(top = hintTopPadding),
            ) {
                PlayerGestureHintCapsule(
                    hint = hintToRender,
                    backdrop = playerBackdrop,
                    alphaProvider = { hintAlpha },
                )
            }
        }

        // 4b. 手势锁定倍速后，仅在控制浮层显示且无其他提示胶囊时提供一键恢复原倍速入口
        val showLockedSpeedBanner = state.isSpeedLocked &&
            state.controlsVisible &&
            !state.isScreenLocked &&
            activePanel == PlayerToolPanel.None &&
            !hasActiveHint
        val lockedBannerAlpha by animateFloatAsState(
            targetValue = if (showLockedSpeedBanner) 1f else 0f,
            animationSpec = tween(durationMillis = if (showLockedSpeedBanner) 140 else 180),
            label = "player_locked_speed_banner_alpha",
        )
        if (showLockedSpeedBanner || lockedBannerAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(topSafeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(top = hintTopPadding),
            ) {
                LockedSpeedBannerCapsule(
                    lockedSpeed = state.playbackSpeed,
                    restoreSpeed = state.lockedSpeedRestoreTarget ?: 1.0f,
                    backdrop = playerBackdrop,
                    alphaProvider = { lockedBannerAlpha },
                    onUnlockClick = {
                        callbacks.onInteractionTick()
                        callbacks.onUnlockLockedSpeed()
                    },
                )
            }
        }

        // 5. 缓冲指示（控制栏隐藏或锁屏时在屏幕中央展示加载圈）
        if (state.isBuffering && (!state.controlsVisible || state.isScreenLocked)) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        backdrop = playerBackdrop,
                        spec = LiquidGlassSpecs.PlayerHud,
                        forceDarkGlass = true,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // 6. 高级工具面板悬浮抽屉（倍速 / 画面比例与镜像 / AB 重复 / 睡眠定时 / 音轨字幕 / 均衡器音效）
        AnimatedVisibility(
            visible = activePanel != PlayerToolPanel.None && !state.isScreenLocked,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 },
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { activePanel = PlayerToolPanel.None },
                    )
                    .windowInsetsPadding(fullSafeInsets)
                    .padding(16.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                PlayerToolPanelContent(
                    panel = activePanel,
                    state = state,
                    callbacks = callbacks,
                    backdrop = playerBackdrop,
                    onClose = { activePanel = PlayerToolPanel.None },
                )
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
 * 播放页顶部控制区（全暗晶液态玻璃组件体系）：
 * - 竖屏：第一行单一暗晶玻璃面板内左侧为返回键、右侧为文件名与时钟/电量/投屏状态；第二行右上为竖排液态玻璃工具胶囊面板（软硬解/旋转/音效/投屏）；
 * - 横屏：单行排布，左为一体化玻璃面板（返回键 + 文件名与状态信息），右为单块横排玻璃工具胶囊面板。
 */
@Composable
private fun PlayerTopControlArea(
    state: PlayerHudUiState,
    isLandscape: Boolean,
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

    if (isLandscape) {
        val toolButtonSize = 36.dp
        Row(
            modifier = safeModifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlayerTopInfoGlassPanel(
                state = state,
                backButtonSize = toolButtonSize,
                horizontalEndPadding = 14.dp,
                verticalPadding = 4.dp,
                metaTopPadding = 1.dp,
                backdrop = backdrop,
                onBackClick = onBackClick,
                modifier = Modifier.weight(1f),
            )

            // 右上角全部工具统一收纳于单块暗晶液态玻璃面板
            Row(
                modifier = Modifier
                    .liquidGlass(
                        shape = ContinuousCapsuleShape,
                        backdrop = backdrop,
                        spec = LiquidGlassSpecs.PlayerHud,
                        forceDarkGlass = true,
                    )
                    .clip(ContinuousCapsuleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                DecoderModePanelButton(
                    decoderMode = state.decoderMode,
                    size = toolButtonSize,
                    onClick = onToggleDecoder,
                )
                PlayerHudIconButton(
                    icon = Icons.Rounded.ScreenRotation,
                    contentDescription = liquidText("旋转屏幕", "Rotate Screen"),
                    buttonSize = toolButtonSize,
                    onClick = onToggleOrientation,
                )
                PlayerHudIconButton(
                    icon = Icons.Rounded.Equalizer,
                    contentDescription = liquidText("均衡器与音效", "Audio Effects"),
                    active = state.audioEffect.enabled,
                    buttonSize = toolButtonSize,
                    onClick = onOpenAudioEffects,
                )
                PlayerHudIconButton(
                    icon = if (state.isDlnaCasting) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                    contentDescription = liquidText("DLNA 无线投屏", "Cast via DLNA"),
                    active = state.isDlnaCasting,
                    activeTint = Color(0xFF34D399),
                    buttonSize = toolButtonSize,
                    onClick = onOpenDlnaCast,
                )
            }
        }
        return
    }

    // 竖屏：返回键与文件名/状态信息共处一块顶部玻璃面板 + 右上竖排一体化玻璃工具条
    Column(
        modifier = safeModifier.padding(top = 8.dp, start = 14.dp, end = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerTopInfoGlassPanel(
            state = state,
            backButtonSize = 40.dp,
            horizontalEndPadding = 16.dp,
            verticalPadding = 6.dp,
            metaTopPadding = 2.dp,
            backdrop = backdrop,
            onBackClick = onBackClick,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Top,
        ) {
            // 右上竖排一体化暗晶玻璃工具面板：硬/软解切换 / 屏幕旋转 / 音效均衡器 / DLNA 投屏
            Column(
                modifier = Modifier
                    .liquidGlass(
                        shape = ContinuousCapsuleShape,
                        backdrop = backdrop,
                        spec = LiquidGlassSpecs.PlayerHud,
                        forceDarkGlass = true,
                    )
                    .clip(ContinuousCapsuleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DecoderModePanelButton(
                    decoderMode = state.decoderMode,
                    size = 40.dp,
                    onClick = onToggleDecoder,
                )
                PlayerHudIconButton(
                    icon = Icons.Rounded.ScreenRotation,
                    contentDescription = liquidText("旋转屏幕", "Rotate Screen"),
                    onClick = onToggleOrientation,
                )
                PlayerHudIconButton(
                    icon = Icons.Rounded.Equalizer,
                    contentDescription = liquidText("均衡器与音效", "Audio Effects"),
                    active = state.audioEffect.enabled,
                    onClick = onOpenAudioEffects,
                )
                PlayerHudIconButton(
                    icon = if (state.isDlnaCasting) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                    contentDescription = liquidText("DLNA 无线投屏", "Cast via DLNA"),
                    active = state.isDlnaCasting,
                    activeTint = Color(0xFF34D399),
                    onClick = onOpenDlnaCast,
                )
            }
        }
    }
}

/**
 * 顶栏一体化返回与文件名暗晶玻璃面板，面板内部不再叠加二层玻璃以避免嵌套折射。
 */
@Composable
private fun PlayerTopInfoGlassPanel(
    state: PlayerHudUiState,
    backButtonSize: Dp,
    horizontalEndPadding: Dp,
    verticalPadding: Dp,
    metaTopPadding: Dp,
    backdrop: Backdrop,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infoPanelShape = remember { ContinuousRoundedCornerShape(20.dp) }
    val noopInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .liquidGlass(
                shape = infoPanelShape,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.PlayerHud,
                forceDarkGlass = true,
            )
            .clip(infoPanelShape)
            .clickable(
                interactionSource = noopInteraction,
                indication = null,
                onClick = {},
            )
            .padding(
                start = 6.dp,
                end = horizontalEndPadding,
                top = verticalPadding,
                bottom = verticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PlayerHudIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = liquidText("返回", "Back"),
            buttonSize = backButtonSize,
            onClick = onBackClick,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.title.ifBlank { "Liquid Player" },
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PlayerStatusMetaRow(
                state = state,
                modifier = Modifier.padding(top = metaTopPadding),
            )
        }
    }
}

/**
 * 顶栏可选轻量状态行（系统时钟 / 电池电量 / DLNA 投屏状态）。
 */
@Composable
private fun PlayerStatusMetaRow(
    state: PlayerHudUiState,
    modifier: Modifier = Modifier,
) {
    val hasClock = state.showClock && state.currentClockText.isNotBlank()
    val hasStatusInfo = hasClock || state.showBattery || state.isDlnaCasting
    if (!hasStatusInfo) return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (hasClock) {
            Text(
                text = state.currentClockText,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
            )
        }
        if (state.showBattery) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "${state.batteryPercent}%",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                )
            }
        }
        if (state.isDlnaCasting) {
            Text(
                text = "DLNA · ${state.dlnaDeviceName.orEmpty()}",
                color = Color(0xFF34D399),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 位于右上角液态玻璃工具面板内部的硬解/软解（HW/SW）按钮，不叠加二层玻璃以避免嵌套折射。
 */
@Composable
private fun DecoderModePanelButton(
    decoderMode: DecoderMode,
    size: Dp,
    onClick: () -> Unit,
) {
    val isSoftware = decoderMode == DecoderMode.Software
    val bgColor = if (isSoftware) Color.White.copy(alpha = 0.18f) else Color.Transparent
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (isSoftware) "SW" else "HW",
            color = if (isSoftware) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.94f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/**
 * 播放进度条与时间戳复用块：供底部一体化主控玻璃面板与横滑临时进度条共用。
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
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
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
        trackHeight = 4.dp,
        thumbSize = 15.dp,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatDurationMs(displayPositionMs),
            color = Color.White.copy(alpha = 0.88f),
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
        if (state.abRepeatStartMs != null) {
            Spacer(modifier = Modifier.width(8.dp))
            val abText = if (state.abRepeatEndMs != null) "A-B 循环" else "已设 A 点"
            LiquidGlassPillBadge(
                text = abText,
                tintColor = Color(0xFFF59E0B),
                contentColor = Color(0xFFFDE68A),
                forceDarkGlass = true,
            )
        }
        if (state.sleepTimerMode != SleepTimerMode.Off) {
            Spacer(modifier = Modifier.width(6.dp))
            val timerText = if (state.sleepTimerMode == SleepTimerMode.EndOfCurrentVideo) {
                liquidText("播完即停", "Stop at end")
            } else {
                formatDurationMs(state.sleepTimerRemainingMs)
            }
            LiquidGlassPillBadge(
                text = timerText,
                tintColor = Color(0xFF38BDF8),
                contentColor = Color(0xFFBAE6FD),
                forceDarkGlass = true,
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
            color = Color.White.copy(alpha = 0.82f),
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

/**
 * 控制栏隐藏时横向滑动调节进度的临时液态玻璃进度条面板：
 * 仅展示进度条与左右时间，不拦截全屏触摸手势，滑动结束后随动画自动隐藏。
 */
@Composable
private fun PlayerTransientSeekBarPanel(
    state: PlayerHudUiState,
    isLandscape: Boolean,
    displayPositionMs: Long,
    durationMs: Long,
    sliderFraction: Float,
    isGestureSeeking: Boolean,
    bufferedFraction: Float?,
    abMarkerFractions: List<Float>,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val panelShape = remember { ContinuousRoundedCornerShape(20.dp) }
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
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .liquidGlass(
                    shape = panelShape,
                    backdrop = backdrop,
                    spec = LiquidGlassSpecs.PlayerHud,
                    forceDarkGlass = true,
                )
                .clip(panelShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                onSliderChange = {},
                onSliderChangeFinished = {},
            )
        }
    }
}

/**
 * 播放页底部一体化暗晶液态玻璃控制面板：
 * 将快捷工具按钮行、流畅进度条与左右时间戳、以及底端三段主控按钮（锁屏 ｜ 上一集/播放暂停/下一集 ｜ 画面比例与镜像）
 * 统一收纳于单块高通透暗晶液态玻璃容器中，避免多层叠加折射。
 */
@Composable
private fun PlayerBottomControlArea(
    state: PlayerHudUiState,
    isLandscape: Boolean,
    displayPositionMs: Long,
    durationMs: Long,
    sliderFraction: Float,
    isGestureSeeking: Boolean,
    bufferedFraction: Float?,
    abMarkerFractions: List<Float>,
    backdrop: Backdrop,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    onToggleScreenLock: () -> Unit,
    onPreviousVideo: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextVideo: () -> Unit,
    onOpenPanel: (PlayerToolPanel) -> Unit,
    onSwitchBackgroundAudio: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleRepeatOne: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomPanelShape = remember { ContinuousRoundedCornerShape(24.dp) }
    val sideButtonShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val quickButtonSize = if (isLandscape) 36.dp else 40.dp
    val aspectModified = state.aspectRatioMode != AspectRatioMode.Fit || state.isMirrored || state.zoomScale != 1f
    val subtitlesActive = state.subtitlesEnabled && state.subtitleTracks.any { it.isSelected }
    val speedModified = kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.01f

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
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .liquidGlass(
                    shape = bottomPanelShape,
                    backdrop = backdrop,
                    spec = LiquidGlassSpecs.PlayerHud,
                    forceDarkGlass = true,
                )
                .clip(bottomPanelShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(
                    horizontal = 14.dp,
                    vertical = if (isLandscape) 6.dp else 10.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 第 1 层：快捷图标行（窄屏可平滑横向滚动）
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerHudIconButton(
                        icon = Icons.Rounded.Subtitles,
                        contentDescription = liquidText("音轨与字幕", "Audio & Subtitles"),
                        active = subtitlesActive,
                        buttonSize = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.Tracks) },
                    )
                    PlayerHudIconButton(
                        icon = Icons.Rounded.Headphones,
                        contentDescription = liquidText("后台听音", "Background Audio"),
                        buttonSize = quickButtonSize,
                        onClick = onSwitchBackgroundAudio,
                    )
                    if (state.isPipSupported) {
                        PlayerHudIconButton(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = liquidText("画中画", "Picture-in-Picture"),
                            buttonSize = quickButtonSize,
                            onClick = onEnterPip,
                        )
                    }
                    PlayerHudTextActionButton(
                        text = formatCompactSpeed(state.playbackSpeed),
                        active = speedModified,
                        buttonHeight = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.Speed) },
                    )
                    PlayerHudIconButton(
                        icon = if (state.isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = if (state.isRepeatOne) liquidText("单集循环", "Loop One") else liquidText("顺序播放", "Play In Order"),
                        active = state.isRepeatOne,
                        buttonSize = quickButtonSize,
                        onClick = onToggleRepeatOne,
                    )
                    PlayerHudTextActionButton(
                        text = "A-B",
                        active = state.abRepeatStartMs != null,
                        activeTint = Color(0xFFFBBF24),
                        buttonHeight = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.AbRepeat) },
                    )
                    PlayerHudIconButton(
                        icon = Icons.Rounded.Bedtime,
                        contentDescription = liquidText("睡眠定时", "Sleep Timer"),
                        active = state.sleepTimerMode != SleepTimerMode.Off,
                        activeTint = Color(0xFF7DD3FC),
                        buttonSize = quickButtonSize,
                        onClick = { onOpenPanel(PlayerToolPanel.SleepTimer) },
                    )
                }
            }

            // 第 2 层：通栏进度条与左右时间戳（及 AB/定时状态徽章）
            PlayerProgressBarSection(
                state = state,
                displayPositionMs = displayPositionMs,
                durationMs = durationMs,
                sliderFraction = sliderFraction,
                isGestureSeeking = isGestureSeeking,
                bufferedFraction = bufferedFraction,
                abMarkerFractions = abMarkerFractions,
                interactive = true,
                onSliderChange = onSliderChange,
                onSliderChangeFinished = onSliderChangeFinished,
            )

            Spacer(modifier = Modifier.height(if (isLandscape) 5.dp else 8.dp))
            LiquidGlassDivider(
                horizontalPadding = 2.dp,
                forceDarkGlass = true,
            )
            Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 6.dp))

            // 第 3 层：底端三段主控按钮行（左：锁屏 ｜ 中：上一集/播放暂停/下一集 ｜ 右：画面比例）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isLandscape) 42.dp else 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 左格：防误触锁屏
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .fillMaxHeight()
                        .clip(sideButtonShape)
                        .clickable(onClick = onToggleScreenLock),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = liquidText("锁定屏幕", "Lock Screen"),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                // 细竖向分割线
                Box(
                    modifier = Modifier
                        .width(0.8.dp)
                        .fillMaxHeight(0.54f)
                        .background(Color.White.copy(alpha = 0.16f)),
                )

                // 中格：上一集 / 播放暂停 / 下一集
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(enabled = state.hasPrevious, onClick = onPreviousVideo),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = liquidText("上一集", "Previous"),
                            tint = Color.White.copy(alpha = if (state.hasPrevious) 0.96f else 0.34f),
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlayPause),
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
                                contentDescription = if (state.isPlaying) liquidText("暂停", "Pause") else liquidText("播放", "Play"),
                                tint = Color.White,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(enabled = state.hasNext, onClick = onNextVideo),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = liquidText("下一集", "Next"),
                            tint = Color.White.copy(alpha = if (state.hasNext) 0.96f else 0.34f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                // 细竖向分割线
                Box(
                    modifier = Modifier
                        .width(0.8.dp)
                        .fillMaxHeight(0.54f)
                        .background(Color.White.copy(alpha = 0.16f)),
                )

                // 右格：画面比例、缩放与镜像
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .fillMaxHeight()
                        .clip(sideButtonShape)
                        .clickable { onOpenPanel(PlayerToolPanel.AspectRatio) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AspectRatio,
                        contentDescription = liquidText("画面比例与镜像", "Aspect Ratio"),
                        tint = if (aspectModified) Color(0xFF7DD3FC) else Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

/**
 * 播放页轻盈通透图标按钮（默认无边框减少遮挡，激活时呈现微光圆底与高亮色）。
 */
@Composable
private fun PlayerHudIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    activeTint: Color = Color(0xFF7DD3FC),
    buttonSize: Dp = 40.dp,
) {
    val bgColor = if (active) Color.White.copy(alpha = 0.18f) else Color.Transparent
    val tintColor = if (active) activeTint else Color.White.copy(alpha = 0.94f)
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tintColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * 播放页轻盈文字快捷按钮（用于倍速如 `1x`/`1.5x` 与 `A-B` 复读入口）。
 */
@Composable
private fun PlayerHudTextActionButton(
    text: String,
    onClick: () -> Unit,
    active: Boolean = false,
    activeTint: Color = Color(0xFF7DD3FC),
    buttonHeight: Dp = 40.dp,
) {
    val bgColor = if (active) Color.White.copy(alpha = 0.18f) else Color.Transparent
    val contentColor = if (active) activeTint else Color.White.copy(alpha = 0.94f)
    Box(
        modifier = Modifier
            .height(buttonHeight)
            .clip(ContinuousCapsuleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

private fun formatCompactSpeed(speed: Float): String {
    val rounded = (speed * 100f).roundToInt() / 100f
    return when {
        kotlin.math.abs(rounded - rounded.roundToInt()) < 0.01f -> "${rounded.roundToInt()}x"
        kotlin.math.abs(rounded * 10f - (rounded * 10f).roundToInt()) < 0.01f -> String.format(Locale.US, "%.1fx", rounded)
        else -> String.format(Locale.US, "%.2fx", rounded)
    }
}

private val PlayerHintGlassSpec = LiquidGlassSpecs.PlayerHud.copy(
    shadowRadius = 0.dp,
    shadowAlpha = 0f,
)

@Composable
private fun PlayerGestureHintCapsule(
    hint: PlayerGestureHintUi,
    backdrop: Backdrop,
    alphaProvider: () -> Float = { 1f },
) {
    Row(
        modifier = Modifier
            .liquidGlass(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                spec = PlayerHintGlassSpec,
                forceDarkGlass = true,
                layerBlock = { alpha = alphaProvider() },
            )
            .clip(ContinuousCapsuleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
                // 使用等宽数字（tnum）与按片长锁定的最小宽度，避免拖动进度时字符宽窄变化导致胶囊不断伸缩抖动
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
                        color = Color.White.copy(alpha = 0.80f),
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
                                alpha = if (hint.isLockReady) 0.80f else (0.70f + 0.28f * hint.dragProgress.coerceIn(0f, 1f)),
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
 * 长按锁定 2x 倍速后的顶部快捷解锁胶囊（仅随控制浮层显示，避免常驻遮挡画面）。
 */
@Composable
private fun LockedSpeedBannerCapsule(
    lockedSpeed: Float,
    restoreSpeed: Float,
    backdrop: Backdrop,
    alphaProvider: () -> Float = { 1f },
    onUnlockClick: () -> Unit,
) {
    val lockedLabel = String.format(Locale.US, "%.1fx", lockedSpeed)
    val restoreLabel = formatCompactSpeed(restoreSpeed)
    Row(
        modifier = Modifier
            .liquidGlass(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                spec = PlayerHintGlassSpec,
                forceDarkGlass = true,
                layerBlock = { alpha = alphaProvider() },
            )
            .clip(ContinuousCapsuleShape)
            .clickable(onClick = onUnlockClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerToolPanelContent(
    panel: PlayerToolPanel,
    state: PlayerHudUiState,
    callbacks: PlayerHudCallbacks,
    backdrop: Backdrop,
    onClose: () -> Unit,
) {
    LiquidModalGlassPanel(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        shape = ContinuousRoundedCornerShape(26.dp),
        backdrop = backdrop,
        spec = LiquidGlassSpecs.Modal,
        forceDarkGlass = true,
        contentModifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) { surfaceBackdrop ->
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
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            LiquidIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = liquidText("关闭面板", "Close"),
                onClick = onClose,
                size = 32.dp,
                touchMinSize = 36.dp,
                iconSize = 18.dp,
                tint = Color.White.copy(alpha = 0.85f),
                useGlassBackground = false,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        when (panel) {
            PlayerToolPanel.Speed -> {
                Text(
                    text = String.format(Locale.US, "当前倍速：%.2fx", state.playbackSpeed),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                )
                LiquidGlassSlider(
                    value = state.playbackSpeed,
                    valueRange = 0.25f..4.0f,
                    onValueChange = { raw ->
                        val snapped = (raw * 20f).roundToInt() / 20f
                        callbacks.onChangePlaybackSpeed(snapped.coerceIn(0.25f, 4.0f))
                    },
                    forceDarkGlass = true,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { speed ->
                        LiquidCapsuleButton(
                            text = "${speed}x",
                            onClick = { callbacks.onChangePlaybackSpeed(speed) },
                            emphasized = kotlin.math.abs(state.playbackSpeed - speed) < 0.03f,
                            forceDarkGlass = true,
                            backdrop = surfaceBackdrop,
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
                            onClick = { callbacks.onChangeAspectRatio(mode) },
                            emphasized = state.aspectRatioMode == mode,
                            forceDarkGlass = true,
                            backdrop = surfaceBackdrop,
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
                        onCheckedChange = { callbacks.onToggleMirror() },
                        forceDarkGlass = true,
                    )
                }
                if (state.zoomScale != 1f) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = liquidText("当前双指缩放：${(state.zoomScale * 100).roundToInt()}%", "Zoom: ${(state.zoomScale * 100).roundToInt()}%"),
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        LiquidCapsuleButton(
                            text = liquidText("重置缩放", "Reset Zoom"),
                            onClick = callbacks.onResetZoom,
                            forceDarkGlass = true,
                            backdrop = surfaceBackdrop,
                        )
                    }
                }
            }

            PlayerToolPanel.AbRepeat -> {
                val aLabel = state.abRepeatStartMs?.let { formatDurationMs(it) } ?: liquidText("未设置", "Not set")
                val bLabel = state.abRepeatEndMs?.let { formatDurationMs(it) } ?: liquidText("未设置", "Not set")
                Text(
                    text = "A 点：$aLabel    |    B 点：$bLabel",
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 13.5.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidCapsuleButton(
                        text = liquidText("将当前时刻设为 A 点", "Set Point A"),
                        onClick = callbacks.onSetAbPointA,
                        emphasized = state.abRepeatStartMs == null,
                        forceDarkGlass = true,
                        backdrop = surfaceBackdrop,
                    )
                    LiquidCapsuleButton(
                        text = liquidText("将当前时刻设为 B 点", "Set Point B"),
                        onClick = callbacks.onSetAbPointB,
                        enabled = state.abRepeatStartMs != null,
                        emphasized = state.abRepeatStartMs != null && state.abRepeatEndMs == null,
                        forceDarkGlass = true,
                        backdrop = surfaceBackdrop,
                    )
                    if (state.abRepeatStartMs != null) {
                        LiquidCapsuleButton(
                            text = liquidText("清除 AB 循环", "Clear A-B"),
                            onClick = callbacks.onClearAbRepeat,
                            forceDarkGlass = true,
                            backdrop = surfaceBackdrop,
                        )
                    }
                }
            }

            PlayerToolPanel.SleepTimer -> {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidCapsuleButton(
                        text = liquidText("关闭", "Off"),
                        onClick = { callbacks.onSelectSleepTimer(SleepTimerMode.Off, 0) },
                        emphasized = state.sleepTimerMode == SleepTimerMode.Off,
                        forceDarkGlass = true,
                        backdrop = surfaceBackdrop,
                    )
                    listOf(15, 30, 45, 60, 90).forEach { mins ->
                        LiquidCapsuleButton(
                            text = liquidText("${mins} 分钟", "${mins}m"),
                            onClick = { callbacks.onSelectSleepTimer(SleepTimerMode.Minutes, mins) },
                            forceDarkGlass = true,
                            backdrop = surfaceBackdrop,
                        )
                    }
                    LiquidCapsuleButton(
                        text = liquidText("播完当前视频后停止", "Stop After Current Video"),
                        onClick = { callbacks.onSelectSleepTimer(SleepTimerMode.EndOfCurrentVideo, 0) },
                        emphasized = state.sleepTimerMode == SleepTimerMode.EndOfCurrentVideo,
                        forceDarkGlass = true,
                        backdrop = surfaceBackdrop,
                    )
                }
            }

            PlayerToolPanel.Tracks -> {
                Text(
                    text = liquidText("音轨选择", "Audio Tracks"),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (state.audioTracks.isEmpty()) {
                    Text(
                        text = liquidText("仅包含默认音轨", "Default audio track only"),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                    )
                } else {
                    state.audioTracks.forEach { track ->
                        val rowShape = ContinuousRoundedCornerShape(12.dp)
                        val interactionSource = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .liquidPressHighlight(interactionSource, rowShape, forceDarkGlass = true)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                ) { callbacks.onSelectAudioTrack(track.id) }
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = track.label,
                                color = Color.White,
                                fontSize = 13.5.sp,
                                modifier = Modifier.weight(1f),
                            )
                            LiquidGlassRadioIndicator(selected = track.isSelected, forceDarkGlass = true)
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
                        onCheckedChange = callbacks.onToggleSubtitles,
                        forceDarkGlass = true,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                state.subtitleTracks.forEach { track ->
                    val rowShape = ContinuousRoundedCornerShape(12.dp)
                    val interactionSource = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .liquidPressHighlight(interactionSource, rowShape, forceDarkGlass = true)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                            ) { callbacks.onSelectSubtitleTrack(track.id) }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (track.isExternal) "${track.label}（外挂）" else track.label,
                            color = Color.White,
                            fontSize = 13.5.sp,
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassRadioIndicator(selected = track.isSelected, forceDarkGlass = true)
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
                            onClose()
                            callbacks.onImportExternalSubtitle()
                        },
                        forceDarkGlass = true,
                        backdrop = surfaceBackdrop,
                    )
                    LiquidCapsuleButton(
                        text = liquidText("字幕样式与时间同步", "Subtitle Style & Sync"),
                        onClick = {
                            onClose()
                            callbacks.onOpenSubtitleStyleSheet()
                        },
                        emphasized = true,
                        forceDarkGlass = true,
                        backdrop = surfaceBackdrop,
                    )
                }
            }

            PlayerToolPanel.AudioFx -> {
                AudioEffectPanelBody(
                    audioEffect = state.audioEffect,
                    backdrop = surfaceBackdrop,
                    onToggleEnabled = callbacks.onToggleAudioEffect,
                    onSelectPreset = callbacks.onSelectAudioPreset,
                    onChangeBand = callbacks.onChangeAudioBandLevel,
                    onChangeBass = callbacks.onChangeBassBoost,
                    onChangeVirtualizer = callbacks.onChangeVirtualizer,
                )
            }

            PlayerToolPanel.None -> Unit
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioEffectPanelBody(
    audioEffect: AudioEffectUi,
    backdrop: Backdrop,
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
                backdrop = backdrop,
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
                color = Color.White.copy(alpha = 0.80f),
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
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 11.5.sp,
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
            color = Color.White.copy(alpha = 0.85f),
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
            color = Color.White.copy(alpha = 0.80f),
            fontSize = 12.sp,
            modifier = Modifier.width(40.dp),
        )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = liquidText("环绕虚拟", "Surround"),
            color = Color.White.copy(alpha = 0.85f),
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
            color = Color.White.copy(alpha = 0.80f),
            fontSize = 12.sp,
            modifier = Modifier.width(40.dp),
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
