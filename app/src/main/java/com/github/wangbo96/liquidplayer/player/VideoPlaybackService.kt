package com.github.wangbo96.liquidplayer.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.github.wangbo96.liquidplayer.R
import com.github.wangbo96.liquidplayer.design.model.BackgroundAudioUi
import com.github.wangbo96.liquidplayer.design.model.DecoderMode
import com.github.wangbo96.liquidplayer.design.model.SleepTimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 后台伴音迷你播放条与睡眠定时器的轻量共享状态，直接供主壳底部浮条与播放页订阅。
 */
data class BackgroundPlaybackState(
    val isActive: Boolean = false,
    val videoId: Long = -1L,
    val contentUri: String = "",
    val title: String = "",
    val subtitle: String = "",
    val thumbnailUri: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.Off,
    val sleepTimerRemainingMs: Long = 0L,
) {
    /** 映射为 `:design` 主壳底部悬浮迷你液态播放条 UI 模型。 */
    fun toBackgroundAudioUi(): BackgroundAudioUi {
        return BackgroundAudioUi(
            isVisible = isActive && title.isNotBlank(),
            videoId = videoId,
            contentUri = contentUri,
            title = title,
            subtitle = subtitle,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            thumbnailUri = thumbnailUri,
        )
    }
}

/**
 * 睡眠定时器状态快照。
 */
data class SleepTimerState(
    val mode: SleepTimerMode = SleepTimerMode.Off,
    val remainingMs: Long = 0L,
)

/**
 * 进程级播放引擎与后台伴音会话协调器：
 * - 让 `PlayerActivity`、`MainActivity`（底部迷你播放条）与 `VideoPlaybackService`（锁屏媒体通知栏）共享同一实例；
 * - 内置睡眠定时器协程（倒计时 N 分钟停止，或“播完当前视频后停止”）；
 * - 提供无需直接绑定 Service 即可调用的快捷暂停/继续/上一集/下一集/关闭接口。
 */
@OptIn(UnstableApi::class)
object LiquidPlayerSessionStore {

    private val lock = Any()
    private val runtimeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var sharedController: LiquidPlayerController? = null
    private var controllerObserverJob: Job? = null
    private var sleepTimerJob: Job? = null

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

    private val _backgroundState = MutableStateFlow(BackgroundPlaybackState())
    val backgroundState: StateFlow<BackgroundPlaybackState> = _backgroundState.asStateFlow()

    private val endOfVideoSleepListener: () -> Unit = {
        if (_sleepTimerState.value.mode == SleepTimerMode.EndOfCurrentVideo) {
            _sleepTimerState.value = SleepTimerState(mode = SleepTimerMode.Off, remainingMs = 0L)
            syncBackgroundState()
        }
    }

    /**
     * 获取或创建进程内共享的 [LiquidPlayerController]。
     */
    fun getOrCreateController(
        context: Context,
        initialDecoderMode: DecoderMode = DecoderMode.Hardware,
        customDataSourceFactory: DataSource.Factory? = null,
    ): LiquidPlayerController {
        synchronized(lock) {
            sharedController?.let { existing ->
                if (customDataSourceFactory != null) {
                    existing.setCustomDataSourceFactory(customDataSourceFactory)
                }
                return existing
            }

            val created = LiquidPlayerController(
                context = context.applicationContext,
                initialDecoderMode = initialDecoderMode,
                customDataSourceFactory = customDataSourceFactory,
            )
            created.addCurrentVideoFinishedListener(endOfVideoSleepListener)
            sharedController = created
            startObservingController(created)
            return created
        }
    }

    fun getControllerOrNull(): LiquidPlayerController? = sharedController

    /**
     * 切入后台伴音播放模式：解绑视频画面并启动前台 [VideoPlaybackService]，同时唤起首页底部迷你播放条。
     */
    fun enterBackgroundAudioMode(context: Context) {
        val controller = sharedController ?: return
        if (controller.state.value.currentItem == null) {
            return
        }
        controller.setBackgroundAudioMode(true)
        VideoPlaybackService.startService(context.applicationContext)
        syncBackgroundState()
    }

    /**
     * 从后台伴音返回全屏视频播放页时调用：保持音频无缝续播并收起底部迷你条。
     */
    fun exitBackgroundAudioMode() {
        val controller = sharedController ?: return
        controller.setBackgroundAudioMode(false)
        syncBackgroundState()
    }

    /**
     * 迷你播放条快捷暂停/继续。
     */
    fun togglePlayPause() {
        sharedController?.togglePlayPause()
    }

