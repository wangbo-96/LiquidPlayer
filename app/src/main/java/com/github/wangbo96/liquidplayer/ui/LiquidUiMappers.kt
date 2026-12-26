package com.github.wangbo96.liquidplayer.ui

import android.content.Context
import android.net.Uri
import android.provider.Settings
import com.github.wangbo96.liquidplayer.BuildConfig
import com.github.wangbo96.liquidplayer.cast.DlnaCastSessionState
import com.github.wangbo96.liquidplayer.cast.DlnaDevice
import com.github.wangbo96.liquidplayer.data.db.PlayHistoryEntity
import com.github.wangbo96.liquidplayer.data.db.PlaylistSummaryRow
import com.github.wangbo96.liquidplayer.data.db.VaultFolderEntity
import com.github.wangbo96.liquidplayer.data.db.VaultVideoEntity
import com.github.wangbo96.liquidplayer.data.media.FolderSummary
import com.github.wangbo96.liquidplayer.data.media.VideoItem
import com.github.wangbo96.liquidplayer.data.prefs.AppDarkMode
import com.github.wangbo96.liquidplayer.data.prefs.AspectRatioPreference
import com.github.wangbo96.liquidplayer.data.prefs.BackgroundLeaveBehavior
import com.github.wangbo96.liquidplayer.data.prefs.DecoderPreference
import com.github.wangbo96.liquidplayer.data.prefs.DefaultVideoSection
import com.github.wangbo96.liquidplayer.data.prefs.GesturePreferences
import com.github.wangbo96.liquidplayer.data.prefs.GlassTierPreference
import com.github.wangbo96.liquidplayer.data.prefs.LibraryViewMode
import com.github.wangbo96.liquidplayer.data.prefs.PlayerPreferences
import com.github.wangbo96.liquidplayer.data.prefs.ResumePolicy
import com.github.wangbo96.liquidplayer.data.prefs.SortOrder
import com.github.wangbo96.liquidplayer.data.prefs.SubtitleAlignment as DataSubtitleAlignment
import com.github.wangbo96.liquidplayer.data.prefs.SubtitleStylePreferences
import com.github.wangbo96.liquidplayer.data.prefs.VerticalSwipeAction
import com.github.wangbo96.liquidplayer.data.prefs.VideoSortBy
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.model.AppSettingsUi
import com.github.wangbo96.liquidplayer.design.model.AspectRatioMode
import com.github.wangbo96.liquidplayer.design.model.BackgroundPlayBehavior
import com.github.wangbo96.liquidplayer.design.model.DecoderMode
import com.github.wangbo96.liquidplayer.design.model.DlnaCastUiState
import com.github.wangbo96.liquidplayer.design.model.DlnaDeviceUi
import com.github.wangbo96.liquidplayer.design.model.FolderItemUi
import com.github.wangbo96.liquidplayer.design.model.PlaylistUi
import com.github.wangbo96.liquidplayer.design.model.RecentPlayUi
import com.github.wangbo96.liquidplayer.design.model.ResumeStrategy
import com.github.wangbo96.liquidplayer.design.model.SortDirection
import com.github.wangbo96.liquidplayer.design.model.SubtitleAlignment as UiSubtitleAlignment
import com.github.wangbo96.liquidplayer.design.model.SubtitleStyleUi
import com.github.wangbo96.liquidplayer.design.model.VaultFolderUi
import com.github.wangbo96.liquidplayer.design.model.VaultVideoUi
import com.github.wangbo96.liquidplayer.design.model.VerticalSwipeGestureAction
import com.github.wangbo96.liquidplayer.design.model.VideoItemUi
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.model.VideoSortField
import com.github.wangbo96.liquidplayer.design.model.VideoViewMode
import com.github.wangbo96.liquidplayer.design.theme.DarkMode
import com.github.wangbo96.liquidplayer.player.DoubleTapActionMode
import com.github.wangbo96.liquidplayer.player.PlaybackQueueItem
import com.github.wangbo96.liquidplayer.player.PlayerGestureConfig
import com.github.wangbo96.liquidplayer.player.VerticalSwipeActionMode
import com.github.wangbo96.liquidplayer.vault.VaultCipherDataSource
import com.github.wangbo96.liquidplayer.vault.VaultCryptoStorage
import com.github.wangbo96.liquidplayer.vault.VaultFolderMetrics
import java.io.File

