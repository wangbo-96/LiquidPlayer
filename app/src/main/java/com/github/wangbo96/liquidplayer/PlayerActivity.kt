package com.github.wangbo96.liquidplayer

import android.Manifest
import android.app.AppOpsManager
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.provider.MediaStore
import android.util.Rational
import android.view.PixelCopy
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.github.wangbo96.liquidplayer.data.prefs.BackgroundLeaveBehavior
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
import com.github.wangbo96.liquidplayer.design.model.PlayerGestureHintUi
import com.github.wangbo96.liquidplayer.design.model.PlayerHudUiState
import com.github.wangbo96.liquidplayer.design.model.PlayerStatusHintIcon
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
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.player.BackgroundAudioEntrySource
import com.github.wangbo96.liquidplayer.player.GestureIndicator
import com.github.wangbo96.liquidplayer.player.LiquidPlayerController
import com.github.wangbo96.liquidplayer.player.PlaybackQueueItem
import com.github.wangbo96.liquidplayer.player.PlayerGestureCallbacks
import com.github.wangbo96.liquidplayer.player.PlayerGestureController
import com.github.wangbo96.liquidplayer.player.PlayerStopAction
import com.github.wangbo96.liquidplayer.player.SubtitleSourceMode
import com.github.wangbo96.liquidplayer.player.SystemBrightnessVolumeHelper
import com.github.wangbo96.liquidplayer.player.VideoPlaybackService
import com.github.wangbo96.liquidplayer.player.VideoPlayerSurface
import com.github.wangbo96.liquidplayer.player.isHomeOrRecentsSystemDialogReason
import com.github.wangbo96.liquidplayer.player.resolvePlayerStopAction
import com.github.wangbo96.liquidplayer.player.shouldEnableAutoPip
import com.github.wangbo96.liquidplayer.player.shouldExitVaultOnBackgroundStop
import com.github.wangbo96.liquidplayer.player.shouldPauseImmediatelyOnPause
import com.github.wangbo96.liquidplayer.player.shouldPauseImmediatelyOnUserLeave
import com.github.wangbo96.liquidplayer.player.shouldPrepareBackgroundAudioOnLeave
import com.github.wangbo96.liquidplayer.player.shouldUseTextureViewSurface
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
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
    private var isCapturingScreenshot: Boolean = false

    // 当前活跃的手势控制器与视口尺寸（供生命周期落盘时同步保存单视频缩放与位置）
    private var activeGestureController: PlayerGestureController? = null
    private var activeViewportSize: IntSize = IntSize.Zero
    private var pendingZoomRestoreMediaId: String? = null

    // 退至后台与画中画生命周期同步状态（禁止在 onStop 里异步读 DataStore 引发竞态或 Android 12+ 后台起服受限）
    private val isLaunchingSystemPickerState = mutableStateOf(false)
    private var isSwitchingToBackgroundAudio: Boolean = false
    private var isEnteringManualPip: Boolean = false
    private var pendingAutoBackgroundAudio: Boolean = false
    private var pendingManualBackgroundAudioAfterPermission: Boolean = false
    private var hasEnteredPipSinceLastResume: Boolean = false
    private var isTopResumedState: Boolean = false
    private var pausedByEarlyLeaveSignal: Boolean = false
    private var isSystemDialogReceiverRegistered: Boolean = false
    private var latestBackgroundBehavior: BackgroundLeaveBehavior = BackgroundLeaveBehavior.AUTO_PIP
    private var latestAutoPipAllowed: Boolean = false
    private var latestFolderPathsById: Map<String, String> = emptyMap()

    // SAF 回调钩子
    private var onExternalSubtitlePicked: ((Uri) -> Unit)? = null
    private var onCustomFontPicked: ((Uri) -> Unit)? = null

    private val externalSubtitlePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        isLaunchingSystemPickerState.value = false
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
        isLaunchingSystemPickerState.value = false
        if (uri != null) {
            onCustomFontPicked?.invoke(uri)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        isLaunchingSystemPickerState.value = false
        if (pendingManualBackgroundAudioAfterPermission) {
            pendingManualBackgroundAudioAfterPermission = false
            switchToManualBackgroundAudioAndFinish()
        }
    }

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

    // 监听系统返回桌面/全面屏上滑手势广播（如 HyperOS 的 reason=fs_gesture 与通用 homekey），
    // 在部分 ROM 推迟到退场动画结束后才回调 onPause/onUserLeaveHint 时第一时间切断声音。
    private val systemDialogCloseReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_CLOSE_SYSTEM_DIALOGS_COMPAT) return
            val reason = intent.getStringExtra(EXTRA_SYSTEM_DIALOG_REASON)
            if (!isHomeOrRecentsSystemDialogReason(reason)) return
            val controller = container.playerSessionStore.getControllerOrNull()
            if (shouldPauseImmediatelyOnUserLeave(
                    behavior = latestBackgroundBehavior,
                    isPrivateVideo = isCurrentSessionPrivate(controller),
                    isFinishing = isFinishing,
                    isChangingConfigurations = isChangingConfigurations,
                    isSwitchingToBackgroundAudio = isSwitchingToBackgroundAudio,
                    isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
                    isInPipMode = isInPipModeState.value,
                    isEnteringManualPip = isEnteringManualPip,
                    canAutoPip = latestAutoPipAllowed,
                    isPipCapable = isPipAllowedBySystem(),
                )
            ) {
                pausePlaybackForEarlyLeaveSignal()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = LiquidApplication.containerOf(this)
        brightnessVolumeHelper = SystemBrightnessVolumeHelper(this)
        hideSystemBars()

        val initialRequest = resolveOrFallbackLaunchRequest(
            intent = intent,
            isActivityRecreation = savedInstanceState != null,
        )
        if (initialRequest == null) {
            finish()
            return
        }
        applyPrivatePrivacyGuard(initialRequest)
        launchRequestFlow.value = initialRequest

        // 尽早将退至后台策略同步到内存，确保 onUserLeaveHint / onPause / onStop 全程同步无延迟读取
        lifecycleScope.launch {
            container.preferencesRepository.preferencesFlow.collect { prefs ->
                latestBackgroundBehavior = prefs.backgroundLeaveBehavior
            }
        }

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
        pausedByEarlyLeaveSignal = false
        val nextRequest = resolveOrFallbackLaunchRequest(intent) ?: return
        applyPrivatePrivacyGuard(nextRequest)
        launchRequestFlow.value = nextRequest
    }

    override fun onStart() {
        super.onStart()
        registerSystemDialogCloseReceiverIfNeeded()
        // 切回前台时立即恢复视频 Surface 绑定并摘除后台通知，避免从桌面/最近任务/锁屏返回后黑屏
        restoreForegroundVideoIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        isTopResumedState = true
        isSwitchingToBackgroundAudio = false
        isEnteringManualPip = false
        hasEnteredPipSinceLastResume = false
        if (!isInPipModeState.value) {
            container.playerSessionStore.clearPipSessionState()
        }
        if (!pendingManualBackgroundAudioAfterPermission) {
            isLaunchingSystemPickerState.value = false
        }
        restoreForegroundVideoIfNeeded()
        resumeIfPausedByCancelledLeave()
        hideSystemBars()
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        isTopResumedState = isTopResumedActivity
        if (isTopResumedActivity) {
            resumeIfPausedByCancelledLeave()
            return
        }
        // Android 10+ 全面屏手势返回桌面时，Launcher 会立刻接管 TopResumed，
        // 而部分系统（如 HyperOS / Shell Transitions）会等到整个退场动画结束后才回调 onPause/onUserLeaveHint；
        // 在失去 TopResumed 时第一时间停声，若用户中途取消手势滑回播放页则自动恢复播放。
        val controller = container.playerSessionStore.getControllerOrNull()
        if (shouldPauseImmediatelyOnPause(
                isFinishing = isFinishing,
                isChangingConfigurations = isChangingConfigurations,
                isSwitchingToBackgroundAudio = isSwitchingToBackgroundAudio,
                behavior = latestBackgroundBehavior,
                isPrivateVideo = isCurrentSessionPrivate(controller),
                isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
                isInPipMode = isInPipModeState.value,
                isEnteringManualPip = isEnteringManualPip,
                isInMultiWindowMode = isInMultiWindowMode,
                isScreenInteractive = isScreenInteractive(),
                canAutoPip = latestAutoPipAllowed,
                isPipCapable = isPipAllowedBySystem(),
            )
        ) {
            pausePlaybackForEarlyLeaveSignal()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            resumeIfPausedByCancelledLeave()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val controller = container.playerSessionStore.getControllerOrNull()
        val isPrivate = isCurrentSessionPrivate(controller)
        val isPlaybackActive = controller?.isPlaybackActiveForBackground() == true
        var pipAutoEnterFailed = false

        // Android 8-11 依赖 onUserLeaveHint 触发自动画中画；Android 12+ 同时配置了 setAutoEnterEnabled
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            if (latestAutoPipAllowed &&
                !isPrivate &&
                !isSwitchingToBackgroundAudio &&
                !isLaunchingSystemPickerState.value &&
                !isInPipModeState.value
            ) {
                if (enterPipModeInternal()) {
                    return
                }
                pipAutoEnterFailed = true
            }
        }

        // 返回桌面/切应用时若最终不会进入画中画或后台伴音，立即切断声音避免拖到后台动画结束（onStop）后才停声
        if (shouldPauseImmediatelyOnUserLeave(
                behavior = latestBackgroundBehavior,
                isPrivateVideo = isPrivate,
                isFinishing = isFinishing,
                isChangingConfigurations = isChangingConfigurations,
                isSwitchingToBackgroundAudio = isSwitchingToBackgroundAudio,
                isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
                isInPipMode = isInPipModeState.value,
                isEnteringManualPip = isEnteringManualPip,
                canAutoPip = latestAutoPipAllowed && !pipAutoEnterFailed,
                isPipCapable = isPipAllowedBySystem() && !pipAutoEnterFailed,
            )
        ) {
            pausePlaybackForEarlyLeaveSignal()
            return
        }

        // 在播放页仍处前台时预热媒体服务，确保 Android 12+ 切出后台伴音时前台服务稳定拉起
        if (shouldPrepareBackgroundAudioOnLeave(
                behavior = latestBackgroundBehavior,
                isSwitchingToBackgroundAudio = isSwitchingToBackgroundAudio,
                isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
                isFinishing = isFinishing,
                isInPipMode = isInPipModeState.value,
                isPrivateVideo = isPrivate,
                isPlaybackActive = isPlaybackActive,
            )
        ) {
            if (container.playerSessionStore.prepareBackgroundAudioService(this)) {
                pendingAutoBackgroundAudio = true
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
        pausedByEarlyLeaveSignal = false
        if (isInPictureInPictureMode) {
            val manualEntry = isEnteringManualPip
            isEnteringManualPip = false
            hasEnteredPipSinceLastResume = true
            container.playerSessionStore.onPlayerPipModeChanged(
                inPipMode = true,
                isManualEntry = manualEntry,
            )
            return
        }
        isEnteringManualPip = false
        container.playerSessionStore.onPlayerPipModeChanged(inPipMode = false)
        // 用户点击画中画关闭按钮（而非还原全屏）时，Activity 已处于 CREATED，立即暂停避免继续发声
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            container.playerSessionStore.getControllerOrNull()?.pause()
        } else {
            hideSystemBars()
        }
    }

    override fun onPause() {
        super.onPause()
        val controller = container.playerSessionStore.getControllerOrNull()
        val isPrivate = isCurrentSessionPrivate(controller)
        val screenInteractive = isScreenInteractive()
        if (shouldPauseImmediatelyOnPause(
                isFinishing = isFinishing,
                isChangingConfigurations = isChangingConfigurations,
                isSwitchingToBackgroundAudio = isSwitchingToBackgroundAudio,
                behavior = latestBackgroundBehavior,
                isPrivateVideo = isPrivate,
                isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
                isInPipMode = isInPipModeState.value,
                isEnteringManualPip = isEnteringManualPip,
                isInMultiWindowMode = isInMultiWindowMode,
                isScreenInteractive = screenInteractive,
                canAutoPip = latestAutoPipAllowed,
                isPipCapable = isPipAllowedBySystem(),
            )
        ) {
            pausePlaybackImmediatelyForExit()
        } else if (controller?.state?.value?.isScrubbing == true) {
            controller.endScrubbing(commit = true)
        }
        persistProgressSyncAsync(incrementPlayCount = false)

        // 直接按电源键锁屏不触发 onUserLeaveHint，在尚处前台的 onPause 中预热后台伴音服务
        if (!screenInteractive &&
            shouldPrepareBackgroundAudioOnLeave(
                behavior = latestBackgroundBehavior,
                isSwitchingToBackgroundAudio = isSwitchingToBackgroundAudio,
                isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
                isFinishing = isFinishing,
                isInPipMode = isInPipModeState.value,
                isPrivateVideo = isPrivate,
                isPlaybackActive = controller?.isPlaybackActiveForBackground() == true,
            )
        ) {
            if (container.playerSessionStore.prepareBackgroundAudioService(this)) {
                pendingAutoBackgroundAudio = true
            }
        }
    }

    override fun onStop() {
        super.onStop()
        pausedByEarlyLeaveSignal = false
        unregisterSystemDialogCloseReceiverIfNeeded()
        val controller = container.playerSessionStore.getControllerOrNull()
        val isPrivate = isCurrentSessionPrivate(controller)
        if (shouldExitVaultOnBackgroundStop(
                isPrivateVideo = isPrivate,
                isChangingConfigurations = isChangingConfigurations,
                isFinishing = isFinishing,
                isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
            )
        ) {
            // 播放保险箱视频时返回桌面或切至后台：立即停播、落盘进度、关闭播放页，并通知主界面退出保险箱回到主界面
            pendingAutoBackgroundAudio = false
            controller?.pauseImmediatelyForExit()
            persistProgressSyncAsync(incrementPlayCount = false)
            container.playerSessionStore.clearPipSessionState()
            if (controller?.state?.value?.isBackgroundAudioMode == true) {
                container.playerSessionStore.exitBackgroundAudioMode(this)
            }
            container.requestExitVaultToMain()
            finish()
            return
        }
        persistProgressSyncAsync(incrementPlayCount = false)
        if (controller == null) return
        val stopAction = resolvePlayerStopAction(
            behavior = latestBackgroundBehavior,
            isChangingConfigurations = isChangingConfigurations,
            isSwitchingToBackgroundAudio = isSwitchingToBackgroundAudio,
            isAlreadyInBackgroundAudioMode = controller.state.value.isBackgroundAudioMode,
            isFinishing = isFinishing,
            isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
            hasEnteredPipSinceLastResume = hasEnteredPipSinceLastResume,
            isScreenInteractive = isScreenInteractive(),
            isPrivateVideo = isPrivate,
            isPlaybackActive = controller.isPlaybackActiveForBackground(),
        )
        when (stopAction) {
            PlayerStopAction.KEEP_AS_IS -> Unit
            PlayerStopAction.ENTER_BACKGROUND_AUDIO -> {
                pendingAutoBackgroundAudio = false
                val entered = container.playerSessionStore.enterBackgroundAudioMode(
                    context = this,
                    entrySource = BackgroundAudioEntrySource.AUTO_LEAVE,
                )
                if (!entered) {
                    controller.pause()
                }
            }
            PlayerStopAction.PAUSE -> {
                controller.pause()
                // 亮屏状态下于画中画内进入 onStop 说明用户手动关闭了 PiP 小窗，立即清理 PiP 会话标记；
                // 锁屏息屏时 PiP 窗口在解锁后仍悬浮于桌面，保留标记以便返回前台时关闭 PiP 回到播放页。
                if (hasEnteredPipSinceLastResume && isScreenInteractive()) {
                    container.playerSessionStore.clearPipSessionState()
                }
                if (pendingAutoBackgroundAudio || controller.state.value.isBackgroundAudioMode) {
                    pendingAutoBackgroundAudio = false
                    container.playerSessionStore.exitBackgroundAudioMode(this)
                }
            }
        }
    }

    override fun onDestroy() {
        pausedByEarlyLeaveSignal = false
        unregisterSystemDialogCloseReceiverIfNeeded()
        if (!isChangingConfigurations) {
            container.playerSessionStore.clearPipSessionState()
        }
        runCatching { unregisterReceiver(batteryReceiver) }
        activeTextureView = null
        activeSurfaceView = null
        activeGestureController = null
        pendingZoomRestoreMediaId = null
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
        DisposableEffect(gestureController) {
            activeGestureController = gestureController
            onDispose {
                if (activeGestureController === gestureController) {
                    activeGestureController = null
                }
            }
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
        var transientStatusHint by remember { mutableStateOf<PlayerGestureHintUi?>(null) }
        var transientStatusHintNonce by remember { mutableLongStateOf(0L) }
        val showTransientStatusHint: (PlayerGestureHintUi) -> Unit = remember {
            { hint ->
                transientStatusHint = hint
                transientStatusHintNonce++
            }
        }
        var aspectRatioMode by remember { mutableStateOf(prefs.savedAspectRatio.toUiAspectRatio()) }
        var orientationLock by remember { mutableStateOf(OrientationLockMode.Sensor) }
        var showSubtitleStyleSheet by remember { mutableStateOf(false) }
        var showDlnaSheet by remember { mutableStateOf(false) }
        var currentClockText by remember { mutableStateOf(formatCurrentClock()) }
        var viewportSize by remember { mutableStateOf(IntSize.Zero) }
        var pendingZoomRestore by remember { mutableStateOf<PendingZoomRestore?>(null) }

        val isPrivateVideo = isPrivateSessionState.value ||
            (playerState.currentItem?.uri?.let(VaultCipherDataSource::isVaultUri) == true)

        // 切换视频（含首次打开、上一集/下一集、自动连播）时自动加载该视频记忆的缩放比例与画面位置
        val currentMediaId = playerState.currentItem?.id
        val currentMediaUri = playerState.currentItem?.uri
        LaunchedEffect(currentMediaId, currentMediaUri) {
            val item = playerState.currentItem
            if (item == null) {
                pendingZoomRestore = null
                pendingZoomRestoreMediaId = null
                return@LaunchedEffect
            }
            val savedTransform = loadSavedZoomTransform(item, isPrivateVideo)
            if (savedTransform != null && abs(savedTransform.scale - 1.0f) > 0.001f) {
                pendingZoomRestoreMediaId = item.id
                pendingZoomRestore = savedTransform
            } else {
                pendingZoomRestore = null
                pendingZoomRestoreMediaId = null
                gestureController.resetTransform()
            }
        }

        // 待视口完成测量后再按归一化偏移精确恢复缩放与位置，避免横竖屏差异导致越界
        LaunchedEffect(pendingZoomRestore, viewportSize, currentMediaId) {
            val pending = pendingZoomRestore ?: return@LaunchedEffect
            if (pending.mediaId != currentMediaId) return@LaunchedEffect
            if (viewportSize.width <= 0 || viewportSize.height <= 0) return@LaunchedEffect
            gestureController.applyNormalizedTransform(
                scale = pending.scale,
                normalizedOffsetX = pending.offsetX,
                normalizedOffsetY = pending.offsetY,
                viewportWidth = viewportSize.width.toFloat(),
                viewportHeight = viewportSize.height.toFloat(),
            )
            pendingZoomRestore = null
            pendingZoomRestoreMediaId = null
        }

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

        // 顶部快捷操作状态提示（与手势提示共享 Clear 光学显影胶囊）停留 1.2 秒后自动消隐
        LaunchedEffect(transientStatusHintNonce) {
            if (transientStatusHint == null) return@LaunchedEffect
            delay(1_200L)
            transientStatusHint = null
        }

        // 用户发起真实手势、拖动进度条或长按倍速时立即让位，避免挡住实时手势反馈
        LaunchedEffect(
            gestureState.indicator,
            playerState.isScrubbing,
            playerState.isTemporarySpeedActive,
        ) {
            if (gestureState.indicator != GestureIndicator.None ||
                playerState.isScrubbing ||
                playerState.isTemporarySpeedActive
            ) {
                transientStatusHint = null
            }
        }

        // 同步系统画中画（PiP）参数与 Android 12+ 自动进画中画开关（与后台伴音严格互斥）
        LaunchedEffect(prefs.backgroundLeaveBehavior) {
            latestBackgroundBehavior = prefs.backgroundLeaveBehavior
        }
        val canAutoPip = shouldEnableAutoPip(
            behavior = prefs.backgroundLeaveBehavior,
            isPlaybackActive = playerState.isPlaying,
            isSwitchingToBackgroundAudio = isSwitchingToBackgroundAudio,
            isLaunchingSystemPicker = isLaunchingSystemPickerState.value,
            isPrivateVideo = isPrivateVideo,
        )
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
                container.playerSessionStore.exitBackgroundAudioMode(this@PlayerActivity)
                return@LaunchedEffect
            }

            if (request.queue.isEmpty()) return@LaunchedEffect
            container.playerSessionStore.exitBackgroundAudioMode(this@PlayerActivity)

            // 应用默认解码器与记忆倍速
            controller.switchDecoderMode(currentPrefs.defaultDecoder.toUiDecoderMode())
            if (currentPrefs.rememberSpeed) {
                controller.setPlaybackSpeed(currentPrefs.savedSpeed)
            } else {
                controller.setPlaybackSpeed(1.0f)
            }
            controller.setAutoPlayNext(currentPrefs.autoPlayNext)

            val targetItem = request.queue[request.startIndex]
            val skipHistoryPersistence = request.isPrivateVideo || targetItem.isEphemeralExternal
            val savedPositionMs = loadSavedPositionMs(targetItem, request.isPrivateVideo)
            val savedHistory = if (!skipHistoryPersistence) {
                container.videoLibraryRepository.getPlayHistory(targetItem.id)
            } else {
                null
            }

            val hasMeaningfulResume = savedPositionMs > 3_000L &&
                (savedHistory?.completed != true)

            if (isFinishing || isDestroyed) return@LaunchedEffect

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
                    if (isFinishing || isDestroyed) return@LaunchedEffect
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
                    pausedByEarlyLeaveSignal = false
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

        val activeGestureHint = gestureState.indicator.toPlayerGestureHintUi()
        val effectiveGestureHint = if (activeGestureHint !is PlayerGestureHintUi.None) {
            activeGestureHint
        } else {
            transientStatusHint ?: PlayerGestureHintUi.None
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
            gestureHint = effectiveGestureHint,
            controlsVisible = controlsVisible,
        )

        // 位于子组件（工具抽屉、字幕样式、弹窗）之前的根返回拦截：
        // 无覆盖层与锁屏拦截时直接走立即停声退出，避免系统退场动画期间继续发声
        BackHandler(enabled = !isInPipModeState.value) {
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
                else -> exitPlayerImmediately()
            }
        }

        LiquidPlayerTheme(
            darkMode = DarkMode.ForceDark,
            glassRenderTier = prefs.glassTier.toUiGlassTier(),
            isPlayerScreen = true,
        ) {
            val resolvedTier = LocalGlassRenderTier.current
            val reduceTransparency = LocalLiquidAccessibility.current.reduceTransparency
            val useTextureSurface = shouldUseTextureViewSurface(
                glassRenderTier = resolvedTier,
                preferPowerSavingSurface = prefs.powerSaveSurfaceView,
                transform = gestureState.transform,
                reduceTransparency = reduceTransparency,
            )
            // FullRefraction 且未开启极致省电 SurfaceView 时，即使开启“降低透明度”也保持实时 videoBackdrop 以渲染真实 32dp 磨砂视频柔光
            val videoBackdrop = if (resolvedTier.usesRealtimeBackdrop && useTextureSurface) {
                rememberLayerBackdrop()
            } else {
                null
            }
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
                    .onSizeChanged {
                        viewportSize = it
                        activeViewportSize = it
                    },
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
                                    onPinchCommit = {
                                        persistProgressSyncAsync(incrementPlayCount = false)
                                    },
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
                                exitPlayerImmediately()
                            },
                            onTogglePlayPause = {
                                pausedByEarlyLeaveSignal = false
                                controller.togglePlayPause()
                                interactionNonce++
                            },
                            onSeekTo = { targetMs ->
                                controller.seekTo(targetMs)
                                interactionNonce++
                            },
                            onScrubStart = {
                                transientStatusHint = null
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
                                val icon = if (nextMode == DecoderMode.Software) {
                                    PlayerStatusHintIcon.DecoderSoftware
                                } else {
                                    PlayerStatusHintIcon.DecoderHardware
                                }
                                showTransientStatusHint(
                                    PlayerGestureHintUi.StatusNotice(
                                        icon = icon,
                                        text = "已无缝切换至 $label",
                                    ),
                                )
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
                                if (isPrivateVideo) {
                                    toastHostState.enqueue(
                                        "私密保险箱视频受隐私保护，不支持画中画播放",
                                        LiquidToastDuration.Long,
                                    )
                                } else {
                                    isEnteringManualPip = true
                                    if (!enterPipModeInternal()) {
                                        isEnteringManualPip = false
                                        toastHostState.enqueue("当前设备不支持系统画中画模式")
                                    }
                                }
                            },
                            onSwitchBackgroundAudio = {
                                if (isPrivateVideo) {
                                    toastHostState.enqueue(
                                        "私密保险箱视频受隐私保护，不支持后台伴音播放",
                                        LiquidToastDuration.Long,
                                    )
                                } else if (!hasNotificationPermission() &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    // 先请求通知权限后再关闭播放页，避免 finish() 立刻打断系统权限弹窗
                                    pendingManualBackgroundAudioAfterPermission = true
                                    disableAutoPipForSystemTransition(
                                        videoWidth = playerState.videoWidth,
                                        videoHeight = playerState.videoHeight,
                                    )
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    switchToManualBackgroundAudioAndFinish()
                                }
                                interactionNonce++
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
                                showTransientStatusHint(PlayerGestureHintUi.SpeedUnlocked(restored))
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
                                showTransientStatusHint(
                                    PlayerGestureHintUi.StatusNotice(
                                        icon = PlayerStatusHintIcon.Mirror,
                                        text = if (mirrored) "已开启画面水平镜像" else "已关闭画面镜像",
                                    ),
                                )
                                interactionNonce++
                            },
                            onResetZoom = {
                                pendingZoomRestore = null
                                pendingZoomRestoreMediaId = null
                                gestureController.resetTransform()
                                persistProgressSyncAsync(incrementPlayCount = false)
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
                                showTransientStatusHint(
                                    PlayerGestureHintUi.StatusNotice(
                                        icon = PlayerStatusHintIcon.Orientation,
                                        text = label,
                                    ),
                                )
                                interactionNonce++
                            },
                            onSetAbPointA = {
                                controller.setAbRepeatPointA()
                                showTransientStatusHint(
                                    PlayerGestureHintUi.AbPoint(
                                        "已标记 A 点：${formatDurationMs(controller.state.value.positionMs)}",
                                    ),
                                )
                                interactionNonce++
                            },
                            onSetAbPointB = {
                                val ok = controller.setAbRepeatPointB()
                                if (ok) {
                                    showTransientStatusHint(
                                        PlayerGestureHintUi.AbPoint("已开启 A-B 区间循环复读"),
                                    )
                                } else {
                                    toastHostState.enqueue("B 点必须晚于 A 点至少 0.5 秒")
                                }
                                interactionNonce++
                            },
                            onClearAbRepeat = {
                                controller.clearAbRepeat()
                                showTransientStatusHint(
                                    PlayerGestureHintUi.AbPoint("已清除 A-B 复读区间"),
                                )
                                interactionNonce++
                            },
                            onSelectSleepTimer = { mode, minutes ->
                                when (mode) {
                                    SleepTimerMode.Off -> {
                                        container.playerSessionStore.cancelSleepTimer()
                                        showTransientStatusHint(
                                            PlayerGestureHintUi.StatusNotice(
                                                icon = PlayerStatusHintIcon.SleepTimer,
                                                text = "已关闭睡眠定时器",
                                            ),
                                        )
                                    }
                                    SleepTimerMode.Minutes -> {
                                        container.playerSessionStore.startSleepTimerMinutes(minutes)
                                        showTransientStatusHint(
                                            PlayerGestureHintUi.StatusNotice(
                                                icon = PlayerStatusHintIcon.SleepTimer,
                                                text = "将在 $minutes 分钟后自动停止播放",
                                            ),
                                        )
                                    }
                                    SleepTimerMode.EndOfCurrentVideo -> {
                                        container.playerSessionStore.startSleepTimerEndOfCurrentVideo()
                                        showTransientStatusHint(
                                            PlayerGestureHintUi.StatusNotice(
                                                icon = PlayerStatusHintIcon.SleepTimer,
                                                text = "将在播完当前视频后自动停止",
                                            ),
                                        )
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
                                disableAutoPipForSystemTransition(
                                    videoWidth = playerState.videoWidth,
                                    videoHeight = playerState.videoHeight,
                                )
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
                                showTransientStatusHint(
                                    PlayerGestureHintUi.StatusNotice(
                                        icon = if (repeatOne) {
                                            PlayerStatusHintIcon.RepeatOne
                                        } else {
                                            PlayerStatusHintIcon.Repeat
                                        },
                                        text = if (repeatOne) "已开启单视频循环" else "已关闭单视频循环",
                                    ),
                                )
                                interactionNonce++
                            },
                            onSubtitlePositionDragFinished = { fraction ->
                                coroutineScope.launch {
                                    container.preferencesRepository.setSubtitleBottomMarginFraction(fraction)
                                }
                            },
                            onCaptureScreenshot = {
                                interactionNonce++
                                if (isPrivateVideo) {
                                    // 隐私红线：私密保险箱视频受隐私保护，严禁将画面导出至公开相册
                                    toastHostState.enqueue("私密保险箱视频受隐私保护，禁止导出截图")
                                } else if (!isCapturingScreenshot) {
                                    isCapturingScreenshot = true
                                    val videoTitle = playerState.currentItem?.title.orEmpty()
                                    val mirrored = gestureState.transform.isMirrored
                                    coroutineScope.launch {
                                        try {
                                            val captured = captureCurrentVideoFrameBitmap(isMirrored = mirrored)
                                            if (captured == null) {
                                                toastHostState.enqueue("截图失败：当前视频画面尚未就绪")
                                                return@launch
                                            }
                                            val saveResult = withContext(Dispatchers.IO) {
                                                try {
                                                    saveScreenshotToGallery(
                                                        bitmap = captured,
                                                        videoTitle = videoTitle,
                                                    )
                                                } finally {
                                                    if (!captured.isRecycled) {
                                                        captured.recycle()
                                                    }
                                                }
                                            }
                                            saveResult.onSuccess {
                                                toastHostState.enqueue("截图已保存至相册 Pictures/LiquidPlayer")
                                            }.onFailure { err ->
                                                toastHostState.enqueue("保存截图失败：${err.message ?: "存储空间不足或权限受限"}")
                                            }
                                        } finally {
                                            isCapturingScreenshot = false
                                        }
                                    }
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
                            disableAutoPipForSystemTransition(
                                videoWidth = playerState.videoWidth,
                                videoHeight = playerState.videoHeight,
                            )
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

    private fun resolveOrFallbackLaunchRequest(
        intent: Intent?,
        isActivityRecreation: Boolean = false,
    ): PlayerLaunchRequest? {
        val existingController = container.playerSessionStore.getControllerOrNull()
        val activeItem = existingController?.state?.value?.currentItem
        // 若 Activity 因系统回收/不保留活动重建且进程内仍有活跃播放会话，直接接管当前播放而不重头加载
        if (isActivityRecreation && activeItem != null) {
            return PlayerLaunchRequest(
                queue = emptyList(),
                startIndex = 0,
                isPrivateVideo = VaultCipherDataSource.isVaultUri(activeItem.uri),
                resumeActiveBackgroundSession = true,
            )
        }
        val parsed = PlayerLaunchContract.parseLaunchRequest(this, intent)
        if (parsed != null) {
            return parsed
        }
        // 从系统锁屏媒体通知栏点回播放页时 Intent 无额外参数，自动恢复当前活跃播放会话
        if (activeItem == null) return null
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
            latestAutoPipAllowed = false
            updateSystemPipParams(videoWidth = 16, videoHeight = 9, autoEnterEnabled = false)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private suspend fun loadSavedPositionMs(item: PlaybackQueueItem, isPrivate: Boolean): Long {
        if (isPrivate || VaultCipherDataSource.isVaultUri(item.uri)) {
            val vaultId = VaultCipherDataSource.extractVaultId(item.uri) ?: item.id
            return container.database.vaultVideoDao().getById(vaultId)?.lastPositionMs ?: 0L
        }
        if (item.isEphemeralExternal) {
            return item.startPositionMs
        }
        val historyPos = container.videoLibraryRepository.getPlayHistory(item.id)?.lastPositionMs
        return historyPos ?: item.startPositionMs
    }

    private suspend fun loadSavedZoomTransform(
        item: PlaybackQueueItem,
        isPrivate: Boolean,
    ): PendingZoomRestore? {
        if (isPrivate || VaultCipherDataSource.isVaultUri(item.uri)) {
            val vaultId = VaultCipherDataSource.extractVaultId(item.uri) ?: item.id
            val vault = container.database.vaultVideoDao().getById(vaultId) ?: return null
            return PendingZoomRestore(
                mediaId = item.id,
                scale = vault.zoomScale,
                offsetX = vault.zoomOffsetX,
                offsetY = vault.zoomOffsetY,
            )
        }
        if (item.isEphemeralExternal) {
            return null
        }
        val history = container.videoLibraryRepository.getPlayHistory(item.id) ?: return null
        return PendingZoomRestore(
            mediaId = item.id,
            scale = history.zoomScale,
            offsetX = history.zoomOffsetX,
            offsetY = history.zoomOffsetY,
        )
    }

    private fun persistProgressSyncAsync(incrementPlayCount: Boolean) {
        val controller = container.playerSessionStore.getControllerOrNull() ?: return
        lifecycleScope.launch {
            withContext(NonCancellable) {
                persistCurrentProgress(controller, incrementPlayCount = incrementPlayCount)
            }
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

        // 若当前视频的记忆缩放尚未完成应用，则暂不覆盖数据库中已保存的缩放比例与位置
        val zoomTriple = if (pendingZoomRestoreMediaId == item.id) {
            null
        } else {
            activeGestureController?.exportNormalizedTransform(
                viewportWidth = activeViewportSize.width.toFloat(),
                viewportHeight = activeViewportSize.height.toFloat(),
            )
        }

        // 私密视频进度严格隔离保存在 VaultVideo 表中，绝不写入公开 PlayHistory
        if (isPrivateSessionState.value || VaultCipherDataSource.isVaultUri(item.uri)) {
            val vaultId = VaultCipherDataSource.extractVaultId(item.uri) ?: item.id
            val effectivePos = if (durationMs > 0L && positionMs >= (durationMs * 0.95).toLong()) 0L else positionMs
            val vaultDao = container.database.vaultVideoDao()
            vaultDao.updatePlaybackProgress(
                vaultId = vaultId,
                positionMs = effectivePos,
                playedAtMs = System.currentTimeMillis(),
            )
            if (zoomTriple != null) {
                vaultDao.updateZoomTransform(
                    vaultId = vaultId,
                    zoomScale = zoomTriple.first,
                    zoomOffsetX = zoomTriple.second,
                    zoomOffsetY = zoomTriple.third,
                )
            }
            return
        }

        // 外部应用通过临时授权传入的一次性视频（如微信/浏览器/网盘 FileProvider）：
        // 退出播放页后临时 URI 权限即会失效，禁止写入公开 PlayHistory 污染“最近播放”列表
        if (item.isEphemeralExternal) {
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
            zoomScale = zoomTriple?.first,
            zoomOffsetX = zoomTriple?.second,
            zoomOffsetY = zoomTriple?.third,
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

    /**
     * 检查设备支持且用户未在系统设置中禁用当前应用的画中画权限。
     */
    private fun isPipAllowedBySystem(): Boolean {
        if (!isPipSupportedOnDevice()) return false
        return runCatching {
            val appOps = getSystemService(AppOpsManager::class.java) ?: return@runCatching true
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                    Process.myUid(),
                    packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                    Process.myUid(),
                    packageName,
                )
            }
            mode != AppOpsManager.MODE_IGNORED && mode != AppOpsManager.MODE_ERRORED
        }.getOrDefault(true)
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

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isCurrentSessionPrivate(controller: LiquidPlayerController?): Boolean {
        if (isPrivateSessionState.value) return true
        val uri = controller?.state?.value?.currentItem?.uri ?: return false
        return VaultCipherDataSource.isVaultUri(uri)
    }

    private fun isScreenInteractive(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java) ?: return true
        return powerManager.isInteractive
    }

    /**
     * 打开系统文件选择器或权限弹窗前，同步关闭自动画中画并标记系统弹窗过渡态，防止误入 PiP 或后台伴音。
     */
    private fun disableAutoPipForSystemTransition(videoWidth: Int, videoHeight: Int) {
        isLaunchingSystemPickerState.value = true
        latestAutoPipAllowed = false
        updateSystemPipParams(
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            autoEnterEnabled = false,
        )
    }

    private fun registerSystemDialogCloseReceiverIfNeeded() {
        if (isSystemDialogReceiverRegistered) return
        val registered = runCatching {
            ContextCompat.registerReceiver(
                this,
                systemDialogCloseReceiver,
                IntentFilter(ACTION_CLOSE_SYSTEM_DIALOGS_COMPAT),
                ContextCompat.RECEIVER_EXPORTED,
            )
            true
        }.getOrDefault(false)
        isSystemDialogReceiverRegistered = registered
    }

    private fun unregisterSystemDialogCloseReceiverIfNeeded() {
        if (!isSystemDialogReceiverRegistered) return
        isSystemDialogReceiverRegistered = false
        runCatching { unregisterReceiver(systemDialogCloseReceiver) }
    }

    /**
     * 响应返回桌面早期手势/焦点信号立即停声，并仅在原本处于播放中时记录可恢复标记，
     * 以便用户中途取消上滑手势滑回播放页时自动续播。
     */
    private fun pausePlaybackForEarlyLeaveSignal() {
        if (!::container.isInitialized) return
        val controller = container.playerSessionStore.getControllerOrNull() ?: return
        if (controller.isPlaybackActiveForBackground()) {
            pausedByEarlyLeaveSignal = true
        }
        pausePlaybackImmediatelyForExit()
    }

    /**
     * 若用户上滑返回桌面中途反悔滑回播放页（尚未进入 onStop），在窗口与顶层焦点恢复后自动续播。
     */
    private fun resumeIfPausedByCancelledLeave() {
        if (!pausedByEarlyLeaveSignal) return
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        if (!hasWindowFocus()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !isTopResumedState) return
        pausedByEarlyLeaveSignal = false
        container.playerSessionStore.getControllerOrNull()?.play()
    }

    /**
     * 立即暂停底层播放声音并清理未生效的后台伴音预热态，
     * 确保返回退出、切往桌面或锁屏停播时在退场动画结束前即切断音频输出。
     */
    private fun pausePlaybackImmediatelyForExit() {
        if (!::container.isInitialized) return
        val controller = container.playerSessionStore.getControllerOrNull() ?: return
        controller.pauseImmediatelyForExit()
        if (pendingAutoBackgroundAudio || controller.state.value.isBackgroundAudioMode) {
            pendingAutoBackgroundAudio = false
            container.playerSessionStore.exitBackgroundAudioMode(this)
        }
    }

    /**
     * 在播放页触发返回（系统返回键/返回手势或左上角返回按钮）时立即关闭声音、落盘进度并退出，
     * 避免等待退场动画与横竖屏切换完成进入 `onStop()` 后才停止声音。
     */
    private fun exitPlayerImmediately() {
        if (isFinishing || isSwitchingToBackgroundAudio) return
        pausedByEarlyLeaveSignal = false
        pausePlaybackImmediatelyForExit()
        latestAutoPipAllowed = false
        val state = container.playerSessionStore.getControllerOrNull()?.state?.value
        updateSystemPipParams(
            videoWidth = state?.videoWidth ?: 16,
            videoHeight = state?.videoHeight ?: 9,
            autoEnterEnabled = false,
        )
        persistProgressSyncAsync(incrementPlayCount = false)
        finish()
    }

    private fun switchToManualBackgroundAudioAndFinish() {
        val controller = container.playerSessionStore.getControllerOrNull()
        if (isCurrentSessionPrivate(controller)) {
            return
        }
        val state = controller?.state?.value
        pausedByEarlyLeaveSignal = false
        isSwitchingToBackgroundAudio = true
        latestAutoPipAllowed = false
        updateSystemPipParams(
            videoWidth = state?.videoWidth ?: 16,
            videoHeight = state?.videoHeight ?: 9,
            autoEnterEnabled = false,
        )
        container.playerSessionStore.enterBackgroundAudioMode(
            context = this,
            entrySource = BackgroundAudioEntrySource.MANUAL_IN_APP,
        )
        finish()
    }

    private fun restoreForegroundVideoIfNeeded() {
        val controller = container.playerSessionStore.getControllerOrNull()
        val inBackgroundMode = controller?.state?.value?.isBackgroundAudioMode == true
        if (inBackgroundMode) {
            pendingAutoBackgroundAudio = false
            container.playerSessionStore.exitBackgroundAudioMode(this)
        } else if (pendingAutoBackgroundAudio) {
            pendingAutoBackgroundAudio = false
            VideoPlaybackService.exitBackgroundService(this)
        }
    }

    private fun formatCurrentClock(): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    /**
     * 从当前活跃的视频渲染视图（TextureView 或 SurfaceView）抓取视频帧，
     * 并在开启了画面水平镜像时自动对齐镜像翻转方向。
     */
    private suspend fun captureCurrentVideoFrameBitmap(isMirrored: Boolean): Bitmap? {
        val textureView = activeTextureView
        val rawBitmap: Bitmap? = if (textureView != null &&
            textureView.isAvailable &&
            textureView.width > 0 &&
            textureView.height > 0
        ) {
            runCatching { textureView.bitmap }.getOrNull()
        } else {
            val surfaceView = activeSurfaceView
            if (surfaceView != null &&
                surfaceView.width > 0 &&
                surfaceView.height > 0 &&
                surfaceView.holder.surface != null &&
                surfaceView.holder.surface.isValid
            ) {
                requestSurfaceViewPixelCopy(surfaceView)
            } else {
                null
            }
        }
        val source = rawBitmap ?: return null
        val softwareBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            source.config == Bitmap.Config.HARDWARE
        ) {
            val copied = source.copy(Bitmap.Config.ARGB_8888, false)
            source.recycle()
            copied ?: return null
        } else {
            source
        }
        if (!isMirrored) {
            return softwareBitmap
        }
        return runCatching {
            val flipMatrix = Matrix().apply { preScale(-1f, 1f) }
            val flipped = Bitmap.createBitmap(
                softwareBitmap,
                0,
                0,
                softwareBitmap.width,
                softwareBitmap.height,
                flipMatrix,
                true,
            )
            if (flipped !== softwareBitmap) {
                softwareBitmap.recycle()
            }
            flipped
        }.getOrDefault(softwareBitmap)
    }

    /**
     * 使用 Android 7.0+ (API 24+) PixelCopy 从硬件直出 SurfaceView 异步截取当前视频帧。
     */
    private suspend fun requestSurfaceViewPixelCopy(surfaceView: SurfaceView): Bitmap? {
        val width = surfaceView.width
        val height = surfaceView.height
        if (width <= 0 || height <= 0) return null
        val targetBitmap = runCatching {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return null

        return suspendCancellableCoroutine { continuation ->
            try {
                PixelCopy.request(
                    surfaceView,
                    targetBitmap,
                    { copyResult ->
                        if (copyResult == PixelCopy.SUCCESS) {
                            if (continuation.isActive) {
                                continuation.resume(targetBitmap)
                            } else {
                                targetBitmap.recycle()
                            }
                        } else {
                            targetBitmap.recycle()
                            if (continuation.isActive) {
                                continuation.resume(null)
                            }
                        }
                    },
                    Handler(Looper.getMainLooper()),
                )
            } catch (_: Throwable) {
                targetBitmap.recycle()
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        }
    }

    /**
     * 将视频帧以无损 PNG 写入系统相册 `Pictures/LiquidPlayer`（API 29+ 走分区存储 RELATIVE_PATH，
     * API 24-28 写入公共 Pictures 目录并主动通知 MediaScanner 索引）。
     */
    private fun saveScreenshotToGallery(bitmap: Bitmap, videoTitle: String): Result<Uri> = runCatching {
        if (isPrivateSessionState.value) {
            throw SecurityException("私密保险箱视频受隐私保护，禁止导出截图")
        }
        val cleanTitle = videoTitle
            .substringBeforeLast('.', videoTitle)
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), "_")
            .trim('_', ' ')
            .take(48)
            .ifBlank { "Video" }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val fileName = "LiquidPlayer_${cleanTitle}_$timestamp.png"
        val nowSec = System.currentTimeMillis() / 1000L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LiquidPlayer")
                put(MediaStore.Images.Media.DATE_ADDED, nowSec)
                put(MediaStore.Images.Media.DATE_MODIFIED, nowSec)
                put(MediaStore.Images.Media.WIDTH, bitmap.width)
                put(MediaStore.Images.Media.HEIGHT, bitmap.height)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val insertedUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法创建系统相册记录")
            try {
                val compressedOk = contentResolver.openOutputStream(insertedUri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: throw IOException("无法打开相册输出流")
                if (!compressedOk) {
                    throw IOException("图像编码失败")
                }
                val publishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                contentResolver.update(insertedUri, publishValues, null, null)
                insertedUri
            } catch (err: Throwable) {
                runCatching { contentResolver.delete(insertedUri, null, null) }
                throw err
            }
        } else {
            @Suppress("DEPRECATION")
            val picturesRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val targetDir = File(picturesRoot, "LiquidPlayer")
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                throw IOException("无法创建 Pictures/LiquidPlayer 目录")
            }
            val targetFile = File(targetDir, fileName)
            val compressedOk = FileOutputStream(targetFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (!compressedOk) {
                runCatching { targetFile.delete() }
                throw IOException("图像编码失败")
            }
            MediaScannerConnection.scanFile(
                applicationContext,
                arrayOf(targetFile.absolutePath),
                arrayOf("image/png"),
                null,
            )
            Uri.fromFile(targetFile)
        }
    }

    companion object {
        private const val EXTERNAL_SUBTITLE_TRACK_ID = "external_subtitle_track"
        private const val ACTION_CLOSE_SYSTEM_DIALOGS_COMPAT = "android.intent.action.CLOSE_SYSTEM_DIALOGS"
        private const val EXTRA_SYSTEM_DIALOG_REASON = "reason"
    }
}

private data class PendingZoomRestore(
    val mediaId: String,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
)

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
    onPinchCommit: () -> Unit = {},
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
                            onPinchCommit()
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
                onPinchCommit()
            }
        }
    }
}
