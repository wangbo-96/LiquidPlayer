package com.github.wangbo96.liquidplayer.data.media

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * 本地视频库与片单核心仓库。
 * 统一封装 MediaStore 扫描、可选隐藏目录/.nomedia 文件系统补充扫描、
 * 黑名单过滤、8 维排序、搜索、平铺/树状目录构造、最近播放、片单管理及文件重命名/删除/分享/属性提取。
 */
class VideoLibraryRepository(
    context: Context,
    private val database: LiquidDatabase = LiquidDatabase.getInstance(context)
) {
    private val appContext = context.applicationContext
    private val mediaDao = database.mediaDao()
    private val playHistoryDao = database.playHistoryDao()
    private val playlistDao = database.playlistDao()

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
     */
    suspend fun refreshLibrary(
        scanHiddenFiles: Boolean,
        scanNoMediaFolders: Boolean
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

        val finalList = scannedItems.values.toList()
        mediaDao.syncScannedMedias(finalList, scanTimestampMs)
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

    fun observeLatestResumeCandidate(): Flow<PlayHistoryEntity?> {
        return playHistoryDao.observeLatest()
    }

    suspend fun getPlayHistory(mediaKey: String): PlayHistoryEntity? = withContext(Dispatchers.IO) {
        playHistoryDao.getByKey(mediaKey)
    }

    /**
     * 记录或更新单条视频的播放进度、播放次数与音轨/字幕记忆。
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
        subtitleSyncOffsetMs: Long? = null
    ) = withContext(Dispatchers.IO) {
        val existing = playHistoryDao.getByKey(mediaKey)
        val safePosition = positionMs.coerceAtLeast(0L)
        val isCompleted = durationMs > 0L && safePosition >= (durationMs * 0.95).toLong()
        val nextCount = when {
            existing == null -> 1
            incrementPlayCount -> existing.playCount + 1
            else -> existing.playCount.coerceAtLeast(1)
        }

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
            subtitleSyncOffsetMs = subtitleSyncOffsetMs ?: (existing?.subtitleSyncOffsetMs ?: 0L)
        )
        playHistoryDao.upsert(updated)
    }

    suspend fun removePlayHistory(mediaKey: String) = withContext(Dispatchers.IO) {
        playHistoryDao.deleteByKey(mediaKey)
    }

    suspend fun clearAllPlayHistory() = withContext(Dispatchers.IO) {
        playHistoryDao.clearAll()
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
                    dateModifiedSec = targetFile.lastModified() / 1000L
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
     * 当 Activity 收到系统删除确认窗返回 RESULT_OK 后调用，立刻同步清理 Room 中所有关联记录。
     */
    suspend fun purgeDeletedMediaCache(mediaKeys: List<String>) = withContext(Dispatchers.IO) {
        if (mediaKeys.isEmpty()) return@withContext
        mediaDao.deleteByKeys(mediaKeys)
        playHistoryDao.deleteByKeys(mediaKeys)
        playlistDao.removeMediaFromAllPlaylists(mediaKeys)
    }

    /**
     * 构建系统分享视频的 Chooser Intent（自动兼容 MediaStore content:// 与 FileProvider）。
     */
    fun createShareIntent(video: VideoItem, chooserTitle: String): Intent {
        val rawUri = Uri.parse(video.contentUri)
        val shareUri = if (rawUri.scheme == "content") {
            rawUri
        } else {
            val file = File(video.filePath.ifEmpty { rawUri.path.orEmpty() })
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = video.mimeType.ifBlank { "video/*" }
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_TITLE, video.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle)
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
            // 忽略不支持格式的元信息读取异常，保留基础文件属性
        } finally {
            runCatching { retriever.release() }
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
                        durationMs = if (durationIdx >= 0) c.getLong(durationIdx).coerceAtLeast(0L) else 0L,
                        sizeBytes = sizeBytes,
                        width = if (widthIdx >= 0) c.getInt(widthIdx).coerceAtLeast(0) else 0,
                        height = if (heightIdx >= 0) c.getInt(heightIdx).coerceAtLeast(0) else 0,
                        dateAddedSec = if (addedIdx >= 0) c.getLong(addedIdx).coerceAtLeast(0L) else 0L,
                        dateModifiedSec = if (modifiedIdx >= 0) c.getLong(modifiedIdx).coerceAtLeast(0L) else 0L,
                        videoCodec = previous?.videoCodec.orEmpty(),
                        audioCodec = previous?.audioCodec.orEmpty(),
                        bitrateBps = previous?.bitrateBps ?: 0L,
                        isHiddenSource = false,
                        lastScannedAtMs = scanTimestampMs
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
            // 跳过系统受保护目录与 Android 沙盒数据目录，防止遍历缓慢或权限拒访
            if (dir != rootDir && (dirName == "Android" && dir.parentFile == rootDir)) {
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
                        lastScannedAtMs = scanTimestampMs
                    )
                )
            }
        }
        return collected
    }

    // endregion

    companion object {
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
         * 将视频列表聚合为“平铺文件夹视图”摘要列表。
         */
        fun buildFlatFolders(videos: List<VideoItem>): List<FolderSummary> {
            if (videos.isEmpty()) return emptyList()
            return videos
                .groupBy { normalizeFolderPath(it.folderPath) }
                .map { (folderPath, group) ->
                    val latest = group.maxByOrNull { it.dateModifiedSec }
                    val displayName = group.first().folderName.ifBlank {
                        folderPath.substringAfterLast('/').ifBlank { "Internal Storage" }
                    }
                    FolderSummary(
                        folderPath = folderPath,
                        folderName = displayName,
                        videoCount = group.size,
                        totalDurationMs = group.sumOf { it.durationMs },
                        totalSizeBytes = group.sumOf { it.sizeBytes },
                        latestModifiedSec = latest?.dateModifiedSec ?: 0L,
                        coverUri = latest?.contentUri
                    )
                }
                .sortedBy { it.folderName.lowercase(Locale.ROOT) }
        }

        /**
         * 将视频列表构造为“树状目录视图”的指定层级（包含面包屑、直属子目录与当前层直属视频）。
         * @param currentTreePath 相对路径，例如 ""（存储根目录）、"Movies"、"Movies/Anime"。
         */
        fun buildDirectoryTree(
            videos: List<VideoItem>,
            currentTreePath: String
        ): FolderTreeLevel {
            val normalizedCurrent = normalizeFolderPath(currentTreePath).trimStart('/')
            val breadcrumbs = buildBreadcrumbs(normalizedCurrent)
            val parentPath = when {
                normalizedCurrent.isEmpty() -> null
                !normalizedCurrent.contains('/') -> ""
                else -> normalizedCurrent.substringBeforeLast('/')
            }

            val directVideos = ArrayList<VideoItem>()
            val childBuckets = LinkedHashMap<String, MutableList<VideoItem>>()

            for (video in videos) {
                val videoTreePath = normalizeRelativeTreePath(video.relativePath, video.folderPath)
                if (normalizedCurrent.isEmpty()) {
                    if (videoTreePath.isEmpty()) {
                        directVideos.add(video)
                    } else {
                        val firstSegment = videoTreePath.substringBefore('/')
                        childBuckets.getOrPut(firstSegment) { ArrayList() }.add(video)
                    }
                } else {
                    if (videoTreePath.equals(normalizedCurrent, ignoreCase = true)) {
                        directVideos.add(video)
                    } else if (videoTreePath.startsWith("$normalizedCurrent/", ignoreCase = true)) {
                        val remainder = videoTreePath.substring(normalizedCurrent.length + 1)
                        val nextSegment = remainder.substringBefore('/')
                        val childPath = "$normalizedCurrent/$nextSegment"
                        childBuckets.getOrPut(childPath) { ArrayList() }.add(video)
                    }
                }
            }

            val childFolders = childBuckets.map { (childTreePath, group) ->
                val latest = group.maxByOrNull { it.dateModifiedSec }
                FolderSummary(
                    folderPath = childTreePath,
                    folderName = childTreePath.substringAfterLast('/'),
                    videoCount = group.size,
                    totalDurationMs = group.sumOf { it.durationMs },
                    totalSizeBytes = group.sumOf { it.sizeBytes },
                    latestModifiedSec = latest?.dateModifiedSec ?: 0L,
                    coverUri = latest?.contentUri
                )
            }.sortedBy { it.folderName.lowercase(Locale.ROOT) }

            return FolderTreeLevel(
                currentTreePath = normalizedCurrent,
                parentTreePath = parentPath,
                breadcrumbs = breadcrumbs,
                childFolders = childFolders,
                directVideos = directVideos
            )
        }

        private fun buildBreadcrumbs(normalizedTreePath: String): List<FolderBreadcrumb> {
            val result = ArrayList<FolderBreadcrumb>()
            result.add(FolderBreadcrumb(treePath = "", label = "Root"))
            if (normalizedTreePath.isEmpty()) {
                return result
            }
            var accumulated = ""
            for (segment in normalizedTreePath.split('/')) {
                if (segment.isBlank()) continue
                accumulated = if (accumulated.isEmpty()) segment else "$accumulated/$segment"
                result.add(FolderBreadcrumb(treePath = accumulated, label = segment))
            }
            return result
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
