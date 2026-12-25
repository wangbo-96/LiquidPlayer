package com.github.wangbo96.liquidplayer.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 私密视频保险箱文件夹元数据表（VaultFolder）。
 * 采用虚拟目录结构组织保险箱内加密视频，支持多级嵌套；
 * 物理密文文件仍统一存放在私有沙盒内，移动/重命名文件夹无需物理搬迁密文，既毫秒级响应又避免损坏文件。
 */
@Entity(
    tableName = "VaultFolder",
    indices = [
        Index(value = ["parentFolderId"]),
        Index(value = ["updatedAtMs"])
    ]
)
data class VaultFolderEntity(
    /** 文件夹唯一标识（UUID） */
    @PrimaryKey
    val folderId: String,
    /** 文件夹显示名称 */
    val name: String,
    /** 上级文件夹 ID；为空表示位于保险箱根目录 */
    val parentFolderId: String? = null,
    /** 创建时间戳（毫秒） */
    val createdAtMs: Long = 0L,
    /** 最近更新时间戳（毫秒） */
    val updatedAtMs: Long = 0L
)