/**
 * 数据层/引擎层模型与 `:design` 纯 UI 模型之间的双向映射工具集合。
 * 保持平铺直观的一一转换，避免引入抽象映射框架。
 */

fun AppDarkMode.toUiDarkMode(): DarkMode = when (this) {
    AppDarkMode.SYSTEM -> DarkMode.Auto
    AppDarkMode.LIGHT -> DarkMode.ForceLight
    AppDarkMode.DARK -> DarkMode.ForceDark
}

fun DarkMode.toDataDarkMode(): AppDarkMode = when (this) {
    DarkMode.Auto -> AppDarkMode.SYSTEM
    DarkMode.ForceLight -> AppDarkMode.LIGHT
    DarkMode.ForceDark -> AppDarkMode.DARK
}

fun GlassTierPreference.toUiGlassTier(): GlassRenderTier = when (this) {
    GlassTierPreference.AUTO -> GlassRenderTier.Auto
    GlassTierPreference.FULL_REFRACTION -> GlassRenderTier.FullRefraction
    GlassTierPreference.LIGHTWEIGHT -> GlassRenderTier.Lightweight
    GlassTierPreference.OFF -> GlassRenderTier.Off
}

fun GlassRenderTier.toDataGlassTier(): GlassTierPreference = when (this) {
    GlassRenderTier.Auto -> GlassTierPreference.AUTO
    GlassRenderTier.FullRefraction -> GlassTierPreference.FULL_REFRACTION
    GlassRenderTier.Lightweight -> GlassTierPreference.LIGHTWEIGHT
    GlassRenderTier.Off -> GlassTierPreference.OFF
}

fun DecoderPreference.toUiDecoderMode(): DecoderMode = when (this) {
    DecoderPreference.HARDWARE -> DecoderMode.Hardware
    DecoderPreference.SOFTWARE -> DecoderMode.Software
}

fun DecoderMode.toDataDecoderPreference(): DecoderPreference = when (this) {
    DecoderMode.Hardware -> DecoderPreference.HARDWARE
    DecoderMode.Software -> DecoderPreference.SOFTWARE
}

fun ResumePolicy.toUiResumeStrategy(): ResumeStrategy = when (this) {
    ResumePolicy.ALWAYS_RESUME -> ResumeStrategy.AlwaysResume
    ResumePolicy.ASK -> ResumeStrategy.AskEveryTime
    ResumePolicy.ALWAYS_RESTART -> ResumeStrategy.StartFromBeginning
}

fun ResumeStrategy.toDataResumePolicy(): ResumePolicy = when (this) {
    ResumeStrategy.AlwaysResume -> ResumePolicy.ALWAYS_RESUME
    ResumeStrategy.AskEveryTime -> ResumePolicy.ASK
    ResumeStrategy.StartFromBeginning -> ResumePolicy.ALWAYS_RESTART
}

fun BackgroundLeaveBehavior.toUiBackgroundPlayBehavior(): BackgroundPlayBehavior = when (this) {
    BackgroundLeaveBehavior.PAUSE -> BackgroundPlayBehavior.Pause
    BackgroundLeaveBehavior.AUTO_PIP -> BackgroundPlayBehavior.AutoPip
    BackgroundLeaveBehavior.BACKGROUND_AUDIO -> BackgroundPlayBehavior.BackgroundAudio
}

fun BackgroundPlayBehavior.toDataBackgroundLeaveBehavior(): BackgroundLeaveBehavior = when (this) {
    BackgroundPlayBehavior.Pause -> BackgroundLeaveBehavior.PAUSE
    BackgroundPlayBehavior.AutoPip -> BackgroundLeaveBehavior.AUTO_PIP
    BackgroundPlayBehavior.BackgroundAudio -> BackgroundLeaveBehavior.BACKGROUND_AUDIO
}

fun AspectRatioPreference.toUiAspectRatio(): AspectRatioMode = when (this) {
    AspectRatioPreference.FIT -> AspectRatioMode.Fit
    AspectRatioPreference.FILL -> AspectRatioMode.Fill
    AspectRatioPreference.STRETCH -> AspectRatioMode.Stretch
    AspectRatioPreference.ORIGINAL -> AspectRatioMode.Original
    AspectRatioPreference.RATIO_16_9 -> AspectRatioMode.Ratio16x9
    AspectRatioPreference.RATIO_4_3 -> AspectRatioMode.Ratio4x3
}

