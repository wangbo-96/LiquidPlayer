package com.github.wangbo96.liquidplayer.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import com.github.wangbo96.liquidplayer.PlayerActivity
import com.github.wangbo96.liquidplayer.data.media.VideoLibraryRepository
import com.github.wangbo96.liquidplayer.design.model.VaultVideoUi
import com.github.wangbo96.liquidplayer.design.model.VideoItemUi
import com.github.wangbo96.liquidplayer.player.PlaybackQueueItem
import com.github.wangbo96.liquidplayer.vault.VaultCipherDataSource
import java.io.File
import java.util.Locale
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
        val resolvedExternal = if (isPrivate) {
            ResolvedExternalLaunch(
                mediaKey = externalUri.toString(),
                playableUri = externalUri,
                folderPath = "",
                isEphemeralExternal = false,
            )
        } else {
            resolveExternalLaunchTarget(context, intent, externalUri)
        }
        return PlayerLaunchRequest(
            queue = listOf(
                PlaybackQueueItem(
                    id = resolvedExternal.mediaKey,
                    uri = resolvedExternal.playableUri,
                    title = displayName.substringBeforeLast('.', displayName),
                    subtitle = resolvedExternal.folderPath.substringAfterLast('/'),
                    thumbnailUri = if (isPrivate) null else resolvedExternal.playableUri,
                    startPositionMs = 0L,
                    isEphemeralExternal = resolvedExternal.isEphemeralExternal,
                )
            ),
            startIndex = 0,
            isPrivateVideo = isPrivate,
            resumeActiveBackgroundSession = false,
            folderPathsById = if (resolvedExternal.folderPath.isNotEmpty()) {
                mapOf(resolvedExternal.mediaKey to resolvedExternal.folderPath)
            } else {
                emptyMap()
            },
        )
    }

    private data class ResolvedExternalLaunch(
        val mediaKey: String,
        val playableUri: Uri,
        val folderPath: String,
        val isEphemeralExternal: Boolean,
    )

    /**
     * 对外部应用传入的视频 URI 做来源归类与本地库规范化：
     * - 若可稳定映射回系统 MediaStore 或共享存储可读本地文件，复用与视频库一致的 mediaKey 并保留历史；
     * - 若为第三方 App 的一次性 FileProvider 授权（未携带可持久化读权限），标记为 `isEphemeralExternal = true`，
     *   当次正常播放但不写入 `PlayHistory`，避免在「最近播放」中残留点不开的失效条目。
     */
    private fun resolveExternalLaunchTarget(
        context: Context,
        intent: Intent,
        externalUri: Uri,
    ): ResolvedExternalLaunch {
        val rawUriString = externalUri.toString()
        val hasFullMediaPermission = hasFullMediaReadPermission(context)

        // 1. 直接匹配系统 MediaStore 视频 URI（如 content://media/external/video/media/<id>）
        val directMediaId = extractMediaStoreVideoId(rawUriString)
        if (directMediaId != null) {
            if (hasFullMediaPermission) {
                val canonicalUri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    directMediaId,
                )
                val folderPath = queryMediaStoreFolderPath(context, canonicalUri)
                return ResolvedExternalLaunch(
                    mediaKey = canonicalUri.toString(),
                    playableUri = canonicalUri,
                    folderPath = folderPath,
                    isEphemeralExternal = false,
                )
            }
            return ResolvedExternalLaunch(
                mediaKey = rawUriString,
                playableUri = externalUri,
                folderPath = "",
                isEphemeralExternal = true,
            )
        }

        // 2. 系统媒体文档提供器（com.android.providers.media.documents -> video:<id>）
        if (externalUri.scheme.equals("content", ignoreCase = true) &&
            externalUri.authority == "com.android.providers.media.documents" &&
            DocumentsContract.isDocumentUri(context, externalUri)
        ) {
            val docId = runCatching { DocumentsContract.getDocumentId(externalUri) }.getOrNull().orEmpty()
            val mediaDocVideoId = extractMediaDocumentVideoId(docId)
            if (mediaDocVideoId != null && hasFullMediaPermission) {
                val canonicalUri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    mediaDocVideoId,
                )
                val folderPath = queryMediaStoreFolderPath(context, canonicalUri)
                return ResolvedExternalLaunch(
                    mediaKey = canonicalUri.toString(),
                    playableUri = canonicalUri,
                    folderPath = folderPath,
                    isEphemeralExternal = false,
                )
            }
        }

        // 3. 本地 file:// 或系统外部存储文档提供器（com.android.externalstorage.documents）
        val candidateFilePath = resolveLocalFilePath(context, externalUri)
        if (!candidateFilePath.isNullOrBlank()) {
            if (hasFullMediaPermission) {
                val matchedMediaUri = queryMediaStoreUriByFilePath(context, candidateFilePath)
                if (matchedMediaUri != null) {
                    val folderPath = VideoLibraryRepository.normalizeFolderPath(
                        File(candidateFilePath).parent.orEmpty()
                    )
                    return ResolvedExternalLaunch(
                        mediaKey = matchedMediaUri.toString(),
                        playableUri = matchedMediaUri,
                        folderPath = folderPath,
                        isEphemeralExternal = false,
                    )
                }
            }
            val file = File(candidateFilePath)
            if (isSharedStorageFilePath(candidateFilePath) && file.isFile && file.canRead()) {
                val canonicalPath = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                val folderPath = VideoLibraryRepository.normalizeFolderPath(
                    File(canonicalPath).parent.orEmpty()
                )
                return ResolvedExternalLaunch(
                    mediaKey = canonicalPath,
                    playableUri = Uri.fromFile(File(canonicalPath)),
                    folderPath = folderPath,
                    isEphemeralExternal = false,
                )
            }
        }

        // 4. 其他 content://（第三方 FileProvider / SAF）：仅当来源方明确授予持久读权限时才允许记录历史
        if (externalUri.scheme.equals("content", ignoreCase = true)) {
            val persisted = tryEnsurePersistableReadPermission(context, intent, externalUri)
            return ResolvedExternalLaunch(
                mediaKey = rawUriString,
                playableUri = externalUri,
                folderPath = "",
                isEphemeralExternal = !persisted,
            )
        }

        return ResolvedExternalLaunch(
            mediaKey = rawUriString,
            playableUri = externalUri,
            folderPath = "",
            isEphemeralExternal = true,
        )
    }

    private fun hasFullMediaReadPermission(context: Context): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun resolveLocalFilePath(context: Context, uri: Uri): String? {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            return uri.path?.takeIf { it.isNotBlank() }
        }
        if (uri.scheme.equals("content", ignoreCase = true) &&
            uri.authority == "com.android.externalstorage.documents" &&
            DocumentsContract.isDocumentUri(context, uri)
        ) {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
            @Suppress("DEPRECATION")
            val storageRoot = Environment.getExternalStorageDirectory()?.absolutePath.orEmpty()
            return extractPrimaryStoragePathFromDocumentId(docId, storageRoot)
        }
        return null
    }

    private fun queryMediaStoreFolderPath(context: Context, mediaUri: Uri): String {
        val projection = buildList {
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()
        return runCatching {
            context.contentResolver.query(mediaUri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use ""
                @Suppress("DEPRECATION")
                val dataIdx = c.getColumnIndex(MediaStore.Video.Media.DATA)
                val filePath = if (dataIdx >= 0) c.getString(dataIdx).orEmpty() else ""
                if (filePath.isNotBlank()) {
                    return@use VideoLibraryRepository.normalizeFolderPath(File(filePath).parent.orEmpty())
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val relIdx = c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                    val relPath = if (relIdx >= 0) c.getString(relIdx).orEmpty() else ""
                    return@use VideoLibraryRepository.normalizeFolderPath(relPath)
                }
                ""
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun queryMediaStoreUriByFilePath(context: Context, filePath: String): Uri? {
        return runCatching {
            @Suppress("DEPRECATION")
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Video.Media._ID),
                "${MediaStore.Video.Media.DATA} = ?",
                arrayOf(filePath),
                null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun tryEnsurePersistableReadPermission(
        context: Context,
        intent: Intent,
        uri: Uri,
    ): Boolean {
        val uriText = uri.toString()
        val alreadyPersisted = runCatching {
            context.contentResolver.persistedUriPermissions.any {
                it.isReadPermission && it.uri.toString() == uriText
            }
        }.getOrDefault(false)
        if (alreadyPersisted) {
            return true
        }
        val canPersist = (intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0
        if (!canPersist) {
            return false
        }
        return runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            context.contentResolver.persistedUriPermissions.any {
                it.isReadPermission && it.uri.toString() == uriText
            }
        }.getOrDefault(false)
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

private val MEDIA_STORE_VIDEO_URI_REGEX = Regex(
    "^content://media/[^/]+/video/media/(\\d+)$",
    RegexOption.IGNORE_CASE,
)

/**
 * 从标准 MediaStore 视频 URI 中提取数字 `_id`（自动忽略查询参数与片段），
 * 支持 `external`、`external_primary` 等卷名。
 */
internal fun extractMediaStoreVideoId(uriString: String): Long? {
    val clean = uriString.trim().substringBefore('?').substringBefore('#')
    val match = MEDIA_STORE_VIDEO_URI_REGEX.matchEntire(clean) ?: return null
    return match.groupValues.getOrNull(1)?.toLongOrNull()
}

/**
 * 从 `com.android.providers.media.documents` 的 documentId（如 `video:12345`）中提取视频 ID。
 */
internal fun extractMediaDocumentVideoId(docId: String): Long? {
    val split = docId.trim().split(':', limit = 2)
    if (split.size != 2 || !split[0].equals("video", ignoreCase = true)) {
        return null
    }
    return split[1].toLongOrNull()
}

/**
 * 将 `com.android.externalstorage.documents` 的主存储 documentId（`primary:Movies/a.mp4`）还原为绝对路径。
 */
internal fun extractPrimaryStoragePathFromDocumentId(
    docId: String,
    externalStorageRoot: String,
): String? {
    val root = externalStorageRoot.trimEnd('/', '\\')
    if (root.isEmpty()) return null
    val split = docId.trim().split(':', limit = 2)
    if (split.size != 2 || !split[0].equals("primary", ignoreCase = true)) {
        return null
    }
    val relative = split[1].trimStart('/', '\\')
    if (relative.isEmpty()) return null
    return "$root/$relative"
}

/**
 * 判断绝对路径是否位于公开共享外部存储（排除 `/data/data` 等其他应用私有目录与本应用私密隐藏目录）。
 */
internal fun isSharedStorageFilePath(filePath: String): Boolean {
    val normalized = VideoLibraryRepository.normalizeFolderPath(filePath).lowercase(Locale.ROOT)
    if (normalized.isEmpty()) return false
    val inSharedRoot = normalized.startsWith("/storage/") ||
        normalized.startsWith("/sdcard/") ||
        normalized.startsWith("/mnt/media_rw/")
    if (!inSharedRoot) return false
    if (normalized.contains("/android/data/") || normalized.contains("/android/obb/")) {
        return false
    }
    if (normalized.contains("/.liquidplayer/.privatefolder/")) {
        return false
    }
    return true
}

/**
 * 判断一条 URI 字符串是否属于第三方 App 临时授权的 `content://` URI（既不是标准 MediaStore 视频 URI，
 * 也不在应用已持有的持久化读取授权列表中）。此类 URI 在播放页关闭后会立即失去访问权限。
 */
internal fun isEphemeralExternalContentUriString(
    uriString: String,
    persistedReadUris: Set<String>,
): Boolean {
    val trimmed = uriString.trim()
    if (!trimmed.startsWith("content://", ignoreCase = true)) {
        return false
    }
    if (extractMediaStoreVideoId(trimmed) != null) {
        return false
    }
    return trimmed !in persistedReadUris
}
