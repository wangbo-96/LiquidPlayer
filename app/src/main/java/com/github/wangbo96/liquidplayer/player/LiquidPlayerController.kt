package com.github.wangbo96.liquidplayer.player

import android.content.Context
import android.net.Uri
import android.view.SurfaceView
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.ScrubbingModeParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.github.wangbo96.liquidplayer.design.model.DecoderMode
import com.github.wangbo96.liquidplayer.design.model.MediaTrackUi
import com.github.wangbo96.liquidplayer.vault.VaultCipherDataSource
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs

/**
 * 播放队列中的单个视频条目。
 */
data class PlaybackQueueItem(
    val id: String,
    val uri: Uri,
    val title: String,
    val subtitle: String = "",
    val thumbnailUri: Uri? = null,
    val startPositionMs: Long = 0L,
    val videoId: Long = -1L,
    /** 是否为外部应用临时授权传入的一次性视频（退出后授权失效，不写入公开 PlayHistory） */
    val isEphemeralExternal: Boolean = false,
)

/**
 * 播放队列循环模式。
 */
enum class PlaybackRepeatMode {
    /** 顺序播放至队尾停止 */
    OFF,
    /** 单视频循环 */
    REPEAT_ONE,
    /** 列表全部循环 */
    REPEAT_ALL,
}

/**
 * 音轨或内封字幕轨的统一描述。
 */
data class PlayerTrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val formatId: String?,
    val label: String,
    val language: String,
    val codec: String,
    val channelCount: Int,
    val isSelected: Boolean,
    val isSupported: Boolean,
) {
    /** 映射为 `:design` 轨道选择抽屉使用的 UI 模型。 */
    fun toMediaTrackUi(): MediaTrackUi {
        return MediaTrackUi(
            id = id,
            label = label,
            language = language,
            codec = codec,
            isSelected = isSelected,
            isExternal = false,
        )
    }
}

/**
 * 播放引擎完整运行态快照，供播放页 HUD、后台伴音服务与迷你播放条订阅。
 */
data class PlayerControllerState(
    val currentItem: PlaybackQueueItem? = null,
    val queue: List<PlaybackQueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isScrubbing: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val decoderMode: DecoderMode = DecoderMode.Hardware,
    val playbackSpeed: Float = 1.0f,
    val effectiveSpeed: Float = 1.0f,
    val isTemporarySpeedActive: Boolean = false,
    val isSpeedLockedByGesture: Boolean = false,
    val speedBeforeGestureLock: Float? = null,
    val volume: Float = 1.0f,
    val repeatMode: PlaybackRepeatMode = PlaybackRepeatMode.OFF,
    val autoPlayNext: Boolean = true,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val pixelWidthHeightRatio: Float = 1.0f,
    val abRepeatStartMs: Long? = null,
    val abRepeatEndMs: Long? = null,
    val audioTracks: List<PlayerTrackOption> = emptyList(),
    val subtitleTracks: List<PlayerTrackOption> = emptyList(),
    val embeddedSubtitlesDisabled: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val isBackgroundAudioMode: Boolean = false,
    val lastErrorMessage: String? = null,
)

/**
 * Liquid Player 核心播放控制器：
 * - 封装 Media3 [ExoPlayer] + NextLib [NextRenderersFactory]（FFmpeg 全格式音视频软解）；
 * - 支持硬解优先（`EXTENSION_RENDERER_MODE_ON`）与软解优先（`EXTENSION_RENDERER_MODE_PREFER`）原地一键无缝切换；
 * - 默认注入 `VaultCipherDataSource.RoutingFactory`，自动识别 `liquidvault://` 流式解密播放，同时允许外部覆写自定义 `DataSource.Factory`；
 * - 集成播放队列、0.25x-4.0x 倍速与临时长按 2x、AB 区间复读、多音轨/内封字幕轨切换、外挂字幕同步与硬件音效联动。
 */
