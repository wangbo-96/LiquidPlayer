package com.github.wangbo96.liquidplayer.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 本地媒体库视频缓存表（AllMedias）。
 * 以 canonical mediaKey（优先 MediaStore contentUri，文件系统补充扫描使用绝对路径）作为主键，
 * 缓存基础文件属性与按需解析出的编码元数据，保证媒体库首屏与筛选排序流畅无卡顿。
 */
@Entity(
    tableName = "AllMedias",
    indices = [
        Index(value = ["folderPath"]),
        Index(value = ["dateModifiedSec"]),
        Index(value = ["displayName"])
    ]
)
data class MediaEntity(
    @PrimaryKey
    val mediaKey: String,
    /** MediaStore 对应的 _ID；若来自文件系统隐藏目录扫描则为 -1 */
    val mediaStoreId: Long = -1L,
    /** 可直接用于 Media3 播放的 URI 字符串（content:// 或 file://） */
    val contentUri: String,
    /** 文件绝对路径（部分分区存储场景下可能为空） */
    val filePath: String = "",
    /** 相对路径（如 Movies/Anime/），用于展示目录层级与移入保险箱后还原 */
    val relativePath: String = "",
    /** 归一化后的父文件夹路径（不含末尾斜杠），用于平铺/树状分组及黑名单过滤 */
    val folderPath: String = "",
    /** 父文件夹展示名称 */
    val folderName: String = "",
    /** 含扩展名的完整文件名 */
    val displayName: String,
    /** 去除扩展名后的简洁标题 */
    val title: String,
    /** MIME 类型（如 video/mp4、video/x-matroska） */
    val mimeType: String = "video/*",
    /** 视频时长（毫秒） */
    val durationMs: Long = 0L,
    /** 文件体积（字节） */
    val sizeBytes: Long = 0L,
    /** 视频宽度（像素） */
    val width: Int = 0,
    /** 视频高度（像素） */
    val height: Int = 0,
    /** 添加时间戳（秒） */
    val dateAddedSec: Long = 0L,
    /** 最后修改时间戳（秒） */
    val dateModifiedSec: Long = 0L,
    /** 视频编码格式（如 H.264 / HEVC / AV1，按需解析后回填） */
    val videoCodec: String = "",
    /** 音频编码格式（如 AAC / AC3 / FLAC，按需解析后回填） */
    val audioCodec: String = "",
    /** 平均总码率（bps，按需解析后回填） */
    val bitrateBps: Long = 0L,
    /** 是否来自隐藏目录或含 .nomedia 文件夹的文件系统补充扫描 */
    val isHiddenSource: Boolean = false,
    /** 最近一次扫描刷新时间（毫秒） */
    val lastScannedAtMs: Long = 0L,
    /** 用户手动选择的自定义封面本地绝对路径（位于 filesDir/covers/），为空表示自动抽帧 */
    val customCoverPath: String = "",
    /** 自定义封面最后更新时间戳（毫秒），用于生成防 Coil 缓存的展示 URI */
    val customCoverUpdatedAtMs: Long = 0L
)
