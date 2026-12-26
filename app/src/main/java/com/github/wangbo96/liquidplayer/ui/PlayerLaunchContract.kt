package com.github.wangbo96.liquidplayer.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.github.wangbo96.liquidplayer.PlayerActivity
import com.github.wangbo96.liquidplayer.design.model.VaultVideoUi
import com.github.wangbo96.liquidplayer.design.model.VideoItemUi
import com.github.wangbo96.liquidplayer.player.PlaybackQueueItem
import com.github.wangbo96.liquidplayer.vault.VaultCipherDataSource
import java.util.concurrent.atomic.AtomicLong

private val launchRequestIdGenerator = AtomicLong(1L)

/**
 * 播放页启动参数解析结果。
 * 附带单调递增的 [requestId]，避免多次从通知栏或迷你条恢复同一会话时被 StateFlow 等值去重吞掉。
 */
data class PlayerLaunchRequest(
    val queue: List<PlaybackQueueItem>,
    val startIndex: Int,
    val isPrivateVideo: Boolean,
    val resumeActiveBackgroundSession: Boolean,
    val folderPathsById: Map<String, String> = emptyMap(),
    val requestId: Long = launchRequestIdGenerator.getAndIncrement(),
)

/**
 * 进程内播放队列暂存器：
 * 当媒体库有数百上千个视频时，避免把超长队列塞进 Binder Intent Bundle 触发 TransactionTooLargeException；
 * 同时在 Intent 中保留当前视频的基础字段，确保跨进程/外部拉起场景同样稳定可用。
 */
object PendingPlayerQueueHolder {
    private val tokenGenerator = AtomicLong(1L)

    @Volatile
    private var lastToken: Long = 0L

    @Volatile
    private var lastQueue: List<PlaybackQueueItem> = emptyList()

    @Volatile
    private var lastFolderMap: Map<String, String> = emptyMap()

    fun stash(queue: List<PlaybackQueueItem>, folderPathsById: Map<String, String>): Long {
        val token = tokenGenerator.getAndIncrement()
        lastQueue = queue
        lastFolderMap = folderPathsById
        lastToken = token
        return token
    }

    fun consume(token: Long): Pair<List<PlaybackQueueItem>, Map<String, String>>? {
        if (token <= 0L || token != lastToken) return null
        return lastQueue to lastFolderMap
    }
}

/**
 * `PlayerActivity` 启动契约：统一处理首页点击、保险箱私密播放、后台迷你条恢复以及外部应用 `ACTION_VIEW` / `ACTION_SEND`。
 */
object PlayerLaunchContract {
    const val EXTRA_VIDEO_URI = "extra_video_uri"
    const val EXTRA_VIDEO_TITLE = "extra_video_title"
    const val EXTRA_MEDIA_KEY = "extra_media_key"
    const val EXTRA_FOLDER_PATH = "extra_folder_path"
    const val EXTRA_START_POSITION_MS = "extra_start_position_ms"
    const val EXTRA_IS_PRIVATE_VIDEO = "extra_is_private_video"
    const val EXTRA_QUEUE_TOKEN = "extra_queue_token"
    const val EXTRA_QUEUE_START_INDEX = "extra_queue_start_index"
    const val EXTRA_RESUME_BACKGROUND_SESSION = "extra_resume_background_session"

