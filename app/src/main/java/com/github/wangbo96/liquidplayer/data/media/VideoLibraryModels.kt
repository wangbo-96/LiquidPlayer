package com.github.wangbo96.liquidplayer.data.media

import android.content.IntentSender
import android.net.Uri
import com.github.wangbo96.liquidplayer.data.db.MediaEntity
import com.github.wangbo96.liquidplayer.data.db.PlayHistoryEntity
import java.io.File

/**
 * 媒体库展示用的视频聚合模型（合并 AllMedias 元数据与 PlayHistory 续播状态）。
 */
data class VideoItem(
    val mediaKey: String,
    val mediaStoreId: Long,
    val contentUri: String,
    val filePath: String,
    val relativePath: String,
    val folderPath: String,
    val folderName: String,
    val displayName: String,
    val title: String,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val videoCodec: String,
    val audioCodec: String,
    val bitrateBps: Long,
    val isHiddenSource: Boolean,
    val customCoverPath: String = "",
    val customCoverUpdatedAtMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
    val playCount: Int = 0,
    val completed: Boolean = false
) {
    /** 是否存在有效自定义封面文件 */
    val hasCustomCover: Boolean
        get() = customCoverPath.isNotBlank() && File(customCoverPath).let { it.exists() && it.isFile }

    /**
     * 实际展示用的缩略图 URI：优先使用用户手动选取的自定义封面（附加时间戳破除 Coil 缓存），
     * 否则回退至视频本身 URI 交由智能抽帧管线处理。
     */
    val effectiveThumbnailUri: String
        get() {
            if (hasCustomCover) {
                val baseUri = Uri.fromFile(File(customCoverPath))
                return if (customCoverUpdatedAtMs > 0L) {
                    baseUri.buildUpon()
                        .appendQueryParameter("v", customCoverUpdatedAtMs.toString())
                        .build()
                        .toString()
                } else {
                    baseUri.toString()
                }
            }
            return contentUri
        }

    /** 播放进度比例（0.0-1.0），用于缩略图底部进度条展示 */
    val progressFraction: Float
        get() {
            if (durationMs <= 0L || lastPositionMs <= 0L) return 0f
            return (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }

    /** 像素总数（用于按分辨率排序） */
    val resolutionPixels: Long
        get() = width.toLong() * height.toLong()

    companion object {
        fun fromEntities(media: MediaEntity, history: PlayHistoryEntity?): VideoItem {
            return VideoItem(
                mediaKey = media.mediaKey,
                mediaStoreId = media.mediaStoreId,
                contentUri = media.contentUri,
                filePath = media.filePath,
                relativePath = media.relativePath,
                folderPath = media.folderPath,
                folderName = media.folderName,
                displayName = media.displayName,
                title = media.title,
                mimeType = media.mimeType,
                durationMs = media.durationMs,
                sizeBytes = media.sizeBytes,
                width = media.width,
                height = media.height,
                dateAddedSec = media.dateAddedSec,
                dateModifiedSec = media.dateModifiedSec,
                videoCodec = media.videoCodec,
                audioCodec = media.audioCodec,
                bitrateBps = media.bitrateBps,
                isHiddenSource = media.isHiddenSource,
                customCoverPath = media.customCoverPath,
                customCoverUpdatedAtMs = media.customCoverUpdatedAtMs,
                lastPositionMs = history?.lastPositionMs ?: 0L,
                lastPlayedAtMs = history?.lastPlayedAtMs ?: 0L,
                playCount = history?.playCount ?: 0,
                completed = history?.completed ?: false
            )
        }
    }
}

/**
 * 平铺文件夹视图的单个文件夹汇总信息。
 */
data class FolderSummary(
    /** 归一化文件夹绝对路径（用于钻取与加入黑名单） */
    val folderPath: String,
    /** 展示名称（末级目录名） */
    val folderName: String,
    /** 相对存储根目录的完整路径（例如 "DCIM/Camera"，根目录为空串） */
    val relativePath: String = "",
    /** 包含视频数量 */
    val videoCount: Int,
    /** 视频总时长（毫秒） */
    val totalDurationMs: Long,
    /** 视频总体积（字节） */
    val totalSizeBytes: Long,
    /** 目录内最新修改时间（秒） */
    val latestModifiedSec: Long,
    /** 封面缩略图 URI */
    val coverUri: String?
)

/**
 * 单个视频文件的详细技术属性（用于“文件属性”弹窗）。
 */
data class VideoMediaProperties(
    val displayName: String,
    val locationPath: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val dateModifiedSec: Long,
    val videoCodec: String,
    val audioCodec: String,
    val bitrateBps: Long,
    val frameRate: Float,
    val audioSampleRateHz: Int,
    val audioChannelCount: Int
)

/**
 * 文件重命名与删除操作结果（完整适配 Android 10/11+ 分区存储用户授权弹窗）。
 */
sealed class MediaFileOperationResult {
    data object Success : MediaFileOperationResult()

    /**
     * 系统分区存储要求通过 Activity 的 ActivityResultLauncher 弹出系统确认框。
     * 用户确认后，调用仓库对应的后置同步方法即可立即刷新本地缓存。
     */
    data class RequiresUserConfirmation(
        val intentSender: IntentSender,
        val pendingMediaKeys: List<String>
    ) : MediaFileOperationResult()

    data class Failure(val reason: String) : MediaFileOperationResult()
}
