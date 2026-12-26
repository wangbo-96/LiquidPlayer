package com.github.wangbo96.liquidplayer

import android.Manifest
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.SurfaceView
import android.view.TextureView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.github.wangbo96.liquidplayer.data.prefs.PlayerPreferences
import com.github.wangbo96.liquidplayer.data.prefs.ResumePolicy
import com.github.wangbo96.liquidplayer.design.components.LiquidAlertResult
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHost
import com.github.wangbo96.liquidplayer.design.components.LiquidToastDuration
import com.github.wangbo96.liquidplayer.design.components.LiquidToastHost
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidToastHostState
import com.github.wangbo96.liquidplayer.design.model.AspectRatioMode
import com.github.wangbo96.liquidplayer.design.model.DecoderMode
import com.github.wangbo96.liquidplayer.design.model.MediaTrackUi
import com.github.wangbo96.liquidplayer.design.model.OrientationLockMode
import com.github.wangbo96.liquidplayer.design.model.PlayerHudUiState
import com.github.wangbo96.liquidplayer.design.model.SleepTimerMode
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.screen.DlnaCastCallbacks
import com.github.wangbo96.liquidplayer.design.screen.DlnaCastSheet
import com.github.wangbo96.liquidplayer.design.screen.PlayerHudCallbacks
import com.github.wangbo96.liquidplayer.design.screen.PlayerHudOverlay
import com.github.wangbo96.liquidplayer.design.screen.SubtitleStyleSheet
import com.github.wangbo96.liquidplayer.design.theme.DarkMode
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.player.GestureIndicator
import com.github.wangbo96.liquidplayer.player.LiquidPlayerController
import com.github.wangbo96.liquidplayer.player.PlaybackQueueItem
import com.github.wangbo96.liquidplayer.player.PlayerGestureCallbacks
import com.github.wangbo96.liquidplayer.player.PlayerGestureController
import com.github.wangbo96.liquidplayer.player.SubtitleSourceMode
import com.github.wangbo96.liquidplayer.player.SystemBrightnessVolumeHelper
import com.github.wangbo96.liquidplayer.player.VideoPlayerSurface
import com.github.wangbo96.liquidplayer.ui.PlayerLaunchContract
import com.github.wangbo96.liquidplayer.ui.PlayerLaunchRequest
import com.github.wangbo96.liquidplayer.ui.toDataAspectRatio
import com.github.wangbo96.liquidplayer.ui.toDataSubtitleStyle
import com.github.wangbo96.liquidplayer.ui.toPlayerGestureConfig
import com.github.wangbo96.liquidplayer.ui.toUiAspectRatio
import com.github.wangbo96.liquidplayer.ui.toUiDecoderMode
import com.github.wangbo96.liquidplayer.ui.toUiDlnaCastState
import com.github.wangbo96.liquidplayer.ui.toUiGlassTier
import com.github.wangbo96.liquidplayer.ui.toUiSubtitleStyle
import com.github.wangbo96.liquidplayer.vault.VaultCipherDataSource
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 全屏液态玻璃视频播放 Activity：
 * - 串联 Media3 + FFmpeg 软硬解播放引擎、`VideoPlayerSurface`（FullRefraction 实时视频光学折射）、
 *   `PlayerHudOverlay`、全套手势状态机、可拖拽自定义字幕与样式面板、音效、PiP、后台伴音与 DLNA 投屏；
 * - 隐私红线：播放私密保险箱 `liquidvault://` 视频时强制开启 `FLAG_SECURE` 防截屏防偷窥，
 *   并禁止以明文 HTTP 方式投屏至局域网 DLNA 设备，且播放进度隔离写入 `VaultVideo` 而不污染公开历史。
 */
class PlayerActivity : FragmentActivity() {

    private lateinit var container: AppContainer
    private lateinit var brightnessVolumeHelper: SystemBrightnessVolumeHelper

    private val launchRequestFlow = MutableStateFlow<PlayerLaunchRequest?>(null)
    private val isPrivateSessionState = mutableStateOf(false)
    private val isInPipModeState = mutableStateOf(false)
    private val batteryPercentState = mutableIntStateOf(100)
    private val isChargingState = mutableStateOf(false)

    // 活跃视频承载视图引用（供截帧使用）
    private var activeTextureView: TextureView? = null
    private var activeSurfaceView: SurfaceView? = null

    // 标记主动进入后台伴音模式，避免 onUserLeaveHint/onStop 误暂停或误进 PiP
    private var isSwitchingToBackgroundAudio: Boolean = false
    private var latestAutoPipAllowed: Boolean = false
    private var latestFolderPathsById: Map<String, String> = emptyMap()

    // SAF 回调钩子
    private var onExternalSubtitlePicked: ((Uri) -> Unit)? = null
    private var onCustomFontPicked: ((Uri) -> Unit)? = null

