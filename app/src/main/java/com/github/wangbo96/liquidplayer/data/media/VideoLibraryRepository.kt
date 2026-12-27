package com.github.wangbo96.liquidplayer.data.media

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.github.wangbo96.liquidplayer.data.db.LiquidDatabase
import com.github.wangbo96.liquidplayer.data.db.MediaEntity
import com.github.wangbo96.liquidplayer.data.db.PlayHistoryEntity
import com.github.wangbo96.liquidplayer.data.db.PlaylistEntity
import com.github.wangbo96.liquidplayer.data.db.PlaylistItemEntity
import com.github.wangbo96.liquidplayer.data.db.PlaylistSummaryRow
import com.github.wangbo96.liquidplayer.data.prefs.PlayerPreferences
import com.github.wangbo96.liquidplayer.data.prefs.SortOrder
import com.github.wangbo96.liquidplayer.data.prefs.VideoSortBy
import com.github.wangbo96.liquidplayer.ui.extractMediaStoreVideoId
import com.github.wangbo96.liquidplayer.ui.isEphemeralExternalContentUriString
import com.github.wangbo96.liquidplayer.vault.VaultCryptoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.util.Locale

/**
 * 本地视频库与片单核心仓库。
 * 统一封装 MediaStore 扫描、可选隐藏目录/.nomedia 文件系统补充扫描、
 * 黑名单过滤、8 维排序、搜索、平铺文件夹聚合、最近播放、片单管理及文件重命名/删除/分享/属性提取。
 */
