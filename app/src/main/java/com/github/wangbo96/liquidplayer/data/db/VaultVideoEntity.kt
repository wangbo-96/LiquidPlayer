package com.github.wangbo96.liquidplayer.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 私密视频保险箱元数据表（VaultVideo）。
 * 仅记录移入应用内部私有沙盒（context.filesDir/vault/）加密保存的视频索引，
 * 与 MediaStore 公共媒体库完全隔离；播放时通过 liquidvault://<vaultId> 流式解密。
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
    /** 原始完整文件名（含扩展名，导出回相册时还原使用） */
    val displayName: String,
    /** 原始 MIME 类型（如 video/mp4），导出写入 MediaStore 时使用 */
    val mimeType: String = "video/mp4",
    /** 移入前的相对目录（如 Movies/Private/），一键导出回相册时优先恢复该目录 */
    val originalRelativePath: String = "",
    /** 移入前的原始绝对路径（仅作展示参考） */
    val originalFilePath: String = "",
    /** 沙盒内密文文件名（位于 context.filesDir/vault/ 目录下） */
    val encryptedFileName: String,
    /** 沙盒内私密缩略图文件名（位于 context.filesDir/vault/thumbs/ 目录下，可为空） */
    val thumbnailFileName: String? = null,
    /** 原始明文视频体积（字节），用于界面显示及流式解密 DataSource 计算范围 */
    val originalSizeBytes: Long = 0L,
    /** 视频时长（毫秒） */
    val durationMs: Long = 0L,
    /** 视频宽度（像素） */
    val width: Int = 0,
    /** 视频高度（像素） */
    val height: Int = 0,
    /** 加密移入时间戳（毫秒） */
    val importedAtMs: Long = 0L,
    /** 保险箱内独立记录的断点续播位置（毫秒），避免污染公共 PlayHistory */
    val lastPositionMs: Long = 0L,
    /** 保险箱内最近播放时间戳（毫秒） */
    val lastPlayedAtMs: Long = 0L,
    /** 所属保险箱文件夹 ID；为空表示直接存放在保险箱根目录 */
    val folderId: String? = null
)
