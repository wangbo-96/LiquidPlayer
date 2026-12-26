package com.github.wangbo96.liquidplayer.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 私密视频保险箱元数据表（VaultVideo）。
 * 记录移入私密隐藏目录（优先 `<外部存储根>/.LiquidPlayer/.privateFolder/`，无权限时回退应用目录，
 * 并兼容旧版 `context.filesDir/vault/` 下的 `.lhide` / `.lvault` 文件）的视频索引；
 * 播放时通过 `liquidvault://<vaultId>` 统一路由读取。
 */
@Entity(
    tableName = "VaultVideo",
    indices = [
        Index(value = ["importedAtMs"]),
        Index(value = ["folderId"])
    ]
)
data class VaultVideoEntity(
    /** 保险箱内唯一标识（通常为 UUID），直接作为 liquidvault://<vaultId> 的访问键 */
    @PrimaryKey
    val vaultId: String,
    /** 原始完整文件名（含扩展名，移出私密文件夹时还原使用） */
    val displayName: String,
    /** 原始 MIME 类型（如 video/mp4），通过 MediaStore 移出时使用 */
    val mimeType: String = "video/mp4",
    /** 移入前的相对目录（如 Movies/Private/，仅作记录参考） */
    val originalRelativePath: String = "",
    /** 移入前的原始绝对路径（仅作记录参考） */
    val originalFilePath: String = "",
    /** 隐藏文件名（新移入为无扩展名毫秒时间戳，旧版为 `<vaultId>.lhide` 或 `.lvault`） */
    val encryptedFileName: String,
    /** 沙盒内私密缩略图文件名（位于 context.filesDir/vault/thumbs/ 目录下，可为空） */
    val thumbnailFileName: String? = null,
    /** 视频体积（字节），用于界面显示及流式读取范围计算 */
    val originalSizeBytes: Long = 0L,
    /** 视频时长（毫秒） */
    val durationMs: Long = 0L,
    /** 视频宽度（像素） */
    val width: Int = 0,
    /** 视频高度（像素） */
    val height: Int = 0,
    /** 移入时间戳（毫秒） */
    val importedAtMs: Long = 0L,
    /** 保险箱内独立记录的断点续播位置（毫秒），避免污染公共 PlayHistory */
    val lastPositionMs: Long = 0L,
    /** 保险箱内最近播放时间戳（毫秒） */
    val lastPlayedAtMs: Long = 0L,
    /** 所属保险箱文件夹 ID；为空表示直接存放在保险箱根目录 */
    val folderId: String? = null,
    /** 隐藏文件的实际绝对路径（对齐 Arc Player）；为空时按旧版 `filesDir/vault/<encryptedFileName>` 解析 */
    val storagePath: String = "",
    /** 该私密视频上次双指缩放比例（0.5 - 4.0） */
    val zoomScale: Float = 1.0f,
    /** 该私密视频上次画面水平平移归一化偏移（相对视口宽度） */
    val zoomOffsetX: Float = 0f,
    /** 该私密视频上次画面垂直平移归一化偏移（相对视口高度） */
    val zoomOffsetY: Float = 0f
)