    /**
     * 从本地视频库启动播放页（携带当前所在列表的完整队列）。
     */
    fun createPlayVideoIntent(
        context: Context,
        targetVideo: VideoItemUi,
        queue: List<VideoItemUi>,
    ): Intent {
        val effectiveQueue = if (queue.any { it.mediaKey == targetVideo.mediaKey }) {
            queue
        } else {
            listOf(targetVideo)
        }
        val startIndex = effectiveQueue.indexOfFirst { it.mediaKey == targetVideo.mediaKey }.coerceAtLeast(0)
        val queueItems = effectiveQueue.map { it.toPlaybackQueueItem() }
        val folderMap = effectiveQueue.associate { it.mediaKey to it.folderPath }
        val token = PendingPlayerQueueHolder.stash(queueItems, folderMap)

        return Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_VIDEO_URI, targetVideo.contentUri)
            putExtra(EXTRA_VIDEO_TITLE, targetVideo.title.ifBlank { targetVideo.fileName })
            putExtra(EXTRA_MEDIA_KEY, targetVideo.mediaKey)
            putExtra(EXTRA_FOLDER_PATH, targetVideo.folderPath)
            putExtra(EXTRA_START_POSITION_MS, targetVideo.lastPositionMs)
            putExtra(EXTRA_IS_PRIVATE_VIDEO, false)
            putExtra(EXTRA_QUEUE_TOKEN, token)
            putExtra(EXTRA_QUEUE_START_INDEX, startIndex)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }

    /**
     * 从私密保险箱启动播放页（强制标记 `EXTRA_IS_PRIVATE_VIDEO = true` 并使用 `liquidvault://` URI）。
     */
    fun createPlayVaultVideoIntent(
        context: Context,
        targetVideo: VaultVideoUi,
        queue: List<VaultVideoUi>,
    ): Intent {
        val effectiveQueue = if (queue.any { it.id == targetVideo.id }) {
            queue
        } else {
            listOf(targetVideo)
        }
        val startIndex = effectiveQueue.indexOfFirst { it.id == targetVideo.id }.coerceAtLeast(0)
        val queueItems = effectiveQueue.map { it.toVaultPlaybackQueueItem() }
        val token = PendingPlayerQueueHolder.stash(queueItems, emptyMap())

        return Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_VIDEO_URI, VaultCipherDataSource.buildUri(targetVideo.id).toString())
            putExtra(EXTRA_VIDEO_TITLE, targetVideo.displayName.substringBeforeLast('.', targetVideo.displayName))
            putExtra(EXTRA_MEDIA_KEY, targetVideo.id)
            putExtra(EXTRA_IS_PRIVATE_VIDEO, true)
            putExtra(EXTRA_QUEUE_TOKEN, token)
            putExtra(EXTRA_QUEUE_START_INDEX, startIndex)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }

    /**
     * 从首页底部迷你伴音条恢复全屏播放页（不重启正在播放的音频流）。
     */
    fun createResumeBackgroundIntent(context: Context): Intent {
        return Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_RESUME_BACKGROUND_SESSION, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }

    /**
     * 统一解析内部 Intent 与外部 `ACTION_VIEW` / `ACTION_SEND` 启动请求。
     */
    fun parseLaunchRequest(context: Context, intent: Intent?): PlayerLaunchRequest? {
        if (intent == null) {
            return null
        }

        if (intent.getBooleanExtra(EXTRA_RESUME_BACKGROUND_SESSION, false)) {
            return PlayerLaunchRequest(
                queue = emptyList(),
                startIndex = 0,
                isPrivateVideo = false,
                resumeActiveBackgroundSession = true,
            )
        }

        // 1. 优先尝试读取内部进程暂存的完整队列
        val token = intent.getLongExtra(EXTRA_QUEUE_TOKEN, 0L)
        val stashed = PendingPlayerQueueHolder.consume(token)
        if (stashed != null && stashed.first.isNotEmpty()) {
            val (queueItems, folderMap) = stashed
            val startIndex = intent.getIntExtra(EXTRA_QUEUE_START_INDEX, 0)
                .coerceIn(0, queueItems.lastIndex)
            val isPrivate = intent.getBooleanExtra(EXTRA_IS_PRIVATE_VIDEO, false) ||
                VaultCipherDataSource.isVaultUri(queueItems[startIndex].uri)
            return PlayerLaunchRequest(
                queue = queueItems,
                startIndex = startIndex,
                isPrivateVideo = isPrivate,
                resumeActiveBackgroundSession = false,
                folderPathsById = folderMap,
            )
        }

        // 2. 回退读取单条内部 Intent Extra
        val extraUriString = intent.getStringExtra(EXTRA_VIDEO_URI)
        if (!extraUriString.isNullOrBlank()) {
            val uri = Uri.parse(extraUriString)
            val title = intent.getStringExtra(EXTRA_VIDEO_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: resolveDisplayName(context, uri)
            val mediaKey = intent.getStringExtra(EXTRA_MEDIA_KEY)?.takeIf { it.isNotBlank() }
                ?: extraUriString
            val folderPath = intent.getStringExtra(EXTRA_FOLDER_PATH).orEmpty()
            val startPos = intent.getLongExtra(EXTRA_START_POSITION_MS, 0L).coerceAtLeast(0L)
            val isPrivate = intent.getBooleanExtra(EXTRA_IS_PRIVATE_VIDEO, false) ||
                VaultCipherDataSource.isVaultUri(uri)

            return PlayerLaunchRequest(
                queue = listOf(
                    PlaybackQueueItem(
                        id = mediaKey,
                        uri = uri,
                        title = title,
                        subtitle = folderPath.substringAfterLast('/'),
                        thumbnailUri = if (isPrivate) null else uri,
                        startPositionMs = startPos,
                    )
                ),
                startIndex = 0,
                isPrivateVideo = isPrivate,
                resumeActiveBackgroundSession = false,
                folderPathsById = if (folderPath.isNotEmpty()) mapOf(mediaKey to folderPath) else emptyMap(),
            )
        }

        // 3. 解析外部应用 ACTION_VIEW / ACTION_SEND 传入的视频 URI
        val externalUri = extractExternalUri(intent) ?: return null
        val displayName = resolveDisplayName(context, externalUri)
        val isPrivate = VaultCipherDataSource.isVaultUri(externalUri)
        return PlayerLaunchRequest(
            queue = listOf(
                PlaybackQueueItem(
                    id = externalUri.toString(),
                    uri = externalUri,
                    title = displayName.substringBeforeLast('.', displayName),
                    subtitle = "",
                    thumbnailUri = if (isPrivate) null else externalUri,
                    startPositionMs = 0L,
                )
            ),
            startIndex = 0,
            isPrivateVideo = isPrivate,
            resumeActiveBackgroundSession = false,
        )
    }

    private fun extractExternalUri(intent: Intent): Uri? {
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                } ?: intent.data
            }
            else -> intent.data
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme.equals("content", ignoreCase = true)) {
            val queried = runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
            }.getOrNull()
            if (!queried.isNullOrBlank()) {
                return queried
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Video"
    }
}
