package com.github.wangbo96.liquidplayer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.liquidPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "liquid_player_preferences"
)

/**
 * 基于 Jetpack DataStore Preferences 的用户偏好仓库。
 * 负责统一读写外观主题、液态玻璃档位、解码器、手势开关、断点策略、顶栏显示、
 * 字幕样式及拖拽位置、黑名单文件夹与保险箱隐藏入口等全部配置。
 */
class PlayerPreferencesRepository(context: Context) {

    private val dataStore: DataStore<Preferences> = context.applicationContext.liquidPreferencesDataStore

    /**
     * 响应式偏好流；遇到磁盘读取异常时优雅降级为默认配置，不导致界面崩溃。
     */
    val preferencesFlow: Flow<PlayerPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs -> mapToPlayerPreferences(prefs) }

    /**
     * 一次性读取当前偏好快照（适合在非 Compose 协程中直接取用）。
     */
    suspend fun getCurrentPreferences(): PlayerPreferences {
        return preferencesFlow.first()
    }

    // region 外观与液态玻璃（含体感高光与无障碍视觉辅助）

    suspend fun setDarkMode(mode: AppDarkMode) {
        dataStore.edit { it[Keys.DARK_MODE] = mode.name }
    }

    suspend fun setGlassTier(tier: GlassTierPreference) {
        dataStore.edit { it[Keys.GLASS_TIER] = tier.name }
    }

    // endregion

    // region 媒体库浏览、排序、黑名单与隐藏文件

    suspend fun setDefaultVideoSection(section: DefaultVideoSection) {
        dataStore.edit { it[Keys.DEFAULT_VIDEO_SECTION] = section.name }
    }

    suspend fun setVideoViewMode(mode: LibraryViewMode) {
        dataStore.edit { it[Keys.VIDEO_VIEW_MODE] = mode.name }
    }

    suspend fun setSort(sortBy: VideoSortBy, sortOrder: SortOrder) {
        dataStore.edit { prefs ->
            prefs[Keys.SORT_BY] = sortBy.name
            prefs[Keys.SORT_ORDER] = sortOrder.name
        }
    }

    suspend fun setShowRecentSection(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_RECENT_SECTION] = show }
    }

    suspend fun addBlacklistFolder(folderPath: String) {
        val normalized = normalizeFolderPath(folderPath)
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            val updated = (prefs[Keys.BLACKLIST_FOLDERS] ?: emptySet()) + normalized
            prefs[Keys.BLACKLIST_FOLDERS] = updated
        }
    }

    suspend fun removeBlacklistFolder(folderPath: String) {
        val normalized = normalizeFolderPath(folderPath)
        dataStore.edit { prefs ->
            val current = prefs[Keys.BLACKLIST_FOLDERS] ?: emptySet()
            prefs[Keys.BLACKLIST_FOLDERS] = current - normalized - folderPath
        }
    }

    suspend fun setBlacklistFolders(folderPaths: Set<String>) {
        val normalized = folderPaths.map(::normalizeFolderPath).filter { it.isNotEmpty() }.toSet()
        dataStore.edit { it[Keys.BLACKLIST_FOLDERS] = normalized }
    }

    suspend fun setScanHiddenAndNoMedia(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SCAN_HIDDEN_AND_NOMEDIA] = enabled
            prefs[Keys.SCAN_HIDDEN_FILES] = enabled
            prefs[Keys.SCAN_NOMEDIA_FOLDERS] = enabled
        }
    }

    suspend fun setScanHiddenFiles(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SCAN_HIDDEN_FILES] = enabled
            val noMedia = prefs[Keys.SCAN_NOMEDIA_FOLDERS] ?: (prefs[Keys.SCAN_HIDDEN_AND_NOMEDIA] ?: false)
            prefs[Keys.SCAN_HIDDEN_AND_NOMEDIA] = enabled || noMedia
        }
    }

    suspend fun setScanNoMediaFolders(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SCAN_NOMEDIA_FOLDERS] = enabled
            val hidden = prefs[Keys.SCAN_HIDDEN_FILES] ?: (prefs[Keys.SCAN_HIDDEN_AND_NOMEDIA] ?: false)
            prefs[Keys.SCAN_HIDDEN_AND_NOMEDIA] = hidden || enabled
        }
    }

    // endregion

    // region 播放偏好与记忆项

    suspend fun setDefaultDecoder(decoder: DecoderPreference) {
        dataStore.edit { it[Keys.DEFAULT_DECODER] = decoder.name }
    }

    suspend fun setResumePolicy(policy: ResumePolicy) {
        dataStore.edit { it[Keys.RESUME_POLICY] = policy.name }
    }

    suspend fun setBackgroundLeaveBehavior(behavior: BackgroundLeaveBehavior) {
        dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_LEAVE_BEHAVIOR] = behavior.name
            prefs.remove(Keys.AUTO_PIP_ENABLED)
            prefs.remove(Keys.REMEMBER_BACKGROUND_PLAY)
            prefs.remove(Keys.BACKGROUND_PLAY_ENABLED)
        }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setPowerSaveSurfaceView(enabled: Boolean) {
        dataStore.edit { it[Keys.POWER_SAVE_SURFACE_VIEW] = enabled }
    }

    suspend fun setRememberSpeed(enabled: Boolean) {
        dataStore.edit { it[Keys.REMEMBER_SPEED] = enabled }
    }

    suspend fun setSavedSpeed(speed: Float) {
        dataStore.edit { it[Keys.SAVED_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    }

    suspend fun setRememberBrightness(enabled: Boolean) {
        dataStore.edit { it[Keys.REMEMBER_BRIGHTNESS] = enabled }
    }

    suspend fun setSavedBrightness(brightness: Float) {
        val clamped = if (brightness < 0f) -1f else brightness.coerceIn(0.01f, 1.0f)
        dataStore.edit { it[Keys.SAVED_BRIGHTNESS] = clamped }
    }

    suspend fun setRememberAspectRatio(enabled: Boolean) {
        dataStore.edit { it[Keys.REMEMBER_ASPECT_RATIO] = enabled }
    }

    suspend fun setSavedAspectRatio(aspectRatio: AspectRatioPreference) {
        dataStore.edit { it[Keys.SAVED_ASPECT_RATIO] = aspectRatio.name }
    }

    suspend fun setShowTopBarClock(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_TOPBAR_CLOCK] = show }
    }

    suspend fun setShowTopBarBattery(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_TOPBAR_BATTERY] = show }
    }

    suspend fun setShowRemainingTime(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_REMAINING_TIME] = show }
    }

    // endregion

    // region 手势设置

    suspend fun updateGestures(transform: (GesturePreferences) -> GesturePreferences) {
        dataStore.edit { prefs ->
            val current = readGesturePreferences(prefs)
            val updated = transform(current)
            prefs[Keys.GESTURE_LEFT_VERTICAL_ACTION] = updated.leftVerticalSwipeAction.name
            prefs[Keys.GESTURE_RIGHT_VERTICAL_ACTION] = updated.rightVerticalSwipeAction.name
            prefs[Keys.GESTURE_BRIGHTNESS] = updated.brightnessEnabled
            prefs[Keys.GESTURE_VOLUME] = updated.volumeEnabled
            prefs[Keys.GESTURE_HORIZONTAL_SEEK] = updated.horizontalSeekEnabled
            prefs[Keys.GESTURE_DOUBLE_TAP_PLAY] = updated.doubleTapPlayPauseEnabled
            prefs[Keys.GESTURE_DOUBLE_TAP_SEEK] = updated.doubleTapEdgeSeekEnabled
            prefs[Keys.GESTURE_LONG_PRESS_2X] = updated.longPress2xSpeedEnabled
            prefs[Keys.GESTURE_PINCH_ZOOM] = updated.pinchZoomEnabled
            prefs[Keys.GESTURE_SEEK_STEP_SECONDS] = updated.seekStepSeconds.coerceIn(3, 60)
        }
    }

    // endregion

    // region 字幕完整样式与拖拽位置

    suspend fun saveSubtitleStyle(style: SubtitleStylePreferences) {
        dataStore.edit { prefs ->
            prefs[Keys.SUB_FONT_SIZE_SP] = style.fontSizeSp.coerceIn(10f, 48f)
            prefs[Keys.SUB_TEXT_COLOR] = style.textColorArgb
            prefs[Keys.SUB_BOLD] = style.isBold
            prefs[Keys.SUB_CUSTOM_FONT_PATH] = style.customFontPath
            prefs[Keys.SUB_ALIGNMENT] = style.alignment.name
            prefs[Keys.SUB_STROKE_ENABLED] = style.strokeEnabled
            prefs[Keys.SUB_STROKE_COLOR] = style.strokeColorArgb
            prefs[Keys.SUB_STROKE_WIDTH_DP] = style.strokeWidthDp.coerceIn(0f, 6f)
            prefs[Keys.SUB_SHADOW_ENABLED] = style.shadowEnabled
            prefs[Keys.SUB_SHADOW_COLOR] = style.shadowColorArgb
            prefs[Keys.SUB_BG_COLOR] = style.backgroundColorArgb
            prefs[Keys.SUB_BG_OPACITY] = style.backgroundOpacity.coerceIn(0f, 1f)
            prefs[Keys.SUB_BG_RADIUS_DP] = style.backgroundCornerRadiusDp.coerceIn(0f, 24f)
            prefs[Keys.SUB_BOTTOM_MARGIN_FRACTION] = style.bottomMarginFraction.coerceIn(0.02f, 0.75f)
            prefs[Keys.SUB_SYNC_OFFSET_MS] = style.syncOffsetMs
        }
    }

    /**
     * 播放画面内直接上下拖拽字幕时，仅轻量更新纵向位置比例，避免重写其余字段。
     */
    suspend fun setSubtitleBottomMarginFraction(fraction: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.SUB_BOTTOM_MARGIN_FRACTION] = fraction.coerceIn(0.02f, 0.75f)
        }
    }

    suspend fun setSubtitleSyncOffsetMs(offsetMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.SUB_SYNC_OFFSET_MS] = offsetMs
        }
    }

    // endregion

    // region 私密保险箱开关

    suspend fun setVaultBiometricEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.VAULT_BIOMETRIC_ENABLED] = enabled }
    }

    /**
     * 记录用户是否关闭了保险箱“安全存储提醒”卡片；设为 true 后不再提醒。
     */
    suspend fun setVaultStorageNoticeDismissed(dismissed: Boolean) {
        dataStore.edit { it[Keys.VAULT_STORAGE_NOTICE_DISMISSED] = dismissed }
    }

    // endregion

    // region 应用自更新偏好

    suspend fun setAutoCheckUpdate(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_CHECK_UPDATE] = enabled }
    }

    suspend fun setLastUpdateCheckTimeMs(timestampMs: Long) {
        dataStore.edit { it[Keys.LAST_UPDATE_CHECK_TIME_MS] = timestampMs }
    }

    suspend fun setIgnoredUpdateVersionCode(versionCode: Int) {
        dataStore.edit { it[Keys.IGNORED_UPDATE_VERSION_CODE] = versionCode }
    }

    // endregion

    private fun mapToPlayerPreferences(prefs: Preferences): PlayerPreferences {
        return PlayerPreferences(
            darkMode = parseEnum(prefs[Keys.DARK_MODE], AppDarkMode.SYSTEM),
            glassTier = parseEnum(prefs[Keys.GLASS_TIER], GlassTierPreference.AUTO),
            defaultVideoSection = parseEnum(prefs[Keys.DEFAULT_VIDEO_SECTION], DefaultVideoSection.ALL_VIDEOS),
            videoViewMode = parseEnum(prefs[Keys.VIDEO_VIEW_MODE], LibraryViewMode.LIST),
            sortBy = parseEnum(prefs[Keys.SORT_BY], VideoSortBy.DATE_MODIFIED),
            sortOrder = parseEnum(prefs[Keys.SORT_ORDER], SortOrder.DESCENDING),
            showRecentSection = prefs[Keys.SHOW_RECENT_SECTION] ?: true,
            blacklistFolders = prefs[Keys.BLACKLIST_FOLDERS] ?: emptySet(),
            scanHiddenFiles = prefs[Keys.SCAN_HIDDEN_FILES] ?: (prefs[Keys.SCAN_HIDDEN_AND_NOMEDIA] ?: false),
            scanNoMediaFolders = prefs[Keys.SCAN_NOMEDIA_FOLDERS] ?: (prefs[Keys.SCAN_HIDDEN_AND_NOMEDIA] ?: false),
            defaultDecoder = parseEnum(prefs[Keys.DEFAULT_DECODER], DecoderPreference.HARDWARE),
            resumePolicy = parseEnum(prefs[Keys.RESUME_POLICY], ResumePolicy.ASK),
            backgroundLeaveBehavior = resolveLegacyBackgroundLeaveBehavior(
                storedBehaviorRaw = prefs[Keys.BACKGROUND_LEAVE_BEHAVIOR],
                legacyAutoPipEnabled = prefs[Keys.AUTO_PIP_ENABLED],
                legacyRememberBackgroundPlay = prefs[Keys.REMEMBER_BACKGROUND_PLAY],
                legacyBackgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY_ENABLED],
            ),
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            powerSaveSurfaceView = prefs[Keys.POWER_SAVE_SURFACE_VIEW] ?: false,
            rememberSpeed = prefs[Keys.REMEMBER_SPEED] ?: true,
            savedSpeed = (prefs[Keys.SAVED_SPEED] ?: 1.0f).coerceIn(0.25f, 4.0f),
            rememberBrightness = prefs[Keys.REMEMBER_BRIGHTNESS] ?: false,
            savedBrightness = prefs[Keys.SAVED_BRIGHTNESS] ?: -1f,
            rememberAspectRatio = prefs[Keys.REMEMBER_ASPECT_RATIO] ?: true,
            savedAspectRatio = parseEnum(prefs[Keys.SAVED_ASPECT_RATIO], AspectRatioPreference.FIT),
            showTopBarClock = prefs[Keys.SHOW_TOPBAR_CLOCK] ?: true,
            showTopBarBattery = prefs[Keys.SHOW_TOPBAR_BATTERY] ?: true,
            showRemainingTime = prefs[Keys.SHOW_REMAINING_TIME] ?: false,
            gestures = readGesturePreferences(prefs),
            subtitleStyle = readSubtitleStylePreferences(prefs),
            vaultBiometricEnabled = prefs[Keys.VAULT_BIOMETRIC_ENABLED] ?: true,
            vaultStorageNoticeDismissed = prefs[Keys.VAULT_STORAGE_NOTICE_DISMISSED] ?: false,
            autoCheckUpdate = prefs[Keys.AUTO_CHECK_UPDATE] ?: true,
            lastUpdateCheckTimeMs = prefs[Keys.LAST_UPDATE_CHECK_TIME_MS] ?: 0L,
            ignoredUpdateVersionCode = prefs[Keys.IGNORED_UPDATE_VERSION_CODE] ?: 0
        )
    }

    private fun readGesturePreferences(prefs: Preferences): GesturePreferences {
        // 兼容旧版本布尔开关：首次升级且未写入新枚举键时，按原左右开关自动迁移
        val legacyLeftDefault = if (prefs[Keys.GESTURE_BRIGHTNESS] == false) {
            VerticalSwipeAction.NONE
        } else {
            VerticalSwipeAction.BRIGHTNESS
        }
        val legacyRightDefault = if (prefs[Keys.GESTURE_VOLUME] == false) {
            VerticalSwipeAction.NONE
        } else {
            VerticalSwipeAction.VOLUME
        }
        return GesturePreferences(
            leftVerticalSwipeAction = parseEnum(prefs[Keys.GESTURE_LEFT_VERTICAL_ACTION], legacyLeftDefault),
            rightVerticalSwipeAction = parseEnum(prefs[Keys.GESTURE_RIGHT_VERTICAL_ACTION], legacyRightDefault),
            horizontalSeekEnabled = prefs[Keys.GESTURE_HORIZONTAL_SEEK] ?: true,
            doubleTapPlayPauseEnabled = prefs[Keys.GESTURE_DOUBLE_TAP_PLAY] ?: true,
            doubleTapEdgeSeekEnabled = prefs[Keys.GESTURE_DOUBLE_TAP_SEEK] ?: true,
            longPress2xSpeedEnabled = prefs[Keys.GESTURE_LONG_PRESS_2X] ?: true,
            pinchZoomEnabled = prefs[Keys.GESTURE_PINCH_ZOOM] ?: true,
            seekStepSeconds = (prefs[Keys.GESTURE_SEEK_STEP_SECONDS] ?: 10).coerceIn(3, 60)
        )
    }

    private fun readSubtitleStylePreferences(prefs: Preferences): SubtitleStylePreferences {
        return SubtitleStylePreferences(
            fontSizeSp = (prefs[Keys.SUB_FONT_SIZE_SP] ?: 20f).coerceIn(10f, 48f),
            textColorArgb = prefs[Keys.SUB_TEXT_COLOR] ?: 0xFFFFFFFFL,
            isBold = prefs[Keys.SUB_BOLD] ?: false,
            customFontPath = prefs[Keys.SUB_CUSTOM_FONT_PATH].orEmpty(),
            alignment = parseEnum(prefs[Keys.SUB_ALIGNMENT], SubtitleAlignment.CENTER),
            strokeEnabled = prefs[Keys.SUB_STROKE_ENABLED] ?: true,
            strokeColorArgb = prefs[Keys.SUB_STROKE_COLOR] ?: 0xFF000000L,
            strokeWidthDp = (prefs[Keys.SUB_STROKE_WIDTH_DP] ?: 1.5f).coerceIn(0f, 6f),
            shadowEnabled = prefs[Keys.SUB_SHADOW_ENABLED] ?: true,
            shadowColorArgb = prefs[Keys.SUB_SHADOW_COLOR] ?: 0xCC000000L,
            backgroundColorArgb = prefs[Keys.SUB_BG_COLOR] ?: 0xFF000000L,
            backgroundOpacity = (prefs[Keys.SUB_BG_OPACITY] ?: 0.45f).coerceIn(0f, 1f),
            backgroundCornerRadiusDp = (prefs[Keys.SUB_BG_RADIUS_DP] ?: 8f).coerceIn(0f, 24f),
            bottomMarginFraction = (prefs[Keys.SUB_BOTTOM_MARGIN_FRACTION] ?: 0.08f).coerceIn(0.02f, 0.75f),
            syncOffsetMs = prefs[Keys.SUB_SYNC_OFFSET_MS] ?: 0L
        )
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, defaultValue: T): T {
        if (raw.isNullOrBlank()) return defaultValue
        return enumValues<T>().firstOrNull { it.name == raw } ?: defaultValue
    }

    private fun normalizeFolderPath(path: String): String {
        return path.trim().replace('\\', '/').trimEnd('/')
    }

    private object Keys {
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val GLASS_TIER = stringPreferencesKey("glass_tier")

        val DEFAULT_VIDEO_SECTION = stringPreferencesKey("default_video_section")
        val VIDEO_VIEW_MODE = stringPreferencesKey("video_view_mode")
        val SORT_BY = stringPreferencesKey("sort_by")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SHOW_RECENT_SECTION = booleanPreferencesKey("show_recent_section")
        val BLACKLIST_FOLDERS = stringSetPreferencesKey("blacklist_folders")
        val SCAN_HIDDEN_AND_NOMEDIA = booleanPreferencesKey("scan_hidden_and_nomedia")
        val SCAN_HIDDEN_FILES = booleanPreferencesKey("scan_hidden_files")
        val SCAN_NOMEDIA_FOLDERS = booleanPreferencesKey("scan_nomedia_folders")

        val DEFAULT_DECODER = stringPreferencesKey("default_decoder")
        val RESUME_POLICY = stringPreferencesKey("resume_policy")
        val BACKGROUND_LEAVE_BEHAVIOR = stringPreferencesKey("background_leave_behavior")
        // 以下三项为旧版独立布尔开关，仅保留用于老配置升级迁移
        val AUTO_PIP_ENABLED = booleanPreferencesKey("auto_pip_enabled")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val POWER_SAVE_SURFACE_VIEW = booleanPreferencesKey("power_save_surface_view")
        val REMEMBER_SPEED = booleanPreferencesKey("remember_speed")
        val SAVED_SPEED = floatPreferencesKey("saved_speed")
        val REMEMBER_BRIGHTNESS = booleanPreferencesKey("remember_brightness")
        val SAVED_BRIGHTNESS = floatPreferencesKey("saved_brightness")
        val REMEMBER_ASPECT_RATIO = booleanPreferencesKey("remember_aspect_ratio")
        val SAVED_ASPECT_RATIO = stringPreferencesKey("saved_aspect_ratio")
        val REMEMBER_BACKGROUND_PLAY = booleanPreferencesKey("remember_background_play")
        val BACKGROUND_PLAY_ENABLED = booleanPreferencesKey("background_play_enabled")

        val SHOW_TOPBAR_CLOCK = booleanPreferencesKey("show_topbar_clock")
        val SHOW_TOPBAR_BATTERY = booleanPreferencesKey("show_topbar_battery")
        val SHOW_REMAINING_TIME = booleanPreferencesKey("show_remaining_time")

        val GESTURE_LEFT_VERTICAL_ACTION = stringPreferencesKey("gesture_left_vertical_action")
        val GESTURE_RIGHT_VERTICAL_ACTION = stringPreferencesKey("gesture_right_vertical_action")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val GESTURE_HORIZONTAL_SEEK = booleanPreferencesKey("gesture_horizontal_seek")
        val GESTURE_DOUBLE_TAP_PLAY = booleanPreferencesKey("gesture_double_tap_play")
        val GESTURE_DOUBLE_TAP_SEEK = booleanPreferencesKey("gesture_double_tap_seek")
        val GESTURE_LONG_PRESS_2X = booleanPreferencesKey("gesture_long_press_2x")
        val GESTURE_PINCH_ZOOM = booleanPreferencesKey("gesture_pinch_zoom")
        val GESTURE_SEEK_STEP_SECONDS = intPreferencesKey("gesture_seek_step_seconds")

        val SUB_FONT_SIZE_SP = floatPreferencesKey("sub_font_size_sp")
        val SUB_TEXT_COLOR = longPreferencesKey("sub_text_color")
        val SUB_BOLD = booleanPreferencesKey("sub_bold")
        val SUB_CUSTOM_FONT_PATH = stringPreferencesKey("sub_custom_font_path")
        val SUB_ALIGNMENT = stringPreferencesKey("sub_alignment")
        val SUB_STROKE_ENABLED = booleanPreferencesKey("sub_stroke_enabled")
        val SUB_STROKE_COLOR = longPreferencesKey("sub_stroke_color")
        val SUB_STROKE_WIDTH_DP = floatPreferencesKey("sub_stroke_width_dp")
        val SUB_SHADOW_ENABLED = booleanPreferencesKey("sub_shadow_enabled")
        val SUB_SHADOW_COLOR = longPreferencesKey("sub_shadow_color")
        val SUB_BG_COLOR = longPreferencesKey("sub_bg_color")
        val SUB_BG_OPACITY = floatPreferencesKey("sub_bg_opacity")
        val SUB_BG_RADIUS_DP = floatPreferencesKey("sub_bg_radius_dp")
        val SUB_BOTTOM_MARGIN_FRACTION = floatPreferencesKey("sub_bottom_margin_fraction")
        val SUB_SYNC_OFFSET_MS = longPreferencesKey("sub_sync_offset_ms")

        val VAULT_BIOMETRIC_ENABLED = booleanPreferencesKey("vault_biometric_enabled")
        val VAULT_STORAGE_NOTICE_DISMISSED = booleanPreferencesKey("vault_storage_notice_dismissed")

        val AUTO_CHECK_UPDATE = booleanPreferencesKey("auto_check_update")
        val LAST_UPDATE_CHECK_TIME_MS = longPreferencesKey("last_update_check_time_ms")
        val IGNORED_UPDATE_VERSION_CODE = intPreferencesKey("ignored_update_version_code")
    }

    companion object {
        /**
         * 解析播放页退至后台行为，并无损兼容旧版独立布尔开关升级迁移：
         * 若旧版本曾开启后台伴音，升级后优先迁移为 [BackgroundLeaveBehavior.BACKGROUND_AUDIO]；
         * 否则沿用旧版自动画中画开关状态。
         */
        internal fun resolveLegacyBackgroundLeaveBehavior(
            storedBehaviorRaw: String?,
            legacyAutoPipEnabled: Boolean?,
            legacyRememberBackgroundPlay: Boolean?,
            legacyBackgroundPlayEnabled: Boolean?,
        ): BackgroundLeaveBehavior {
            if (!storedBehaviorRaw.isNullOrBlank()) {
                BackgroundLeaveBehavior.entries
                    .firstOrNull { it.name == storedBehaviorRaw }
                    ?.let { return it }
            }
            val legacyBackgroundOn = legacyRememberBackgroundPlay == true &&
                legacyBackgroundPlayEnabled != false
            if (legacyBackgroundOn) {
                return BackgroundLeaveBehavior.BACKGROUND_AUDIO
            }
            return if (legacyAutoPipEnabled == false) {
                BackgroundLeaveBehavior.PAUSE
            } else {
                BackgroundLeaveBehavior.AUTO_PIP
            }
        }
    }
}
