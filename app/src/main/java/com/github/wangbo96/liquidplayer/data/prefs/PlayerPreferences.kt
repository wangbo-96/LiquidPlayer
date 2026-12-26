package com.github.wangbo96.liquidplayer.data.prefs

/**
 * 深浅色主题模式。
 */
enum class AppDarkMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * 液态玻璃渲染档位（与 :design 模块的 GlassRenderTier 一一对应）。
 */
enum class GlassTierPreference {
    AUTO,
    FULL_REFRACTION,
    LIGHTWEIGHT,
    OFF
}

/**
 * 默认音视频解码策略。
 */
enum class DecoderPreference {
    /** 硬件解码优先，不支持的轨道自动回落 FFmpeg 软解 */
    HARDWARE,
    /** FFmpeg 软件解码优先 */
    SOFTWARE
}

/**
 * 断点续播三态策略。
 */
enum class ResumePolicy {
    /** 每次进入有历史进度的视频时弹窗询问 */
    ASK,
    /** 自动从上次断点继续播放 */
    ALWAYS_RESUME,
    /** 总是从 0 秒开始播放 */
    ALWAYS_RESTART
}

/**
 * 播放页退至后台（按 Home、切换应用或锁屏）时的默认行为。
 */
enum class BackgroundLeaveBehavior {
    /** 暂停播放 */
    PAUSE,
    /** 返回桌面或切换应用时自动进入画中画 (PiP)，锁屏时自动暂停 */
    AUTO_PIP,
    /** 切出应用或锁屏时自动切换后台伴音并显示锁屏媒体控制 */
    BACKGROUND_AUDIO
}

/**
 * 画面缩放比例模式。
 */
enum class AspectRatioPreference {
    FIT,
    FILL,
    STRETCH,
    ORIGINAL,
    RATIO_16_9,
    RATIO_4_3
}

/**
 * 字幕水平对齐方式。
 */
enum class SubtitleAlignment {
    LEFT,
    CENTER,
    RIGHT
}

/**
 * 主界面默认打开的视频模块（全部视频 / 文件夹 / 片单）。
 */
enum class DefaultVideoSection {
    ALL_VIDEOS,
    FOLDERS,
    PLAYLISTS
}

/**
 * 媒体库展示视图模式（列表 / 双列网格）。
 */
enum class LibraryViewMode {
    LIST,
    GRID
}

/**
 * 8 维视频排序字段。
 */
enum class VideoSortBy {
    NAME,
    DATE_ADDED,
    DATE_MODIFIED,
    DURATION,
    SIZE,
    RESOLUTION,
    PLAY_COUNT,
    LAST_PLAYED
}

/**
 * 排序升降序方向。
 */
enum class SortOrder {
    ASCENDING,
    DESCENDING
}

/**
 * 播放页左右两侧上下滑动手势功能。
 */
enum class VerticalSwipeAction {
    /** 调节屏幕亮度 */
    BRIGHTNESS,
    /** 调节系统媒体音量 */
    VOLUME,
    /** 关闭该侧上下滑动手势 */
    NONE
}

/**
 * 播放页手势分项配置。
 */
data class GesturePreferences(
    val leftVerticalSwipeAction: VerticalSwipeAction = VerticalSwipeAction.BRIGHTNESS,
    val rightVerticalSwipeAction: VerticalSwipeAction = VerticalSwipeAction.VOLUME,
    val horizontalSeekEnabled: Boolean = true,
    val doubleTapPlayPauseEnabled: Boolean = true,
    val doubleTapEdgeSeekEnabled: Boolean = true,
    val longPress2xSpeedEnabled: Boolean = true,
    val pinchZoomEnabled: Boolean = true,
    /** 单次快进/快退步长（秒），常用值 5、10、15、30 */
    val seekStepSeconds: Int = 10
) {
    /** 是否至少有一侧上下滑动映射为调节亮度（用于兼容旧键写入）。 */
    val brightnessEnabled: Boolean
        get() = leftVerticalSwipeAction == VerticalSwipeAction.BRIGHTNESS ||
            rightVerticalSwipeAction == VerticalSwipeAction.BRIGHTNESS

    /** 是否至少有一侧上下滑动映射为调节音量（用于兼容旧键写入）。 */
    val volumeEnabled: Boolean
        get() = leftVerticalSwipeAction == VerticalSwipeAction.VOLUME ||
            rightVerticalSwipeAction == VerticalSwipeAction.VOLUME
}