fun AspectRatioMode.toDataAspectRatio(): AspectRatioPreference = when (this) {
    AspectRatioMode.Fit -> AspectRatioPreference.FIT
    AspectRatioMode.Fill -> AspectRatioPreference.FILL
    AspectRatioMode.Stretch -> AspectRatioPreference.STRETCH
    AspectRatioMode.Original -> AspectRatioPreference.ORIGINAL
    AspectRatioMode.Ratio16x9 -> AspectRatioPreference.RATIO_16_9
    AspectRatioMode.Ratio4x3 -> AspectRatioPreference.RATIO_4_3
}

fun DefaultVideoSection.toUiVideoSection(): VideoSectionTab = when (this) {
    DefaultVideoSection.ALL_VIDEOS -> VideoSectionTab.AllVideos
    DefaultVideoSection.FOLDERS -> VideoSectionTab.Folders
    DefaultVideoSection.PLAYLISTS -> VideoSectionTab.Playlists
}

fun VideoSectionTab.toDataDefaultVideoSection(): DefaultVideoSection = when (this) {
    VideoSectionTab.AllVideos -> DefaultVideoSection.ALL_VIDEOS
    VideoSectionTab.Folders -> DefaultVideoSection.FOLDERS
    VideoSectionTab.Playlists -> DefaultVideoSection.PLAYLISTS
}

fun LibraryViewMode.toUiViewMode(): VideoViewMode = when (this) {
    LibraryViewMode.LIST -> VideoViewMode.List
    LibraryViewMode.GRID -> VideoViewMode.Grid
}

fun VideoViewMode.toDataViewMode(): LibraryViewMode = when (this) {
    VideoViewMode.List -> LibraryViewMode.LIST
    VideoViewMode.Grid -> LibraryViewMode.GRID
}

fun VideoSortBy.toUiSortField(): VideoSortField = when (this) {
    VideoSortBy.NAME -> VideoSortField.Title
    VideoSortBy.DATE_ADDED -> VideoSortField.DateAdded
    VideoSortBy.DATE_MODIFIED -> VideoSortField.DateModified
    VideoSortBy.DURATION -> VideoSortField.Duration
    VideoSortBy.SIZE -> VideoSortField.Size
    VideoSortBy.RESOLUTION -> VideoSortField.Resolution
    VideoSortBy.PLAY_COUNT -> VideoSortField.PlayCount
    VideoSortBy.LAST_PLAYED -> VideoSortField.LastPlayed
}

fun VideoSortField.toDataSortBy(): VideoSortBy = when (this) {
    VideoSortField.Title -> VideoSortBy.NAME
    VideoSortField.DateAdded -> VideoSortBy.DATE_ADDED
    VideoSortField.DateModified -> VideoSortBy.DATE_MODIFIED
    VideoSortField.Duration -> VideoSortBy.DURATION
    VideoSortField.Size -> VideoSortBy.SIZE
    VideoSortField.Resolution -> VideoSortBy.RESOLUTION
    VideoSortField.PlayCount -> VideoSortBy.PLAY_COUNT
    VideoSortField.LastPlayed -> VideoSortBy.LAST_PLAYED
}

fun SortOrder.toUiSortDirection(): SortDirection = when (this) {
    SortOrder.ASCENDING -> SortDirection.Ascending
    SortOrder.DESCENDING -> SortDirection.Descending
}

fun SortDirection.toDataSortOrder(): SortOrder = when (this) {
    SortDirection.Ascending -> SortOrder.ASCENDING
    SortDirection.Descending -> SortOrder.DESCENDING
}

fun SubtitleStylePreferences.toUiSubtitleStyle(): SubtitleStyleUi {
    val cleanFontPath = customFontPath.takeIf { it.isNotBlank() }
    val fontDisplayName = cleanFontPath?.let { File(it).nameWithoutExtension }
    return SubtitleStyleUi(
        fontSizeSp = fontSizeSp,
        textColorArgb = textColorArgb.toInt(),
        isBold = isBold,
        customFontPath = cleanFontPath,
        customFontName = fontDisplayName,
        alignment = when (alignment) {
            DataSubtitleAlignment.LEFT -> UiSubtitleAlignment.Start
            DataSubtitleAlignment.CENTER -> UiSubtitleAlignment.Center
            DataSubtitleAlignment.RIGHT -> UiSubtitleAlignment.End
        },
        strokeEnabled = strokeEnabled,
        strokeColorArgb = strokeColorArgb.toInt(),
        strokeWidthDp = strokeWidthDp,
        shadowEnabled = shadowEnabled,
        shadowColorArgb = shadowColorArgb.toInt(),
        backgroundColorArgb = backgroundColorArgb.toInt(),
        backgroundOpacity = backgroundOpacity,
        backgroundCornerRadiusDp = backgroundCornerRadiusDp,
        syncOffsetMs = syncOffsetMs,
        bottomPositionFraction = bottomMarginFraction,
    )
}

