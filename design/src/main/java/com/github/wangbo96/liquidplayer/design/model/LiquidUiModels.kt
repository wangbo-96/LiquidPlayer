package com.github.wangbo96.liquidplayer.design.model

import androidx.compose.runtime.Immutable
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.DarkMode
import java.util.Locale
import kotlin.math.abs

/**
 * 底部悬浮液态胶囊双主页签（仅保留视频与设置，零音乐模块残留）。
 */
enum class MainTab {
    Video,
    Settings,
}

/**
 * 视频页顶部分段液态胶囊切页：全部视频 / 文件夹 / 片单。
 */
enum class VideoSectionTab {
    AllVideos,
    Folders,
    Playlists,
}

/**
 * iOS 26 分离式悬浮底栏四个一级目的地：全部视频 / 文件夹 / 片单 / 设置。
 */
enum class MainDestination {
    AllVideos,
    Folders,
    Playlists,
    Settings,
}

/**
 * 媒体库展示视图模式：列表视图 / 双列网格（统一作用于全部视频、文件夹与片单）。
 */
enum class VideoViewMode {
    List,
    Grid,
}

/**
 * 本地视频 8 维排序字段（与数据层 `VideoSortBy` 一一对应）。
 */
enum class VideoSortField {
    Title,
    DateAdded,
    DateModified,
    Duration,
    Size,
    Resolution,
    PlayCount,
    LastPlayed,
}

/**
 * 排序方向：升序 / 降序。
 */
enum class SortDirection {
    Ascending,
    Descending,
}

/**
 * 视频画面比例模式。
 */
enum class AspectRatioMode {
    Fit,
    Fill,
    Stretch,
    Original,
    Ratio16x9,
    Ratio4x3,
}

/**
 * 解码器模式：硬件解码优先（硬解遇不支持轨道自动回落软解）/ 软件解码优先（FFmpeg）。
 */
enum class DecoderMode {
    Hardware,
    Software,
}

/**
 * 断点续播三态策略：自动续播 / 每次询问 / 始终从头播放。
 */
enum class ResumeStrategy {
    AlwaysResume,
    AskEveryTime,
    StartFromBeginning,
}

/**
 * 播放页退至后台（按 Home / 切换应用 / 锁屏）时的默认行为。
 */
enum class BackgroundPlayBehavior {
    Pause,
    AutoPip,
    BackgroundAudio,
}

/**
 * 屏幕方向模式：跟随重力传感器 / 锁定横屏 / 锁定竖屏。
 */
enum class OrientationLockMode {
    Sensor,
    Landscape,
    Portrait,
}

/**
 * 字幕水平对齐方式。
 */
enum class SubtitleAlignment {
    Start,
    Center,
    End,
}

/**
 * 睡眠定时器模式。
 */
enum class SleepTimerMode {
    Off,
    Minutes,
    EndOfCurrentVideo,
}

/**
 * 播放页左右两侧上下滑动手势功能。
 */
enum class VerticalSwipeGestureAction {
    Brightness,
    Volume,
    None,
}

/**
 * 单个本地视频条目的不可变 UI 展示模型。
 */
@Immutable
data class VideoItemUi(
    val id: Long,
    val contentUri: String,
    /** 全局唯一主键（兼容隐藏/`.nomedia` 视频 `mediaStoreId == -1L` 场景），默认取 `contentUri` */
    val mediaKey: String = contentUri,
    val filePath: String = "",
    val title: String,
    val fileName: String = title,
    val folderPath: String = "",
    val folderName: String = "",
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String = "",
    val videoCodec: String = "",
    val audioCodec: String = "",
    val bitrateBps: Long = 0L,
    val playCount: Int = 0,
    val dateModifiedSec: Long = 0L,
    val dateAddedSec: Long = 0L,
    val isNew: Boolean = false,
    val thumbnailUri: String? = null,
    val hasCustomCover: Boolean = false,
) {
    /**
     * 归一化播放进度（0f-1f），用于在缩略图底部绘制细进度条。
     */
    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    /**
     * 简洁清晰度标签（如 4K / 2K / 1080P / 720P），未知分辨率时返回空串。
     */
    val resolutionLabel: String
        get() {
            val shortEdge = minOf(width, height)
            val longEdge = maxOf(width, height)
            return when {
                longEdge >= 3800 || shortEdge >= 2100 -> "4K"
                longEdge >= 2500 || shortEdge >= 1400 -> "2K"
                shortEdge >= 1000 -> "1080P"
                shortEdge >= 700 -> "720P"
                shortEdge >= 460 -> "480P"
                width > 0 && height > 0 -> "${width}x${height}"
                else -> ""
            }
        }
}