    /**
     * 迷你播放条快捷快进/快退（毫秒）。
     */
    fun seekBy(deltaMs: Long) {
        sharedController?.seekBy(deltaMs)
    }

    fun skipToNext() {
        sharedController?.skipToNext()
    }

    fun skipToPrevious() {
        sharedController?.skipToPrevious()
    }

    /**
     * 一键停止后台伴音并关闭前台媒体服务与底部迷你播放条。
     */
    fun stopBackgroundPlaybackAndDismiss(context: Context) {
        cancelSleepTimer()
        sharedController?.let { controller ->
            controller.pause()
            controller.stop()
            controller.setBackgroundAudioMode(false)
        }
        VideoPlaybackService.stopService(context.applicationContext)
        _backgroundState.value = BackgroundPlaybackState()
    }

    /**
     * 启动倒计时睡眠定时器（N 分钟后自动暂停播放，并在后台伴音模式下收起前台服务）。
     */
    fun startSleepTimerMinutes(minutes: Int) {
        val safeMinutes = minutes.coerceIn(1, 720)
        cancelSleepTimerInternal()

        val totalMs = safeMinutes * 60_000L
        _sleepTimerState.value = SleepTimerState(
            mode = SleepTimerMode.Minutes,
            remainingMs = totalMs,
        )
        syncBackgroundState()

        sleepTimerJob = runtimeScope.launch {
            var remaining = totalMs
            while (isActive && remaining > 0L) {
                delay(1_000L)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
                _sleepTimerState.value = SleepTimerState(
                    mode = SleepTimerMode.Minutes,
                    remainingMs = remaining,
                )
                syncBackgroundState()
            }

            if (isActive) {
                sharedController?.pause()
                _sleepTimerState.value = SleepTimerState(mode = SleepTimerMode.Off, remainingMs = 0L)
                syncBackgroundState()
            }
        }
    }

    /**
     * 启动“播完当前视频后停止”睡眠定时器。
     */
    fun startSleepTimerEndOfCurrentVideo() {
        cancelSleepTimerInternal()
        sharedController?.setStopAfterCurrentVideo(true)
        _sleepTimerState.value = SleepTimerState(
            mode = SleepTimerMode.EndOfCurrentVideo,
            remainingMs = 0L,
        )
        syncBackgroundState()
    }

    /**
     * 取消当前激活的睡眠定时器。
     */
    fun cancelSleepTimer() {
        cancelSleepTimerInternal()
        _sleepTimerState.value = SleepTimerState(mode = SleepTimerMode.Off, remainingMs = 0L)
        syncBackgroundState()
    }

    /**
     * 彻底释放全局共享播放器（仅在应用完全退出或无需保活时调用）。
     */
    fun releaseSharedController() {
        synchronized(lock) {
            cancelSleepTimerInternal()
            controllerObserverJob?.cancel()
            controllerObserverJob = null
            sharedController?.removeCurrentVideoFinishedListener(endOfVideoSleepListener)
            sharedController?.release()
            sharedController = null
            _sleepTimerState.value = SleepTimerState()
            _backgroundState.value = BackgroundPlaybackState()
        }
    }

    private fun cancelSleepTimerInternal() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sharedController?.setStopAfterCurrentVideo(false)
    }

    private fun startObservingController(controller: LiquidPlayerController) {
        controllerObserverJob?.cancel()
        controllerObserverJob = runtimeScope.launch {
            controller.state.collect { playerState ->
                publishBackgroundState(playerState, _sleepTimerState.value)
            }
        }
    }

    private fun syncBackgroundState() {
        val controllerState = sharedController?.state?.value ?: PlayerControllerState()
        publishBackgroundState(controllerState, _sleepTimerState.value)
    }

    private fun publishBackgroundState(
        playerState: PlayerControllerState,
        timerState: SleepTimerState,
    ) {
        val item = playerState.currentItem
        val active = playerState.isBackgroundAudioMode && item != null
        _backgroundState.value = BackgroundPlaybackState(
            isActive = active,
            videoId = item?.videoId ?: -1L,
            contentUri = item?.uri?.toString().orEmpty(),
            title = item?.title.orEmpty(),
            subtitle = item?.subtitle.orEmpty(),
            thumbnailUri = item?.thumbnailUri?.toString(),
            isPlaying = playerState.isPlaying,
            positionMs = playerState.positionMs,
            durationMs = playerState.durationMs,
            sleepTimerMode = timerState.mode,
            sleepTimerRemainingMs = timerState.remainingMs,
        )
    }
}