class VideoLibraryRepository(
    context: Context,
    private val database: LiquidDatabase = LiquidDatabase.getInstance(context)
) {
    private val appContext = context.applicationContext
    private val mediaDao = database.mediaDao()
    private val playHistoryDao = database.playHistoryDao()
    private val playlistDao = database.playlistDao()
    private val coversDir = File(appContext.filesDir, COVERS_DIR_NAME)

    /**
     * 刷新本地视频库并同步至 Room 缓存（AllMedias）。
     * @param scanHiddenAndNoMedia 为 true 时同时启用隐藏文件与 .nomedia 目录补充扫描。
     */
    suspend fun refreshLibrary(scanHiddenAndNoMedia: Boolean): Int {
        return refreshLibrary(
            scanHiddenFiles = scanHiddenAndNoMedia,
            scanNoMediaFolders = scanHiddenAndNoMedia
        )
    }

    /**
     * 刷新本地视频库并同步至 Room 缓存（支持分别控制隐藏文件与 .nomedia 目录扫描）。
     * 同步完成后顺带清理已明确失效的外部临时授权历史与已从磁盘删除的历史残影。
     */
    suspend fun refreshLibrary(
        scanHiddenFiles: Boolean,
        scanNoMediaFolders: Boolean,
        canPruneMissingLocalFiles: Boolean = false
    ): Int = withContext(Dispatchers.IO) {
        val scanTimestampMs = System.currentTimeMillis()
        // 保留已解析缓存的视频编码、音频编码与码率，避免每次刷新丢失技术属性
        val existingByKey = mediaDao.getAll().associateBy { it.mediaKey }

        val scannedItems = LinkedHashMap<String, MediaEntity>()
        val seenFilePaths = HashSet<String>()

        // 第一步：扫描系统 MediaStore 视频索引（权限受限时安全返回空列表）
        val mediaStoreItems = queryMediaStoreVideos(scanTimestampMs, existingByKey)
        for (item in mediaStoreItems) {
            scannedItems[item.mediaKey] = item
            if (item.filePath.isNotEmpty()) {
                seenFilePaths.add(item.filePath.lowercase(Locale.ROOT))
            }
        }

        // 第二步：若用户开启隐藏文件或 .nomedia 目录扫描，则补充遍历外部存储跳过区域
        if (scanHiddenFiles || scanNoMediaFolders) {
            val hiddenItems = scanHiddenFileSystemVideos(
                scanTimestampMs = scanTimestampMs,
                seenFilePaths = seenFilePaths,
                existingByKey = existingByKey,
                scanHiddenFiles = scanHiddenFiles,
                scanNoMediaFolders = scanNoMediaFolders
            )
            for (item in hiddenItems) {
                scannedItems[item.mediaKey] = item
            }
        }

        val finalList = scannedItems.values.map { item ->
            enrichMissingMetadataIfNeeded(item, existingByKey[item.mediaKey])
        }
        mediaDao.syncScannedMedias(finalList, scanTimestampMs)
        pruneInvalidPlayHistoryInternal(
            existingMediaKeys = finalList.mapTo(HashSet(finalList.size)) { it.mediaKey },
            canPruneMissingLocalFiles = canPruneMissingLocalFiles
        )
        finalList.size
    }

    /**
     * 响应式观察经过黑名单过滤、关键词搜索与 8 维排序后的视频列表。
     */
    fun observeAllVideos(
        preferencesFlow: Flow<PlayerPreferences>,
        searchQueryFlow: Flow<String>
    ): Flow<List<VideoItem>> {
        return combine(
            mediaDao.observeAll(),
            playHistoryDao.observeAll(),
            preferencesFlow,
            searchQueryFlow
        ) { medias, histories, prefs, rawQuery ->
            val historyMap = histories.associateBy { it.mediaKey }
            val query = rawQuery.trim()
            val filtered = ArrayList<VideoItem>(medias.size)

            for (media in medias) {
                // 若已关闭隐藏文件扫描，立刻隐藏先前扫描到的隐藏目录视频
                if (!prefs.scanHiddenAndNoMedia && media.isHiddenSource) {
                    continue
                }
                // 跳过黑名单文件夹及其全部子目录
                if (isPathBlacklisted(media.folderPath, prefs.blacklistFolders)) {
                    continue
                }
                if (query.isNotEmpty()) {
                    val matchesName = media.displayName.contains(query, ignoreCase = true)
                    val matchesTitle = media.title.contains(query, ignoreCase = true)
                    val matchesFolder = media.folderName.contains(query, ignoreCase = true)
                    if (!matchesName && !matchesTitle && !matchesFolder) {
                        continue
                    }
                }
                filtered.add(VideoItem.fromEntities(media, historyMap[media.mediaKey]))
            }

            sortVideos(filtered, prefs.sortBy, prefs.sortOrder)
        }
    }

    /**
     * 观察指定文件夹下的视频列表（复用全局排序偏好）。
     */
    fun observeFolderVideos(
        folderPath: String,
        preferencesFlow: Flow<PlayerPreferences>
    ): Flow<List<VideoItem>> {
        val targetPath = normalizeFolderPath(folderPath)
        return combine(
            mediaDao.observeByFolder(targetPath),
            playHistoryDao.observeAll(),
            preferencesFlow
        ) { medias, histories, prefs ->
            val historyMap = histories.associateBy { it.mediaKey }
            val items = medias
                .filter { prefs.scanHiddenAndNoMedia || !it.isHiddenSource }
                .map { VideoItem.fromEntities(it, historyMap[it.mediaKey]) }
            sortVideos(items, prefs.sortBy, prefs.sortOrder)
        }
    }

    // region 最近播放与断点历史

    fun observeRecentPlays(limit: Int = 20): Flow<List<PlayHistoryEntity>> {
        return playHistoryDao.observeRecent(limit)
    }

    suspend fun getPlayHistory(mediaKey: String): PlayHistoryEntity? = withContext(Dispatchers.IO) {
        playHistoryDao.getByKey(mediaKey)
    }

    /**
     * 记录或更新单条视频的播放进度、播放次数、音轨/字幕记忆与画面缩放平移状态。
     */
    suspend fun recordPlaybackProgress(
        mediaKey: String,
        contentUri: String,
        displayName: String,
        folderPath: String = "",
        durationMs: Long,
        positionMs: Long,
        speed: Float = 1.0f,
        incrementPlayCount: Boolean = false,
        audioTrackId: String? = null,
        subtitleUri: String? = null,
        subtitleTrackId: String? = null,
        subtitleSyncOffsetMs: Long? = null,
        zoomScale: Float? = null,
        zoomOffsetX: Float? = null,
        zoomOffsetY: Float? = null
    ) = withContext(Dispatchers.IO) {
        val existing = playHistoryDao.getByKey(mediaKey)
        val safePosition = positionMs.coerceAtLeast(0L)
        val isCompleted = durationMs > 0L && safePosition >= (durationMs * 0.95).toLong()
        val nextCount = when {
            existing == null -> 1
            incrementPlayCount -> existing.playCount + 1
            else -> existing.playCount.coerceAtLeast(1)
        }
        val nextZoomScale = (zoomScale ?: existing?.zoomScale ?: 1.0f).coerceIn(0.5f, 4.0f)
        val nextZoomOffsetX = if (nextZoomScale <= 1.0f) 0f else (zoomOffsetX ?: existing?.zoomOffsetX ?: 0f)
        val nextZoomOffsetY = if (nextZoomScale <= 1.0f) 0f else (zoomOffsetY ?: existing?.zoomOffsetY ?: 0f)

        val updated = PlayHistoryEntity(
            mediaKey = mediaKey,
            contentUri = contentUri,
            displayName = displayName,
            folderPath = folderPath.ifEmpty { existing?.folderPath.orEmpty() },
            durationMs = if (durationMs > 0L) durationMs else (existing?.durationMs ?: 0L),
            lastPositionMs = if (isCompleted) 0L else safePosition,
            lastPlayedAtMs = System.currentTimeMillis(),
            playCount = nextCount,
            completed = isCompleted,
            lastSpeed = speed.coerceIn(0.25f, 4.0f),
            lastAudioTrackId = audioTrackId ?: existing?.lastAudioTrackId,
            lastSubtitleUri = subtitleUri ?: existing?.lastSubtitleUri,
            lastSubtitleTrackId = subtitleTrackId ?: existing?.lastSubtitleTrackId,
            subtitleSyncOffsetMs = subtitleSyncOffsetMs ?: (existing?.subtitleSyncOffsetMs ?: 0L),
            zoomScale = nextZoomScale,
            zoomOffsetX = nextZoomOffsetX,
            zoomOffsetY = nextZoomOffsetY
        )
        playHistoryDao.upsert(updated)
    }

    suspend fun removePlayHistory(mediaKey: String) = withContext(Dispatchers.IO) {
        playHistoryDao.deleteByKey(mediaKey)
    }

    suspend fun clearAllPlayHistory() = withContext(Dispatchers.IO) {
        playHistoryDao.clearAll()
    }

    /**
     * 获取当前应用持有持久化读取授权的 URI 字符串集合（SAF / 带可持久权限的外部文档）。
     */
    fun getPersistedReadUris(): Set<String> {
        return runCatching {
            appContext.contentResolver.persistedUriPermissions
                .asSequence()
                .filter { it.isReadPermission }
                .map { it.uri.toString() }
                .toHashSet()
        }.getOrDefault(emptySet())
    }

    /**
     * 清理 `PlayHistory` 中明确已失效的历史记录：
     * - 第三方 App 临时授权的 `content://` URI（未持有持久化读取权限，切回主界面后无法再播放）；
     * - 当 `canPruneMissingLocalFiles = true`（具备完整存储权限）时，一并清理已从磁盘删除的本地视频残影；
     * - 严禁误删被加入黑名单或临时关闭隐藏目录扫描的视频进度，便于用户恢复显示后继续续播。
     */
    suspend fun pruneInvalidPlayHistory(
        canPruneMissingLocalFiles: Boolean = false
    ): Int = withContext(Dispatchers.IO) {
        val existingKeys = mediaDao.getAll().mapTo(HashSet()) { it.mediaKey }
        pruneInvalidPlayHistoryInternal(
            existingMediaKeys = existingKeys,
            canPruneMissingLocalFiles = canPruneMissingLocalFiles
        )
    }

    /**
     * 校验一条视频记录当前是否仍然可读（用于点击「最近播放」前的轻量防呆，避免外部文件被删或权限过期后进入播放页黑屏报错）。
     */
    suspend fun isVideoPlayable(
        contentUri: String,
        filePath: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        val trimmedUri = contentUri.trim()
        if (trimmedUri.isEmpty()) return@withContext false
        val uri = runCatching { Uri.parse(trimmedUri) }.getOrNull() ?: return@withContext false
        when (uri.scheme?.lowercase(Locale.ROOT)) {
            "content" -> {
                if (isEphemeralExternalContentUriString(trimmedUri, getPersistedReadUris())) {
                    return@withContext false
                }
                try {
                    appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                } catch (_: SecurityException) {
                    false
                } catch (_: FileNotFoundException) {
                    false
                } catch (_: Exception) {
                    false
                }
            }
            "file" -> {
                val path = filePath.ifBlank { uri.path.orEmpty() }
                if (path.isBlank()) return@withContext false
                val file = File(path)
                file.isFile && file.canRead()
            }
            else -> false
        }
    }

    private suspend fun pruneInvalidPlayHistoryInternal(
        existingMediaKeys: Set<String>,
        canPruneMissingLocalFiles: Boolean
    ): Int {
        val histories = playHistoryDao.getAll()
        if (histories.isEmpty()) return 0

        val persistedReadUris = getPersistedReadUris()
        val hasDirectFileAccess = hasDirectFileReadAccess()
        val staleKeys = ArrayList<String>()

        for (history in histories) {
            if (history.mediaKey in existingMediaKeys) {
                continue
            }
            val uriStr = history.contentUri.trim()
            if (uriStr.isEmpty()) {
                staleKeys.add(history.mediaKey)
                continue
            }
            // 1. 第三方 App 临时授权 content://（未持久化）：离开原播放页后即失权，直接安全清理
            if (isEphemeralExternalContentUriString(uriStr, persistedReadUris)) {
                staleKeys.add(history.mediaKey)
                continue
            }
            if (!canPruneMissingLocalFiles) {
                continue
            }
            // 2. 具备完整媒体权限时，确认外部删除的 MediaStore 视频已不存在再清理
            if (extractMediaStoreVideoId(uriStr) != null) {
                if (isMediaStoreVideoConfirmedMissing(Uri.parse(uriStr))) {
                    staleKeys.add(history.mediaKey)
                }
                continue
            }
            // 3. 具备直接文件访问权限时，确认 file:// 对应的物理文件确实已从磁盘消失再清理
            if (uriStr.startsWith("file://", ignoreCase = true) && hasDirectFileAccess) {
                val path = runCatching { Uri.parse(uriStr).path.orEmpty() }.getOrDefault("")
                if (path.isNotBlank() && !File(path).exists()) {
                    staleKeys.add(history.mediaKey)
                }
            }
        }

        if (staleKeys.isEmpty()) return 0
        staleKeys.chunked(SQL_BATCH_SIZE).forEach { chunk ->
            playHistoryDao.deleteByKeys(chunk)
        }
        return staleKeys.size
    }

    private fun hasDirectFileReadAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun isMediaStoreVideoConfirmedMissing(uri: Uri): Boolean {
        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(MediaStore.Video.Media._ID),
                null,
                null,
                null
            )?.use { cursor ->
                cursor.count == 0
            } ?: false
        } catch (_: FileNotFoundException) {
            true
        } catch (_: SecurityException) {
            // 仅因权限不足无法查询时绝不误删历史记录
            false
        } catch (_: Exception) {
            false
        }
    }

    // endregion

    // region 自建片单管理

    fun observePlaylists(): Flow<List<PlaylistSummaryRow>> {
        return playlistDao.observePlaylistSummaries()
    }

    fun observePlaylistVideos(playlistId: Long): Flow<List<VideoItem>> {
        return combine(
            playlistDao.observePlaylistMedias(playlistId),
            playHistoryDao.observeAll()
        ) { medias, histories ->
            val historyMap = histories.associateBy { it.mediaKey }
            medias.map { VideoItem.fromEntities(it, historyMap[it.mediaKey]) }
        }
    }

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "片单名称不能为空" }
        val now = System.currentTimeMillis()
        playlistDao.insertPlaylist(
            PlaylistEntity(
                name = trimmed,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return@withContext
        playlistDao.renamePlaylist(playlistId, trimmed, System.currentTimeMillis())
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addVideosToPlaylist(
        playlistId: Long,
        videos: List<VideoItem>
    ) = withContext(Dispatchers.IO) {
        if (videos.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        var order = playlistDao.getMaxSortOrder(playlistId) + 1
        val items = videos.map { video ->
            PlaylistItemEntity(
                playlistId = playlistId,
                mediaKey = video.mediaKey,
                sortOrder = order++,
                addedAtMs = now
            )
        }
        playlistDao.insertItems(items)
        playlistDao.touchPlaylist(
            playlistId = playlistId,
            updatedAtMs = now,
            fallbackCoverUri = videos.firstOrNull()?.contentUri
        )
    }

    suspend fun removeVideoFromPlaylist(playlistId: Long, mediaKey: String) = withContext(Dispatchers.IO) {
        playlistDao.removeItem(playlistId, mediaKey)
    }

    /**
     * 从指定片单中批量移出多个视频（按 500 条分批执行，避免超出 SQLite 绑定参数上限）。
     */
    suspend fun removeVideosFromPlaylist(
        playlistId: Long,
        mediaKeys: List<String>
    ) = withContext(Dispatchers.IO) {
        if (mediaKeys.isEmpty()) return@withContext
        mediaKeys.chunked(SQL_BATCH_SIZE).forEach { chunk ->
            playlistDao.removeItems(playlistId, chunk)
        }
    }

    // endregion

    // region 文件重命名、删除、分享与技术属性解析

    /**
     * 重命名单个视频文件。
     * - 对于 MediaStore 内容，在 Android 10/11+ 遇到分区存储权限受限时返回系统授权 IntentSender；
     * - 对于文件直读路径，直接执行 File.renameTo 并同步更新 Room 缓存。
     */
    suspend fun renameVideo(
        video: VideoItem,
        rawNewName: String
    ): MediaFileOperationResult = withContext(Dispatchers.IO) {
        val sanitizedBase = sanitizeFileName(rawNewName)
        if (sanitizedBase.isEmpty()) {
            return@withContext MediaFileOperationResult.Failure("文件名不能为空或包含非法字符")
        }

        val currentExt = video.displayName.substringAfterLast('.', "")
        val finalDisplayName = if (currentExt.isNotEmpty() && !sanitizedBase.contains('.')) {
            "$sanitizedBase.$currentExt"
        } else {
            sanitizedBase
        }
        val finalTitle = finalDisplayName.substringBeforeLast('.', finalDisplayName)

        val uri = Uri.parse(video.contentUri)
        if (uri.scheme == "content") {
            return@withContext renameMediaStoreVideo(video, uri, finalDisplayName, finalTitle)
        }

        val sourceFile = File(video.filePath.ifEmpty { uri.path.orEmpty() })
        if (!sourceFile.exists()) {
            return@withContext MediaFileOperationResult.Failure("目标文件不存在")
        }
        val targetFile = File(sourceFile.parentFile, finalDisplayName)
        if (targetFile.exists()) {
            return@withContext MediaFileOperationResult.Failure("同名文件已存在")
        }
        if (!sourceFile.renameTo(targetFile)) {
            return@withContext MediaFileOperationResult.Failure("无法重命名文件，请检查存储权限")
        }

        val newKey = targetFile.absolutePath
        val newUri = Uri.fromFile(targetFile).toString()
        val oldEntity = mediaDao.getByKey(video.mediaKey)
        if (oldEntity != null) {
            mediaDao.deleteByKey(video.mediaKey)
            mediaDao.upsert(
                oldEntity.copy(
                    mediaKey = newKey,
                    contentUri = newUri,
                    filePath = targetFile.absolutePath,
                    displayName = finalDisplayName,
                    title = finalTitle,
                    dateModifiedSec = targetFile.lastModified() / 1000L,
                    customCoverPath = oldEntity.customCoverPath,
                    customCoverUpdatedAtMs = oldEntity.customCoverUpdatedAtMs
                )
            )
        }
        val oldHistory = playHistoryDao.getByKey(video.mediaKey)
        if (oldHistory != null) {
            playHistoryDao.deleteByKey(video.mediaKey)
            playHistoryDao.upsert(
                oldHistory.copy(
                    mediaKey = newKey,
                    contentUri = newUri,
                    displayName = finalDisplayName
                )
            )
        }
        // 同步更新片单明细的 mediaKey 与片单封面引用，防止重命名后视频从所属片单丢失
        playlistDao.replaceMediaKeyInPlaylists(
            oldMediaKey = video.mediaKey,
            newMediaKey = newKey,
            oldCoverUri = video.contentUri,
            newCoverUri = newUri
        )
        MediaFileOperationResult.Success
    }

    private suspend fun renameMediaStoreVideo(
        video: VideoItem,
        uri: Uri,
        finalDisplayName: String,
        finalTitle: String
    ): MediaFileOperationResult {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, finalDisplayName)
        }
        return try {
            val updatedRows = appContext.contentResolver.update(uri, values, null, null)
            if (updatedRows <= 0) {
                MediaFileOperationResult.Failure("系统媒体库未能更新该文件名")
            } else {
                val oldEntity = mediaDao.getByKey(video.mediaKey)
                if (oldEntity != null) {
                    val newPath = if (oldEntity.filePath.isNotEmpty()) {
                        File(File(oldEntity.filePath).parentFile, finalDisplayName).absolutePath
                    } else {
                        ""
                    }
                    mediaDao.upsert(
                        oldEntity.copy(
                            displayName = finalDisplayName,
                            title = finalTitle,
                            filePath = newPath
                        )
                    )
                }
                val oldHistory = playHistoryDao.getByKey(video.mediaKey)
                if (oldHistory != null) {
                    playHistoryDao.upsert(oldHistory.copy(displayName = finalDisplayName))
                }
                MediaFileOperationResult.Success
            }
        } catch (securityException: SecurityException) {
            // Android 11+：直接构造系统批量写授权请求，交由 Activity 调起确认窗
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pendingIntent = MediaStore.createWriteRequest(
                    appContext.contentResolver,
                    listOf(uri)
                )
                return MediaFileOperationResult.RequiresUserConfirmation(
                    intentSender = pendingIntent.intentSender,
                    pendingMediaKeys = listOf(video.mediaKey)
                )
            }
            // Android 10：尝试从 RecoverableSecurityException 中提取系统确认弹窗
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                securityException is RecoverableSecurityException
            ) {
                return MediaFileOperationResult.RequiresUserConfirmation(
                    intentSender = securityException.userAction.actionIntent.intentSender,
                    pendingMediaKeys = listOf(video.mediaKey)
                )
            }
            MediaFileOperationResult.Failure("缺少修改该视频的存储权限")
        }
    }

    /**
     * 删除一个或多个视频文件。
     * Android 11+ 对 MediaStore 内容统一交由系统 `createDeleteRequest` 确认框安全删除。
     */
    suspend fun deleteVideos(videos: List<VideoItem>): MediaFileOperationResult = withContext(Dispatchers.IO) {
        if (videos.isEmpty()) return@withContext MediaFileOperationResult.Success

        val contentVideos = videos.filter { Uri.parse(it.contentUri).scheme == "content" }
        val fileVideos = videos.filter { Uri.parse(it.contentUri).scheme != "content" }

        // 先直接清理独立文件系统扫描出的文件
        val deletedKeys = ArrayList<String>()
        for (video in fileVideos) {
            val file = File(video.filePath.ifEmpty { Uri.parse(video.contentUri).path.orEmpty() })
            if (!file.exists() || file.delete()) {
                deletedKeys.add(video.mediaKey)
            }
        }
        if (deletedKeys.isNotEmpty()) {
            purgeDeletedMediaCache(deletedKeys)
        }

        if (contentVideos.isEmpty()) {
            return@withContext if (deletedKeys.size == fileVideos.size) {
                MediaFileOperationResult.Success
            } else {
                MediaFileOperationResult.Failure("部分隐藏目录视频未能删除")
            }
        }

        // Android 11+ 使用官方系统删除确认弹窗，彻底规避分区存储权限异常
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uris = contentVideos.map { Uri.parse(it.contentUri) }
            val pendingIntent = MediaStore.createDeleteRequest(appContext.contentResolver, uris)
            return@withContext MediaFileOperationResult.RequiresUserConfirmation(
                intentSender = pendingIntent.intentSender,
                pendingMediaKeys = contentVideos.map { it.mediaKey }
            )
        }

        // Android 7-10 直接通过 ContentResolver 删除
        val deletedContentKeys = ArrayList<String>()
        for (video in contentVideos) {
            val uri = Uri.parse(video.contentUri)
            try {
                val rows = appContext.contentResolver.delete(uri, null, null)
                if (rows > 0) {
                    deletedContentKeys.add(video.mediaKey)
                }
            } catch (securityException: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    securityException is RecoverableSecurityException
                ) {
                    if (deletedContentKeys.isNotEmpty()) {
                        purgeDeletedMediaCache(deletedContentKeys)
                    }
                    return@withContext MediaFileOperationResult.RequiresUserConfirmation(
                        intentSender = securityException.userAction.actionIntent.intentSender,
                        pendingMediaKeys = listOf(video.mediaKey)
                    )
                }
                return@withContext MediaFileOperationResult.Failure("没有删除视频的存储权限")
            }
        }
        if (deletedContentKeys.isNotEmpty()) {
            purgeDeletedMediaCache(deletedContentKeys)
        }
        MediaFileOperationResult.Success
    }

    /**
     * 当 Activity 收到系统删除确认窗返回 RESULT_OK 后调用，立刻同步清理 Room 中所有关联记录与孤立自定义封面。
     */
    suspend fun purgeDeletedMediaCache(mediaKeys: List<String>) = withContext(Dispatchers.IO) {
        if (mediaKeys.isEmpty()) return@withContext
        mediaKeys.chunked(SQL_BATCH_SIZE).forEach { chunk ->
            val oldEntities = mediaDao.getByKeys(chunk)
            for (entity in oldEntities) {
                deleteCustomCoverFileQuietly(entity.customCoverPath)
            }
            mediaDao.deleteByKeys(chunk)
            playHistoryDao.deleteByKeys(chunk)
            playlistDao.removeMediaFromAllPlaylists(chunk)
        }
    }

    /**
     * 抽取普通视频指定时间点的预览帧（`positionMs < 0` 时自动选取智能代表帧）。
     */
    suspend fun previewCoverFrame(
        video: VideoItem,
        positionMs: Long,
        maxDimensionPx: Int = COVER_PREVIEW_MAX_PX,
    ): ExtractedPreviewFrame = withContext(Dispatchers.IO) {
        val frame = VideoMediaInspector.extractFrameAtPosition(
            context = appContext,
            uri = Uri.parse(video.contentUri),
            positionMs = positionMs,
            filePath = video.filePath,
            maxDimensionPx = maxDimensionPx,
            knownDurationMs = video.durationMs,
            preferClosest = false,
        )
        // 若此前缺少时长或分辨率，顺手回填进缓存便于下次直接拖动时间轴
        if ((video.durationMs <= 0L && frame.durationMs > 0L) ||
            (video.width <= 0 && frame.width > 0) ||
            (video.height <= 0 && frame.height > 0)
        ) {
            mediaDao.fillMissingMediaBounds(
                mediaKey = video.mediaKey,
                durationMs = frame.durationMs,
                width = frame.width,
                height = frame.height,
            )
        }
        frame
    }

    /**
     * 将普通视频指定时间点的画面保存为自定义封面（写入 `filesDir/covers/` 私有目录并更新数据库）。
     */
    suspend fun saveCustomCover(
        video: VideoItem,
        positionMs: Long,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val extracted = VideoMediaInspector.extractFrameAtPosition(
                context = appContext,
                uri = Uri.parse(video.contentUri),
                positionMs = positionMs,
                filePath = video.filePath,
                maxDimensionPx = COVER_SAVE_MAX_PX,
                knownDurationMs = video.durationMs,
                preferClosest = true,
            )
            val bitmap = extracted.bitmap ?: throw IllegalStateException("无法解码该时间点的视频画面")
            try {
                if (!coversDir.exists()) {
                    coversDir.mkdirs()
                }
                val fileName = VideoMediaInspector.buildCustomCoverFileName(video.mediaKey)
                val targetFile = File(coversDir, fileName)
                val saved = VideoMediaInspector.saveBitmapAsJpegAtomically(
                    bitmap = bitmap,
                    targetFile = targetFile,
                    quality = COVER_JPEG_QUALITY,
                )
                if (!saved) {
                    throw IllegalStateException("保存封面文件失败")
                }
                if (video.customCoverPath.isNotBlank() && video.customCoverPath != targetFile.absolutePath) {
                    deleteCustomCoverFileQuietly(video.customCoverPath)
                }
                val nowMs = System.currentTimeMillis()
                mediaDao.updateCustomCover(
                    mediaKey = video.mediaKey,
                    customCoverPath = targetFile.absolutePath,
                    customCoverUpdatedAtMs = nowMs,
                )
                if ((video.durationMs <= 0L && extracted.durationMs > 0L) ||
                    (video.width <= 0 && extracted.width > 0) ||
                    (video.height <= 0 && extracted.height > 0)
                ) {
                    mediaDao.fillMissingMediaBounds(
                        mediaKey = video.mediaKey,
                        durationMs = extracted.durationMs,
                        width = extracted.width,
                        height = extracted.height,
                    )
                }
                targetFile.absolutePath
            } finally {
                bitmap.recycle()
            }
        }
    }

    /**
     * 清除普通视频的自定义封面并恢复默认自动抽帧。
     */
    suspend fun resetCustomCover(video: VideoItem) = withContext(Dispatchers.IO) {
        deleteCustomCoverFileQuietly(video.customCoverPath)
        val fallbackFile = File(coversDir, VideoMediaInspector.buildCustomCoverFileName(video.mediaKey))
        if (fallbackFile.exists()) {
            fallbackFile.delete()
        }
        mediaDao.updateCustomCover(
            mediaKey = video.mediaKey,
            customCoverPath = "",
            customCoverUpdatedAtMs = 0L,
        )
    }

    private fun deleteCustomCoverFileQuietly(rawPath: String) {
        val trimmed = rawPath.trim()
        if (trimmed.isEmpty()) return
        val coversCanonical = runCatching { coversDir.canonicalPath }.getOrNull() ?: return
        val targetCanonical = runCatching { File(trimmed).canonicalPath }.getOrNull() ?: return
        // 仅允许清理本应用 covers 私有目录下的文件，防止任何误删风险
        if (!targetCanonical.startsWith(coversCanonical + File.separator)) return
        runCatching { File(targetCanonical).delete() }
    }

    /**
     * 构建系统分享视频的 Chooser Intent（自动兼容 MediaStore content:// 与 FileProvider）。
     */
    fun createShareIntent(video: VideoItem, chooserTitle: String): Intent {
        val shareUri = resolveShareableUri(video)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = video.mimeType.ifBlank { "video/*" }
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_TITLE, video.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle)
    }

    /**
     * 构建单个或多个视频的系统分享 Chooser Intent；多选时附加 ClipData 以确保每个 URI 都获得临时读取授权。
     */
    fun createShareVideosIntent(videos: List<VideoItem>, chooserTitle: String): Intent {
        require(videos.isNotEmpty()) { "至少需要选择一个视频才能分享" }
        if (videos.size == 1) {
            return createShareIntent(videos.first(), chooserTitle)
        }

        val shareUris = ArrayList<Uri>(videos.size)
        var commonMime: String? = null
        var mimeMismatch = false

        for (video in videos) {
            shareUris.add(resolveShareableUri(video))
            val mime = video.mimeType.trim()
            if (mime.isEmpty()) {
                mimeMismatch = true
            } else if (commonMime == null) {
                commonMime = mime
            } else if (!commonMime.equals(mime, ignoreCase = true)) {
                mimeMismatch = true
            }
        }

        val resolvedMime = if (!mimeMismatch && !commonMime.isNullOrBlank()) commonMime else "video/*"
        val clipData = android.content.ClipData.newUri(appContext.contentResolver, chooserTitle, shareUris.first()).apply {
            for (index in 1 until shareUris.size) {
                addItem(android.content.ClipData.Item(shareUris[index]))
            }
        }
        val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = resolvedMime
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, shareUris)
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle)
    }

    private fun resolveShareableUri(video: VideoItem): Uri {
        val rawUri = Uri.parse(video.contentUri)
        return if (rawUri.scheme == "content") {
            rawUri
        } else {
            val file = File(video.filePath.ifEmpty { rawUri.path.orEmpty() })
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
        }
    }

    /**
     * 提取单个视频的详细媒体属性（编码格式、码率、帧率、音频采样率与声道数），
     * 并将结果回写至 Room 缓存以便后续直接展示。
     */
    suspend fun extractMediaProperties(video: VideoItem): VideoMediaProperties = withContext(Dispatchers.IO) {
        var width = video.width
        var height = video.height
        var durationMs = video.durationMs
        var bitrateBps = video.bitrateBps
        var frameRate = 0f
        var videoCodec = video.videoCodec
        var audioCodec = video.audioCodec
        var audioSampleRateHz = 0
        var audioChannelCount = 0

        val uri = Uri.parse(video.contentUri)

        // 先通过 MediaExtractor 解析封装轨道编码与帧率信息
        val extractor = MediaExtractor()
        try {
            if (uri.scheme == "content") {
                extractor.setDataSource(appContext, uri, null)
            } else {
                extractor.setDataSource(video.filePath.ifEmpty { uri.path.orEmpty() })
            }
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") && videoCodec.isEmpty()) {
                    videoCodec = formatCodecDisplayName(mime)
                    if (format.containsKey(MediaFormat.KEY_WIDTH)) {
                        width = format.getInteger(MediaFormat.KEY_WIDTH)
                    }
                    if (format.containsKey(MediaFormat.KEY_HEIGHT)) {
                        height = format.getInteger(MediaFormat.KEY_HEIGHT)
                    }
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        frameRate = runCatching {
                            format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat()
                        }.getOrElse {
                            runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrDefault(0f)
                        }
                    }
                } else if (mime.startsWith("audio/") && audioCodec.isEmpty()) {
                    audioCodec = formatCodecDisplayName(mime)
                    if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        audioSampleRateHz = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        audioChannelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                }
            }
        } catch (_: Exception) {
            // 某些特殊容器（如 RMVB / FLV）可能不被系统原生 MediaExtractor 识别，继续尝试 MMR 回退
        } finally {
            runCatching { extractor.release() }
        }

        // 再通过 MediaMetadataRetriever 补全总码率、分辨率与时长
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "content") {
                retriever.setDataSource(appContext, uri)
            } else {
                retriever.setDataSource(video.filePath.ifEmpty { uri.path.orEmpty() })
            }
            if (width <= 0) {
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: width
            }
            if (height <= 0) {
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: height
            }
            if (durationMs <= 0L) {
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: durationMs
            }
            if (bitrateBps <= 0L) {
                bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toLongOrNull() ?: bitrateBps
            }
        } catch (_: Exception) {
            // 忽略不支持格式的元信息读取异常，继续尝试 FFmpeg 兜底
        } finally {
            runCatching { retriever.release() }
        }

        // 若原生解析器仍有缺失字段（常见于 .avi / .rmvb / .flv / .wmv），回退使用 FFmpeg（nextlib-mediainfo）补全
        val needsFfmpegFallback = width <= 0 || height <= 0 || durationMs <= 0L ||
            videoCodec.isEmpty() || audioCodec.isEmpty() || bitrateBps <= 0L ||
            frameRate <= 0f || audioSampleRateHz <= 0 || audioChannelCount <= 0
        if (needsFfmpegFallback) {
            val ffmpegMeta = VideoMediaInspector.readFfmpegMetadata(
                context = appContext,
                uri = uri,
                filePath = video.filePath,
            )
            if (ffmpegMeta != null) {
                if (width <= 0 && ffmpegMeta.width > 0) width = ffmpegMeta.width
                if (height <= 0 && ffmpegMeta.height > 0) height = ffmpegMeta.height
                if (durationMs <= 0L && ffmpegMeta.durationMs > 0L) durationMs = ffmpegMeta.durationMs
                if (bitrateBps <= 0L && ffmpegMeta.bitrateBps > 0L) bitrateBps = ffmpegMeta.bitrateBps
                if (videoCodec.isEmpty() && ffmpegMeta.videoCodec.isNotEmpty()) videoCodec = ffmpegMeta.videoCodec
                if (audioCodec.isEmpty() && ffmpegMeta.audioCodec.isNotEmpty()) audioCodec = ffmpegMeta.audioCodec
                if (frameRate <= 0f && ffmpegMeta.frameRate > 0f) frameRate = ffmpegMeta.frameRate
                if (audioSampleRateHz <= 0 && ffmpegMeta.audioSampleRateHz > 0) {
                    audioSampleRateHz = ffmpegMeta.audioSampleRateHz
                }
                if (audioChannelCount <= 0 && ffmpegMeta.audioChannelCount > 0) {
                    audioChannelCount = ffmpegMeta.audioChannelCount
                }
            }
        }

        // 若系统未能算出码率但已知体积与时长，则给出平均估算码率
        if (bitrateBps <= 0L && video.sizeBytes > 0L && durationMs > 0L) {
            bitrateBps = (video.sizeBytes * 8_000L) / durationMs
        }

        // 将解析结果回填至 Room 缓存
        mediaDao.updateMediaProperties(
            mediaKey = video.mediaKey,
            videoCodec = videoCodec,
            audioCodec = audioCodec,
            bitrateBps = bitrateBps,
            width = width,
            height = height,
            durationMs = durationMs
        )

        VideoMediaProperties(
            displayName = video.displayName,
            locationPath = video.filePath.ifEmpty { video.relativePath.ifEmpty { video.folderPath } },
            sizeBytes = video.sizeBytes,
            durationMs = durationMs,
            width = width,
            height = height,
            mimeType = video.mimeType,
            dateModifiedSec = video.dateModifiedSec,
            videoCodec = videoCodec.ifEmpty { "Unknown" },
            audioCodec = audioCodec.ifEmpty { "Unknown" },
            bitrateBps = bitrateBps,
            frameRate = frameRate,
            audioSampleRateHz = audioSampleRateHz,
            audioChannelCount = audioChannelCount
        )
    }

    // endregion

    // region 内部扫描实现

    private fun queryMediaStoreVideos(
        scanTimestampMs: Long,
        existingByKey: Map<String, MediaEntity>
    ): List<MediaEntity> {
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val result = ArrayList<MediaEntity>()
        val cursor = try {
            appContext.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )
        } catch (_: SecurityException) {
            null
        } ?: return emptyList()

        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameIdx = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
            val titleIdx = c.getColumnIndex(MediaStore.Video.Media.TITLE)
            val mimeIdx = c.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
            val durationIdx = c.getColumnIndex(MediaStore.Video.Media.DURATION)
            val sizeIdx = c.getColumnIndex(MediaStore.Video.Media.SIZE)
            val widthIdx = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
            val heightIdx = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)
            val addedIdx = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
            val modifiedIdx = c.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
            val bucketIdx = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            @Suppress("DEPRECATION")
            val dataIdx = c.getColumnIndex(MediaStore.Video.Media.DATA)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                -1
            }

            while (c.moveToNext()) {
                val id = c.getLong(idIdx)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    id
                ).toString()

                val sizeBytes = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                if (sizeBytes <= 0L) {
                    continue
                }

                val filePath = if (dataIdx >= 0) c.getString(dataIdx).orEmpty() else ""
                val displayName = (if (nameIdx >= 0) c.getString(nameIdx) else null)
                    ?.takeIf { it.isNotBlank() }
                    ?: File(filePath).name.ifBlank { "video_$id" }
                val title = (if (titleIdx >= 0) c.getString(titleIdx) else null)
                    ?.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.', displayName)

                val rawRelPath = if (relPathIdx >= 0) c.getString(relPathIdx).orEmpty() else ""
                val folderPath = resolveFolderPath(filePath, rawRelPath)
                val relativePath = normalizeRelativeTreePath(rawRelPath, folderPath)
                val bucketName = if (bucketIdx >= 0) c.getString(bucketIdx).orEmpty() else ""
                val folderName = bucketName.ifBlank {
                    folderPath.substringAfterLast('/').ifBlank { "Internal Storage" }
                }

                val previous = existingByKey[contentUri]
                val mediaStoreDuration = if (durationIdx >= 0) c.getLong(durationIdx).coerceAtLeast(0L) else 0L
                val mediaStoreWidth = if (widthIdx >= 0) c.getInt(widthIdx).coerceAtLeast(0) else 0
                val mediaStoreHeight = if (heightIdx >= 0) c.getInt(heightIdx).coerceAtLeast(0) else 0
                val dateModifiedSec = if (modifiedIdx >= 0) c.getLong(modifiedIdx).coerceAtLeast(0L) else 0L
                val canReusePrevMeta = previous != null &&
                    previous.sizeBytes == sizeBytes &&
                    previous.dateModifiedSec == dateModifiedSec

                result.add(
                    MediaEntity(
                        mediaKey = contentUri,
                        mediaStoreId = id,
                        contentUri = contentUri,
                        filePath = filePath,
                        relativePath = relativePath,
                        folderPath = folderPath,
                        folderName = folderName,
                        displayName = displayName,
                        title = title,
                        mimeType = (if (mimeIdx >= 0) c.getString(mimeIdx) else null)
                            ?.takeIf { it.isNotBlank() } ?: "video/*",
                        durationMs = if (mediaStoreDuration > 0L) mediaStoreDuration
                        else if (canReusePrevMeta) previous!!.durationMs else 0L,
                        sizeBytes = sizeBytes,
                        width = if (mediaStoreWidth > 0) mediaStoreWidth
                        else if (canReusePrevMeta) previous!!.width else 0,
                        height = if (mediaStoreHeight > 0) mediaStoreHeight
                        else if (canReusePrevMeta) previous!!.height else 0,
                        dateAddedSec = if (addedIdx >= 0) c.getLong(addedIdx).coerceAtLeast(0L) else 0L,
                        dateModifiedSec = dateModifiedSec,
                        videoCodec = if (canReusePrevMeta) previous!!.videoCodec else "",
                        audioCodec = if (canReusePrevMeta) previous!!.audioCodec else "",
                        bitrateBps = if (canReusePrevMeta) previous!!.bitrateBps else 0L,
                        isHiddenSource = false,
                        lastScannedAtMs = scanTimestampMs,
                        customCoverPath = previous?.customCoverPath.orEmpty(),
                        customCoverUpdatedAtMs = previous?.customCoverUpdatedAtMs ?: 0L
                    )
                )
            }
        }
        return result
    }

    /**
     * 遍历外部存储根目录，补充采集 MediaStore 因 `.nomedia` 或 `.` 隐藏前缀而跳过的本地视频。
     */
    private fun scanHiddenFileSystemVideos(
        scanTimestampMs: Long,
        seenFilePaths: Set<String>,
        existingByKey: Map<String, MediaEntity>,
        scanHiddenFiles: Boolean,
        scanNoMediaFolders: Boolean
    ): List<MediaEntity> {
        val rootDir = Environment.getExternalStorageDirectory() ?: return emptyList()
        if (!rootDir.exists() || !rootDir.canRead()) {
            return emptyList()
        }

        val rootPrefix = normalizeFolderPath(rootDir.absolutePath)
        val collected = ArrayList<MediaEntity>()
        // Triple(目录, 是否处于以点开头的隐藏目录子树, 是否处于含 .nomedia 的目录子树)
        val stack = ArrayDeque<Triple<File, Boolean, Boolean>>()
        stack.addLast(Triple(rootDir, false, false))

        while (stack.isNotEmpty()) {
            val (dir, inheritedDotHidden, inheritedNoMedia) = stack.removeLast()
            val dirName = dir.name
            // 跳过系统受保护目录、Android 沙盒数据目录与本应用私密隐藏目录，防止遍历缓慢或误收录私密视频
            if (dir != rootDir &&
                ((dirName == "Android" && dir.parentFile == rootDir) || isAppPrivateFolderDir(dir))
            ) {
                continue
            }

            val children = dir.listFiles() ?: continue
            val hasNoMedia = children.any { it.isFile && it.name.equals(".nomedia", ignoreCase = true) }
            val inDotHiddenDir = inheritedDotHidden || (dir != rootDir && dirName.startsWith("."))
            val inNoMediaDir = inheritedNoMedia || hasNoMedia

            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(Triple(child, inDotHiddenDir, inNoMediaDir))
                    continue
                }
                if (!child.isFile || child.length() <= 0L) {
                    continue
                }
                val ext = child.extension.lowercase(Locale.ROOT)
                if (ext !in SUPPORTED_VIDEO_EXTENSIONS) {
                    continue
                }

                val absPath = child.absolutePath
                if (absPath.lowercase(Locale.ROOT) in seenFilePaths) {
                    continue
                }
                val isDotHidden = inDotHiddenDir || child.name.startsWith(".")
                val shouldInclude = (scanHiddenFiles && isDotHidden) || (scanNoMediaFolders && inNoMediaDir)
                if (!shouldInclude) {
                    continue
                }

                val parentPath = normalizeFolderPath(child.parent.orEmpty())
                val relPath = parentPath
                    .removePrefix(rootPrefix)
                    .trimStart('/')
                val folderName = child.parentFile?.name?.ifBlank { "Internal Storage" } ?: "Internal Storage"
                val displayName = child.name
                val title = displayName.substringBeforeLast('.', displayName)
                val previous = existingByKey[absPath]

                collected.add(
                    MediaEntity(
                        mediaKey = absPath,
                        mediaStoreId = -1L,
                        contentUri = Uri.fromFile(child).toString(),
                        filePath = absPath,
                        relativePath = relPath,
                        folderPath = parentPath,
                        folderName = folderName,
                        displayName = displayName,
                        title = title,
                        mimeType = guessMimeTypeFromExtension(ext),
                        durationMs = previous?.durationMs ?: 0L,
                        sizeBytes = child.length(),
                        width = previous?.width ?: 0,
                        height = previous?.height ?: 0,
                        dateAddedSec = child.lastModified() / 1000L,
                        dateModifiedSec = child.lastModified() / 1000L,
                        videoCodec = previous?.videoCodec.orEmpty(),
                        audioCodec = previous?.audioCodec.orEmpty(),
                        bitrateBps = previous?.bitrateBps ?: 0L,
                        isHiddenSource = true,
                        lastScannedAtMs = scanTimestampMs,
                        customCoverPath = previous?.customCoverPath.orEmpty(),
                        customCoverUpdatedAtMs = previous?.customCoverUpdatedAtMs ?: 0L
                    )
                )
            }
        }
        return collected
    }

    /**
     * 针对系统 MediaStore 或隐藏目录扫描未能获取时长/分辨率的视频（如 `.avi`、`.rmvb`、`.flv`），
     * 使用 FFmpeg（`nextlib-mediainfo`）补充解析并写入 Room 缓存；文件未变化且已解析过的条目跳过以保持刷新极速。
     */
    private fun enrichMissingMetadataIfNeeded(
        item: MediaEntity,
        previous: MediaEntity?,
    ): MediaEntity {
        val missingCoreMeta = item.durationMs <= 0L || item.width <= 0 || item.height <= 0
        if (!missingCoreMeta) {
            return item
        }
        val unchangedSinceLastScan = previous != null &&
            previous.sizeBytes == item.sizeBytes &&
            previous.dateModifiedSec == item.dateModifiedSec
        if (unchangedSinceLastScan && previous!!.videoCodec.isNotEmpty()) {
            return item
        }

        val ffmpegMeta = VideoMediaInspector.readFfmpegMetadata(
            context = appContext,
            uri = Uri.parse(item.contentUri),
            filePath = item.filePath,
        ) ?: return item

        val resolvedDuration = if (item.durationMs > 0L) item.durationMs else ffmpegMeta.durationMs
        val resolvedWidth = if (item.width > 0) item.width else ffmpegMeta.width
        val resolvedHeight = if (item.height > 0) item.height else ffmpegMeta.height
        val resolvedBitrate = when {
            item.bitrateBps > 0L -> item.bitrateBps
            ffmpegMeta.bitrateBps > 0L -> ffmpegMeta.bitrateBps
            item.sizeBytes > 0L && resolvedDuration > 0L -> (item.sizeBytes * 8_000L) / resolvedDuration
            else -> 0L
        }

        return item.copy(
            durationMs = resolvedDuration,
            width = resolvedWidth,
            height = resolvedHeight,
            videoCodec = item.videoCodec.ifEmpty { ffmpegMeta.videoCodec },
            audioCodec = item.audioCodec.ifEmpty { ffmpegMeta.audioCodec },
            bitrateBps = resolvedBitrate,
        )
    }

    // endregion

    companion object {
        // 控制 Room IN (...) 单次查询参数数量，规避旧版 SQLite 999 参数上限
        private const val SQL_BATCH_SIZE = 500
        private const val COVERS_DIR_NAME = "covers"
        private const val COVER_PREVIEW_MAX_PX = 540
        private const val COVER_SAVE_MAX_PX = 720
        private const val COVER_JPEG_QUALITY = 85

        val SUPPORTED_VIDEO_EXTENSIONS: Set<String> = setOf(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v",
            "3gp", "3gpp", "ts", "m2ts", "mts", "vob", "rm", "rmvb",
            "asf", "mpg", "mpeg", "ogv", "f4v", "divx", "mxf", "wtv"
        )

        /**
         * 统一归一化目录路径格式（使用正斜杠并去除末尾斜杠）。
         */
        fun normalizeFolderPath(path: String): String {
            return path.trim().replace('\\', '/').trimEnd('/')
        }

        /**
         * 判断是否为本应用私密视频目录（`.LiquidPlayer/.privateFolder`），扫描隐藏目录时必须跳过。
         */
        fun isAppPrivateFolderDir(dir: File): Boolean {
            return dir.name.equals(VaultCryptoStorage.PRIVATE_FOLDER_NAME, ignoreCase = true) &&
                dir.parentFile?.name?.equals(VaultCryptoStorage.HIDDEN_ROOT_DIR_NAME, ignoreCase = true) == true
        }

        /**
         * 判断给定文件夹是否命中黑名单（支持精确匹配以及子目录级联隐藏）。
         */
        fun isPathBlacklisted(folderPath: String, blacklist: Set<String>): Boolean {
            if (blacklist.isEmpty()) return false
            val target = normalizeFolderPath(folderPath)
            if (target.isEmpty()) return false
            for (blocked in blacklist) {
                val normalizedBlocked = normalizeFolderPath(blocked)
                if (normalizedBlocked.isEmpty()) continue
                if (target.equals(normalizedBlocked, ignoreCase = true)) {
                    return true
                }
                if (target.startsWith("$normalizedBlocked/", ignoreCase = true)) {
                    return true
                }
            }
            return false
        }

        /**
         * 过滤用于首页「最近播放」横栏展示的有效历史记录：
         * - 自动剔除第三方 App 临时授权的 `content://` 残留条目；
         * - 自动剔除命中黑名单文件夹、已被关闭隐藏扫描、已被外部删除或无权限读取的条目；
         * - 仅保留当前可见视频库中存在或持有持久化读取授权的视频记录。
         */
        fun filterRecentPlaysForDisplay(
            histories: List<PlayHistoryEntity>,
            visibleMediaKeys: Set<String>,
            blacklistFolders: Set<String>,
            persistedReadUris: Set<String>,
            limit: Int = 20
        ): List<PlayHistoryEntity> {
            if (histories.isEmpty() || limit <= 0) return emptyList()
            val result = ArrayList<PlayHistoryEntity>(minOf(histories.size, limit))
            for (history in histories) {
                val uriStr = history.contentUri.trim()
                if (uriStr.isEmpty()) continue
                if (isEphemeralExternalContentUriString(uriStr, persistedReadUris)) {
                    continue
                }
                if (history.folderPath.isNotBlank() && isPathBlacklisted(history.folderPath, blacklistFolders)) {
                    continue
                }
                val isVisibleLocalVideo = history.mediaKey in visibleMediaKeys
                val isPersistedExternalVideo = uriStr in persistedReadUris
                if (!isVisibleLocalVideo && !isPersistedExternalVideo) {
                    continue
                }
                result.add(history)
                if (result.size >= limit) {
                    break
                }
            }
            return result
        }

        /**
         * 按 8 种排序维度与升降序方向对视频列表进行排序。
         */
        fun sortVideos(
            videos: List<VideoItem>,
            sortBy: VideoSortBy,
            sortOrder: SortOrder
        ): List<VideoItem> {
            val baseComparator = when (sortBy) {
                VideoSortBy.NAME -> compareBy<VideoItem> { it.displayName.lowercase(Locale.ROOT) }
                VideoSortBy.DATE_ADDED -> compareBy<VideoItem> { it.dateAddedSec }
                VideoSortBy.DATE_MODIFIED -> compareBy<VideoItem> { it.dateModifiedSec }
                VideoSortBy.DURATION -> compareBy<VideoItem> { it.durationMs }
                VideoSortBy.SIZE -> compareBy<VideoItem> { it.sizeBytes }
                VideoSortBy.RESOLUTION -> compareBy<VideoItem> { it.resolutionPixels }
                VideoSortBy.PLAY_COUNT -> compareBy<VideoItem> { it.playCount }
                VideoSortBy.LAST_PLAYED -> compareBy<VideoItem> { it.lastPlayedAtMs }
            }.thenBy { it.displayName.lowercase(Locale.ROOT) }

            val finalComparator = if (sortOrder == SortOrder.DESCENDING) {
                baseComparator.reversed()
            } else {
                baseComparator
            }
            return videos.sortedWith(finalComparator)
        }

        /**
         * 将视频列表聚合为平铺文件夹摘要列表（直接列出每个含视频的目录，并附带相对路径）。
         */
        fun buildFlatFolders(videos: List<VideoItem>): List<FolderSummary> {
            if (videos.isEmpty()) return emptyList()
            return videos
                .groupBy { normalizeFolderPath(it.folderPath) }
                .map { (folderPath, group) ->
                    val latest = group.maxByOrNull { it.dateModifiedSec }
                    val first = group.first()
                    val relPath = normalizeRelativeTreePath(first.relativePath, folderPath)
                    val displayName = first.folderName.ifBlank {
                        folderPath.substringAfterLast('/').ifBlank { "Internal Storage" }
                    }
                    FolderSummary(
                        folderPath = folderPath,
                        folderName = displayName,
                        relativePath = relPath,
                        videoCount = group.size,
                        totalDurationMs = group.sumOf { it.durationMs },
                        totalSizeBytes = group.sumOf { it.sizeBytes },
                        latestModifiedSec = latest?.dateModifiedSec ?: 0L,
                        coverUri = latest?.effectiveThumbnailUri
                    )
                }
                .sortedBy { it.folderName.lowercase(Locale.ROOT) }
        }

        private fun resolveFolderPath(filePath: String, relativePath: String): String {
            if (filePath.isNotBlank()) {
                val parent = File(filePath).parent
                if (!parent.isNullOrBlank()) {
                    return normalizeFolderPath(parent)
                }
            }
            return normalizeFolderPath(relativePath)
        }

        internal fun normalizeRelativeTreePath(relativePath: String, folderPath: String): String {
            val cleanedRelative = normalizeFolderPath(relativePath).trimStart('/')
            if (cleanedRelative.isNotEmpty() && !cleanedRelative.startsWith("storage/")) {
                return cleanedRelative
            }
            val cleanedFolder = normalizeFolderPath(folderPath)
            val stripped = cleanedFolder
                .replace(Regex("^/storage/emulated/\\d+/?", RegexOption.IGNORE_CASE), "")
                .replace(Regex("^/sdcard/?", RegexOption.IGNORE_CASE), "")
                .trim('/')
            return stripped
        }

        private fun sanitizeFileName(raw: String): String {
            return raw.trim()
                .replace(Regex("[\\\\/:*?\"<>|]"), "")
                .trim('.')
                .trim()
        }

        private fun guessMimeTypeFromExtension(ext: String): String {
            return when (ext) {
                "mp4", "m4v" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "webm" -> "video/webm"
                "avi" -> "video/x-msvideo"
                "mov" -> "video/quicktime"
                "wmv", "asf" -> "video/x-ms-wmv"
                "flv", "f4v" -> "video/x-flv"
                "3gp", "3gpp" -> "video/3gpp"
                "ts", "m2ts", "mts" -> "video/mp2t"
                "mpg", "mpeg" -> "video/mpeg"
                "ogv" -> "video/ogg"
                else -> "video/*"
            }
        }

        private fun formatCodecDisplayName(mime: String): String {
            return when (mime.lowercase(Locale.ROOT)) {
                "video/avc" -> "H.264 (AVC)"
                "video/hevc" -> "H.265 (HEVC)"
                "video/av01" -> "AV1"
                "video/x-vnd.on2.vp9" -> "VP9"
                "video/x-vnd.on2.vp8" -> "VP8"
                "video/mp4v-es" -> "MPEG-4"
                "video/mpeg2" -> "MPEG-2"
                "audio/mp4a-latm" -> "AAC"
                "audio/ac3" -> "AC-3 (Dolby)"
                "audio/eac3", "audio/eac3-joc" -> "E-AC-3 (Dolby Digital+)"
                "audio/opus" -> "Opus"
                "audio/vorbis" -> "Vorbis"
                "audio/flac" -> "FLAC"
                "audio/mpeg" -> "MP3"
                "audio/vnd.dts", "audio/vnd.dts.hd" -> "DTS"
                else -> mime.substringAfter('/').uppercase(Locale.ROOT)
            }
        }
    }
}
