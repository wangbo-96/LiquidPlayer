package com.github.wangbo96.liquidplayer.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 用户自建视频片单主表（PlayList）。
 */
@Entity(tableName = "PlayList")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val playlistId: Long = 0L,
    /** 片单名称 */
    val name: String,
    /** 创建时间（毫秒） */
    val createdAtMs: Long,
    /** 最近更新时间（毫秒） */
    val updatedAtMs: Long,
    /** 片单封面缩略图 URI（默认取首个视频的 contentUri） */
    val coverUri: String? = null
)

/**
 * 片单与视频关联明细表（PlayListItem）。
 * 通过外键关联 PlayList.playlistId，删除片单时由 SQLite 自动级联清理全部明细记录。
 */
@Entity(
    tableName = "PlayListItem",
    primaryKeys = ["playlistId", "mediaKey"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["playlistId"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["mediaKey"])
    ]
)
data class PlaylistItemEntity(
    val playlistId: Long,
    /** 对应 AllMedias.mediaKey */
    val mediaKey: String,
    /** 片单内排序序号，数值越小越靠前 */
    val sortOrder: Int = 0,
    /** 加入片单时间戳（毫秒） */
    val addedAtMs: Long = 0L
)
