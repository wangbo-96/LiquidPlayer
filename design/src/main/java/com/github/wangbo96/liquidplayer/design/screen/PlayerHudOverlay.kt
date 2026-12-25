package com.github.wangbo96.liquidplayer.design.screen

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val onSeekRelative: (Long) -> Unit = {},
    val onPreviousVideo: () -> Unit = {},
    val onNextVideo: () -> Unit = {},
    val onToggleDecoder: () -> Unit = {},
    val onOpenDlnaCast: () -> Unit = {},
    val onEnterPip: () -> Unit = {},
    val onSwitchBackgroundAudio: () -> Unit = {},
    val onToggleScreenLock: () -> Unit = {},
    val onChangePlaybackSpeed: (Float) -> Unit = {},
    val onChangeAspectRatio: (AspectRatioMode) -> Unit = {},
    val onToggleMirror: () -> Unit = {},
    val onResetZoom: () -> Unit = {},
    val onToggleOrientation: () -> Unit = {},
    val onSetAbPointA: () -> Unit = {},
    val onSetAbPointB: () -> Unit = {},
    val onClearAbRepeat: () -> Unit = {},
    val onSelectSleepTimer: (mode: SleepTimerMode, minutes: Int) -> Unit = { _, _ -> },
    val onTakeScreenshot: () -> Unit = {},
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
 * - 统一采用暗晶玻璃材质（`forceDarkGlass = true` + [LiquidGlassSpecs.PlayerHud]），
 *   接入播放页 `playerBackdrop`（TextureView 模式）即可实时折射运动视频边缘光影；
 * - 内置上下可拖拽字幕层、中央手势提示胶囊（亮度/音量/进度差气泡/2x 长按/AB 点/缩放）、
 *   顶栏状态与快捷功能、底栏进度条与 8 项工具面板（倍速、画面比例镜像、AB 重复、睡眠定时、截图、音轨字幕、均衡器音效、旋转循环）。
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
    var scrubbingFraction by remember { mutableFloatStateOf(0f) }

    val durationMs = state.durationMs.coerceAtLeast(0L)
    val displayPositionMs = if (isScrubbing && durationMs > 0L) {
        (durationMs * scrubbingFraction).toLong()
    } else {
        state.positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
    }
    val sliderFraction = if (durationMs > 0L) {
        if (isScrubbing) scrubbingFraction else (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val bufferedFraction = if (durationMs > 0L) {
        (state.bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }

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
    val density = LocalDensity.current
    val topSafeInsets = WindowInsets.displayCutout.union(WindowInsets.statusBars)
    val bottomSafeInsets = WindowInsets.displayCutout.union(WindowInsets.navigationBars)
    val fullSafeInsets = WindowInsets.displayCutout.union(WindowInsets.systemBars)
    val topSafeInsetDp = with(density) { topSafeInsets.getTop(density).toDp() }
    val bottomSafeInsetDp = with(density) { bottomSafeInsets.getBottom(density).toDp() }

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
            // 3. 顶栏与底栏液态玻璃控制组（带柔和边缘暗角，防止明亮视频画面发白）
            AnimatedVisibility(
                visible = state.controlsVisible && activePanel == PlayerToolPanel.None,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // 顶部轻暗角衬托（叠加顶部挖孔/状态栏安全区高度，保证下移后的顶栏仍被柔和包覆）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp + topSafeInsetDp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.56f), Color.Transparent),
                                )
                            ),
                    )
                    // 底部轻暗角衬托
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp + bottomSafeInsetDp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.64f)),
                                )
                            ),
                    )

                    // 3a. 顶部液态玻璃控制胶囊栏
                    PlayerTopBar(
                        state = state,
                        backdrop = playerBackdrop,
                        onBackClick = callbacks.onBackClick,
                        onToggleDecoder = {
                            callbacks.onInteractionTick()
                            callbacks.onToggleDecoder()
                        },
                        onOpenDlnaCast = {
                            callbacks.onInteractionTick()
                            callbacks.onOpenDlnaCast()
                        },
                        onEnterPip = {
                            callbacks.onInteractionTick()
                            callbacks.onEnterPip()
                        },
                        onSwitchBackgroundAudio = {
                            callbacks.onInteractionTick()
                            callbacks.onSwitchBackgroundAudio()
                        },
                        onToggleScreenLock = {
                            callbacks.onInteractionTick()
                            callbacks.onToggleScreenLock()
                        },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    // 3b. 中央播放 / 暂停 / 切集与快进退控制组
                    PlayerCenterTransportBar(
                        isPlaying = state.isPlaying,
                        isBuffering = state.isBuffering,
                        hasPrevious = state.hasPrevious,
                        hasNext = state.hasNext,
                        seekStepSeconds = state.seekStepSeconds,
                        backdrop = playerBackdrop,
                        onPrevious = {
                            callbacks.onInteractionTick()
                            callbacks.onPreviousVideo()
                        },
                        onRewind = {
                            callbacks.onInteractionTick()
                            callbacks.onSeekRelative(-state.seekStepSeconds * 1000L)
                        },
                        onTogglePlayPause = {
                            callbacks.onInteractionTick()
                            callbacks.onTogglePlayPause()
                        },
                        onForward = {
                            callbacks.onInteractionTick()
                            callbacks.onSeekRelative(state.seekStepSeconds * 1000L)
                        },
                        onNext = {
                            callbacks.onInteractionTick()
                            callbacks.onNextVideo()
                        },
                        modifier = Modifier.align(Alignment.Center),
                    )

                    // 3c. 底部液态玻璃进度条与全功能工具栏
                    PlayerBottomControlDeck(
                        state = state,
                        displayPositionMs = displayPositionMs,
                        sliderFraction = sliderFraction,
                        bufferedFraction = bufferedFraction,
                        abMarkerFractions = abMarkerFractions,
                        backdrop = playerBackdrop,
                        onSliderChange = { frac ->
                            callbacks.onInteractionTick()
                            isScrubbing = true
                            scrubbingFraction = frac
                        },
                        onSliderChangeFinished = {
                            isScrubbing = false
                            if (durationMs > 0L) {
                                callbacks.onSeekTo((durationMs * scrubbingFraction).toLong())
                            }
                        },
                        onOpenPanel = { panel ->
                            callbacks.onInteractionTick()
                            activePanel = panel
                        },
                        onTakeScreenshot = {
                            callbacks.onInteractionTick()
                            callbacks.onTakeScreenshot()
                        },
                        onToggleOrientation = {
                            callbacks.onInteractionTick()
                            callbacks.onToggleOrientation()
                        },
                        onToggleRepeatOne = {
                            callbacks.onInteractionTick()
                            callbacks.onToggleRepeatOne()
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        // 4. 中央手势提示胶囊（亮度 / 音量 / 进度差气泡 / 2x 长按倍速 / AB 点 / 缩放）
        AnimatedVisibility(
            visible = state.gestureHint !is PlayerGestureHintUi.None || state.isLongPressSpeedActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(topSafeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(top = 74.dp),
        ) {
            val effectiveHint = when {
                state.gestureHint !is PlayerGestureHintUi.None -> state.gestureHint
                state.isLongPressSpeedActive -> PlayerGestureHintUi.Speed2x(2.0f)
                else -> PlayerGestureHintUi.None
            }
            if (effectiveHint !is PlayerGestureHintUi.None) {
                PlayerGestureHintCapsule(
                    hint = effectiveHint,
                    backdrop = playerBackdrop,
                )
            }
        }

        // 5. 缓冲指示（控制栏隐藏时也能感知加载状态）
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

@Composable
private fun PlayerTopBar(
    state: PlayerHudUiState,
    backdrop: Backdrop,
    onBackClick: () -> Unit,
    onToggleDecoder: () -> Unit,
    onOpenDlnaCast: () -> Unit,
    onEnterPip: () -> Unit,
    onSwitchBackgroundAudio: () -> Unit,
    onToggleScreenLock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.displayCutout
                    .union(WindowInsets.statusBars)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiquidIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = liquidText("返回", "Back"),
            onClick = onBackClick,
            size = 40.dp,
            touchMinSize = 44.dp,
            iconSize = 20.dp,
            tint = Color.White,
            forceDarkGlass = true,
            backdrop = backdrop,
            spec = LiquidGlassSpecs.PlayerHud,
        )
        Spacer(modifier = Modifier.width(10.dp))

        // 标题与状态栏（时钟 / 电量 / 投屏标识）
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.title.ifBlank { "Liquid Player" },
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val hasStatusInfo = state.showClock || state.showBattery || state.isDlnaCasting
            if (hasStatusInfo) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.showClock && state.currentClockText.isNotBlank()) {
                        Text(
                            text = state.currentClockText,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.5.sp,
                        )
                    }
                    if (state.showBattery) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "${state.batteryPercent}%",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                    if (state.isDlnaCasting) {
                        Text(
                            text = "DLNA · ${state.dlnaDeviceName.orEmpty()}",
                            color = Color(0xFF34D399),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // 顶栏右侧液态玻璃操作胶囊（硬/软解、DLNA 投屏、PiP、后台听音、锁屏）
        Row(
            modifier = Modifier
                .liquidGlass(
                    shape = ContinuousCapsuleShape,
                    backdrop = backdrop,
                    spec = LiquidGlassSpecs.PlayerHud,
                    forceDarkGlass = true,
                )
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(ContinuousCapsuleShape)
                    .clickable(onClick = onToggleDecoder)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (state.decoderMode == DecoderMode.Hardware) "HW" else "SW",
                    color = if (state.decoderMode == DecoderMode.Hardware) Color.White else Color(0xFFFBBF24),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            LiquidIconButton(
                icon = if (state.isDlnaCasting) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                contentDescription = liquidText("DLNA 无线投屏", "Cast via DLNA"),
                onClick = onOpenDlnaCast,
                size = 34.dp,
                touchMinSize = 38.dp,
                iconSize = 18.dp,
                tint = if (state.isDlnaCasting) Color(0xFF34D399) else Color.White,
                useGlassBackground = false,
            )
            if (state.isPipSupported) {
                LiquidIconButton(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    contentDescription = liquidText("画中画", "Picture-in-Picture"),
                    onClick = onEnterPip,
                    size = 34.dp,
                    touchMinSize = 38.dp,
                    iconSize = 18.dp,
                    tint = Color.White,
                    useGlassBackground = false,
                )
            }
            LiquidIconButton(
                icon = Icons.Rounded.Headphones,
                contentDescription = liquidText("后台听音", "Background Audio"),
                onClick = onSwitchBackgroundAudio,
                size = 34.dp,
                touchMinSize = 38.dp,
                iconSize = 18.dp,
                tint = Color.White,
                useGlassBackground = false,
            )
            LiquidIconButton(
                icon = Icons.Rounded.LockOpen,
                contentDescription = liquidText("锁定屏幕", "Lock Screen"),
                onClick = onToggleScreenLock,
                size = 34.dp,
                touchMinSize = 38.dp,
                iconSize = 18.dp,
                tint = Color.White,
                useGlassBackground = false,
            )
        }
    }
}

@Composable
private fun PlayerCenterTransportBar(
    isPlaying: Boolean,
    isBuffering: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    seekStepSeconds: Int,
    backdrop: Backdrop,
    onPrevious: () -> Unit,
    onRewind: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (hasPrevious) {
            LiquidIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = liquidText("上一集", "Previous"),
                onClick = onPrevious,
                size = 44.dp,
                iconSize = 24.dp,
                tint = Color.White,
                forceDarkGlass = true,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.PlayerHud,
            )
        }
        LiquidIconButton(
            icon = Icons.Rounded.Replay10,
            contentDescription = liquidText("快退 $seekStepSeconds 秒", "Rewind ${seekStepSeconds}s"),
            onClick = onRewind,
            size = 44.dp,
            iconSize = 24.dp,
            tint = Color.White,
            forceDarkGlass = true,
            backdrop = backdrop,
            spec = LiquidGlassSpecs.PlayerHud,
        )
        Box(
            modifier = Modifier
                .size(62.dp)
                .liquidGlass(
                    shape = CircleShape,
                    backdrop = backdrop,
                    spec = LiquidGlassSpecs.PlayerHud,
                    forceDarkGlass = true,
                )
                .clip(CircleShape)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
        ) {
            if (isBuffering) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp),
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) liquidText("暂停", "Pause") else liquidText("播放", "Play"),
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        LiquidIconButton(
            icon = Icons.Rounded.Forward10,
            contentDescription = liquidText("快进 $seekStepSeconds 秒", "Forward ${seekStepSeconds}s"),
            onClick = onForward,
            size = 44.dp,
            iconSize = 24.dp,
            tint = Color.White,
            forceDarkGlass = true,
            backdrop = backdrop,
            spec = LiquidGlassSpecs.PlayerHud,
        )
        if (hasNext) {
            LiquidIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = liquidText("下一集", "Next"),
                onClick = onNext,
                size = 44.dp,
                iconSize = 24.dp,
                tint = Color.White,
                forceDarkGlass = true,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.PlayerHud,
            )
        }
    }
}