/**
 * 单个视频文件夹条目的不可变 UI 模型（平铺展示全部含视频目录）。
 */
@Immutable
data class FolderItemUi(
    val path: String,
    val name: String,
    val parentPath: String = "",
    /** 相对存储根目录的完整路径（例如 "DCIM/Camera"，根目录为空串） */
    val relativePath: String = "",
    val videoCount: Int,
    val totalSizeBytes: Long = 0L,
    val totalDurationMs: Long = 0L,
    val coverVideoUri: String? = null,
    val latestModifiedSec: Long = 0L,
    val isHiddenOrNoMedia: Boolean = false,
)

/**
 * 用户自建片单 UI 模型。
 */
@Immutable
data class PlaylistUi(
    val id: Long,
    val name: String,
    val videoCount: Int,
    val totalDurationMs: Long = 0L,
    val coverVideoUri: String? = null,
    val updatedAtMs: Long = 0L,
)

/**
 * 最近播放历史卡片 UI 模型。
 */
@Immutable
data class RecentPlayUi(
    val video: VideoItemUi,
    val lastPositionMs: Long,
    val lastPlayedAtMs: Long = 0L,
) {
    val progressFraction: Float
        get() = if (video.durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * 后台伴音迷你液态玻璃播放条 UI 状态（显示在底部双页签胶囊上方）。
 */
@Immutable
data class BackgroundAudioUi(
    val isVisible: Boolean = false,
    val videoId: Long = -1L,
    val contentUri: String = "",
    val title: String = "",
    val subtitle: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val thumbnailUri: String? = null,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * 播放器内音轨或字幕轨 UI 描述。
 */
@Immutable
data class MediaTrackUi(
    val id: String,
    val label: String,
    val language: String = "",
    val codec: String = "",
    val isSelected: Boolean = false,
    val isExternal: Boolean = false,
)

/**
 * 播放器中央手势提示胶囊状态（亮度 / 音量 / 快进退差值气泡 / 长按 2x / AB 点 / 缩放倍率 / 普通提示）。
 */
@Immutable
sealed interface PlayerGestureHintUi {
    data object None : PlayerGestureHintUi

    @Immutable
    data class Brightness(val percent: Int) : PlayerGestureHintUi

    @Immutable
    data class Volume(val percent: Int) : PlayerGestureHintUi

    @Immutable
    data class SeekDelta(
        val targetPositionMs: Long,
        val durationMs: Long,
        val deltaMs: Long,
    ) : PlayerGestureHintUi

    @Immutable
    data class Speed2x(
        val speed: Float = 2.0f,
        val isLockReady: Boolean = false,
        val dragProgress: Float = 0f,
    ) : PlayerGestureHintUi

    @Immutable
    data class SpeedLocked(val speed: Float = 2.0f) : PlayerGestureHintUi

    @Immutable
    data class SpeedUnlocked(val restoredSpeed: Float = 1.0f) : PlayerGestureHintUi

    @Immutable
    data class AbPoint(val label: String) : PlayerGestureHintUi

    @Immutable
    data class ZoomScale(val scale: Float) : PlayerGestureHintUi

    @Immutable
    data class StatusNotice(
        val icon: PlayerStatusHintIcon,
        val text: String,
    ) : PlayerGestureHintUi

    @Immutable
    data class Message(val text: String) : PlayerGestureHintUi
}

/**
 * 播放页顶部 `Clear` 状态提示胶囊使用的语义图标枚举（与手势提示共享统一光学显影样式）。
 */
enum class PlayerStatusHintIcon {
    RepeatOne,
    Repeat,
    DecoderSoftware,
    DecoderHardware,
    Mirror,
    Orientation,
    SleepTimer,
}

/**
 * 字幕样式深度自定义 UI 配置（含实时渲染、背景底衬、时间同步偏移与上下拖拽位置）。
 */
@Immutable
data class SubtitleStyleUi(
    val fontSizeSp: Float = 18f,
    val textColorArgb: Int = 0xFFFFFFFF.toInt(),
    val isBold: Boolean = false,
    val customFontPath: String? = null,
    val customFontName: String? = null,
    val alignment: SubtitleAlignment = SubtitleAlignment.Center,
    val strokeEnabled: Boolean = true,
    val strokeColorArgb: Int = 0xFF000000.toInt(),
    val strokeWidthDp: Float = 1.5f,
    val shadowEnabled: Boolean = true,
    val shadowColorArgb: Int = 0xB3000000.toInt(),
    val backgroundColorArgb: Int = 0xFF000000.toInt(),
    val backgroundOpacity: Float = 0.45f,
    val backgroundCornerRadiusDp: Float = 8f,
    val syncOffsetMs: Long = 0L,
    /** 字幕距离画面底部的高度比例（0.02f-0.75f），支持在播放页直接上下拖拽 */
    val bottomPositionFraction: Float = 0.08f,
)

/**
 * 视频均衡器与音效面板 UI 状态（原生 Equalizer + BassBoost + Virtualizer）。
 */
@Immutable
data class AudioEffectUi(
    val enabled: Boolean = false,
    val equalizerSupported: Boolean = true,
    val presetIndex: Int = 0,
    val presetNames: List<String> = listOf("常规", "平坦", "流行", "摇滚", "爵士", "古典", "人声", "自定义"),
    val bandLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
    /** 各频段增益分贝值，典型范围 -12f..12f */
    val bandLevelsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val minBandLevelDb: Float = -12f,
    val maxBandLevelDb: Float = 12f,
    /** 低音增强强度（0-1000） */
    val bassBoostStrength: Int = 0,
    /** 环绕虚拟器强度（0-1000） */
    val virtualizerStrength: Int = 0,
)

/**
 * 全屏液态玻璃视频播放控制浮层（Player HUD）完整状态模型。
 */
@Immutable
data class PlayerHudUiState(
    val title: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val decoderMode: DecoderMode = DecoderMode.Hardware,
    val playbackSpeed: Float = 1.0f,
    val isLongPressSpeedActive: Boolean = false,
    val isSpeedLocked: Boolean = false,
    val lockedSpeedRestoreTarget: Float? = null,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.Fit,
    val isMirrored: Boolean = false,
    val zoomScale: Float = 1.0f,
    val orientationLock: OrientationLockMode = OrientationLockMode.Sensor,
    val isScreenLocked: Boolean = false,
    val showClock: Boolean = true,
    val showBattery: Boolean = true,
    val showRemainingTime: Boolean = false,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val currentClockText: String = "",
    val abRepeatStartMs: Long? = null,
    val abRepeatEndMs: Long? = null,
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.Off,
    val sleepTimerRemainingMs: Long = 0L,
    val audioTracks: List<MediaTrackUi> = emptyList(),
    val subtitleTracks: List<MediaTrackUi> = emptyList(),
    val subtitlesEnabled: Boolean = true,
    val currentSubtitleText: String = "",
    val subtitleStyle: SubtitleStyleUi = SubtitleStyleUi(),
    val audioEffect: AudioEffectUi = AudioEffectUi(),
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val isRepeatOne: Boolean = false,
    val isDlnaCasting: Boolean = false,
    val dlnaDeviceName: String? = null,
    val isPipSupported: Boolean = true,
    val seekStepSeconds: Int = 10,
    val gestureHint: PlayerGestureHintUi = PlayerGestureHintUi.None,
    val controlsVisible: Boolean = true,
)

/**
 * 私密保险箱内已加密视频条目 UI 模型。
 */
@Immutable
data class VaultVideoUi(
    val id: String,
    val displayName: String,
    val originalRelativePath: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val addedAtMs: Long = 0L,
    val thumbnailPath: String? = null,
    val thumbnailUri: String? = thumbnailPath,
    val folderId: String? = null,
)

/**
 * 私密保险箱内用户自建文件夹 UI 模型。
 */
@Immutable
data class VaultFolderUi(
    val id: String,
    val name: String,
    val parentFolderId: String? = null,
    val depth: Int = 0,
    val directSubFolderCount: Int = 0,
    val totalVideoCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val coverThumbnailPath: String? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

/**
 * 局域网发现的 DLNA 投屏设备信息。
 */
@Immutable
data class DlnaDeviceUi(
    val udn: String,
    val friendlyName: String,
    val manufacturer: String = "",
    val ipAddress: String = "",
    val isConnected: Boolean = false,
)

/**
 * DLNA 无线投屏设备搜索与远控面板状态。
 */
@Immutable
data class DlnaCastUiState(
    val isScanning: Boolean = false,
    val devices: List<DlnaDeviceUi> = emptyList(),
    val connectedDevice: DlnaDeviceUi? = null,
    val mediaTitle: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 50,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * 【设置】页完整偏好 UI 状态模型。
 */
@Immutable
data class AppSettingsUi(
    // 外观与液态玻璃
    val darkMode: DarkMode = DarkMode.Auto,
    val glassRenderTier: GlassRenderTier = GlassRenderTier.Auto,
    val autoEffectiveTier: GlassRenderTier? = null,
    val useTextureViewForGlassHud: Boolean = true,

    // 播放偏好
    val defaultDecoder: DecoderMode = DecoderMode.Hardware,
    val resumeStrategy: ResumeStrategy = ResumeStrategy.AlwaysResume,
    val backgroundPlayBehavior: BackgroundPlayBehavior = BackgroundPlayBehavior.AutoPip,
    val autoPlayNext: Boolean = true,
    val rememberSpeed: Boolean = true,
    val rememberBrightness: Boolean = false,
    val rememberAspectRatio: Boolean = true,
    val showTopBarClock: Boolean = true,
    val showTopBarBattery: Boolean = true,
    val showRemainingTime: Boolean = false,

    // 手势分项开关与步长
    val leftVerticalSwipeAction: VerticalSwipeGestureAction = VerticalSwipeGestureAction.Brightness,
    val rightVerticalSwipeAction: VerticalSwipeGestureAction = VerticalSwipeGestureAction.Volume,
    val gestureSeekEnabled: Boolean = true,
    val gestureDoubleTapEnabled: Boolean = true,
    val doubleTapSideSeekEnabled: Boolean = true,
    val gestureLongPress2xEnabled: Boolean = true,
    val gesturePinchZoomEnabled: Boolean = true,
    val seekStepSeconds: Int = 10,

    // 媒体库扫描与隐私
    val defaultVideoSection: VideoSectionTab = VideoSectionTab.AllVideos,
    val blacklistedFolders: List<String> = emptyList(),
    val scanHiddenFiles: Boolean = false,
    val scanNoMediaFolders: Boolean = false,

    // 私密保险箱设置
    val hasVaultPin: Boolean = false,
    val biometricVaultAvailable: Boolean = false,
    val biometricVaultEnabled: Boolean = true,

    // 关于与更新信息
    val autoCheckUpdate: Boolean = true,
    val isCheckingUpdate: Boolean = false,
    val appVersionName: String = "1.1.0",
    val appVersionCode: Int = 1,
)

/**
 * 将毫秒时长格式化为 `HH:mm:ss` 或 `mm:ss`。
 */
fun formatDurationMs(durationMs: Long): String {
    val safeMs = durationMs.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * 将快进/快退差值格式化为 `+00:15` 或 `-00:10`。
 */
fun formatDeltaMs(deltaMs: Long): String {
    val sign = if (deltaMs >= 0L) "+" else "-"
    return sign + formatDurationMs(abs(deltaMs))
}

/**
 * 将字节数格式化为人类易读的大小文本（如 `1.42 GB`、`256 MB`）。
 */
fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}