fun SubtitleStyleUi.toDataSubtitleStyle(): SubtitleStylePreferences {
    return SubtitleStylePreferences(
        fontSizeSp = fontSizeSp,
        textColorArgb = textColorArgb.toLong() and 0xFFFFFFFFL,
        isBold = isBold,
        customFontPath = customFontPath.orEmpty(),
        alignment = when (alignment) {
            UiSubtitleAlignment.Start -> DataSubtitleAlignment.LEFT
            UiSubtitleAlignment.Center -> DataSubtitleAlignment.CENTER
            UiSubtitleAlignment.End -> DataSubtitleAlignment.RIGHT
        },
        strokeEnabled = strokeEnabled,
        strokeColorArgb = strokeColorArgb.toLong() and 0xFFFFFFFFL,
        strokeWidthDp = strokeWidthDp,
        shadowEnabled = shadowEnabled,
        shadowColorArgb = shadowColorArgb.toLong() and 0xFFFFFFFFL,
        backgroundColorArgb = backgroundColorArgb.toLong() and 0xFFFFFFFFL,
        backgroundOpacity = backgroundOpacity,
        backgroundCornerRadiusDp = backgroundCornerRadiusDp,
        bottomMarginFraction = bottomPositionFraction,
        syncOffsetMs = syncOffsetMs,
    )
}

fun VerticalSwipeAction.toUiVerticalSwipeAction(): VerticalSwipeGestureAction = when (this) {
    VerticalSwipeAction.BRIGHTNESS -> VerticalSwipeGestureAction.Brightness
    VerticalSwipeAction.VOLUME -> VerticalSwipeGestureAction.Volume
    VerticalSwipeAction.NONE -> VerticalSwipeGestureAction.None
}

fun VerticalSwipeGestureAction.toDataVerticalSwipeAction(): VerticalSwipeAction = when (this) {
    VerticalSwipeGestureAction.Brightness -> VerticalSwipeAction.BRIGHTNESS
    VerticalSwipeGestureAction.Volume -> VerticalSwipeAction.VOLUME
    VerticalSwipeGestureAction.None -> VerticalSwipeAction.NONE
}

fun VerticalSwipeAction.toPlayerVerticalSwipeAction(): VerticalSwipeActionMode = when (this) {
    VerticalSwipeAction.BRIGHTNESS -> VerticalSwipeActionMode.BRIGHTNESS
    VerticalSwipeAction.VOLUME -> VerticalSwipeActionMode.VOLUME
    VerticalSwipeAction.NONE -> VerticalSwipeActionMode.NONE
}

fun GesturePreferences.toPlayerGestureConfig(): PlayerGestureConfig {
    val doubleTapMode = when {
        doubleTapPlayPauseEnabled && doubleTapEdgeSeekEnabled -> DoubleTapActionMode.SEEK_AND_PLAY_PAUSE
        doubleTapEdgeSeekEnabled -> DoubleTapActionMode.SEEK
        doubleTapPlayPauseEnabled -> DoubleTapActionMode.PLAY_PAUSE
        else -> DoubleTapActionMode.DISABLED
    }
    return PlayerGestureConfig(
        leftVerticalSwipeAction = leftVerticalSwipeAction.toPlayerVerticalSwipeAction(),
        rightVerticalSwipeAction = rightVerticalSwipeAction.toPlayerVerticalSwipeAction(),
        seekEnabled = horizontalSeekEnabled,
        doubleTapMode = doubleTapMode,
        seekStepSeconds = seekStepSeconds.coerceIn(3, 60),
        longPress2xEnabled = longPress2xSpeedEnabled,
        pinchZoomEnabled = pinchZoomEnabled,
    )
}

