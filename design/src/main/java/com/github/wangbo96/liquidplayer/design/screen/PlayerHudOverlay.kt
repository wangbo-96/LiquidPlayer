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
import com.github.wangbo96.liquidplayer.design.icons.rounded.CameraAlt
import com.github.wangbo96.liquidplayer.design.icons.rounded.Cast
import com.github.wangbo96.liquidplayer.design.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import com.github.wangbo96.liquidplayer.design.icons.rounded.Equalizer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * - 参考 Arc Player 极简通透播放布局并融合暗晶液态玻璃材质（`forceDarkGlass = true` + [LiquidGlassSpecs.PlayerHud]）；
 * - 顶部独立通栏标题 + 左上返回/软硬解 + 右上竖排工具（横屏自动合并单行），严格避开挖孔屏与状态栏安全区；
 * - 画面中央保持纯净无按钮遮挡；底部采用三段式结构（快捷图标排、全宽进度条与左右时间、一体化三段暗晶主控条）。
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
                    // 顶部轻暗角衬托（叠加顶部挖孔/状态栏安全区高度，保证标题与工具图标清晰可读）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((if (isLandscape) 96.dp else 148.dp) + topSafeInsetDp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                                )
                            ),
                    )
                    // 底部轻暗角衬托（托起快捷图标、通栏进度条与底端主控条）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((if (isLandscape) 172.dp else 220.dp) + bottomSafeInsetDp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f)),
                                )
                            ),
                    )

                    // 3a. 顶部标题区与侧边/右上工具区（竖屏复刻 Arc Player 标题独立通栏 + 右侧竖排；横屏收为单行）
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
                        onTakeScreenshot = {
                            callbacks.onInteractionTick()
                            callbacks.onTakeScreenshot()
                        },
                        onOpenDlnaCast = {
                            callbacks.onInteractionTick()
                            callbacks.onOpenDlnaCast()
                        },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    // 3b. 底部三段式 Arc Player 控制底座（快捷图标排 -> 进度条与时间 -> 一体化暗晶主控条）
                    PlayerBottomControlArea(
                        state = state,
                        isLandscape = isLandscape,
                        displayPositionMs = displayPositionMs,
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
        val hintTopPadding = when {
            isLandscape && state.controlsVisible -> 60.dp
            isLandscape -> 48.dp
            else -> 72.dp
        }
        AnimatedVisibility(
            visible = effectiveHint !is PlayerGestureHintUi.None,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(topSafeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(top = hintTopPadding),
        ) {
            if (effectiveHint !is PlayerGestureHintUi.None) {
                PlayerGestureHintCapsule(
                    hint = effectiveHint,
                    backdrop = playerBackdrop,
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
 * 播放页顶部控制区（参考 Arc Player 结构）：
 * - 竖屏：第一行独立通栏居中显示完整文件名与可选时钟/电量，第二行左侧放返回与硬/软解切换，右侧沿屏幕边缘竖排旋转、音效、截图与投屏；
 * - 横屏：宽度充裕而高度紧凑，合并为单行顶栏，避免右侧竖排与底部控制区碰撞。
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
    onTakeScreenshot: () -> Unit,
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
        Row(
            modifier = safeModifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerHudIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = liquidText("返回", "Back"),
                onClick = onBackClick,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.title.ifBlank { "Liquid Player" },
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PlayerStatusMetaRow(state = state, centered = false)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                DecoderModeChip(
                    decoderMode = state.decoderMode,
                    backdrop = backdrop,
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
                    icon = Icons.Rounded.CameraAlt,
                    contentDescription = liquidText("视频截图", "Screenshot"),
                    onClick = onTakeScreenshot,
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
        return
    }

    // 竖屏：复刻 Arc Player 顶部通栏文件名 + 左上返回 + 右上竖排工具栏
    Column(
        modifier = safeModifier.padding(top = 6.dp),
    ) {
        Text(
            text = state.title.ifBlank { "Liquid Player" },
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        )
        PlayerStatusMetaRow(
            state = state,
            centered = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, start = 20.dp, end = 20.dp),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // 左上：返回箭头 + 软/硬解快捷切换
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlayerHudIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = liquidText("返回", "Back"),
                    onClick = onBackClick,
                )
                DecoderModeChip(
                    decoderMode = state.decoderMode,
                    backdrop = backdrop,
                    onClick = onToggleDecoder,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // 右上竖排：屏幕旋转 / 音效均衡器 / 截图 / DLNA 投屏
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                    icon = Icons.Rounded.CameraAlt,
                    contentDescription = liquidText("视频截图", "Screenshot"),
                    onClick = onTakeScreenshot,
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
 * 顶栏可选轻量状态行（系统时钟 / 电池电量 / DLNA 投屏状态）。
 */
@Composable
private fun PlayerStatusMetaRow(
    state: PlayerHudUiState,
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    val hasClock = state.showClock && state.currentClockText.isNotBlank()
    val hasStatusInfo = hasClock || state.showBattery || state.isDlnaCasting
    if (!hasStatusInfo) return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            space = 8.dp,
            alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ),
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
 * 硬解/软解（HW/SW）紧凑切换药丸。
 */
@Composable
private fun DecoderModeChip(
    decoderMode: DecoderMode,
    backdrop: Backdrop,
    onClick: () -> Unit,
) {
    val isSoftware = decoderMode == DecoderMode.Software
    Box(
        modifier = Modifier
            .liquidGlass(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.PlayerHud,
                forceDarkGlass = true,
            )
            .clip(ContinuousCapsuleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (isSoftware) "SW" else "HW",
            color = if (isSoftware) Color(0xFFFBBF24) else Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * 播放页底部三段式控制区（参考 Arc Player 结构）：
 * 1. 进度条上方靠右对齐的横向快捷图标行（音轨字幕、后台听音、画中画、倍速、循环、AB 重复、睡眠定时）；
 * 2. 全宽流畅进度条与下方左右播放时间（及 AB/定时状态小徽章）；
 * 3. 底端一体化暗晶液态玻璃三段主控条（左：锁屏 ｜ 中：上一集 / 播放暂停 / 下一集 ｜ 右：画面比例与镜像）。
 */
@Composable
private fun PlayerBottomControlArea(
    state: PlayerHudUiState,
    isLandscape: Boolean,
    displayPositionMs: Long,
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
    val transportBarShape = remember { ContinuousRoundedCornerShape(18.dp) }
    val aspectModified = state.aspectRatioMode != AspectRatioMode.Fit || state.isMirrored || state.zoomScale != 1f
    val subtitlesActive = state.subtitlesEnabled && state.subtitleTracks.any { it.isSelected }
    val speedModified = kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.01f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.displayCutout
                    .union(WindowInsets.navigationBars)
                    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            )
            .padding(
                start = 16.dp,
                end = 16.dp,
                bottom = if (isLandscape) 10.dp else 14.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 第 1 层：进度条上方靠右对齐的快捷图标行（窄屏可平滑横向滚动）
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerHudIconButton(
                    icon = Icons.Rounded.Subtitles,
                    contentDescription = liquidText("音轨与字幕", "Audio & Subtitles"),
                    active = subtitlesActive,
                    onClick = { onOpenPanel(PlayerToolPanel.Tracks) },
                )
                PlayerHudIconButton(
                    icon = Icons.Rounded.Headphones,
                    contentDescription = liquidText("后台听音", "Background Audio"),
                    onClick = onSwitchBackgroundAudio,
                )
                if (state.isPipSupported) {
                    PlayerHudIconButton(
                        icon = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = liquidText("画中画", "Picture-in-Picture"),
                        onClick = onEnterPip,
                    )
                }
                PlayerHudTextActionButton(
                    text = formatCompactSpeed(state.playbackSpeed),
                    active = speedModified,
                    onClick = { onOpenPanel(PlayerToolPanel.Speed) },
                )
                PlayerHudIconButton(
                    icon = if (state.isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = if (state.isRepeatOne) liquidText("单集循环", "Loop One") else liquidText("顺序播放", "Play In Order"),
                    active = state.isRepeatOne,
                    onClick = onToggleRepeatOne,
                )
                PlayerHudTextActionButton(
                    text = "A-B",
                    active = state.abRepeatStartMs != null,
                    activeTint = Color(0xFFFBBF24),
                    onClick = { onOpenPanel(PlayerToolPanel.AbRepeat) },
                )
                PlayerHudIconButton(
                    icon = Icons.Rounded.Bedtime,
                    contentDescription = liquidText("睡眠定时", "Sleep Timer"),
                    active = state.sleepTimerMode != SleepTimerMode.Off,
                    activeTint = Color(0xFF7DD3FC),
                    onClick = { onOpenPanel(PlayerToolPanel.SleepTimer) },
                )
            }
        }

        // 第 2 层：通栏白色进度条
        LiquidGlassSlider(
            value = sliderFraction,
            onValueChange = onSliderChange,
            onValueChangeFinished = onSliderChangeFinished,
            bufferedFraction = bufferedFraction,
            markerFractions = abMarkerFractions,
            isExternallyDragging = isGestureSeeking,
            forceDarkGlass = true,
            trackHeight = 4.dp,
            thumbSize = 16.dp,
        )

        // 进度条正下方：左侧当前时间 + 可选 AB/定时徽章 + 右侧总时长/剩余时间
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatDurationMs(displayPositionMs),
                color = Color.White.copy(alpha = 0.86f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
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

        Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 12.dp))

        // 第 3 层：底端一体化暗晶液态玻璃三段主控条（左：锁屏 ｜ 中：上一集/播放暂停/下一集 ｜ 右：画面比例）
        Row(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .height(if (isLandscape) 50.dp else 56.dp)
                .liquidGlass(
                    shape = transportBarShape,
                    backdrop = backdrop,
                    spec = LiquidGlassSpecs.PlayerHud,
                    forceDarkGlass = true,
                )
                .clip(transportBarShape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左格：防误触锁屏
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .fillMaxHeight()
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
) {
    val bgColor = if (active) Color.White.copy(alpha = 0.18f) else Color.Transparent
    val tintColor = if (active) activeTint else Color.White.copy(alpha = 0.94f)
    Box(
        modifier = Modifier
            .size(40.dp)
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
) {
    val bgColor = if (active) Color.White.copy(alpha = 0.18f) else Color.Transparent
    val contentColor = if (active) activeTint else Color.White.copy(alpha = 0.94f)
    Box(
        modifier = Modifier
            .height(40.dp)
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
private fun aspectRatioFullLabel(mode: AspectRatioMode): String = when (mode) {
    AspectRatioMode.Fit -> liquidText("适应屏幕", "Fit Screen")
    AspectRatioMode.Fill -> liquidText("裁切填充", "Crop Fill")
    AspectRatioMode.Stretch -> liquidText("全屏拉伸", "Stretch")
    AspectRatioMode.Original -> liquidText("原始尺寸", "Original")
    AspectRatioMode.Ratio16x9 -> "16:9"
    AspectRatioMode.Ratio4x3 -> "4:3"
}