    private val externalSubtitlePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onExternalSubtitlePicked?.invoke(uri)
        }
    }

    private val customFontPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onCustomFontPicked?.invoke(uri)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 后台通知权限可选，不阻断后台听音 */ }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            if (level >= 0) {
                batteryPercentState.intValue = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
            }
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            isChargingState.value = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = LiquidApplication.containerOf(this)
        brightnessVolumeHelper = SystemBrightnessVolumeHelper(this)
        hideSystemBars()

        val initialRequest = resolveOrFallbackLaunchRequest(intent)
        if (initialRequest == null) {
            finish()
            return
        }
        applyPrivatePrivacyGuard(initialRequest)
        launchRequestFlow.value = initialRequest

        ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            LiquidPlayerRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        isSwitchingToBackgroundAudio = false
        val nextRequest = resolveOrFallbackLaunchRequest(intent) ?: return
        applyPrivatePrivacyGuard(nextRequest)
        launchRequestFlow.value = nextRequest
    }

    override fun onResume() {
        super.onResume()
        isSwitchingToBackgroundAudio = false
        hideSystemBars()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Android 8-11 依赖 onUserLeaveHint 触发自动画中画；Android 12+ 同时配置了 setAutoEnterEnabled
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            if (latestAutoPipAllowed && !isSwitchingToBackgroundAudio && !isInPipModeState.value) {
                enterPipModeInternal()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            hideSystemBars()
        }
    }

    override fun onPause() {
        super.onPause()
        val controller = container.playerSessionStore.getControllerOrNull()
        if (controller?.state?.value?.isScrubbing == true) {
            controller.endScrubbing(commit = true)
        }
        persistProgressSyncAsync(incrementPlayCount = false)
    }

    override fun onStop() {
        super.onStop()
        persistProgressSyncAsync(incrementPlayCount = false)
        if (isChangingConfigurations || isInPipModeState.value || isSwitchingToBackgroundAudio) {
            return
        }
        val controller = container.playerSessionStore.getControllerOrNull() ?: return
        if (controller.state.value.isBackgroundAudioMode) {
            return
        }
        if (isFinishing) {
            // 用户按返回键主动退出播放页（非点按“后台听音”），立即暂停避免误进后台伴音
            controller.pause()
            return
        }
        // 非主动退出场景（如按 Home 键）：若用户开启了自动后台伴音且正在播放则无缝续播，否则暂停释放焦点
        val finishingAtStop = isFinishing
        lifecycleScope.launch {
            val prefs = container.preferencesRepository.getCurrentPreferences()
            if (!finishingAtStop &&
                prefs.rememberBackgroundPlay &&
                prefs.backgroundPlayEnabled &&
                controller.state.value.isPlaying
            ) {
                container.playerSessionStore.enterBackgroundAudioMode(this@PlayerActivity)
            } else {
                controller.pause()
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(batteryReceiver) }
        activeTextureView = null
        activeSurfaceView = null
        super.onDestroy()
    }

    @Composable
    private fun LiquidPlayerRoot() {
        val coroutineScope = rememberCoroutineScope()
        val prefs by container.preferencesRepository.preferencesFlow.collectAsState(
            initial = PlayerPreferences()
        )
        val launchRequest by launchRequestFlow.collectAsState()

        val controller = remember {
            container.playerSessionStore.getOrCreateController(
                context = this@PlayerActivity,
                initialDecoderMode = prefs.defaultDecoder.toUiDecoderMode(),
            )
        }
        val gestureController = remember {
            PlayerGestureController(prefs.gestures.toPlayerGestureConfig())
        }

        val playerState by controller.state.collectAsState()
        val gestureState by gestureController.state.collectAsState()
        val subtitleState by controller.subtitleManager.state.collectAsState()
        val audioEffectsState by controller.audioEffects.state.collectAsState()
        val sleepTimerState by container.playerSessionStore.sleepTimerState.collectAsState()
        val dlnaSession by container.dlnaCastManager.sessionState.collectAsState()

        val modalHostState = rememberLiquidModalHostState()
        val toastHostState = rememberLiquidToastHostState()

        var controlsVisible by remember { mutableStateOf(true) }
        var interactionNonce by remember { mutableLongStateOf(0L) }
        var aspectRatioMode by remember { mutableStateOf(prefs.savedAspectRatio.toUiAspectRatio()) }
        var orientationLock by remember { mutableStateOf(OrientationLockMode.Sensor) }
        var showSubtitleStyleSheet by remember { mutableStateOf(false) }
        var showDlnaSheet by remember { mutableStateOf(false) }
        var currentClockText by remember { mutableStateOf(formatCurrentClock()) }
        var viewportSize by remember { mutableStateOf(IntSize.Zero) }

        val isPrivateVideo = isPrivateSessionState.value ||
            (playerState.currentItem?.uri?.let(VaultCipherDataSource::isVaultUri) == true)

        // 实时同步手势配置、自动连播、字幕偏移、自定义字体与记住的画面比例/亮度
        LaunchedEffect(prefs.gestures) {
            gestureController.updateConfig(prefs.gestures.toPlayerGestureConfig())
        }
        LaunchedEffect(prefs.autoPlayNext) {
            controller.setAutoPlayNext(prefs.autoPlayNext)
        }
        LaunchedEffect(prefs.subtitleStyle.syncOffsetMs) {
            controller.subtitleManager.setOffsetMs(prefs.subtitleStyle.syncOffsetMs)
        }
        LaunchedEffect(prefs.subtitleStyle.customFontPath) {
            controller.subtitleManager.selectCustomFont(prefs.subtitleStyle.customFontPath.takeIf { it.isNotBlank() })
        }
        LaunchedEffect(prefs.rememberAspectRatio, prefs.savedAspectRatio) {
            if (prefs.rememberAspectRatio) {
                aspectRatioMode = prefs.savedAspectRatio.toUiAspectRatio()
            }
        }
        LaunchedEffect(prefs.rememberBrightness, prefs.savedBrightness) {
            if (prefs.rememberBrightness && prefs.savedBrightness > 0f) {
                brightnessVolumeHelper.applyWindowBrightness(window, prefs.savedBrightness)
            }
        }

        // 保持亮屏（播放时常亮，暂停时允许息屏省电）
        LaunchedEffect(playerState.isPlaying) {
            if (playerState.isPlaying) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        // 实时刷新顶栏时钟（每 15 秒更新一次）
        LaunchedEffect(Unit) {
            while (isActive) {
                currentClockText = formatCurrentClock()
                delay(15_000L)
            }
        }

        // 播放期间每 5 秒落盘一次断点进度（拖动预览期间跳过，避免把中间预览时间频繁写库）
        LaunchedEffect(playerState.currentItem?.id, playerState.isPlaying) {
            if (!playerState.isPlaying || playerState.currentItem == null) return@LaunchedEffect
            while (isActive) {
                delay(5_000L)
                if (!controller.state.value.isScrubbing) {
                    persistCurrentProgress(controller, incrementPlayCount = false)
                }
            }
        }

        // 持续拖拽调节进度（横滑手势或底部进度条）/亮度/音量/缩放或长按倍速期间暂停控制栏自动隐藏，避免拖动中途进度条消失
        val isGestureAdjusting = playerState.isScrubbing ||
            gestureState.indicator is GestureIndicator.SeekPreview ||
            gestureState.indicator is GestureIndicator.Brightness ||
            gestureState.indicator is GestureIndicator.Volume ||
            gestureState.indicator is GestureIndicator.ZoomLevel ||
            gestureState.indicator is GestureIndicator.LongPressSpeed

        // 控制浮层无操作 4 秒后自动隐藏
        LaunchedEffect(
            controlsVisible,
            interactionNonce,
            playerState.isPlaying,
            showSubtitleStyleSheet,
            showDlnaSheet,
            isGestureAdjusting,
        ) {
            if (!controlsVisible ||
                !playerState.isPlaying ||
                showSubtitleStyleSheet ||
                showDlnaSheet ||
                isGestureAdjusting
            ) {
                return@LaunchedEffect
            }
            delay(4_000L)
            controlsVisible = false
        }

        // 双击/锁屏/锁定倍速瞬态手势提示自动消隐；锁屏状态下点按屏幕时同时唤醒左侧解锁玻璃球
        LaunchedEffect(gestureState.indicator) {
            val indicator = gestureState.indicator
            if (indicator is GestureIndicator.ScreenLockedHint) {
                controlsVisible = true
                interactionNonce++
            }
            when (indicator) {
                is GestureIndicator.DoubleTap,
                is GestureIndicator.ScreenLockedHint,
                -> {
                    delay(900L)
                    gestureController.clearIndicator()
                }
                is GestureIndicator.LongPressSpeedLocked,
                is GestureIndicator.LongPressSpeedUnlocked,
                -> {
                    delay(1_200L)
                    gestureController.clearIndicator()
                }
                else -> Unit
            }
        }

        // 同步系统画中画（PiP）参数与 Android 12+ 自动进画中画开关
        val canAutoPip = prefs.autoPipEnabled && playerState.isPlaying && !isSwitchingToBackgroundAudio
        LaunchedEffect(canAutoPip, playerState.videoWidth, playerState.videoHeight) {
            latestAutoPipAllowed = canAutoPip
            updateSystemPipParams(
                videoWidth = playerState.videoWidth,
                videoHeight = playerState.videoHeight,
                autoEnterEnabled = canAutoPip,
            )
        }

        // 响应新启动请求（含断点续播三态策略与后台伴音恢复）
        LaunchedEffect(launchRequest) {
            val request = launchRequest ?: return@LaunchedEffect
            latestFolderPathsById = request.folderPathsById
            val currentPrefs = container.preferencesRepository.getCurrentPreferences()

            if (request.resumeActiveBackgroundSession) {
                container.playerSessionStore.exitBackgroundAudioMode()
                if (!controller.state.value.isPlaying) {
                    controller.play()
                }
                return@LaunchedEffect
            }

            if (request.queue.isEmpty()) return@LaunchedEffect
            container.playerSessionStore.exitBackgroundAudioMode()

            // 应用默认解码器与记忆倍速
            controller.switchDecoderMode(currentPrefs.defaultDecoder.toUiDecoderMode())
            if (currentPrefs.rememberSpeed) {
                controller.setPlaybackSpeed(currentPrefs.savedSpeed)
            } else {
                controller.setPlaybackSpeed(1.0f)
            }
            controller.setAutoPlayNext(currentPrefs.autoPlayNext)

            val targetItem = request.queue[request.startIndex]
            val savedPositionMs = loadSavedPositionMs(targetItem, request.isPrivateVideo)
            val savedHistory = if (!request.isPrivateVideo) {
                container.videoLibraryRepository.getPlayHistory(targetItem.id)
            } else {
                null
            }

            val hasMeaningfulResume = savedPositionMs > 3_000L &&
                (savedHistory?.completed != true)

            when {
                !hasMeaningfulResume || currentPrefs.resumePolicy == ResumePolicy.ALWAYS_RESTART -> {
                    controller.setPlaylist(
                        items = request.queue,
                        startIndex = request.startIndex,
                        startPositionMs = 0L,
                        autoPlay = true,
                    )
                }
                currentPrefs.resumePolicy == ResumePolicy.ALWAYS_RESUME -> {
                    controller.setPlaylist(
                        items = request.queue,
                        startIndex = request.startIndex,
                        startPositionMs = savedPositionMs,
                        autoPlay = true,
                    )
                    toastHostState.enqueue("已从 ${formatDurationMs(savedPositionMs)} 继续播放")
                }
                currentPrefs.resumePolicy == ResumePolicy.ASK -> {
                    controller.setPlaylist(
                        items = request.queue,
                        startIndex = request.startIndex,
                        startPositionMs = 0L,
                        autoPlay = false,
                    )
                    val choice = modalHostState.showAlert(
                        title = getString(R.string.player_resume_prompt_title),
                        message = getString(
                            R.string.player_resume_prompt_desc,
                            formatDurationMs(savedPositionMs),
                        ),
                        confirmLabel = getString(R.string.action_resume),
                        dismissLabel = getString(R.string.action_restart),
                    )
                    if (choice == LiquidAlertResult.Confirmed) {
                        controller.seekTo(savedPositionMs)
                    } else {
                        controller.seekTo(0L)
                    }
                    controller.play()
                }
            }

            // 尝试自动恢复该视频上次的外挂字幕与同步偏移
            if (savedHistory != null) {
                if (savedHistory.subtitleSyncOffsetMs != 0L) {
                    controller.subtitleManager.setOffsetMs(savedHistory.subtitleSyncOffsetMs)
                }
                val externalSub = savedHistory.lastSubtitleUri
                if (!externalSub.isNullOrBlank()) {
                    controller.subtitleManager.importExternalSubtitle(Uri.parse(externalSub))
                }
            }

            persistCurrentProgress(controller, incrementPlayCount = true)
        }

        // 绑定 SAF 外挂字幕与自定义字体导入回调
        DisposableEffect(controller) {
            onExternalSubtitlePicked = { uri ->
                coroutineScope.launch {
                    val result = controller.subtitleManager.importExternalSubtitle(uri)
                    result.onSuccess { count ->
                        toastHostState.enqueue("已加载外挂字幕（共 $count 条）")
                        persistCurrentProgress(
                            controller = controller,
                            incrementPlayCount = false,
                            externalSubtitleUri = uri.toString(),
                        )
                    }.onFailure { err ->
                        toastHostState.enqueue("加载字幕失败：${err.message ?: "格式不受支持"}")
                    }
                }
            }
            onCustomFontPicked = { uri ->
                coroutineScope.launch {
                    val result = controller.subtitleManager.importFont(uri)
                    result.onSuccess { font ->
                        val updatedStyle = prefs.subtitleStyle.copy(customFontPath = font.filePath)
                        container.preferencesRepository.saveSubtitleStyle(updatedStyle)
                        toastHostState.enqueue("已导入字幕字体：${font.displayName}")
                    }.onFailure { err ->
                        toastHostState.enqueue(err.message ?: "导入字体失败")
                    }
                }
            }
            onDispose {
                onExternalSubtitlePicked = null
                onCustomFontPicked = null
            }
        }

        // 构造手势状态机回调桥接
        val gestureCallbacks = remember(controller, prefs.rememberBrightness) {
            object : PlayerGestureCallbacks {
                override fun onSingleTap() {
                    controlsVisible = !controlsVisible
                    interactionNonce++
                }

                override fun onTogglePlayPause() {
                    controller.togglePlayPause()
                    interactionNonce++
                }

                override fun onSeekTo(positionMs: Long) {
                    controller.seekTo(positionMs)
                    interactionNonce++
                }

                override fun onSeekScrubStart() {
                    controller.beginScrubbing()
                    interactionNonce++
                }

                override fun onSeekScrubUpdate(positionMs: Long) {
                    controller.scrubTo(positionMs)
                }

                override fun onSeekScrubEnd(positionMs: Long, commit: Boolean) {
                    controller.endScrubbing(targetPositionMs = positionMs, commit = commit)
                    interactionNonce++
                }

                override fun onSeekBy(deltaMs: Long) {
                    controller.seekBy(deltaMs)
                    interactionNonce++
                }

                override fun onBrightnessChange(brightness: Float) {
                    brightnessVolumeHelper.applyWindowBrightness(window, brightness)
                    if (prefs.rememberBrightness) {
                        coroutineScope.launch {
                            container.preferencesRepository.setSavedBrightness(brightness)
                        }
                    }
                }

                override fun onVolumeChange(volumeFraction: Float, volumeIndex: Int, maxVolume: Int) {
                    brightnessVolumeHelper.setMediaVolume(volumeIndex)
                }

                override fun onLongPressSpeedStart(speed: Float) {
                    controller.startTemporarySpeed(speed)
                }

                override fun onLongPressSpeedEnd() {
                    controller.stopTemporarySpeed()
                }

                override fun onLongPressSpeedLock(speed: Float) {
                    controller.lockTemporarySpeed(speed)
                    interactionNonce++
                }

                override fun onLongPressSpeedUnlock(): Float {
                    val restored = controller.unlockGestureLockedSpeed()
                    interactionNonce++
                    return restored
                }

                override fun isLongPressSpeedLocked(): Boolean =
                    controller.state.value.isSpeedLockedByGesture

                override fun getCurrentPositionMs(): Long = controller.state.value.positionMs
                override fun getDurationMs(): Long = controller.state.value.durationMs
                override fun getCurrentBrightness(): Float = brightnessVolumeHelper.getCurrentBrightness(window)
                override fun getCurrentVolume(): Pair<Int, Int> = brightnessVolumeHelper.getMediaVolume()
            }
        }

        // 构造播放页 HUD 展示所需的字幕轨道列表（合并内封轨与已导入外挂轨）
        val combinedSubtitleTracks = remember(playerState.subtitleTracks, subtitleState) {
            buildList {
                if (!subtitleState.externalFileName.isNullOrBlank()) {
                    add(
                        MediaTrackUi(
                            id = EXTERNAL_SUBTITLE_TRACK_ID,
                            label = subtitleState.externalFileName.orEmpty(),
                            codec = "外挂",
                            isSelected = subtitleState.sourceMode == SubtitleSourceMode.EXTERNAL,
                            isExternal = true,
                        )
                    )
                }
                playerState.subtitleTracks.forEach { track ->
                    val selected = track.isSelected && subtitleState.sourceMode == SubtitleSourceMode.EMBEDDED
                    add(track.toMediaTrackUi().copy(isSelected = selected))
                }
            }
        }

        val hudState = PlayerHudUiState(
            title = playerState.currentItem?.title.orEmpty(),
            isPlaying = playerState.isPlaying,
            isBuffering = playerState.isBuffering,
            positionMs = playerState.positionMs,
            durationMs = playerState.durationMs,
            bufferedPositionMs = playerState.bufferedPositionMs,
            decoderMode = playerState.decoderMode,
            playbackSpeed = playerState.playbackSpeed,
            isLongPressSpeedActive = playerState.isTemporarySpeedActive,
            isSpeedLocked = playerState.isSpeedLockedByGesture,
            lockedSpeedRestoreTarget = playerState.speedBeforeGestureLock,
            aspectRatioMode = aspectRatioMode,
            isMirrored = gestureState.transform.isMirrored,
            zoomScale = gestureState.transform.scale,
            orientationLock = orientationLock,
            isScreenLocked = gestureState.isLocked,
            showClock = prefs.showTopBarClock,
            showBattery = prefs.showTopBarBattery,
            showRemainingTime = prefs.showRemainingTime,
            batteryPercent = batteryPercentState.intValue,
            isCharging = isChargingState.value,
            currentClockText = currentClockText,
            abRepeatStartMs = playerState.abRepeatStartMs,
            abRepeatEndMs = playerState.abRepeatEndMs,
            sleepTimerMode = sleepTimerState.mode,
            sleepTimerRemainingMs = sleepTimerState.remainingMs,
            audioTracks = playerState.audioTracks.map { it.toMediaTrackUi() },
            subtitleTracks = combinedSubtitleTracks,
            subtitlesEnabled = subtitleState.sourceMode != SubtitleSourceMode.OFF,
            currentSubtitleText = if (subtitleState.isVisible) subtitleState.displayText else "",
            subtitleStyle = prefs.subtitleStyle.toUiSubtitleStyle().copy(
                syncOffsetMs = subtitleState.offsetMs,
            ),
            audioEffect = audioEffectsState.toAudioEffectUi(),
            hasPrevious = playerState.hasPrevious,
            hasNext = playerState.hasNext,
            isRepeatOne = playerState.repeatMode == com.github.wangbo96.liquidplayer.player.PlaybackRepeatMode.REPEAT_ONE,
            isDlnaCasting = dlnaSession.isConnected,
            dlnaDeviceName = dlnaSession.connectedDevice?.friendlyName,
            isPipSupported = isPipSupportedOnDevice(),
            seekStepSeconds = prefs.gestures.seekStepSeconds,
            gestureHint = gestureState.indicator.toPlayerGestureHintUi(),
            controlsVisible = controlsVisible,
        )

        BackHandler(enabled = showSubtitleStyleSheet || showDlnaSheet || gestureState.isLocked) {
            when {
                showSubtitleStyleSheet -> showSubtitleStyleSheet = false
                showDlnaSheet -> {
                    container.dlnaCastManager.stopScan()
                    showDlnaSheet = false
                }
                gestureState.isLocked -> {
                    controlsVisible = true
                    toastHostState.enqueue("屏幕已锁定，请点击左侧锁图标解锁")
                }
            }
        }

        LiquidPlayerTheme(
            darkMode = DarkMode.ForceDark,
            glassRenderTier = prefs.glassTier.toUiGlassTier(),
        ) {
            val resolvedTier = LocalGlassRenderTier.current
            val videoBackdrop = if (resolvedTier.usesRealtimeBackdrop) rememberLayerBackdrop() else null
            val playerBackdrop: Backdrop = videoBackdrop ?: emptyBackdrop()
            val density = LocalDensity.current
            val hapticFeedback = LocalHapticFeedback.current
            val touchSlopPx = LocalViewConfiguration.current.touchSlop
            val longPressTimeoutMs = LocalViewConfiguration.current.longPressTimeoutMillis
            val doubleTapTimeoutMs = LocalViewConfiguration.current.doubleTapTimeoutMillis
            val longPressLockThresholdPx = with(density) { 56.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .onSizeChanged { viewportSize = it },
            ) {
                // Layer 0：自适应 TextureView（实时光学折射）/ SurfaceView（省电）视频画面
                VideoPlayerSurface(
                    controller = controller,
                    glassRenderTier = resolvedTier,
                    preferPowerSavingSurface = prefs.powerSaveSurfaceView,
                    aspectRatioMode = aspectRatioMode,
                    transform = gestureState.transform,
                    videoBackdrop = videoBackdrop,
                    onTextureViewChanged = { activeTextureView = it },
                    onSurfaceViewChanged = { activeSurfaceView = it },
                    modifier = Modifier.fillMaxSize(),
                )

                // Layer 1：全屏播放手势捕获层（单击/双击/长按 2x 与下滑锁定/亮度/音量/快进退/双指缩放平移）
                if (!isInPipModeState.value) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(viewportSize, touchSlopPx, longPressLockThresholdPx, gestureCallbacks) {
                                detectPlayerGestures(
                                    viewportSize = viewportSize,
                                    touchSlopPx = touchSlopPx,
                                    longPressTimeoutMs = longPressTimeoutMs,
                                    doubleTapTimeoutMs = doubleTapTimeoutMs,
                                    longPressLockThresholdPx = longPressLockThresholdPx,
                                    hapticFeedback = hapticFeedback,
                                    gestureController = gestureController,
                                    callbacks = gestureCallbacks,
                                )
                            },
                    )
                }

                // Layer 2：全屏暗晶液态玻璃 HUD 浮层（进入画中画时自动隐藏保持画面纯净）
                if (!isInPipModeState.value) {
                    PlayerHudOverlay(
                        state = hudState,
                        playerBackdrop = playerBackdrop,
                        callbacks = PlayerHudCallbacks(
                            onBackClick = {
                                persistProgressSyncAsync(incrementPlayCount = false)
                                finish()
                            },
                            onTogglePlayPause = {
                                controller.togglePlayPause()
                                interactionNonce++
                            },
                            onSeekTo = { targetMs ->
                                controller.seekTo(targetMs)
                                interactionNonce++
                            },
                            onScrubStart = {
                                controller.beginScrubbing()
                                interactionNonce++
                            },
                            onScrubUpdate = { targetMs ->
                                controller.scrubTo(targetMs)
                            },
                            onScrubEnd = { targetMs, commit ->
                                controller.endScrubbing(targetPositionMs = targetMs, commit = commit)
                                interactionNonce++
                            },
                            onSeekRelative = { deltaMs ->
                                controller.seekBy(deltaMs)
                                interactionNonce++
                            },
                            onPreviousVideo = {
                                persistProgressSyncAsync(incrementPlayCount = false)
                                controller.skipToPrevious()
                                interactionNonce++
                            },
                            onNextVideo = {
                                persistProgressSyncAsync(incrementPlayCount = false)
                                controller.skipToNext()
                                interactionNonce++
                            },
                            onToggleDecoder = {
                                val nextMode = controller.toggleDecoderMode()
                                val label = if (nextMode == DecoderMode.Software) "FFmpeg 软解" else "硬件解码"
                                toastHostState.enqueue("已无缝切换至 $label")
                                interactionNonce++
                            },
                            onOpenDlnaCast = {
                                // 隐私红线：严禁将保险箱加密视频以局域网明文 HTTP 流外发
                                if (isPrivateVideo) {
                                    toastHostState.enqueue(
                                        "私密保险箱视频已加密保护，禁止以明文投屏至局域网设备",
                                        LiquidToastDuration.Long,
                                    )
                                } else {
                                    showDlnaSheet = true
                                    container.dlnaCastManager.startScan()
                                }
                                interactionNonce++
                            },
                            onEnterPip = {
                                if (!enterPipModeInternal()) {
                                    toastHostState.enqueue("当前设备不支持系统画中画模式")
                                }
                            },
                            onSwitchBackgroundAudio = {
                                requestNotificationPermissionIfNeeded()
                                isSwitchingToBackgroundAudio = true
                                if (prefs.rememberBackgroundPlay) {
                                    coroutineScope.launch {
                                        container.preferencesRepository.setBackgroundPlayEnabled(true)
                                    }
                                }
                                container.playerSessionStore.enterBackgroundAudioMode(this@PlayerActivity)
                                finish()
                            },
                            onToggleScreenLock = {
                                if (controller.state.value.isScrubbing) {
                                    controller.endScrubbing(commit = true)
                                }
                                val locked = gestureController.toggleLocked()
                                controlsVisible = !locked
                                interactionNonce++
                            },
                            onChangePlaybackSpeed = { speed ->
                                controller.setPlaybackSpeed(speed)
                                if (prefs.rememberSpeed) {
                                    coroutineScope.launch {
                                        container.preferencesRepository.setSavedSpeed(speed)
                                    }
                                }
                                interactionNonce++
                            },
                            onUnlockLockedSpeed = {
                                val restored = controller.unlockGestureLockedSpeed()
                                val speedLabel = when {
                                    abs(restored - restored.roundToInt()) < 0.01f -> "${restored.roundToInt()}x"
                                    abs(restored * 10f - (restored * 10f).roundToInt()) < 0.01f -> {
                                        String.format(Locale.US, "%.1fx", restored)
                                    }
                                    else -> String.format(Locale.US, "%.2fx", restored)
                                }
                                toastHostState.enqueue("已恢复 $speedLabel 倍速")
                                interactionNonce++
                            },
                            onChangeAspectRatio = { mode ->
                                aspectRatioMode = mode
                                if (prefs.rememberAspectRatio) {
                                    coroutineScope.launch {
                                        container.preferencesRepository.setSavedAspectRatio(mode.toDataAspectRatio())
                                    }
                                }
                                interactionNonce++
                            },
                            onToggleMirror = {
                                val mirrored = gestureController.toggleMirror()
                                toastHostState.enqueue(if (mirrored) "已开启画面水平镜像" else "已关闭画面镜像")
                                interactionNonce++
                            },
                            onResetZoom = {
                                gestureController.resetTransform()
                                interactionNonce++
                            },
                            onToggleOrientation = {
                                orientationLock = nextOrientationMode(orientationLock)
                                applyOrientationLock(orientationLock)
                                val label = when (orientationLock) {
                                    OrientationLockMode.Sensor -> "方向：跟随传感器"
                                    OrientationLockMode.Landscape -> "方向：锁定横屏"
                                    OrientationLockMode.Portrait -> "方向：锁定竖屏"
                                }
                                toastHostState.enqueue(label)
                                interactionNonce++
                            },
                            onSetAbPointA = {
                                controller.setAbRepeatPointA()
                                toastHostState.enqueue("已标记 A 点：${formatDurationMs(controller.state.value.positionMs)}")
                                interactionNonce++
                            },
                            onSetAbPointB = {
                                val ok = controller.setAbRepeatPointB()
                                if (ok) {
                                    toastHostState.enqueue("已开启 A-B 区间循环复读")
                                } else {
                                    toastHostState.enqueue("B 点必须晚于 A 点至少 0.5 秒")
                                }
                                interactionNonce++
                            },
                            onClearAbRepeat = {
                                controller.clearAbRepeat()
                                toastHostState.enqueue("已清除 A-B 复读区间")
                                interactionNonce++
                            },
                            onSelectSleepTimer = { mode, minutes ->
                                when (mode) {
                                    SleepTimerMode.Off -> {
                                        container.playerSessionStore.cancelSleepTimer()
                                        toastHostState.enqueue("已关闭睡眠定时器")
                                    }
                                    SleepTimerMode.Minutes -> {
                                        container.playerSessionStore.startSleepTimerMinutes(minutes)
                                        toastHostState.enqueue("将在 $minutes 分钟后自动停止播放")
                                    }
                                    SleepTimerMode.EndOfCurrentVideo -> {
                                        container.playerSessionStore.startSleepTimerEndOfCurrentVideo()
                                        toastHostState.enqueue("将在播完当前视频后自动停止")
                                    }
                                }
                                interactionNonce++
                            },
                            onSelectAudioTrack = { trackId ->
                                controller.selectAudioTrack(trackId)
                                interactionNonce++
                            },
                            onToggleSubtitles = { enabled ->
                                if (!enabled) {
                                    controller.disableEmbeddedSubtitles()
                                    controller.subtitleManager.disableSubtitles()
                                } else if (!controller.subtitleManager.switchToExternalMode()) {
                                    val firstTrack = playerState.subtitleTracks.firstOrNull()
                                    if (firstTrack != null) {
                                        controller.selectEmbeddedSubtitleTrack(firstTrack.id)
                                    } else {
                                        controller.subtitleManager.switchToEmbeddedMode()
                                    }
                                }
                                interactionNonce++
                            },
                            onSelectSubtitleTrack = { trackId ->
                                if (trackId == EXTERNAL_SUBTITLE_TRACK_ID) {
                                    controller.subtitleManager.switchToExternalMode()
                                } else {
                                    controller.selectEmbeddedSubtitleTrack(trackId)
                                }
                                interactionNonce++
                            },
                            onImportExternalSubtitle = {
                                externalSubtitlePickerLauncher.launch(arrayOf("*/*"))
                                interactionNonce++
                            },
                            onOpenSubtitleStyleSheet = {
                                showSubtitleStyleSheet = true
                                interactionNonce++
                            },
                            onToggleAudioEffect = { enabled ->
                                controller.audioEffects.setEnabled(enabled)
                                interactionNonce++
                            },
                            onSelectAudioPreset = { presetIndex ->
                                controller.audioEffects.selectPresetByIndex(presetIndex)
                                interactionNonce++
                            },
                            onChangeAudioBandLevel = { bandIndex, levelDb ->
                                controller.audioEffects.setBandLevel(bandIndex, (levelDb * 100f).roundToInt())
                                interactionNonce++
                            },
                            onChangeBassBoost = { strength ->
                                controller.audioEffects.setBassBoostStrength(strength)
                                interactionNonce++
                            },
                            onChangeVirtualizer = { strength ->
                                controller.audioEffects.setVirtualizerStrength(strength)
                                interactionNonce++
                            },
                            onToggleRepeatOne = {
                                val repeatOne = controller.toggleRepeatOne()
                                toastHostState.enqueue(if (repeatOne) "已开启单视频循环" else "已关闭单视频循环")
                                interactionNonce++
                            },
                            onSubtitlePositionDragFinished = { fraction ->
                                coroutineScope.launch {
                                    container.preferencesRepository.setSubtitleBottomMarginFraction(fraction)
                                }
                            },
                            onInteractionTick = { interactionNonce++ },
                        ),
                    )
                }

                // Layer 3：字幕样式自定义面板
                if (showSubtitleStyleSheet && !isInPipModeState.value) {
                    SubtitleStyleSheet(
                        initialStyle = prefs.subtitleStyle.toUiSubtitleStyle().copy(
                            syncOffsetMs = subtitleState.offsetMs,
                        ),
                        backdrop = playerBackdrop,
                        onSave = { updatedUiStyle ->
                            coroutineScope.launch {
                                container.preferencesRepository.saveSubtitleStyle(updatedUiStyle.toDataSubtitleStyle())
                                controller.subtitleManager.setOffsetMs(updatedUiStyle.syncOffsetMs)
                                persistCurrentProgress(controller, incrementPlayCount = false)
                                showSubtitleStyleSheet = false
                                toastHostState.enqueue("字幕样式已保存")
                            }
                        },
                        onDismiss = { showSubtitleStyleSheet = false },
                        onImportFontClick = {
                            customFontPickerLauncher.launch(arrayOf("*/*"))
                        },
                    )
                }

                // Layer 3：DLNA 局域网无线投屏设备选择与遥控器抽屉（仅非私密视频可用）
                if (showDlnaSheet && !isPrivateVideo && !isInPipModeState.value) {
                    DlnaCastSheet(
                        state = dlnaSession.toUiDlnaCastState(),
                        forceDarkGlass = true,
                        backdrop = playerBackdrop,
                        callbacks = DlnaCastCallbacks(
                            onRescan = { container.dlnaCastManager.startScan() },
                            onConnectDevice = { deviceUi ->
                                val currentItem = playerState.currentItem ?: return@DlnaCastCallbacks
                                val targetDevice = dlnaSession.discoveredDevices.firstOrNull { it.udn == deviceUi.udn }
                                    ?: return@DlnaCastCallbacks
                                coroutineScope.launch {
                                    controller.pause()
                                    val uri = currentItem.uri
                                    val result = if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
                                        container.dlnaCastManager.castFile(
                                            device = targetDevice,
                                            file = File(uri.path!!),
                                            title = currentItem.title,
                                            durationMs = playerState.durationMs,
                                            startPositionMs = playerState.positionMs,
                                        )
                                    } else {
                                        container.dlnaCastManager.castVideo(
                                            device = targetDevice,
                                            uri = uri,
                                            title = currentItem.title,
                                            durationMs = playerState.durationMs,
                                            startPositionMs = playerState.positionMs,
                                        )
                                    }
                                    result.onFailure { err ->
                                        toastHostState.enqueue("投屏失败：${err.message ?: "请确认电视与手机在同一 Wi-Fi"}")
                                    }
                                }
                            },
                            onDisconnect = {
                                coroutineScope.launch { container.dlnaCastManager.disconnect() }
                            },
                            onTogglePlayPause = {
                                coroutineScope.launch { container.dlnaCastManager.togglePlayPause() }
                            },
                            onSeekTo = { posMs ->
                                coroutineScope.launch { container.dlnaCastManager.seekTo(posMs) }
                            },
                            onSeekRelative = { deltaMs ->
                                coroutineScope.launch {
                                    val nextPos = (dlnaSession.positionMs + deltaMs).coerceAtLeast(0L)
                                    container.dlnaCastManager.seekTo(nextPos)
                                }
                            },
                            onVolumeChange = { vol ->
                                coroutineScope.launch { container.dlnaCastManager.setVolume(vol) }
                            },
                            onDismiss = {
                                container.dlnaCastManager.stopScan()
                                showDlnaSheet = false
                            },
                        ),
                    )
                }

                // Layer 3：播放页全局液态弹窗与 Toast 宿主
                LiquidToastHost(
                    hostState = toastHostState,
                    backdrop = playerBackdrop,
                )
                LiquidModalHost(
                    hostState = modalHostState,
                    backdrop = playerBackdrop,
                )
            }
        }
    }

    private fun resolveOrFallbackLaunchRequest(intent: Intent?): PlayerLaunchRequest? {
        val parsed = PlayerLaunchContract.parseLaunchRequest(this, intent)
        if (parsed != null) {
            return parsed
        }
        // 从系统锁屏媒体通知栏点回播放页时 Intent 无额外参数，自动恢复当前活跃播放会话
        val existingController = container.playerSessionStore.getControllerOrNull()
        val activeItem = existingController?.state?.value?.currentItem ?: return null
        return PlayerLaunchRequest(
            queue = emptyList(),
            startIndex = 0,
            isPrivateVideo = VaultCipherDataSource.isVaultUri(activeItem.uri),
            resumeActiveBackgroundSession = true,
        )
    }

    /**
     * 隐私红线：凡涉及保险箱加密视频（`EXTRA_IS_PRIVATE_VIDEO` 或 `liquidvault://`），
     * 立即在窗口挂载 `FLAG_SECURE` 防截屏与多任务预览泄露。
     */
    private fun applyPrivatePrivacyGuard(request: PlayerLaunchRequest) {
        val isPrivate = request.isPrivateVideo ||
            request.queue.any { VaultCipherDataSource.isVaultUri(it.uri) } ||
            (container.playerSessionStore.getControllerOrNull()?.state?.value?.currentItem?.uri
                ?.let(VaultCipherDataSource::isVaultUri) == true && request.resumeActiveBackgroundSession)
        isPrivateSessionState.value = isPrivate
        if (isPrivate) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private suspend fun loadSavedPositionMs(item: PlaybackQueueItem, isPrivate: Boolean): Long {
        if (isPrivate || VaultCipherDataSource.isVaultUri(item.uri)) {
            val vaultId = VaultCipherDataSource.extractVaultId(item.uri) ?: item.id
            return container.database.vaultVideoDao().getById(vaultId)?.lastPositionMs ?: 0L
        }
        val historyPos = container.videoLibraryRepository.getPlayHistory(item.id)?.lastPositionMs
        return historyPos ?: item.startPositionMs
    }

    private fun persistProgressSyncAsync(incrementPlayCount: Boolean) {
        val controller = container.playerSessionStore.getControllerOrNull() ?: return
        lifecycleScope.launch {
            persistCurrentProgress(controller, incrementPlayCount = incrementPlayCount)
        }
    }

    private suspend fun persistCurrentProgress(
        controller: LiquidPlayerController,
        incrementPlayCount: Boolean,
        externalSubtitleUri: String? = null,
    ) {
        val state = controller.state.value
        val item = state.currentItem ?: return
        val positionMs = state.positionMs.coerceAtLeast(0L)
        val durationMs = state.durationMs.coerceAtLeast(0L)

        // 私密视频进度严格隔离保存在 VaultVideo 表中，绝不写入公开 PlayHistory
        if (isPrivateSessionState.value || VaultCipherDataSource.isVaultUri(item.uri)) {
            val vaultId = VaultCipherDataSource.extractVaultId(item.uri) ?: item.id
            val effectivePos = if (durationMs > 0L && positionMs >= (durationMs * 0.95).toLong()) 0L else positionMs
            container.database.vaultVideoDao().updatePlaybackProgress(
                vaultId = vaultId,
                positionMs = effectivePos,
                playedAtMs = System.currentTimeMillis(),
            )
            return
        }

        val subState = controller.subtitleManager.state.value
        val selectedAudio = state.audioTracks.firstOrNull { it.isSelected }?.id
        val selectedSub = state.subtitleTracks.firstOrNull { it.isSelected }?.id
        container.videoLibraryRepository.recordPlaybackProgress(
            mediaKey = item.id,
            contentUri = item.uri.toString(),
            displayName = item.title,
            folderPath = latestFolderPathsById[item.id].orEmpty(),
            durationMs = durationMs,
            positionMs = positionMs,
            speed = state.playbackSpeed,
            incrementPlayCount = incrementPlayCount,
            audioTrackId = selectedAudio,
            subtitleUri = externalSubtitleUri ?: subState.externalFilePath,
            subtitleTrackId = selectedSub,
            subtitleSyncOffsetMs = subState.offsetMs,
        )
    }

    private fun hideSystemBars() {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun nextOrientationMode(current: OrientationLockMode): OrientationLockMode {
        return when (current) {
            OrientationLockMode.Sensor -> OrientationLockMode.Landscape
            OrientationLockMode.Landscape -> OrientationLockMode.Portrait
            OrientationLockMode.Portrait -> OrientationLockMode.Sensor
        }
    }

    private fun applyOrientationLock(mode: OrientationLockMode) {
        requestedOrientation = when (mode) {
            OrientationLockMode.Sensor -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
            OrientationLockMode.Landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationLockMode.Portrait -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    private fun isPipSupportedOnDevice(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun buildPipParams(
        videoWidth: Int,
        videoHeight: Int,
        autoEnterEnabled: Boolean,
    ): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val ratio = computeSafePipAspectRatio(videoWidth, videoHeight)
        val builder = PictureInPictureParams.Builder().setAspectRatio(ratio)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnterEnabled)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updateSystemPipParams(
        videoWidth: Int,
        videoHeight: Int,
        autoEnterEnabled: Boolean,
    ) {
        if (!isPipSupportedOnDevice() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val params = buildPipParams(videoWidth, videoHeight, autoEnterEnabled) ?: return
        runCatching { setPictureInPictureParams(params) }
    }

    private fun enterPipModeInternal(): Boolean {
        if (!isPipSupportedOnDevice() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val state = container.playerSessionStore.getControllerOrNull()?.state?.value
        val params = buildPipParams(
            videoWidth = state?.videoWidth ?: 16,
            videoHeight = state?.videoHeight ?: 9,
            autoEnterEnabled = latestAutoPipAllowed,
        ) ?: return false
        return runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)
    }

    /**
     * 将视频宽高比裁剪至 Android 系统画中画允许区间（0.42 - 2.38），防止超宽屏或细长竖屏视频抛异常。
     */
    private fun computeSafePipAspectRatio(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) {
            return Rational(16, 9)
        }
        val ratio = (width.toFloat() / height.toFloat()).coerceIn(0.42f, 2.38f)
        return Rational((ratio * 1000f).roundToInt(), 1000)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun formatCurrentClock(): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    companion object {
        private const val EXTERNAL_SUBTITLE_TRACK_ID = "external_subtitle_track"
    }
}

/**
 * 统一全屏播放手势识别器：
 * 在单个 `awaitEachGesture` 状态机中无冲突地协调单击、双击、长按按住 2x 倍速与下滑锁定、
 * 单指拖拽（亮度/音量/进度气泡）以及双指缩放平移，避免多个手势监听互相抢夺事件。
 */
private suspend fun PointerInputScope.detectPlayerGestures(
    viewportSize: IntSize,
    touchSlopPx: Float,
    longPressTimeoutMs: Long,
    doubleTapTimeoutMs: Long,
    longPressLockThresholdPx: Float,
    hapticFeedback: HapticFeedback,
    gestureController: PlayerGestureController,
    callbacks: PlayerGestureCallbacks,
) {
    var lastTapTimeMs = 0L
    var lastTapX = 0f
    var lastTapY = 0f
    var pendingSingleTapActive = false

    awaitEachGesture {
        val firstDown = awaitFirstDown(requireUnconsumed = false)
        val downTimeMs = System.currentTimeMillis()
        val startPos = firstDown.position
        val width = viewportSize.width.toFloat().coerceAtLeast(1f)
        val height = viewportSize.height.toFloat().coerceAtLeast(1f)

        var movedBeyondSlop = false
        var multiTouchUsed = false
        var longPressTriggered = false
        var longPressAnchorY = startPos.y
        var latestSinglePointerY = startPos.y
        var singleDragStarted = false

        try {
            while (true) {
                val remainingToLongPress = if (!movedBeyondSlop && !multiTouchUsed && !longPressTriggered) {
                    (longPressTimeoutMs - (System.currentTimeMillis() - downTimeMs)).coerceAtLeast(1L)
                } else {
                    Long.MAX_VALUE
                }

                val event = if (remainingToLongPress < Long.MAX_VALUE) {
                    withTimeoutOrNull(remainingToLongPress) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }

                // 达到长按阈值且手指未移动：触发按住 2x 临时倍速，记录锚点纵坐标用于检测下滑锁定
                if (event == null) {
                    longPressTriggered = true
                    longPressAnchorY = latestSinglePointerY
                    pendingSingleTapActive = false
                    if (gestureController.onLongPressStart(callbacks)) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    continue
                }

                val pressedPointers = event.changes.filter { it.pressed }

                // 全部手指离开屏幕
                if (pressedPointers.isEmpty()) {
                    val isCancelled = event.changes.any { it.isConsumed }
                    when {
                        longPressTriggered -> {
                            longPressTriggered = false
                            if (!isCancelled) {
                                val releaseY = event.changes.firstOrNull()?.position?.y
                                if (releaseY != null) {
                                    val lockThresholdPx = PlayerGestureController.computeLongPressLockThresholdPx(
                                        anchorY = longPressAnchorY,
                                        viewportHeight = height,
                                        preferredThresholdPx = longPressLockThresholdPx,
                                        touchSlopPx = touchSlopPx,
                                    )
                                    val crossed = gestureController.onLongPressMove(
                                        deltaYFromAnchor = releaseY - longPressAnchorY,
                                        lockThresholdPx = lockThresholdPx,
                                    )
                                    if (crossed) {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            }
                            gestureController.onLongPressEnd(
                                callbacks = callbacks,
                                commitLockIfReady = !isCancelled,
                            )
                        }
                        multiTouchUsed -> {
                            multiTouchUsed = false
                            gestureController.onPinchEnd()
                        }
                        singleDragStarted -> {
                            singleDragStarted = false
                            gestureController.onDragEnd(
                                commitSeek = !isCancelled,
                                callbacks = callbacks,
                            )
                        }
                        !movedBeyondSlop && !isCancelled -> {
                            val upTimeMs = System.currentTimeMillis()
                            val withinDoubleTapWindow = pendingSingleTapActive &&
                                (upTimeMs - lastTapTimeMs) <= doubleTapTimeoutMs &&
                                hypot(
                                    (startPos.x - lastTapX).toDouble(),
                                    (startPos.y - lastTapY).toDouble(),
                                ) <= touchSlopPx * 4.5f

                            if (withinDoubleTapWindow) {
                                pendingSingleTapActive = false
                                lastTapTimeMs = 0L
                                gestureController.onDoubleTap(
                                    tapX = startPos.x,
                                    viewportWidth = width,
                                    callbacks = callbacks,
                                )
                            } else {
                                pendingSingleTapActive = true
                                lastTapTimeMs = upTimeMs
                                lastTapX = startPos.x
                                lastTapY = startPos.y
                                gestureController.onSingleTap(callbacks)
                            }
                        }
                    }
                    break
                }

                // 双指及以上：进入双指缩放与平移模式
                if (pressedPointers.size >= 2) {
                    if (longPressTriggered) {
                        longPressTriggered = false
                        gestureController.onLongPressEnd(
                            callbacks = callbacks,
                            commitLockIfReady = false,
                        )
                    }
                    if (singleDragStarted) {
                        singleDragStarted = false
                        gestureController.onDragEnd(commitSeek = false, callbacks = callbacks)
                    }
                    multiTouchUsed = true
                    movedBeyondSlop = true
                    pendingSingleTapActive = false

                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    if (abs(zoom - 1f) > 0.001f || abs(pan.x) > 0.1f || abs(pan.y) > 0.1f) {
                        gestureController.onPinchZoomAndPan(
                            zoomFactor = zoom,
                            panX = pan.x,
                            panY = pan.y,
                            viewportWidth = width,
                            viewportHeight = height,
                        )
                        event.changes.forEach { change ->
                            if (change.positionChanged()) change.consume()
                        }
                    }
                    continue
                }

                if (multiTouchUsed) {
                    continue
                }

                val activeChange = pressedPointers.first()

                // 长按 2x 生效期间：跟踪手指下滑位移，达到阈值进入“松手锁定 2x”态，上滑回撤则取消锁定
                if (longPressTriggered) {
                    val deltaYFromAnchor = activeChange.position.y - longPressAnchorY
                    val lockThresholdPx = PlayerGestureController.computeLongPressLockThresholdPx(
                        anchorY = longPressAnchorY,
                        viewportHeight = height,
                        preferredThresholdPx = longPressLockThresholdPx,
                        touchSlopPx = touchSlopPx,
                    )
                    val crossedIntoLockReady = gestureController.onLongPressMove(
                        deltaYFromAnchor = deltaYFromAnchor,
                        lockThresholdPx = lockThresholdPx,
                    )
                    if (crossedIntoLockReady) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    if (activeChange.positionChanged()) {
                        activeChange.consume()
                    }
                    continue
                }

                latestSinglePointerY = activeChange.position.y

                // 单指滑动处理（亮度 / 音量 / 进度气泡）
                val delta = activeChange.position - activeChange.previousPosition
                val distFromStart = hypot(
                    (activeChange.position.x - startPos.x).toDouble(),
                    (activeChange.position.y - startPos.y).toDouble(),
                ).toFloat()

                val justStartedDrag = !movedBeyondSlop && distFromStart >= touchSlopPx
                if (justStartedDrag) {
                    movedBeyondSlop = true
                    pendingSingleTapActive = false
                    singleDragStarted = true
                    gestureController.onDragStart(
                        startX = startPos.x,
                        startY = startPos.y,
                        viewportHeight = height,
                        callbacks = callbacks,
                    )
                }

                if (singleDragStarted) {
                    // 首帧直接传入相对落点的总位移，避免在状态机内部再等第二个 touchSlop 导致起滑迟滞
                    val updateDeltaX = if (justStartedDrag) activeChange.position.x - startPos.x else delta.x
                    val updateDeltaY = if (justStartedDrag) activeChange.position.y - startPos.y else delta.y
                    if (abs(updateDeltaX) > 0f || abs(updateDeltaY) > 0f) {
                        gestureController.onDragUpdate(
                            deltaX = updateDeltaX,
                            deltaY = updateDeltaY,
                            viewportWidth = width,
                            viewportHeight = height,
                            touchSlopPx = touchSlopPx,
                            callbacks = callbacks,
                        )
                        activeChange.consume()
                    }
                }
            }
        } finally {
            // 手势协程因旋转屏幕或页面退场被取消时，强制收尾避免遗留在拖动预览或长按倍速状态
            if (longPressTriggered) {
                gestureController.onLongPressEnd(
                    callbacks = callbacks,
                    commitLockIfReady = false,
                )
            }
            if (singleDragStarted) {
                gestureController.onDragEnd(commitSeek = true, callbacks = callbacks)
            }
            if (multiTouchUsed) {
                gestureController.onPinchEnd()
            }
        }
    }
}