@Composable
private fun PlayerBottomControlDeck(
    state: PlayerHudUiState,
    displayPositionMs: Long,
    sliderFraction: Float,
    bufferedFraction: Float?,
    abMarkerFractions: List<Float>,
    backdrop: Backdrop,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    onOpenPanel: (PlayerToolPanel) -> Unit,
    onTakeScreenshot: () -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleRepeatOne: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val deckShape = remember { ContinuousRoundedCornerShape(24.dp) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.displayCutout
                    .union(WindowInsets.navigationBars)
                    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .liquidGlass(
                shape = deckShape,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.PlayerHud,
                forceDarkGlass = true,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        // 时间信息与 AB 循环状态徽章
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatDurationMs(displayPositionMs),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.width(8.dp))
            if (state.abRepeatStartMs != null) {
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
            val rightTimeText = if (state.showRemainingTime && state.durationMs > 0L) {
                "-${formatDurationMs((state.durationMs - displayPositionMs).coerceAtLeast(0L))}"
            } else {
                formatDurationMs(state.durationMs)
            }
            Text(
                text = rightTimeText,
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        // 交互式液态玻璃进度条
        LiquidGlassSlider(
            value = sliderFraction,
            onValueChange = onSliderChange,
            onValueChangeFinished = onSliderChangeFinished,
            bufferedFraction = bufferedFraction,
            markerFractions = abMarkerFractions,
            forceDarkGlass = true,
            trackHeight = 5.dp,
            thumbSize = 16.dp,
        )

        // 全功能横向液态工具栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudToolChip(
                icon = Icons.Rounded.Speed,
                label = String.format(Locale.US, "%.2gx", state.playbackSpeed),
                active = state.playbackSpeed != 1.0f,
                onClick = { onOpenPanel(PlayerToolPanel.Speed) },
            )
            HudToolChip(
                icon = Icons.Rounded.Subtitles,
                label = liquidText("音轨/字幕", "Tracks"),
                active = state.subtitlesEnabled && state.subtitleTracks.any { it.isSelected },
                onClick = { onOpenPanel(PlayerToolPanel.Tracks) },
            )
            HudToolChip(
                icon = Icons.Rounded.AspectRatio,
                label = aspectRatioShortLabel(state.aspectRatioMode),
                active = state.aspectRatioMode != AspectRatioMode.Fit || state.isMirrored || state.zoomScale != 1f,
                onClick = { onOpenPanel(PlayerToolPanel.AspectRatio) },
            )
            HudToolChip(
                icon = Icons.Rounded.Repeat,
                label = liquidText("AB 重复", "A-B"),
                active = state.abRepeatStartMs != null,
                onClick = { onOpenPanel(PlayerToolPanel.AbRepeat) },
            )
            HudToolChip(
                icon = Icons.Rounded.Equalizer,
                label = liquidText("音效", "EQ"),
                active = state.audioEffect.enabled,
                onClick = { onOpenPanel(PlayerToolPanel.AudioFx) },
            )
            HudToolChip(
                icon = Icons.Rounded.Bedtime,
                label = liquidText("定时", "Timer"),
                active = state.sleepTimerMode != SleepTimerMode.Off,
                onClick = { onOpenPanel(PlayerToolPanel.SleepTimer) },
            )
            HudToolChip(
                icon = Icons.Rounded.CameraAlt,
                label = liquidText("截图", "Shot"),
                active = false,
                onClick = onTakeScreenshot,
            )
            HudToolChip(
                icon = Icons.Rounded.ScreenRotation,
                label = liquidText("旋转", "Rotate"),
                active = false,
                onClick = onToggleOrientation,
            )
            HudToolChip(
                icon = if (state.isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                label = if (state.isRepeatOne) liquidText("单集循环", "Loop 1") else liquidText("顺序播", "Order"),
                active = state.isRepeatOne,
                onClick = onToggleRepeatOne,
            )
        }
    }
}

@Composable
private fun HudToolChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (active) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f)
    val contentColor = if (active) Color.White else Color.White.copy(alpha = 0.86f)
    Row(
        modifier = Modifier
            .clip(ContinuousCapsuleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlayerGestureHintCapsule(
    hint: PlayerGestureHintUi,
    backdrop: Backdrop,
) {
    Row(
        modifier = Modifier
            .liquidGlass(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.PlayerHud,
                forceDarkGlass = true,
            )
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
                    modifier = Modifier.width(108.dp),
                )
                Text(
                    text = "${hint.percent}%",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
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
                    modifier = Modifier.width(108.dp),
                )
                Text(
                    text = "${hint.percent}%",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            is PlayerGestureHintUi.SeekDelta -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatDeltaMs(hint.deltaMs),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${formatDurationMs(hint.targetPositionMs)} / ${formatDurationMs(hint.durationMs)}",
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                    )
                }
            }

            is PlayerGestureHintUi.Speed2x -> {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = String.format(Locale.US, "%.1fx 快进中", hint.speed),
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
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedCornerShape(12.dp))
                                .clickable { callbacks.onSelectAudioTrack(track.id) }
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ContinuousRoundedCornerShape(12.dp))
                            .clickable { callbacks.onSelectSubtitleTrack(track.id) }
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
private fun aspectRatioShortLabel(mode: AspectRatioMode): String = when (mode) {
    AspectRatioMode.Fit -> liquidText("适应", "Fit")
    AspectRatioMode.Fill -> liquidText("填充", "Fill")
    AspectRatioMode.Stretch -> liquidText("拉伸", "Stretch")
    AspectRatioMode.Original -> liquidText("原始", "100%")
    AspectRatioMode.Ratio16x9 -> "16:9"
    AspectRatioMode.Ratio4x3 -> "4:3"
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