@OptIn(UnstableApi::class)
class LiquidPlayerController(
    context: Context,
    initialDecoderMode: DecoderMode = DecoderMode.Hardware,
    customDataSourceFactory: DataSource.Factory? = null,
    val audioEffects: PlayerAudioEffects = PlayerAudioEffects(),
    val subtitleManager: SubtitleManager = SubtitleManager(context.applicationContext),
) {

    /**
     * 切换软硬解码器时用于跨 ExoPlayer 实例精准还原轨道的轻量指纹。
     */
    private data class TrackRestoreKey(
        val formatId: String?,
        val language: String,
        val label: String,
        val groupIndex: Int,
        val trackIndex: Int,
    )

    private val appContext = context.applicationContext
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // 允许外部传入自定义 DataSource.Factory；未传入时默认使用自动路由保险箱密文与普通本地视频的 RoutingFactory
    private var dataSourceFactory: DataSource.Factory =
        customDataSourceFactory ?: VaultCipherDataSource.RoutingFactory(appContext)

    private val playerRebuiltListeners = CopyOnWriteArrayList<(ExoPlayer) -> Unit>()
    private val currentVideoFinishedListeners = CopyOnWriteArrayList<() -> Unit>()

    private var queueItems: List<PlaybackQueueItem> = emptyList()
    private var normalPlaybackSpeed: Float = 1.0f
    private var temporaryPlaybackSpeed: Float = 2.0f
    private var isTemporarySpeedActive: Boolean = false
    /** 由长按 2x 下滑锁定前的原倍速；非空表示当前正处于手势锁定倍速状态 */
    private var speedBeforeTemporaryLock: Float? = null
    private var repeatMode: PlaybackRepeatMode = PlaybackRepeatMode.OFF
    private var autoPlayNext: Boolean = true
    private var stopAfterCurrentVideo: Boolean = false
    private var decoderMode: DecoderMode = initialDecoderMode

    private var attachedTextureView: TextureView? = null
    private var attachedSurfaceView: SurfaceView? = null
    private var isBackgroundAudioMode: Boolean = false

    // 连续拖动进度（横滑手势 / 拖动进度条）实时出帧预览状态
    private var isScrubbing: Boolean = false
    private var isExoScrubbingActive: Boolean = false
    private var wasPlayingBeforeScrubbing: Boolean = false
    private var scrubStartPositionMs: Long = 0L
    private var latestScrubTargetMs: Long = 0L
    private var lastDispatchedScrubPositionMs: Long = C.TIME_UNSET

    private var pendingAudioTrackRestore: TrackRestoreKey? = null
    private var pendingSubtitleTrackRestore: TrackRestoreKey? = null
    private var pendingTextTrackDisabled: Boolean? = null

    private var tickerJob: Job? = null
    private var isReleased: Boolean = false

    private val _state = MutableStateFlow(PlayerControllerState(decoderMode = initialDecoderMode))
    val state: StateFlow<PlayerControllerState> = _state.asStateFlow()

    private var exoPlayer: ExoPlayer = createExoPlayer(initialDecoderMode)

    /** 暴露当前底层 ExoPlayer 实例（供 MediaSession 绑定）。 */
    val currentExoPlayer: ExoPlayer
        get() = exoPlayer

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncProgressLoop()
            refreshSnapshot()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && stopAfterCurrentVideo && !isScrubbing) {
                notifyStopAfterCurrentVideoReached()
            }
            syncProgressLoop()
            refreshSnapshot()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady &&
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                stopAfterCurrentVideo &&
                !isScrubbing
            ) {
                notifyStopAfterCurrentVideoReached()
            }
            refreshSnapshot()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // 切换到新视频时自动清除旧视频的 AB 复读区间与外挂字幕
            clearAbRepeat()
            subtitleManager.clearExternalSubtitle()
            refreshSnapshot()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _state.value = _state.value.copy(
                videoWidth = videoSize.width,
                videoHeight = videoSize.height,
                pixelWidthHeightRatio = if (videoSize.pixelWidthHeightRatio > 0f) {
                    videoSize.pixelWidthHeightRatio
                } else {
                    1.0f
                },
            )
        }

        override fun onTracksChanged(tracks: Tracks) {
            // 拖动预览期间 ScrubbingMode 会临时禁用音轨以加速视频出帧，忽略该瞬态轨道回调避免 UI 闪动
            if (isScrubbing) {
                return
            }
            applyPendingTrackRestoration(tracks)
            refreshTracksSnapshot(tracks)
        }

        override fun onCues(cueGroup: CueGroup) {
            val lines = cueGroup.cues.mapNotNull { cue ->
                cue.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            }
            subtitleManager.updateEmbeddedCues(lines)
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            audioEffects.attachToAudioSession(audioSessionId)
        }

        override fun onPlayerError(error: PlaybackException) {
            val message = error.localizedMessage ?: "播放失败（错误码 ${error.errorCode}）"
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                lastErrorMessage = message,
            )
        }
    }

    init {
        exoPlayer.addListener(playerListener)
        audioEffects.attachToAudioSession(exoPlayer.audioSessionId)
        applyPauseAtEndPolicy()
    }

    /**
     * 监听底层 ExoPlayer 因切换软硬解码器而原地重建的事件（主要供 VideoPlaybackService 同步 MediaSession）。
     */
    fun addPlayerRebuiltListener(listener: (ExoPlayer) -> Unit) {
        playerRebuiltListeners.add(listener)
    }

    fun removePlayerRebuiltListener(listener: (ExoPlayer) -> Unit) {
        playerRebuiltListeners.remove(listener)
    }

    /**
     * 监听“播完当前视频后停止”的完成触发事件（供睡眠定时器复位状态）。
     */
    fun addCurrentVideoFinishedListener(listener: () -> Unit) {
        currentVideoFinishedListeners.add(listener)
    }

    fun removeCurrentVideoFinishedListener(listener: () -> Unit) {
        currentVideoFinishedListeners.remove(listener)
    }

    /**
     * 替换自定义 DataSource.Factory（如接入新的流式协议或测试桩），下次重建播放器或切集生效；
     * 传入 null 恢复默认的 `VaultCipherDataSource.RoutingFactory`。
     */
    fun setCustomDataSourceFactory(factory: DataSource.Factory?) {
        dataSourceFactory = factory ?: VaultCipherDataSource.RoutingFactory(appContext)
    }

    /**
     * 加载完整播放列表并从指定索引与进度开始播放。
     */
    fun setPlaylist(
        items: List<PlaybackQueueItem>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true,
    ) {
        if (isReleased || items.isEmpty()) {
            return
        }
        cancelScrubbingIfActive(restorePosition = false)

        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        val initialPosition = startPositionMs.coerceAtLeast(0L)

        queueItems = items.toList()
        pendingAudioTrackRestore = null
        pendingSubtitleTrackRestore = null
        pendingTextTrackDisabled = null
        clearAbRepeat()
        subtitleManager.clearExternalSubtitle()

        val mediaItems = queueItems.map(::buildMediaItem)
        exoPlayer.setMediaItems(mediaItems, safeIndex, initialPosition)
        exoPlayer.playbackParameters = PlaybackParameters(getTargetPlaybackSpeed())
        exoPlayer.repeatMode = repeatMode.toMedia3RepeatMode()
        applyPauseAtEndPolicy()
        exoPlayer.prepare()
        exoPlayer.playWhenReady = autoPlay

        _state.value = _state.value.copy(
            queue = queueItems,
            currentIndex = safeIndex,
            currentItem = queueItems[safeIndex],
            positionMs = initialPosition,
            lastErrorMessage = null,
        )
        subtitleManager.updatePlaybackPosition(initialPosition)
        syncProgressLoop()
        refreshSnapshot()
    }

    /**
     * 播放单个视频条目（等价于单元素队列）。
     */
    fun playSingle(
        item: PlaybackQueueItem,
        startPositionMs: Long = item.startPositionMs,
        autoPlay: Boolean = true,
    ) {
        setPlaylist(
            items = listOf(item),
            startIndex = 0,
            startPositionMs = startPositionMs,
            autoPlay = autoPlay,
        )
    }

    /**
     * 硬解优先与软解优先一键无缝切换：
     * 1. 完整快照播放位置、倍速、音量、循环模式、选定音轨与内封字幕轨；
     * 2. 先释放旧 ExoPlayer 解除硬件解码器与 Surface 占用；
     * 3. 用新解码策略重建 NextRenderersFactory + ExoPlayer，原位恢复全部状态与 MediaSession 绑定。
     */
    fun switchDecoderMode(targetMode: DecoderMode) {
        if (isReleased || decoderMode == targetMode) {
            return
        }
        // 切换解码器前先退出拖动预览，确保音轨禁用状态与播放位置快照准确无误
        cancelScrubbingIfActive(restorePosition = false)

        val oldPlayer = exoPlayer
        val snapshotIndex = oldPlayer.currentMediaItemIndex.coerceAtLeast(0)
        val snapshotPositionMs = oldPlayer.currentPosition.coerceAtLeast(0L)
        val snapshotPlayWhenReady = oldPlayer.playWhenReady
        val snapshotVolume = oldPlayer.volume
        val snapshotTextDisabled = oldPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

        val currentAudio = _state.value.audioTracks.firstOrNull { it.isSelected }
        val currentSubtitle = _state.value.subtitleTracks.firstOrNull { it.isSelected }
        pendingAudioTrackRestore = currentAudio?.toRestoreKey()
        pendingSubtitleTrackRestore = currentSubtitle?.toRestoreKey()
        pendingTextTrackDisabled = snapshotTextDisabled

        // 先彻底解绑视图并释放旧播放器，避免 4K 硬解实例占用上限导致新解码器初始化失败
        oldPlayer.removeListener(playerListener)
        attachedTextureView?.let { oldPlayer.clearVideoTextureView(it) }
        attachedSurfaceView?.let { oldPlayer.clearVideoSurfaceView(it) }
        oldPlayer.release()

        decoderMode = targetMode
        val newPlayer = createExoPlayer(targetMode)
        exoPlayer = newPlayer
        newPlayer.addListener(playerListener)

        if (!isBackgroundAudioMode) {
            attachedTextureView?.let { newPlayer.setVideoTextureView(it) }
            attachedSurfaceView?.let { newPlayer.setVideoSurfaceView(it) }
        }

        audioEffects.attachToAudioSession(newPlayer.audioSessionId)
        newPlayer.volume = snapshotVolume
        newPlayer.repeatMode = repeatMode.toMedia3RepeatMode()
        newPlayer.playbackParameters = PlaybackParameters(getTargetPlaybackSpeed())
        applyPauseAtEndPolicy()

        if (queueItems.isNotEmpty()) {
            val safeIndex = snapshotIndex.coerceIn(0, queueItems.lastIndex)
            val mediaItems = queueItems.map(::buildMediaItem)
            newPlayer.setMediaItems(mediaItems, safeIndex, snapshotPositionMs)
            newPlayer.prepare()
            newPlayer.playWhenReady = snapshotPlayWhenReady
        }

        _state.value = _state.value.copy(
            decoderMode = targetMode,
            positionMs = snapshotPositionMs,
            lastErrorMessage = null,
        )

        // 通知后台服务将 MediaSession 无缝切换至新的 ExoPlayer 实例
        for (listener in playerRebuiltListeners) {
            listener(newPlayer)
        }
        syncProgressLoop()
        refreshSnapshot()
    }

    /**
     * 在硬件解码优先与 FFmpeg 软件解码优先之间一键翻转。
     */
    fun toggleDecoderMode(): DecoderMode {
        val next = if (decoderMode == DecoderMode.Hardware) {
            DecoderMode.Software
        } else {
            DecoderMode.Hardware
        }
        switchDecoderMode(next)
        return next
    }

    fun play() {
        if (isReleased) return
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
        }
        exoPlayer.play()
        refreshSnapshot()
    }

    fun pause() {
        if (isReleased) return
        wasPlayingBeforeScrubbing = false
        exoPlayer.pause()
        refreshSnapshot()
    }

    /**
     * 返回退出播放页时立即停止声音并结束可能激活的拖动预览态，
     * 同时完整保留当前播放位置与轨道快照供退出前落盘。
     */
    fun pauseImmediatelyForExit() {
        if (isReleased) return
        wasPlayingBeforeScrubbing = false
        exoPlayer.pause()
        if (isScrubbing) {
            endScrubbing(commit = true)
        } else {
            refreshSnapshot()
        }
    }

    fun togglePlayPause() {
        if (isReleased) return
        if (exoPlayer.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    /**
     * 当前是否处于有效播放中（含正常播放及缓冲续播，排除空队列、暂停与播完态）。
     */
    fun isPlaybackActiveForBackground(): Boolean {
        if (isReleased) return false
        if (_state.value.currentItem == null) return false
        val playbackState = exoPlayer.playbackState
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            return false
        }
        return exoPlayer.isPlaying || exoPlayer.playWhenReady
    }

    fun seekTo(positionMs: Long) {
        if (isReleased) return
        val duration = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = positionMs.coerceIn(0L, duration)
        exoPlayer.seekTo(target)
        subtitleManager.updatePlaybackPosition(target)
        _state.value = _state.value.copy(positionMs = target)
    }

    /**
     * 进入连续拖动进度预览模式（屏幕横向滑动 / 拖动底部进度条共用）：
     * 开启 Media3 1.8 原生 ScrubbingMode，让主画面在拖动过程中以关键帧优先策略高频流畅刷新。
     */
    fun beginScrubbing() {
        if (isReleased || isScrubbing) return
        val duration = getDurationMs()
        if (duration <= 0L) return

        isScrubbing = true
        scrubStartPositionMs = getCurrentPositionMs().coerceIn(0L, duration)
        latestScrubTargetMs = scrubStartPositionMs
        lastDispatchedScrubPositionMs = C.TIME_UNSET
        wasPlayingBeforeScrubbing = exoPlayer.playWhenReady && exoPlayer.playbackState != Player.STATE_ENDED

        // 仅在存在视频输出画面且未处于后台伴音模式时开启底层 ScrubbingMode，
        // 避免无视频帧可渲染的媒体因等待首帧回调而卡住内部拖动队列
        val hasActiveVideoOutput = !isBackgroundAudioMode &&
            (exoPlayer.videoFormat != null || _state.value.videoWidth > 0)
        if (hasActiveVideoOutput) {
            exoPlayer.setScrubbingModeEnabled(true)
            isExoScrubbingActive = true
        } else {
            isExoScrubbingActive = false
        }

        syncProgressLoop()
        _state.value = _state.value.copy(
            isScrubbing = true,
            isBuffering = false,
            isPlaying = wasPlayingBeforeScrubbing,
        )
    }

    /**
     * 连续拖动过程中实时刷新预览进度并驱动视频画面快速变化。
     */
    fun scrubTo(positionMs: Long) {
        if (isReleased) return
        val duration = getDurationMs()
        if (duration <= 0L) return

        if (!isScrubbing) {
            beginScrubbing()
        }

        val clampedTargetMs = positionMs.coerceIn(0L, duration)
        latestScrubTargetMs = clampedTargetMs
        subtitleManager.updatePlaybackPosition(clampedTargetMs)
        _state.value = _state.value.copy(
            positionMs = clampedTargetMs,
            isScrubbing = true,
            isBuffering = false,
            isPlaying = wasPlayingBeforeScrubbing,
        )

        if (!isExoScrubbingActive) {
            return
        }

        val previewSeekMs = computeScrubPreviewPositionMs(clampedTargetMs, duration)
        if (shouldDispatchScrubSeek(previewSeekMs, lastDispatchedScrubPositionMs, duration)) {
            lastDispatchedScrubPositionMs = previewSeekMs
            exoPlayer.seekTo(previewSeekMs)
        }
    }

    /**
     * 结束连续拖动预览模式：
     * 退出 ScrubbingMode 恢复音轨与常规精确 seek，随后将播放位置精准定位至松手目标点（取消时回退起点）。
     */
    fun endScrubbing(
        targetPositionMs: Long = latestScrubTargetMs,
        commit: Boolean = true,
    ) {
        if (isReleased) return
        if (!isScrubbing) {
            if (commit) {
                seekTo(targetPositionMs)
            }
            return
        }

        val duration = getDurationMs()
        val rawFinalTarget = if (commit) targetPositionMs else scrubStartPositionMs
        val finalTargetMs = if (duration > 0L) {
            rawFinalTarget.coerceIn(0L, duration)
        } else {
            rawFinalTarget.coerceAtLeast(0L)
        }

        // 先锁定目标值并在 isScrubbing 仍为 true 时退出 ScrubbingMode，避免同步回调把进度条闪回关键帧位置
        latestScrubTargetMs = finalTargetMs
        if (isExoScrubbingActive) {
            isExoScrubbingActive = false
            exoPlayer.setScrubbingModeEnabled(false)
        }
        exoPlayer.seekTo(finalTargetMs)

        isScrubbing = false
        lastDispatchedScrubPositionMs = C.TIME_UNSET
        subtitleManager.updatePlaybackPosition(finalTargetMs)
        syncProgressLoop()
        refreshSnapshot()
        _state.value = _state.value.copy(
            positionMs = finalTargetMs,
            isScrubbing = false,
        )
    }

    fun seekBy(deltaMs: Long) {
        if (isReleased) return
        seekTo(exoPlayer.currentPosition + deltaMs)
    }

    fun skipToNext(): Boolean {
        if (isReleased || queueItems.isEmpty()) return false
        if (!exoPlayer.hasNextMediaItem()) return false
        cancelScrubbingIfActive(restorePosition = false)
        clearAbRepeat()
        exoPlayer.seekToNextMediaItem()
        refreshSnapshot()
        return true
    }

    fun skipToPrevious(): Boolean {
        if (isReleased || queueItems.isEmpty()) return false
        if (!exoPlayer.hasPreviousMediaItem()) return false
        cancelScrubbingIfActive(restorePosition = false)
        clearAbRepeat()
        exoPlayer.seekToPreviousMediaItem()
        refreshSnapshot()
        return true
    }

    fun skipToIndex(index: Int, startPositionMs: Long = 0L): Boolean {
        if (isReleased || index !in queueItems.indices) return false
        cancelScrubbingIfActive(restorePosition = false)
        clearAbRepeat()
        exoPlayer.seekTo(index, startPositionMs.coerceAtLeast(0L))
        refreshSnapshot()
        return true
    }

    /**
     * 设置常规播放倍速（支持 0.25x - 4.0x），同时解除由长按手势锁定的倍速状态。
     */
    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(MIN_SPEED, MAX_SPEED)
        speedBeforeTemporaryLock = null
        normalPlaybackSpeed = clamped
        if (!isTemporarySpeedActive && !isReleased) {
            exoPlayer.playbackParameters = PlaybackParameters(clamped)
        }
        refreshSnapshot()
    }

    /**
     * 开启长按临时倍速（默认 2.0x），松手时调用 [stopTemporarySpeed] 精准恢复原倍速。
     */
    fun startTemporarySpeed(speed: Float = 2.0f) {
        if (isReleased) return
        temporaryPlaybackSpeed = speed.coerceIn(MIN_SPEED, MAX_SPEED)
        isTemporarySpeedActive = true
        exoPlayer.playbackParameters = PlaybackParameters(temporaryPlaybackSpeed)
        refreshSnapshot()
    }

    /**
     * 结束长按临时倍速并恢复正常倍速。
     */
    fun stopTemporarySpeed() {
        if (!isTemporarySpeedActive) return
        isTemporarySpeedActive = false
        if (!isReleased) {
            exoPlayer.playbackParameters = PlaybackParameters(normalPlaybackSpeed)
        }
        refreshSnapshot()
    }

    /**
     * 长按 2x 下滑锁定倍速：将临时倍速原地转为当前播放倍速并记住原倍速，全程保持平滑播放不回落抖动。
     */
    fun lockTemporarySpeed(speed: Float = temporaryPlaybackSpeed) {
        if (isReleased) return
        val targetSpeed = speed.coerceIn(MIN_SPEED, MAX_SPEED)
        if (speedBeforeTemporaryLock == null) {
            // 若锁定前原本就已是相同倍速，则一键恢复目标回退至 1.0x
            speedBeforeTemporaryLock = if (abs(normalPlaybackSpeed - targetSpeed) > 0.01f) {
                normalPlaybackSpeed
            } else {
                1.0f
            }
        }
        normalPlaybackSpeed = targetSpeed
        isTemporarySpeedActive = false
        exoPlayer.playbackParameters = PlaybackParameters(targetSpeed)
        refreshSnapshot()
    }

    /**
     * 解除长按手势锁定的倍速并恢复至锁定前的原倍速。
     * @return 恢复后的实际播放倍速。
     */
    fun unlockGestureLockedSpeed(): Float {
        val restoreSpeed = (speedBeforeTemporaryLock ?: 1.0f).coerceIn(MIN_SPEED, MAX_SPEED)
        speedBeforeTemporaryLock = null
        normalPlaybackSpeed = restoreSpeed
        if (!isTemporarySpeedActive && !isReleased) {
            exoPlayer.playbackParameters = PlaybackParameters(restoreSpeed)
        }
        refreshSnapshot()
        return restoreSpeed
    }

    fun setVolume(volume: Float) {
        if (isReleased) return
        val clamped = volume.coerceIn(0f, 1f)
        exoPlayer.volume = clamped
        _state.value = _state.value.copy(volume = clamped)
    }

    fun setRepeatMode(mode: PlaybackRepeatMode) {
        repeatMode = mode
        if (!isReleased) {
            exoPlayer.repeatMode = mode.toMedia3RepeatMode()
            applyPauseAtEndPolicy()
        }
        refreshSnapshot()
    }

    fun toggleRepeatOne(): Boolean {
        val nextMode = if (repeatMode == PlaybackRepeatMode.REPEAT_ONE) {
            PlaybackRepeatMode.OFF
        } else {
            PlaybackRepeatMode.REPEAT_ONE
        }
        setRepeatMode(nextMode)
        return nextMode == PlaybackRepeatMode.REPEAT_ONE
    }

    /**
     * 配置当前视频播完后是否自动续播队列下一集。
     */
    fun setAutoPlayNext(enabled: Boolean) {
        autoPlayNext = enabled
        applyPauseAtEndPolicy()
        refreshSnapshot()
    }

    /**
     * 供睡眠定时器调用：设置“播完当前视频后停止”策略，防止自动切至下一集。
     */
    fun setStopAfterCurrentVideo(enabled: Boolean) {
        stopAfterCurrentVideo = enabled
        applyPauseAtEndPolicy()
    }

    /**
     * 设置 AB 区间复读起点 A。若原终点 B 早于或等于 A，自动清空 B 等待重设。
     */
    fun setAbRepeatPointA(positionMs: Long = getCurrentPositionMs()) {
        val safeA = positionMs.coerceAtLeast(0L)
        val currentB = _state.value.abRepeatEndMs
        val validB = if (currentB != null && currentB > safeA + MIN_AB_INTERVAL_MS) currentB else null
        _state.value = _state.value.copy(
            abRepeatStartMs = safeA,
            abRepeatEndMs = validB,
        )
    }

    /**
     * 设置 AB 区间复读终点 B 并立即生效（要求 B 晚于 A 至少 200ms）。
     */
    fun setAbRepeatPointB(positionMs: Long = getCurrentPositionMs()): Boolean {
        val startA = _state.value.abRepeatStartMs ?: return false
        val safeB = positionMs.coerceAtLeast(0L)
        if (safeB <= startA + MIN_AB_INTERVAL_MS) {
            return false
        }
        _state.value = _state.value.copy(abRepeatEndMs = safeB)
        return true
    }

    /**
     * 三态循环快捷操作：未设 -> 设 A 点 -> 设 B 点开启复读 -> 清除 AB 复读。
     */
    fun cycleAbRepeatPoint(currentPositionMs: Long = getCurrentPositionMs()): String {
        val current = _state.value
        return when {
            current.abRepeatStartMs == null -> {
                setAbRepeatPointA(currentPositionMs)
                "A"
            }
            current.abRepeatEndMs == null -> {
                if (setAbRepeatPointB(currentPositionMs)) {
                    "AB"
                } else {
                    "A_TOO_CLOSE"
                }
            }
            else -> {
                clearAbRepeat()
                "CLEARED"
            }
        }
    }

    fun clearAbRepeat() {
        val current = _state.value
        if (current.abRepeatStartMs == null && current.abRepeatEndMs == null) {
            return
        }
        _state.value = current.copy(
            abRepeatStartMs = null,
            abRepeatEndMs = null,
        )
    }

    /**
     * 切换音轨（传入 [PlayerTrackOption.id]）。
     */
    fun selectAudioTrack(trackId: String): Boolean {
        if (isReleased) return false
        val target = _state.value.audioTracks.firstOrNull { it.id == trackId } ?: return false
        val group = exoPlayer.currentTracks.groups.getOrNull(target.groupIndex) ?: return false
        if (group.type != C.TRACK_TYPE_AUDIO) {
            return false
        }

        val updatedParams = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(target.trackIndex)))
            .build()
        exoPlayer.trackSelectionParameters = updatedParams
        return true
    }

    /**
     * 切换内封字幕轨（传入 [PlayerTrackOption.id]），并自动切换字幕管理器至内封模式。
     */
    fun selectEmbeddedSubtitleTrack(trackId: String): Boolean {
        if (isReleased) return false
        val target = _state.value.subtitleTracks.firstOrNull { it.id == trackId } ?: return false
        val group = exoPlayer.currentTracks.groups.getOrNull(target.groupIndex) ?: return false
        if (group.type != C.TRACK_TYPE_TEXT) {
            return false
        }

        val updatedParams = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(target.trackIndex)))
            .build()
        exoPlayer.trackSelectionParameters = updatedParams
        subtitleManager.switchToEmbeddedMode()
        return true
    }

    /**
     * 关闭内封字幕轨；若当前正使用内封字幕则同步隐藏显示层。
     */
    fun disableEmbeddedSubtitles() {
        if (isReleased) return
        val updatedParams = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        exoPlayer.trackSelectionParameters = updatedParams
        if (subtitleManager.state.value.sourceMode == SubtitleSourceMode.EMBEDDED) {
            subtitleManager.disableSubtitles()
        }
        _state.value = _state.value.copy(embeddedSubtitlesDisabled = true)
    }

    /**
     * 绑定 TextureView 视频承载视图（开启 FullRefraction 实时液态折射或画面变换时使用）。
     */
    fun attachTextureView(textureView: TextureView) {
        if (isReleased) return
        attachedSurfaceView?.let { oldSurface ->
            exoPlayer.clearVideoSurfaceView(oldSurface)
        }
        attachedSurfaceView = null
        attachedTextureView = textureView
        if (!isBackgroundAudioMode) {
            exoPlayer.setVideoTextureView(textureView)
        }
    }

    fun detachTextureView(textureView: TextureView) {
        if (attachedTextureView === textureView) {
            if (!isReleased) {
                exoPlayer.clearVideoTextureView(textureView)
            }
            attachedTextureView = null
        }
    }

    /**
     * 绑定 SurfaceView 视频承载视图（省电/低开销硬解渲染模式使用）。
     */
    fun attachSurfaceView(surfaceView: SurfaceView) {
        if (isReleased) return
        attachedTextureView?.let { oldTexture ->
            exoPlayer.clearVideoTextureView(oldTexture)
        }
        attachedTextureView = null
        attachedSurfaceView = surfaceView
        if (!isBackgroundAudioMode) {
            exoPlayer.setVideoSurfaceView(surfaceView)
        }
    }

    fun detachSurfaceView(surfaceView: SurfaceView) {
        if (attachedSurfaceView === surfaceView) {
            if (!isReleased) {
                exoPlayer.clearVideoSurfaceView(surfaceView)
            }
            attachedSurfaceView = null
        }
    }

    /**
     * 进入或退出后台伴音模式：
     * 进入时主动解绑视频渲染 Surface 释放 GPU/显示管线，仅保留音频在后台服务继续输出。
     */
    fun setBackgroundAudioMode(enabled: Boolean) {
        if (isReleased || isBackgroundAudioMode == enabled) return
        if (enabled) {
            cancelScrubbingIfActive(restorePosition = false)
        }
        isBackgroundAudioMode = enabled
        if (enabled) {
            attachedTextureView?.let { exoPlayer.clearVideoTextureView(it) }
            attachedSurfaceView?.let { exoPlayer.clearVideoSurfaceView(it) }
        } else {
            attachedTextureView?.let { exoPlayer.setVideoTextureView(it) }
            attachedSurfaceView?.let { exoPlayer.setVideoSurfaceView(it) }
        }
        _state.value = _state.value.copy(isBackgroundAudioMode = enabled)
    }

    fun getCurrentPositionMs(): Long {
        if (isReleased) return _state.value.positionMs
        return exoPlayer.currentPosition.coerceAtLeast(0L)
    }

    fun getDurationMs(): Long {
        if (isReleased) return _state.value.durationMs
        return exoPlayer.duration.takeIf { it > 0L } ?: 0L
    }

    fun stop() {
        if (isReleased) return
        cancelScrubbingIfActive(restorePosition = false)
        clearAbRepeat()
        exoPlayer.stop()
        refreshSnapshot()
    }

    /**
     * 彻底释放播放器、音频音效句柄与协程作用域。
     */
    fun release() {
        if (isReleased) return
        isScrubbing = false
        isExoScrubbingActive = false
        lastDispatchedScrubPositionMs = C.TIME_UNSET
        isReleased = true
        tickerJob?.cancel()
        tickerJob = null
        attachedTextureView?.let { exoPlayer.clearVideoTextureView(it) }
        attachedSurfaceView?.let { exoPlayer.clearVideoSurfaceView(it) }
        attachedTextureView = null
        attachedSurfaceView = null
        exoPlayer.removeListener(playerListener)
        exoPlayer.release()
        audioEffects.release()
        playerRebuiltListeners.clear()
        currentVideoFinishedListeners.clear()
        controllerScope.cancel()
    }

    private fun cancelScrubbingIfActive(restorePosition: Boolean) {
        if (!isScrubbing) return
        if (restorePosition) {
            endScrubbing(targetPositionMs = scrubStartPositionMs, commit = false)
            return
        }
        isScrubbing = false
        lastDispatchedScrubPositionMs = C.TIME_UNSET
        if (isExoScrubbingActive) {
            isExoScrubbingActive = false
            exoPlayer.setScrubbingModeEnabled(false)
        }
        _state.value = _state.value.copy(isScrubbing = false)
    }

    private fun buildScrubbingModeParameters(): ScrubbingModeParameters {
        return ScrubbingModeParameters.Builder()
            // 拖动预览期间临时屏蔽音频与元数据轨，专注视频解码，消除音频重冲刷延迟与爆音
            .setDisabledTrackTypes(setOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_METADATA))
            // 拖动过程中直接吸附最近关键帧（I 帧）实现单帧毫秒级出图；松手退出拖动模式后自动恢复精确 seek
            .setFractionalSeekTolerance(1.0, 1.0)
            // 拉升解码器运行帧率并跳过不必要的 MediaCodec Flush，最大化连续拖帧流畅度
            .setShouldIncreaseCodecOperatingRate(true)
            .setAllowSkippingMediaCodecFlush(true)
            .setShouldEnableDynamicScheduling(true)
            .setUseDecodeOnlyFlag(true)
            .build()
    }

    private fun createExoPlayer(mode: DecoderMode): ExoPlayer {
        val extensionMode = when (mode) {
            DecoderMode.Hardware -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderMode.Software -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }

        val renderersFactory = NextRenderersFactory(appContext)
            .setExtensionRendererMode(extensionMode)
            .setEnableDecoderFallback(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(appContext, LiquidExtractorsFactory())
            .setDataSourceFactory(dataSourceFactory)

        // 针对本地视频优化缓冲：保留 10 秒后向内存缓冲加速回拖，降低起播阈值让松手后秒级续播
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                LOCAL_MIN_BUFFER_MS,
                LOCAL_MAX_BUFFER_MS,
                LOCAL_BUFFER_FOR_PLAYBACK_MS,
                LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .setBackBuffer(
                LOCAL_BACK_BUFFER_MS,
                /* retainBackBufferFromKeyframe = */ true,
            )
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(appContext, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setScrubbingModeParameters(buildScrubbingModeParameters())
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
    }

    private fun buildMediaItem(item: PlaybackQueueItem): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(item.title)
        if (item.subtitle.isNotBlank()) {
            metadataBuilder.setSubtitle(item.subtitle)
        }
        if (item.thumbnailUri != null) {
            metadataBuilder.setArtworkUri(item.thumbnailUri)
        }

        return MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(item.uri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun applyPauseAtEndPolicy() {
        if (isReleased) return
        // 当睡眠定时为“播完当前视频停止”，或用户关闭自动续播且未开启循环时，播完单集即暂停
        val shouldPauseAtEnd = stopAfterCurrentVideo ||
            (!autoPlayNext && repeatMode == PlaybackRepeatMode.OFF)
        exoPlayer.pauseAtEndOfMediaItems = shouldPauseAtEnd
    }

    private fun notifyStopAfterCurrentVideoReached() {
        stopAfterCurrentVideo = false
        applyPauseAtEndPolicy()
        for (listener in currentVideoFinishedListeners) {
            listener()
        }
    }

    private fun syncProgressLoop() {
        if (isReleased) return
        val shouldTick = !isScrubbing &&
            (exoPlayer.isPlaying || exoPlayer.playbackState == Player.STATE_BUFFERING)
        if (shouldTick && tickerJob?.isActive == true) {
            return
        }
        if (!shouldTick) {
            tickerJob?.cancel()
            tickerJob = null
            return
        }

        tickerJob = controllerScope.launch {
            while (isActive && !isReleased) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it > 0L } ?: 0L
                val buffered = exoPlayer.bufferedPosition.coerceAtLeast(0L)

                // AB 区间复读：到达 B 点立即回跳至 A 点
                val currentState = _state.value
                val startA = currentState.abRepeatStartMs
                val endB = currentState.abRepeatEndMs
                if (startA != null && endB != null && pos >= endB) {
                    exoPlayer.seekTo(startA)
                    subtitleManager.updatePlaybackPosition(startA)
                    _state.value = currentState.copy(positionMs = startA, durationMs = dur, bufferedPositionMs = buffered)
                } else {
                    subtitleManager.updatePlaybackPosition(pos)
                    _state.value = currentState.copy(
                        positionMs = pos,
                        durationMs = dur,
                        bufferedPositionMs = buffered,
                    )
                }

                delay(POSITION_TICK_INTERVAL_MS)
            }
        }
    }

    private fun refreshSnapshot() {
        if (isReleased) return
        val index = exoPlayer.currentMediaItemIndex
        val currentItem = queueItems.getOrNull(index)
        val duration = exoPlayer.duration.takeIf { it > 0L } ?: 0L
        val position = if (isScrubbing) {
            latestScrubTargetMs
        } else {
            exoPlayer.currentPosition.coerceAtLeast(0L)
        }
        val effectiveIsPlaying = if (isScrubbing) wasPlayingBeforeScrubbing else exoPlayer.isPlaying
        val effectiveIsBuffering = if (isScrubbing) false else exoPlayer.playbackState == Player.STATE_BUFFERING

        _state.value = _state.value.copy(
            currentItem = currentItem,
            queue = queueItems,
            currentIndex = if (currentItem != null) index else -1,
            isPlaying = effectiveIsPlaying,
            isBuffering = effectiveIsBuffering,
            isScrubbing = isScrubbing,
            playbackState = exoPlayer.playbackState,
            positionMs = position,
            durationMs = duration,
            bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L),
            decoderMode = decoderMode,
            playbackSpeed = normalPlaybackSpeed,
            effectiveSpeed = getTargetPlaybackSpeed(),
            isTemporarySpeedActive = isTemporarySpeedActive,
            isSpeedLockedByGesture = speedBeforeTemporaryLock != null,
            speedBeforeGestureLock = speedBeforeTemporaryLock,
            volume = exoPlayer.volume,
            repeatMode = repeatMode,
            autoPlayNext = autoPlayNext,
            hasPrevious = exoPlayer.hasPreviousMediaItem(),
            hasNext = exoPlayer.hasNextMediaItem(),
            isBackgroundAudioMode = isBackgroundAudioMode,
        )
    }

    private fun applyPendingTrackRestoration(tracks: Tracks) {
        // 切解码器重建后 Media3 可能先回调一次空轨道 Tracks.EMPTY，此时保留待恢复键直到真实轨道就绪
        if (tracks.groups.isEmpty()) {
            return
        }

        val audioKey = pendingAudioTrackRestore
        val subtitleKey = pendingSubtitleTrackRestore
        val textDisabled = pendingTextTrackDisabled
        if (audioKey == null && subtitleKey == null && textDisabled == null) {
            return
        }

        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        var changed = false

        if (audioKey != null) {
            val matched = findMatchingTrack(tracks, C.TRACK_TYPE_AUDIO, audioKey)
            if (matched != null) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                builder.setOverrideForType(TrackSelectionOverride(matched.first.mediaTrackGroup, listOf(matched.second)))
                changed = true
            }
            pendingAudioTrackRestore = null
        }

        if (textDisabled != null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, textDisabled)
            changed = true
            pendingTextTrackDisabled = null
        }

        if (subtitleKey != null && textDisabled != true) {
            val matched = findMatchingTrack(tracks, C.TRACK_TYPE_TEXT, subtitleKey)
            if (matched != null) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                builder.setOverrideForType(TrackSelectionOverride(matched.first.mediaTrackGroup, listOf(matched.second)))
                changed = true
            }
            pendingSubtitleTrackRestore = null
        } else {
            pendingSubtitleTrackRestore = null
        }

        if (changed) {
            exoPlayer.trackSelectionParameters = builder.build()
        }
    }

    private fun findMatchingTrack(
        tracks: Tracks,
        trackType: Int,
        key: TrackRestoreKey,
    ): Pair<Tracks.Group, Int>? {
        val candidates = mutableListOf<Triple<Int, Tracks.Group, Int>>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == trackType) {
                for (trackIdx in 0 until group.length) {
                    candidates.add(Triple(groupIdx, group, trackIdx))
                }
            }
        }
        if (candidates.isEmpty()) return null

        // 优先按稳定的 formatId 匹配，其次按语言与标签匹配，最后回退索引位置
        if (!key.formatId.isNullOrBlank()) {
            candidates.firstOrNull { (_, group, trackIdx) ->
                group.getTrackFormat(trackIdx).id == key.formatId
            }?.let { return it.second to it.third }
        }

        if (key.language.isNotBlank() || key.label.isNotBlank()) {
            candidates.firstOrNull { (_, group, trackIdx) ->
                val format = group.getTrackFormat(trackIdx)
                val formattedLang = formatLanguageLabel(format.language)
                val formattedCodec = formatCodecLabel(format.sampleMimeType, format.codecs)
                val langMatched = key.language.isBlank() ||
                    formattedLang.equals(key.language, ignoreCase = true) ||
                    format.language.orEmpty().equals(key.language, ignoreCase = true)
                val labelOrCodecMatched = key.label.isBlank() ||
                    format.label.orEmpty().equals(key.label, ignoreCase = true) ||
                    (formattedCodec.isNotBlank() && key.label.contains(formattedCodec, ignoreCase = true))
                langMatched && labelOrCodecMatched
            }?.let { return it.second to it.third }
        }

        return candidates.firstOrNull { (groupIdx, _, trackIdx) ->
            groupIdx == key.groupIndex && trackIdx == key.trackIndex
        }?.let { it.second to it.third }
    }

    private fun refreshTracksSnapshot(tracks: Tracks) {
        val audioOptions = mutableListOf<PlayerTrackOption>()
        val subtitleOptions = mutableListOf<PlayerTrackOption>()
        var audioSeq = 1
        var subtitleSeq = 1

        tracks.groups.forEachIndexed { groupIndex, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val language = formatLanguageLabel(format.language)
                        val codec = formatCodecLabel(format.sampleMimeType, format.codecs)
                        val channels = format.channelCount.takeIf { it > 0 } ?: 0
                        val displayLabel = buildTrackDisplayLabel(
                            rawLabel = format.label,
                            language = language,
                            codec = codec,
                            channels = channels,
                            fallback = "音轨 $audioSeq",
                        )
                        audioOptions.add(
                            PlayerTrackOption(
                                id = "audio:$groupIndex:$trackIndex",
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                formatId = format.id,
                                label = displayLabel,
                                language = language,
                                codec = codec,
                                channelCount = channels,
                                isSelected = group.isTrackSelected(trackIndex),
                                isSupported = group.isTrackSupported(trackIndex),
                            )
                        )
                        audioSeq++
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val language = formatLanguageLabel(format.language)
                        val codec = formatCodecLabel(format.sampleMimeType, format.codecs)
                        val displayLabel = buildTrackDisplayLabel(
                            rawLabel = format.label,
                            language = language,
                            codec = codec,
                            channels = 0,
                            fallback = "内封字幕 $subtitleSeq",
                        )
                        subtitleOptions.add(
                            PlayerTrackOption(
                                id = "text:$groupIndex:$trackIndex",
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                formatId = format.id,
                                label = displayLabel,
                                language = language,
                                codec = codec,
                                channelCount = 0,
                                isSelected = group.isTrackSelected(trackIndex),
                                isSupported = group.isTrackSupported(trackIndex),
                            )
                        )
                        subtitleSeq++
                    }
                }
            }
        }

        val textDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        // 若视频本身自带默认选中的内封字幕且当前处于 OFF 状态，自动切到内封字幕模式展示
        if (!textDisabled &&
            subtitleOptions.any { it.isSelected } &&
            subtitleManager.state.value.sourceMode == SubtitleSourceMode.OFF
        ) {
            subtitleManager.switchToEmbeddedMode()
        }

        _state.value = _state.value.copy(
            audioTracks = audioOptions,
            subtitleTracks = subtitleOptions,
            embeddedSubtitlesDisabled = textDisabled,
        )
    }

    private fun getTargetPlaybackSpeed(): Float {
        return if (isTemporarySpeedActive) temporaryPlaybackSpeed else normalPlaybackSpeed
    }

    private fun PlaybackRepeatMode.toMedia3RepeatMode(): Int {
        return when (this) {
            PlaybackRepeatMode.OFF -> Player.REPEAT_MODE_OFF
            PlaybackRepeatMode.REPEAT_ONE -> Player.REPEAT_MODE_ONE
            PlaybackRepeatMode.REPEAT_ALL -> Player.REPEAT_MODE_ALL
        }
    }

    private fun PlayerTrackOption.toRestoreKey(): TrackRestoreKey {
        return TrackRestoreKey(
            formatId = formatId,
            language = language,
            label = label,
            groupIndex = groupIndex,
            trackIndex = trackIndex,
        )
    }

    private fun formatLanguageLabel(rawLanguage: String?): String {
        if (rawLanguage.isNullOrBlank() || rawLanguage.equals("und", ignoreCase = true)) {
            return ""
        }
        val locale = Locale.forLanguageTag(rawLanguage)
        return locale.getDisplayLanguage(Locale.getDefault()).ifBlank { rawLanguage }
    }

    private fun formatCodecLabel(mimeType: String?, codecs: String?): String {
        val raw = mimeType?.substringAfter('/')?.uppercase(Locale.US)
            ?: codecs?.uppercase(Locale.US)
            ?: ""
        return when (raw) {
            "MP4A-LATM", "MPEG" -> "AAC"
            "AC3" -> "AC3"
            "EAC3", "EAC3-JOC" -> "E-AC3"
            "VND.DTS", "VND.DTS.HD" -> "DTS"
            "X-SUBRIP" -> "SRT"
            "X-SSA" -> "ASS/SSA"
            "VTT" -> "WebVTT"
            else -> raw
        }
    }

    private fun buildTrackDisplayLabel(
        rawLabel: String?,
        language: String,
        codec: String,
        channels: Int,
        fallback: String,
    ): String {
        val parts = mutableListOf<String>()
        if (!rawLabel.isNullOrBlank()) {
            parts.add(rawLabel.trim())
        } else if (language.isNotBlank()) {
            parts.add(language)
        } else {
            parts.add(fallback)
        }
        if (codec.isNotBlank()) {
            parts.add(codec)
        }
        if (channels > 0) {
            parts.add(
                when (channels) {
                    1 -> "单声道"
                    2 -> "立体声"
                    6 -> "5.1"
                    8 -> "7.1"
                    else -> "${channels}ch"
                }
            )
        }
        return parts.joinToString(" · ")
    }

    companion object {
        const val MIN_SPEED = 0.25f
        const val MAX_SPEED = 4.0f
        private const val MIN_AB_INTERVAL_MS = 200L
        private const val POSITION_TICK_INTERVAL_MS = 100L

        private const val LOCAL_MIN_BUFFER_MS = 15_000
        private const val LOCAL_MAX_BUFFER_MS = 30_000
        private const val LOCAL_BUFFER_FOR_PLAYBACK_MS = 500
        private const val LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 1_000
        private const val LOCAL_BACK_BUFFER_MS = 10_000

        private const val SCRUB_END_GUARD_MIN_DURATION_MS = 1_000L
        private const val SCRUB_END_GUARD_MARGIN_MS = 250L
        private const val MIN_SCRUB_SEEK_STEP_MS = 40L
        private const val MAX_SCRUB_SEEK_STEP_MS = 120L

        /**
         * 将拖动预览阶段的 seek 目标位置钳制在安全可出帧区间内：
         * 若在拖动中直接 seek 到 durationMs 末尾，容易触发 STATE_ENDED 且无新视频帧渲染，
         * 导致 Media3 ScrubbingMode 内部的待渲染标志无法收到首帧回调而卡住回拖；
         * 因此预览阶段保留少量尾边距，松手提交时再精准定位至目标点。
         */
        internal fun computeScrubPreviewPositionMs(
            targetPositionMs: Long,
            durationMs: Long,
        ): Long {
            if (durationMs <= 0L) {
                return targetPositionMs.coerceAtLeast(0L)
            }
            val safeTailMarginMs = if (durationMs > SCRUB_END_GUARD_MIN_DURATION_MS) {
                SCRUB_END_GUARD_MARGIN_MS
            } else {
                (durationMs / 10L).coerceAtMost(SCRUB_END_GUARD_MARGIN_MS)
            }
            val maxPreviewMs = (durationMs - safeTailMarginMs).coerceAtLeast(0L)
            return targetPositionMs.coerceIn(0L, maxPreviewMs)
        }

        /**
         * 判断本次拖动位置是否达到最小派发步长，过滤高刷触控屏微小抖动产生的无效重复 seek，
         * 同时保证首帧与起止边界始终立即触发画面更新。
         */
        internal fun shouldDispatchScrubSeek(
            previewPositionMs: Long,
            lastDispatchedPositionMs: Long,
            durationMs: Long,
        ): Boolean {
            if (lastDispatchedPositionMs < 0L) {
                return true
            }
            if (previewPositionMs == lastDispatchedPositionMs) {
                return false
            }
            val maxPreviewMs = computeScrubPreviewPositionMs(durationMs, durationMs)
            if (previewPositionMs == 0L || (durationMs > 0L && previewPositionMs == maxPreviewMs)) {
                return true
            }
            val minStepMs = if (durationMs > 0L) {
                (durationMs / 400L).coerceIn(MIN_SCRUB_SEEK_STEP_MS, MAX_SCRUB_SEEK_STEP_MS)
            } else {
                MIN_SCRUB_SEEK_STEP_MS
            }
            return abs(previewPositionMs - lastDispatchedPositionMs) >= minStepMs
        }
    }
}