fun VideoItem.toUiVideoItem(nowSec: Long = System.currentTimeMillis() / 1000L): VideoItemUi {
    val isRecentAdded = dateAddedSec > 0L && (nowSec - dateAddedSec) in 0L..(3L * 24L * 3600L)
    return VideoItemUi(
        id = mediaStoreId,
        contentUri = contentUri,
        mediaKey = mediaKey,
        filePath = filePath,
        title = title.ifBlank { displayName },
        fileName = displayName,
        folderPath = folderPath,
        folderName = folderName,
        durationMs = durationMs,
        lastPositionMs = lastPositionMs,
        sizeBytes = sizeBytes,
        width = width,
        height = height,
        mimeType = mimeType,
        videoCodec = videoCodec,
        audioCodec = audioCodec,
        bitrateBps = bitrateBps,
        playCount = playCount,
        dateModifiedSec = dateModifiedSec,
        dateAddedSec = dateAddedSec,
        isNew = isRecentAdded && playCount == 0 && lastPositionMs <= 0L,
        thumbnailUri = effectiveThumbnailUri,
        hasCustomCover = hasCustomCover,
    )
}

fun FolderSummary.toUiFolderItem(): FolderItemUi {
    val parent = folderPath.substringBeforeLast('/', "")
    val looksHidden = folderName.startsWith(".")
    return FolderItemUi(
        path = folderPath,
        name = folderName,
        parentPath = parent,
        relativePath = relativePath,
        videoCount = videoCount,
        totalSizeBytes = totalSizeBytes,
        totalDurationMs = totalDurationMs,
        coverVideoUri = coverUri,
        latestModifiedSec = latestModifiedSec,
        isHiddenOrNoMedia = looksHidden,
    )
}

fun PlaylistSummaryRow.toUiPlaylist(): PlaylistUi {
    return PlaylistUi(
        id = playlistId,
        name = name,
        videoCount = videoCount,
        totalDurationMs = totalDurationMs,
        coverVideoUri = coverUri,
        updatedAtMs = updatedAtMs,
    )
}

fun PlayHistoryEntity.toUiRecentPlay(matchedVideo: VideoItemUi?): RecentPlayUi {
    val videoUi = matchedVideo?.copy(lastPositionMs = lastPositionMs) ?: VideoItemUi(
        id = -1L,
        contentUri = contentUri,
        mediaKey = mediaKey,
        title = displayName.substringBeforeLast('.', displayName),
        fileName = displayName,
        folderPath = folderPath,
        folderName = folderPath.substringAfterLast('/'),
        durationMs = durationMs,
        lastPositionMs = lastPositionMs,
        playCount = playCount,
        thumbnailUri = contentUri,
    )
    return RecentPlayUi(
        video = videoUi,
        lastPositionMs = lastPositionMs,
        lastPlayedAtMs = lastPlayedAtMs,
    )
}

fun VaultVideoEntity.toUiVaultVideo(storage: VaultCryptoStorage): VaultVideoUi {
    val thumbFile = storage.resolveThumbnailFile(this)
    val thumbUri = thumbFile?.let { file ->
        Uri.fromFile(file).buildUpon()
            .appendQueryParameter("v", file.lastModified().toString())
            .build()
            .toString()
    }
    return VaultVideoUi(
        id = vaultId,
        displayName = displayName,
        originalRelativePath = originalRelativePath,
        durationMs = durationMs,
        sizeBytes = originalSizeBytes,
        width = width,
        height = height,
        addedAtMs = importedAtMs,
        thumbnailPath = thumbFile?.absolutePath,
        thumbnailUri = thumbUri,
        folderId = folderId,
    )
}

fun VaultFolderEntity.toUiVaultFolder(
    metrics: VaultFolderMetrics?,
    storage: VaultCryptoStorage,
    depth: Int = 0,
): VaultFolderUi {
    val coverThumbPath = metrics?.coverVideo?.let { storage.resolveThumbnailFile(it)?.absolutePath }
    return VaultFolderUi(
        id = folderId,
        name = name,
        parentFolderId = parentFolderId,
        depth = depth,
        directSubFolderCount = metrics?.directSubFolderCount ?: 0,
        totalVideoCount = metrics?.totalVideoCount ?: 0,
        totalSizeBytes = metrics?.totalSizeBytes ?: 0L,
        coverThumbnailPath = coverThumbPath,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
    )
}

fun DlnaDevice.toUiDlnaDevice(connectedUdn: String?): DlnaDeviceUi {
    return DlnaDeviceUi(
        udn = udn,
        friendlyName = friendlyName,
        manufacturer = manufacturer,
        ipAddress = ipAddress,
        isConnected = udn == connectedUdn,
    )
}

