package com.github.wangbo96.liquidplayer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * 本地视频元数据表（AllMedias）数据访问对象。
 */
@Dao
interface MediaDao {
    @Query("SELECT * FROM AllMedias ORDER BY dateModifiedSec DESC")
    fun observeAll(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM AllMedias")
    suspend fun getAll(): List<MediaEntity>

    @Query("SELECT * FROM AllMedias WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getByKey(mediaKey: String): MediaEntity?

    @Query("SELECT * FROM AllMedias WHERE mediaKey IN (:mediaKeys)")
    suspend fun getByKeys(mediaKeys: List<String>): List<MediaEntity>

    @Query("SELECT * FROM AllMedias WHERE folderPath = :folderPath ORDER BY displayName ASC")
    fun observeByFolder(folderPath: String): Flow<List<MediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaEntity)

    @Query("DELETE FROM AllMedias WHERE mediaKey = :mediaKey")
    suspend fun deleteByKey(mediaKey: String)

    @Query("DELETE FROM AllMedias WHERE mediaKey IN (:mediaKeys)")
    suspend fun deleteByKeys(mediaKeys: List<String>)

    @Query("DELETE FROM AllMedias WHERE lastScannedAtMs < :scanTimestampMs")
    suspend fun deleteStaleRecords(scanTimestampMs: Long)

    @Query(
        """
        UPDATE AllMedias
        SET videoCodec = :videoCodec,
            audioCodec = :audioCodec,
            bitrateBps = :bitrateBps,
            width = CASE WHEN :width > 0 THEN :width ELSE width END,
            height = CASE WHEN :height > 0 THEN :height ELSE height END,
            durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END
        WHERE mediaKey = :mediaKey
        """
    )
    suspend fun updateMediaProperties(
        mediaKey: String,
        videoCodec: String,
        audioCodec: String,
        bitrateBps: Long,
        width: Int,
        height: Int,
        durationMs: Long
    )

    @Query(
        """
        UPDATE AllMedias
        SET customCoverPath = :customCoverPath,
            customCoverUpdatedAtMs = :customCoverUpdatedAtMs
        WHERE mediaKey = :mediaKey
        """
    )
    suspend fun updateCustomCover(
        mediaKey: String,
        customCoverPath: String,
        customCoverUpdatedAtMs: Long
    )

    @Query(
        """
        UPDATE AllMedias
        SET durationMs = CASE WHEN durationMs <= 0 AND :durationMs > 0 THEN :durationMs ELSE durationMs END,
            width = CASE WHEN width <= 0 AND :width > 0 THEN :width ELSE width END,
            height = CASE WHEN height <= 0 AND :height > 0 THEN :height ELSE height END
        WHERE mediaKey = :mediaKey
        """
    )
    suspend fun fillMissingMediaBounds(
        mediaKey: String,
        durationMs: Long,
        width: Int,
        height: Int
    )

    /**
     * 以单次事务完成全量扫描同步：写入最新扫描结果并清理已从磁盘移除的旧条目。
     */
    @Transaction
    suspend fun syncScannedMedias(items: List<MediaEntity>, scanTimestampMs: Long) {
        if (items.isNotEmpty()) {
            upsertAll(items)
        }
        deleteStaleRecords(scanTimestampMs)
    }
}

/**
 * 播放历史与续播记录表（PlayHistory）数据访问对象。
 */
@Dao
interface PlayHistoryDao {
    @Query("SELECT * FROM PlayHistory ORDER BY lastPlayedAtMs DESC")
    fun observeAll(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM PlayHistory ORDER BY lastPlayedAtMs DESC")
    suspend fun getAll(): List<PlayHistoryEntity>

    @Query("SELECT * FROM PlayHistory ORDER BY lastPlayedAtMs DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM PlayHistory WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getByKey(mediaKey: String): PlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(history: PlayHistoryEntity)

    @Query("DELETE FROM PlayHistory WHERE mediaKey = :mediaKey")
    suspend fun deleteByKey(mediaKey: String)

    @Query("DELETE FROM PlayHistory WHERE mediaKey IN (:mediaKeys)")
    suspend fun deleteByKeys(mediaKeys: List<String>)

    @Query("DELETE FROM PlayHistory")
    suspend fun clearAll()
}

/**
 * 自建片单与片单明细联表统计结果。
 */
data class PlaylistSummaryRow(
    val playlistId: Long,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val coverUri: String?,
    val videoCount: Int,
    val totalDurationMs: Long
)

/**
 * 自建片单（PlayList / PlayListItem）数据访问对象。
 */
@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.playlistId,
               p.name,
               p.createdAtMs,
               p.updatedAtMs,
               COALESCE(p.coverUri, MIN(m.contentUri)) AS coverUri,
               COUNT(m.mediaKey) AS videoCount,
               COALESCE(SUM(m.durationMs), 0) AS totalDurationMs
        FROM PlayList p
        LEFT JOIN PlayListItem i ON p.playlistId = i.playlistId
        LEFT JOIN AllMedias m ON i.mediaKey = m.mediaKey
        GROUP BY p.playlistId
        ORDER BY p.updatedAtMs DESC
        """
    )
    fun observePlaylistSummaries(): Flow<List<PlaylistSummaryRow>>

    @Query(
        """
        SELECT m.*
        FROM PlayListItem i
        INNER JOIN AllMedias m ON i.mediaKey = m.mediaKey
        WHERE i.playlistId = :playlistId
        ORDER BY i.sortOrder ASC, i.addedAtMs ASC
        """
    )
    fun observePlaylistMedias(playlistId: Long): Flow<List<MediaEntity>>

    @Query("SELECT * FROM PlayList WHERE playlistId = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: Long): PlaylistEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM PlayListItem WHERE playlistId = :playlistId")
    suspend fun getMaxSortOrder(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE PlayList SET name = :newName, updatedAtMs = :updatedAtMs WHERE playlistId = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String, updatedAtMs: Long)

    @Query("UPDATE PlayList SET updatedAtMs = :updatedAtMs, coverUri = COALESCE(coverUri, :fallbackCoverUri) WHERE playlistId = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, updatedAtMs: Long, fallbackCoverUri: String?)

    @Query("DELETE FROM PlayList WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItems(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM PlayListItem WHERE playlistId = :playlistId AND mediaKey = :mediaKey")
    suspend fun removeItem(playlistId: Long, mediaKey: String)

    @Query("DELETE FROM PlayListItem WHERE playlistId = :playlistId AND mediaKey IN (:mediaKeys)")
    suspend fun removeItems(playlistId: Long, mediaKeys: List<String>)

    @Query("DELETE FROM PlayListItem WHERE mediaKey IN (:mediaKeys)")
    suspend fun removeMediaFromAllPlaylists(mediaKeys: List<String>)

    @Query("UPDATE OR IGNORE PlayListItem SET mediaKey = :newMediaKey WHERE mediaKey = :oldMediaKey")
    suspend fun updateItemMediaKey(oldMediaKey: String, newMediaKey: String)

    @Query("DELETE FROM PlayListItem WHERE mediaKey = :oldMediaKey")
    suspend fun deleteItemByMediaKey(oldMediaKey: String)

    @Query("UPDATE PlayList SET coverUri = :newCoverUri WHERE coverUri = :oldCoverUri")
    suspend fun updateCoverUri(oldCoverUri: String, newCoverUri: String)

    /**
     * 文件直读路径重命名导致 mediaKey 变化时，同步迁移全部片单明细与片单封面引用，
     * 使用 UPDATE OR IGNORE + 清理残留旧键避免联合主键冲突。
     */
    @Transaction
    suspend fun replaceMediaKeyInPlaylists(
        oldMediaKey: String,
        newMediaKey: String,
        oldCoverUri: String,
        newCoverUri: String
    ) {
        if (oldMediaKey != newMediaKey) {
            updateItemMediaKey(oldMediaKey, newMediaKey)
            deleteItemByMediaKey(oldMediaKey)
        }
        if (oldCoverUri != newCoverUri) {
            updateCoverUri(oldCoverUri, newCoverUri)
        }
    }
}

/**
 * 私密视频保险箱（VaultVideo）数据访问对象。
 * 供 vault 模块管理沙盒密文索引、独立播放断点与一键批量导出清理。
 */
@Dao
interface VaultVideoDao {
    @Query("SELECT * FROM VaultVideo ORDER BY importedAtMs DESC")
    fun observeAll(): Flow<List<VaultVideoEntity>>

    @Query("SELECT * FROM VaultVideo ORDER BY importedAtMs DESC")
    suspend fun getAll(): List<VaultVideoEntity>

    @Query("SELECT * FROM VaultVideo WHERE vaultId = :vaultId LIMIT 1")
    suspend fun getById(vaultId: String): VaultVideoEntity?

    /** 供 ExoPlayer 工作线程上的 `VaultCipherDataSource.open` 同步解析实际物理文件路径。 */
    @Query("SELECT * FROM VaultVideo WHERE vaultId = :vaultId LIMIT 1")
    fun getByIdSync(vaultId: String): VaultVideoEntity?

    @Query("SELECT * FROM VaultVideo WHERE vaultId IN (:vaultIds)")
    suspend fun getByIds(vaultIds: List<String>): List<VaultVideoEntity>

    @Query("SELECT * FROM VaultVideo WHERE folderId IN (:folderIds) ORDER BY importedAtMs DESC")
    suspend fun getByFolderIds(folderIds: List<String>): List<VaultVideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(video: VaultVideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(videos: List<VaultVideoEntity>)

    @Query(
        """
        UPDATE VaultVideo
        SET folderId = :targetFolderId
        WHERE vaultId IN (:vaultIds)
        """
    )
    suspend fun updateFolderForVideos(vaultIds: List<String>, targetFolderId: String?): Int

    @Query(
        """
        UPDATE VaultVideo
        SET lastPositionMs = :positionMs, lastPlayedAtMs = :playedAtMs
        WHERE vaultId = :vaultId
        """
    )
    suspend fun updatePlaybackProgress(vaultId: String, positionMs: Long, playedAtMs: Long)

    @Query(
        """
        UPDATE VaultVideo
        SET zoomScale = :zoomScale,
            zoomOffsetX = :zoomOffsetX,
            zoomOffsetY = :zoomOffsetY
        WHERE vaultId = :vaultId
        """
    )
    suspend fun updateZoomTransform(
        vaultId: String,
        zoomScale: Float,
        zoomOffsetX: Float,
        zoomOffsetY: Float
    )

    @Query(
        """
        UPDATE VaultVideo
        SET thumbnailFileName = :thumbnailFileName,
            durationMs = CASE WHEN durationMs <= 0 AND :durationMs > 0 THEN :durationMs ELSE durationMs END,
            width = CASE WHEN width <= 0 AND :width > 0 THEN :width ELSE width END,
            height = CASE WHEN height <= 0 AND :height > 0 THEN :height ELSE height END
        WHERE vaultId = :vaultId
        """
    )
    suspend fun updateThumbnailAndBounds(
        vaultId: String,
        thumbnailFileName: String?,
        durationMs: Long,
        width: Int,
        height: Int
    )

    @Query("DELETE FROM VaultVideo WHERE vaultId = :vaultId")
    suspend fun deleteById(vaultId: String)

    @Query("DELETE FROM VaultVideo WHERE vaultId IN (:vaultIds)")
    suspend fun deleteByIds(vaultIds: List<String>)

    @Query("SELECT COUNT(*) FROM VaultVideo")
    suspend fun count(): Int
}

/**
 * 私密视频保险箱文件夹（VaultFolder）数据访问对象。
 * 支持创建、重命名、移动以及原子化的“仅删除文件夹并保留视频”操作。
 */
@Dao
interface VaultFolderDao {
    @Query("SELECT * FROM VaultFolder ORDER BY name COLLATE NOCASE ASC, createdAtMs ASC")
    fun observeAll(): Flow<List<VaultFolderEntity>>

    @Query("SELECT * FROM VaultFolder ORDER BY name COLLATE NOCASE ASC, createdAtMs ASC")
    suspend fun getAll(): List<VaultFolderEntity>

    @Query("SELECT * FROM VaultFolder WHERE folderId = :folderId LIMIT 1")
    suspend fun getById(folderId: String): VaultFolderEntity?

    @Query(
        """
        SELECT COUNT(*) FROM VaultFolder
        WHERE ((:parentFolderId IS NULL AND parentFolderId IS NULL) OR parentFolderId = :parentFolderId)
          AND LOWER(TRIM(name)) = LOWER(TRIM(:name))
          AND folderId != :excludeFolderId
        """
    )
    suspend fun countSiblingWithName(
        parentFolderId: String?,
        name: String,
        excludeFolderId: String = ""
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: VaultFolderEntity)

    @Query("UPDATE VaultFolder SET name = :newName, updatedAtMs = :updatedAtMs WHERE folderId = :folderId")
    suspend fun rename(folderId: String, newName: String, updatedAtMs: Long)

    @Query("UPDATE VaultFolder SET parentFolderId = :newParentFolderId, updatedAtMs = :updatedAtMs WHERE folderId = :folderId")
    suspend fun moveFolder(folderId: String, newParentFolderId: String?, updatedAtMs: Long)

    @Query("UPDATE VaultFolder SET parentFolderId = :newParentFolderId, updatedAtMs = :updatedAtMs WHERE parentFolderId = :oldParentFolderId")
    suspend fun reparentChildFolders(oldParentFolderId: String, newParentFolderId: String?, updatedAtMs: Long)

    @Query("UPDATE VaultVideo SET folderId = :targetFolderId WHERE folderId = :oldFolderId")
    suspend fun reparentVideosInFolder(oldFolderId: String, targetFolderId: String?)

    @Query("DELETE FROM VaultFolder WHERE folderId = :folderId")
    suspend fun deleteById(folderId: String)

    @Query("DELETE FROM VaultFolder WHERE folderId IN (:folderIds)")
    suspend fun deleteByIds(folderIds: List<String>)

    /**
     * 原子化删除文件夹但安全保留全部内容：
     * 先将该文件夹下的直接子文件夹与视频全部上移至上级目录（或根目录），再删除该文件夹记录。
     */
    @Transaction
    suspend fun deleteFolderAndReparentContents(
        folderId: String,
        targetParentId: String?,
        updatedAtMs: Long
    ) {
        reparentChildFolders(
            oldParentFolderId = folderId,
            newParentFolderId = targetParentId,
            updatedAtMs = updatedAtMs
        )
        reparentVideosInFolder(
            oldFolderId = folderId,
            targetFolderId = targetParentId
        )
        deleteById(folderId)
    }
}