/**
 * 字幕完整视觉样式与纵向拖拽定位配置。
 */
data class SubtitleStylePreferences(
    val fontSizeSp: Float = 20f,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val isBold: Boolean = false,
    /** 用户导入的自定义字体文件绝对路径（位于 filesDir/fonts/ 下，为空时使用系统字体） */
    val customFontPath: String = "",
    val alignment: SubtitleAlignment = SubtitleAlignment.CENTER,
    val strokeEnabled: Boolean = true,
    val strokeColorArgb: Long = 0xFF000000L,
    val strokeWidthDp: Float = 1.5f,
    val shadowEnabled: Boolean = true,
    val shadowColorArgb: Long = 0xCC000000L,
    val backgroundColorArgb: Long = 0xFF000000L,
    /** 圆角底衬不透明度（0.0-1.0） */
    val backgroundOpacity: Float = 0.45f,
    /** 圆角底衬圆角半径（dp） */
    val backgroundCornerRadiusDp: Float = 8f,
    /** 字幕距播放画面底部的纵向边距比例（0.02-0.75），拖动字幕时实时持久化 */
    val bottomMarginFraction: Float = 0.08f,
    /** 默认时间轴偏移（毫秒） */
    val syncOffsetMs: Long = 0L
)

/**
 * 应用全局用户偏好快照（由 DataStore 响应式提供）。
 */
data class PlayerPreferences(
    // 外观与液态玻璃
    val darkMode: AppDarkMode = AppDarkMode.SYSTEM,
    val glassTier: GlassTierPreference = GlassTierPreference.AUTO,

    // 媒体库视图、排序、过滤与隐藏文件扫描
    val defaultVideoSection: DefaultVideoSection = DefaultVideoSection.ALL_VIDEOS,
    val videoViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val sortBy: VideoSortBy = VideoSortBy.DATE_MODIFIED,
    val sortOrder: SortOrder = SortOrder.DESCENDING,
    val showRecentSection: Boolean = true,
    val blacklistFolders: Set<String> = emptySet(),
    val scanHiddenFiles: Boolean = false,
    val scanNoMediaFolders: Boolean = false,

    // 播放引擎与记忆行为
    val defaultDecoder: DecoderPreference = DecoderPreference.HARDWARE,
    val resumePolicy: ResumePolicy = ResumePolicy.ASK,
    val backgroundLeaveBehavior: BackgroundLeaveBehavior = BackgroundLeaveBehavior.AUTO_PIP,
    val autoPlayNext: Boolean = true,
    /** true 时强制使用省电 SurfaceView；false 时按液态玻璃档位自适应 TextureView/SurfaceView */
    val powerSaveSurfaceView: Boolean = false,
    val rememberSpeed: Boolean = true,
    val savedSpeed: Float = 1.0f,
    val rememberBrightness: Boolean = false,
    /** 记忆的屏幕亮度（0.01-1.0），-1f 表示跟随系统亮度 */
    val savedBrightness: Float = -1f,
    val rememberAspectRatio: Boolean = true,
    val savedAspectRatio: AspectRatioPreference = AspectRatioPreference.FIT,

    // 播放页顶栏状态项
    val showTopBarClock: Boolean = true,
    val showTopBarBattery: Boolean = true,
    val showRemainingTime: Boolean = false,

    // 手势与字幕
    val gestures: GesturePreferences = GesturePreferences(),
    val subtitleStyle: SubtitleStylePreferences = SubtitleStylePreferences(),

    // 私密保险箱解锁与提示偏好
    val vaultBiometricEnabled: Boolean = true,
    /** 是否已关闭保险箱顶部“安全存储提醒（防卸载丢失）”卡片，关闭后不再提示 */
    val vaultStorageNoticeDismissed: Boolean = false,

    // 应用自更新偏好
    val autoCheckUpdate: Boolean = true,
    val lastUpdateCheckTimeMs: Long = 0L,
    val ignoredUpdateVersionCode: Int = 0
) {
    /** 任一隐藏目录扫描开关开启时，需要执行文件系统补充扫描。 */
    val scanHiddenAndNoMedia: Boolean
        get() = scanHiddenFiles || scanNoMediaFolders
}