fun DlnaCastSessionState.toUiDlnaCastState(): DlnaCastUiState {
    val connectedUdn = connectedDevice?.udn
    val statusText = when {
        isConnecting -> "正在连接电视设备…"
        isConnected && isPlaying -> "正在投屏播放"
        isConnected -> "已连接投屏设备（已暂停）"
        isScanning -> "正在搜索同一 Wi-Fi 下的设备…"
        else -> null
    }
    return DlnaCastUiState(
        isScanning = isScanning,
        devices = discoveredDevices.map { it.toUiDlnaDevice(connectedUdn) },
        connectedDevice = connectedDevice?.toUiDlnaDevice(connectedUdn),
        mediaTitle = mediaTitle,
        isPlaying = isPlaying,
        positionMs = positionMs,
        durationMs = durationMs,
        volume = volume,
        statusMessage = statusText,
        errorMessage = errorMessage,
    )
}

fun PlayerPreferences.toAppSettingsUi(
    context: Context,
    hasVaultPin: Boolean,
    biometricAvailable: Boolean,
    isCheckingUpdate: Boolean = false,
): AppSettingsUi {
    val uiTier = glassTier.toUiGlassTier()
    val autoResolved = if (uiTier == GlassRenderTier.Auto) {
        GlassRenderTier.Auto.resolve(context)
    } else {
        null
    }
    return AppSettingsUi(
        darkMode = darkMode.toUiDarkMode(),
        glassRenderTier = uiTier,
        autoEffectiveTier = autoResolved,
        useTextureViewForGlassHud = !powerSaveSurfaceView,
        defaultDecoder = defaultDecoder.toUiDecoderMode(),
        resumeStrategy = resumePolicy.toUiResumeStrategy(),
        backgroundPlayBehavior = backgroundLeaveBehavior.toUiBackgroundPlayBehavior(),
        autoPlayNext = autoPlayNext,
        rememberSpeed = rememberSpeed,
        rememberBrightness = rememberBrightness,
        rememberAspectRatio = rememberAspectRatio,
        showTopBarClock = showTopBarClock,
        showTopBarBattery = showTopBarBattery,
        showRemainingTime = showRemainingTime,
        leftVerticalSwipeAction = gestures.leftVerticalSwipeAction.toUiVerticalSwipeAction(),
        rightVerticalSwipeAction = gestures.rightVerticalSwipeAction.toUiVerticalSwipeAction(),
        gestureSeekEnabled = gestures.horizontalSeekEnabled,
        gestureDoubleTapEnabled = gestures.doubleTapPlayPauseEnabled,
        doubleTapSideSeekEnabled = gestures.doubleTapEdgeSeekEnabled,
        gestureLongPress2xEnabled = gestures.longPress2xSpeedEnabled,
        gesturePinchZoomEnabled = gestures.pinchZoomEnabled,
        seekStepSeconds = gestures.seekStepSeconds,
        defaultVideoSection = defaultVideoSection.toUiVideoSection(),
        blacklistedFolders = blacklistFolders.sorted(),
        scanHiddenFiles = scanHiddenFiles,
        scanNoMediaFolders = scanNoMediaFolders,
        hasVaultPin = hasVaultPin,
        biometricVaultAvailable = biometricAvailable,
        biometricVaultEnabled = vaultBiometricEnabled,
        autoCheckUpdate = autoCheckUpdate,
        isCheckingUpdate = isCheckingUpdate,
        appVersionName = BuildConfig.VERSION_NAME,
        appVersionCode = BuildConfig.VERSION_CODE,
    )
}

fun VideoItemUi.toPlaybackQueueItem(): PlaybackQueueItem {
    return PlaybackQueueItem(
        id = mediaKey,
        uri = Uri.parse(contentUri),
        title = title.ifBlank { fileName },
        subtitle = folderName,
        thumbnailUri = thumbnailUri?.let(Uri::parse),
        startPositionMs = lastPositionMs,
        videoId = id,
    )
}

fun VaultVideoUi.toVaultPlaybackQueueItem(): PlaybackQueueItem {
    val thumbUri = thumbnailPath?.takeIf { it.isNotBlank() }?.let { Uri.fromFile(File(it)) }
    return PlaybackQueueItem(
        id = id,
        uri = VaultCipherDataSource.buildUri(id),
        title = displayName.substringBeforeLast('.', displayName),
        subtitle = "私密保险箱",
        thumbnailUri = thumbUri,
        startPositionMs = 0L,
        videoId = -1L,
    )
}