/**
 * Media3 前台后台伴音播放服务（`FOREGROUND_SERVICE_MEDIA_PLAYBACK`）：
 * - 提供系统锁屏媒体通知栏、通知进度条与蓝牙耳机按键控制（播放/暂停/上曲/下曲）；
 * - 监听底层软硬解切换重建 `ExoPlayer` 时自动通过 `mediaSession.setPlayer(newPlayer)` 无缝热切换；
 * - 联动 [LiquidPlayerSessionStore] 的后台伴音状态流与睡眠定时器。
 */
@OptIn(UnstableApi::class)
class VideoPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var controller: LiquidPlayerController? = null

    private val onPlayerRebuilt: (ExoPlayer) -> Unit = { newPlayer ->
        mediaSession?.setPlayer(newPlayer)
    }

    override fun onCreate() {
        super.onCreate()
        ensurePlaybackNotificationChannel()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.player_notification_channel_name)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_play)
            }
        setMediaNotificationProvider(notificationProvider)
        setShowNotificationForIdlePlayer(SHOW_NOTIFICATION_FOR_IDLE_PLAYER_NEVER)

        val shared = LiquidPlayerSessionStore.getOrCreateController(this)
        shared.addPlayerRebuiltListener(onPlayerRebuilt)
        controller = shared

        val sessionBuilder = MediaSession.Builder(this, shared.currentExoPlayer)
            .setId(MEDIA_SESSION_ID)
        buildSessionActivityPendingIntent()?.let { pendingIntent ->
            sessionBuilder.setSessionActivity(pendingIntent)
        }
        mediaSession = sessionBuilder.build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_BACKGROUND) {
            LiquidPlayerSessionStore.stopBackgroundPlaybackAndDismiss(this)
            stopSelf()
            return START_NOT_STICKY
        }
        val result = super.onStartCommand(intent, flags, startId)
        val session = mediaSession
        val player = controller?.currentExoPlayer
        if (intent?.action == ACTION_START_BACKGROUND && session != null && player != null && player.playWhenReady) {
            onUpdateNotification(session, /* startInForegroundRequired = */ true)
        }
        return result
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentState = controller?.state?.value
        // 仅在主动处于后台伴音且仍在播放时保活；其余场景随任务卡片划掉自动停止前台服务
        val keepAlive = currentState?.isBackgroundAudioMode == true && currentState.isPlaying
        if (!keepAlive) {
            pauseAllPlayersAndStopSelf()
        }
    }

    override fun onDestroy() {
        controller?.removePlayerRebuiltListener(onPlayerRebuilt)
        mediaSession?.release()
        mediaSession = null
        controller = null
        super.onDestroy()
    }

    private fun ensurePlaybackNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) != null) {
            return
        }

        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.player_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.player_notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildSessionActivityPendingIntent(): PendingIntent? {
        val launchIntent = Intent().apply {
            component = ComponentName(packageName, PLAYER_ACTIVITY_CLASS_NAME)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return runCatching {
            PendingIntent.getActivity(this, SESSION_ACTIVITY_REQUEST_CODE, launchIntent, flags)
        }.getOrNull()
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "liquid_player_media_playback"
        const val ACTION_START_BACKGROUND = "com.github.wangbo96.liquidplayer.action.START_BACKGROUND"
        const val ACTION_STOP_BACKGROUND = "com.github.wangbo96.liquidplayer.action.STOP_BACKGROUND"

        private const val MEDIA_SESSION_ID = "LiquidPlayerMediaSession"
        private const val PLAYER_ACTIVITY_CLASS_NAME = "com.github.wangbo96.liquidplayer.PlayerActivity"
        private const val SESSION_ACTIVITY_REQUEST_CODE = 2001

        /**
         * 启动后台媒体播放服务：
         * 优先使用普通 startService（从播放页前台切后台时始终允许，避免暂停状态下触发 5 秒前台通知超时异常），
         * Media3 MediaSessionService 会在播放进行中自动提升为 `FOREGROUND_SERVICE_MEDIA_PLAYBACK` 前台服务；
         * 若因后台启动限制被拒，再回落使用 startForegroundService。
         */
        fun startService(context: Context) {
            val intent = Intent(context, VideoPlaybackService::class.java).apply {
                action = ACTION_START_BACKGROUND
            }
            runCatching {
                context.startService(intent)
            }.onFailure {
                runCatching { ContextCompat.startForegroundService(context, intent) }
            }
        }

        /**
         * 快捷停止后台媒体播放服务。
         */
        fun stopService(context: Context) {
            val intent = Intent(context, VideoPlaybackService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}
