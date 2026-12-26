package com.github.wangbo96.liquidplayer.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 播放历史与断点进度表（PlayHistory）。
 * 记录每个视频的毫秒级续播位置、播放次数、记忆倍速及音轨/外挂字幕选择，
 * 供“最近播放”横栏与断点续播三态策略使用。
 */
@Entity(
    tableName = "PlayHistory",
    indices = [
        Index(value = ["lastPlayedAtMs"])
    ]
)
data class PlayHistoryEntity(
    @PrimaryKey
    val mediaKey: String,
    /** 播放时使用的 URI 字符串 */
    val contentUri: String,
    /** 视频文件名（用于文件已被移走或外部文件打开时仍能展示历史标题） */
    val displayName: String,
    /** 所在父目录路径，便于按黑名单规则同步过滤历史展示 */
    val folderPath: String = "",
    /** 视频总时长（毫秒） */
    val durationMs: Long = 0L,
    /** 上次离开时的播放位置（毫秒） */
    val lastPositionMs: Long = 0L,
    /** 最近一次播放时间戳（毫秒） */
    val lastPlayedAtMs: Long = 0L,
    /** 累计播放次数 */
    val playCount: Int = 0,
    /** 是否已播放完毕（通常超过总时长 95% 视为已看完） */
    val completed: Boolean = false,
    /** 该视频上次使用的播放倍速 */
    val lastSpeed: Float = 1.0f,
    /** 该视频上次选择的音轨标识 */
    val lastAudioTrackId: String? = null,
    /** 该视频上次导入的本地外挂字幕 URI */
    val lastSubtitleUri: String? = null,
    /** 该视频上次选择的内封字幕轨标识 */
    val lastSubtitleTrackId: String? = null,
    /** 该视频专属的字幕时间轴同步偏移（毫秒） */
    val subtitleSyncOffsetMs: Long = 0L,
    /** 该视频上次双指缩放比例（0.5 - 4.0） */
    val zoomScale: Float = 1.0f,
    /** 该视频上次画面水平平移归一化偏移（相对视口宽度） */
    val zoomOffsetX: Float = 0f,
    /** 该视频上次画面垂直平移归一化偏移（相对视口高度） */
    val zoomOffsetY: Float = 0f
)
