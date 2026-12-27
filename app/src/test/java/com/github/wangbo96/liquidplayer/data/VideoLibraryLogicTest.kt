package com.github.wangbo96.liquidplayer.data

import com.github.wangbo96.liquidplayer.data.db.PlayHistoryEntity
import com.github.wangbo96.liquidplayer.data.media.VideoItem
import com.github.wangbo96.liquidplayer.data.media.VideoLibraryRepository
import com.github.wangbo96.liquidplayer.data.prefs.DefaultVideoSection
import com.github.wangbo96.liquidplayer.data.prefs.LibraryViewMode
import com.github.wangbo96.liquidplayer.data.prefs.PlayerPreferences
import com.github.wangbo96.liquidplayer.data.prefs.SortOrder
import com.github.wangbo96.liquidplayer.data.prefs.VideoSortBy
import com.github.wangbo96.liquidplayer.design.components.computeDragSelectionKeys
import com.github.wangbo96.liquidplayer.design.components.computeEdgeAutoScrollVelocity
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.model.VideoViewMode
import com.github.wangbo96.liquidplayer.ui.extractMediaDocumentVideoId
import com.github.wangbo96.liquidplayer.ui.extractMediaStoreVideoId
import com.github.wangbo96.liquidplayer.ui.extractPrimaryStoragePathFromDocumentId
import com.github.wangbo96.liquidplayer.ui.isEphemeralExternalContentUriString
import com.github.wangbo96.liquidplayer.ui.isSharedStorageFilePath
import com.github.wangbo96.liquidplayer.ui.toDataDefaultVideoSection
import com.github.wangbo96.liquidplayer.ui.toDataViewMode
import com.github.wangbo96.liquidplayer.ui.toUiFolderItem
import com.github.wangbo96.liquidplayer.ui.toUiVideoSection
import com.github.wangbo96.liquidplayer.ui.toUiViewMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 验证视频库核心纯逻辑：黑名单目录过滤、8 维排序、平铺文件夹聚合与视图模式映射。
 */
class VideoLibraryLogicTest {

    private fun sampleVideo(
        key: String,
        displayName: String,
        folderPath: String = "/storage/emulated/0/Movies",
        relativePath: String = "Movies",
        durationMs: Long = 60_000L,
        sizeBytes: Long = 10_000L,
        width: Int = 1920,
        height: Int = 1080,
        dateAddedSec: Long = 100L,
        dateModifiedSec: Long = 100L,
        playCount: Int = 0,
        lastPlayedAtMs: Long = 0L
    ): VideoItem {
        return VideoItem(
            mediaKey = key,
            mediaStoreId = 1L,
            contentUri = "content://media/external/video/media/$key",
            filePath = "$folderPath/$displayName",
            relativePath = relativePath,
            folderPath = folderPath,
            folderName = folderPath.substringAfterLast('/'),
            displayName = displayName,
            title = displayName.substringBeforeLast('.'),
            mimeType = "video/mp4",
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            width = width,
            height = height,
            dateAddedSec = dateAddedSec,
            dateModifiedSec = dateModifiedSec,
            videoCodec = "H.264 (AVC)",
            audioCodec = "AAC",
            bitrateBps = 2_000_000L,
            isHiddenSource = false,
            playCount = playCount,
            lastPlayedAtMs = lastPlayedAtMs
        )
    }

    @Test
    fun blacklistMatchesExactAndSubfolderOnly() {
        val blacklist = setOf("/storage/emulated/0/Secret/")
        assertTrue(VideoLibraryRepository.isPathBlacklisted("/storage/emulated/0/Secret", blacklist))
        assertTrue(VideoLibraryRepository.isPathBlacklisted("/storage/emulated/0/Secret/Sub", blacklist))
        assertTrue(VideoLibraryRepository.isPathBlacklisted("/storage/emulated/0/secret/nested/a", blacklist))
        // 前缀相似但非子目录的路径不应误杀
        assertFalse(VideoLibraryRepository.isPathBlacklisted("/storage/emulated/0/Secret2", blacklist))
        assertFalse(VideoLibraryRepository.isPathBlacklisted("/storage/emulated/0/Movies", blacklist))
    }

    @Test
    fun sortVideosCoversAllEightDimensions() {
        val v1 = sampleVideo(
            key = "1",
            displayName = "beta.mp4",
            durationMs = 300_000L,
            sizeBytes = 500L,
            width = 3840,
            height = 2160,
            dateAddedSec = 200L,
            dateModifiedSec = 300L,
            playCount = 1,
            lastPlayedAtMs = 5000L
        )
        val v2 = sampleVideo(
            key = "2",
            displayName = "Alpha.mkv",
            durationMs = 100_000L,
            sizeBytes = 900L,
            width = 1280,
            height = 720,
            dateAddedSec = 300L,
            dateModifiedSec = 100L,
            playCount = 5,
            lastPlayedAtMs = 1000L
        )
        val v3 = sampleVideo(
            key = "3",
            displayName = "gamma.webm",
            durationMs = 200_000L,
            sizeBytes = 700L,
            width = 1920,
            height = 1080,
            dateAddedSec = 100L,
            dateModifiedSec = 200L,
            playCount = 3,
            lastPlayedAtMs = 9000L
        )
        val list = listOf(v1, v2, v3)

        assertEquals(
            listOf("2", "1", "3"),
            VideoLibraryRepository.sortVideos(list, VideoSortBy.NAME, SortOrder.ASCENDING).map { it.mediaKey }
        )
        assertEquals(
            listOf("2", "1", "3"),
            VideoLibraryRepository.sortVideos(list, VideoSortBy.DATE_ADDED, SortOrder.DESCENDING).map { it.mediaKey }
        )
        assertEquals(
            listOf("1", "3", "2"),
            VideoLibraryRepository.sortVideos(list, VideoSortBy.DATE_MODIFIED, SortOrder.DESCENDING).map { it.mediaKey }
        )
        assertEquals(
            listOf("1", "3", "2"),
            VideoLibraryRepository.sortVideos(list, VideoSortBy.DURATION, SortOrder.DESCENDING).map { it.mediaKey }
        )
        assertEquals(
            listOf("2", "3", "1"),
            VideoLibraryRepository.sortVideos(list, VideoSortBy.SIZE, SortOrder.DESCENDING).map { it.mediaKey }
        )
        assertEquals(
            listOf("1", "3", "2"),
            VideoLibraryRepository.sortVideos(list, VideoSortBy.RESOLUTION, SortOrder.DESCENDING).map { it.mediaKey }
        )
        assertEquals(
            listOf("2", "3", "1"),
            VideoLibraryRepository.sortVideos(list, VideoSortBy.PLAY_COUNT, SortOrder.DESCENDING).map { it.mediaKey }
        )
        assertEquals(
            listOf("3", "1", "2"),
            VideoLibraryRepository.sortVideos(list, VideoSortBy.LAST_PLAYED, SortOrder.DESCENDING).map { it.mediaKey }
        )
    }

    @Test
    fun buildFlatFoldersAggregatesVideosAndRelativePathsAccurately() {
        val videos = listOf(
            sampleVideo(
                key = "1",
                displayName = "root.mp4",
                folderPath = "/storage/emulated/0",
                relativePath = "",
                durationMs = 10_000L,
                sizeBytes = 100L,
                dateModifiedSec = 100L
            ),
            sampleVideo(
                key = "2",
                displayName = "movie.mp4",
                folderPath = "/storage/emulated/0/Movies",
                relativePath = "Movies",
                durationMs = 20_000L,
                sizeBytes = 200L,
                dateModifiedSec = 200L
            ),
            sampleVideo(
                key = "3",
                displayName = "ep01.mkv",
                folderPath = "/storage/emulated/0/Movies/Anime",
                relativePath = "Movies/Anime",
                durationMs = 30_000L,
                sizeBytes = 300L,
                dateModifiedSec = 300L
            ),
            sampleVideo(
                key = "4",
                displayName = "ep02.mkv",
                folderPath = "/storage/emulated/0/Movies/Anime",
                relativePath = "Movies/Anime",
                durationMs = 45_000L,
                sizeBytes = 500L,
                dateModifiedSec = 500L
            ),
            sampleVideo(
                key = "5",
                displayName = "cam.mp4",
                folderPath = "/storage/emulated/0/DCIM/Camera",
                relativePath = "DCIM/Camera",
                durationMs = 40_000L,
                sizeBytes = 400L,
                dateModifiedSec = 400L
            )
        )

        val flat = VideoLibraryRepository.buildFlatFolders(videos)
        assertEquals(4, flat.size)
        assertEquals(listOf("0", "Anime", "Camera", "Movies"), flat.map { it.folderName })

        val flatAnime = flat.first { it.folderName == "Anime" }
        assertEquals("Movies/Anime", flatAnime.relativePath)
        assertEquals(2, flatAnime.videoCount)
        assertEquals(75_000L, flatAnime.totalDurationMs)
        assertEquals(800L, flatAnime.totalSizeBytes)
        assertEquals("content://media/external/video/media/4", flatAnime.coverUri)
        assertEquals("Movies/Anime", flatAnime.toUiFolderItem().relativePath)
    }

    @Test
    fun libraryViewModeOnlyHasListAndGridWithCleanRoundTrip() {
        assertEquals(listOf(LibraryViewMode.LIST, LibraryViewMode.GRID), LibraryViewMode.entries)
        assertEquals(listOf(VideoViewMode.List, VideoViewMode.Grid), VideoViewMode.entries)
        for (mode in VideoViewMode.entries) {
            assertEquals(mode, mode.toDataViewMode().toUiViewMode())
        }
    }

    @Test
    fun dragSelectionComputesForwardReverseBacktrackAndDeselectRangesAccurately() {
        val keys = listOf("v0", "v1", "v2", "v3", "v4", "v5")
        val initial = setOf("v0")

        // 向下滑选 1..4，保留初始已选的 v0
        val forward = computeDragSelectionKeys(
            orderedKeys = keys,
            initialSelectedKeys = initial,
            anchorIndex = 1,
            currentIndex = 4,
            selectRange = true,
        )
        assertEquals(setOf("v0", "v1", "v2", "v3", "v4"), forward)

        // 手指不松手回滑至 2，3 与 4 自动撤销选中
        val backtrack = computeDragSelectionKeys(
            orderedKeys = keys,
            initialSelectedKeys = initial,
            anchorIndex = 1,
            currentIndex = 2,
            selectRange = true,
        )
        assertEquals(setOf("v0", "v1", "v2"), backtrack)

        // 从已选项 4 向上反向拖动取消选中 4..2，保留 v0、v1 与 v5
        val deselect = computeDragSelectionKeys(
            orderedKeys = keys,
            initialSelectedKeys = setOf("v0", "v1", "v2", "v3", "v4", "v5"),
            anchorIndex = 4,
            currentIndex = 2,
            selectRange = false,
        )
        assertEquals(setOf("v0", "v1", "v5"), deselect)
    }

    @Test
    fun edgeAutoScrollVelocityRampsNearTopAndBottomOnly() {
        val viewport = 1000f
        // 中间安全区不自动滚动
        assertEquals(0f, computeEdgeAutoScrollVelocity(500f, viewport, 150f, 150f, 200f, 800f), 0.01f)
        // 靠近顶部向上滚动（负值）且越近越快
        val topGentle = computeEdgeAutoScrollVelocity(120f, viewport, 150f, 150f, 200f, 800f)
        val topEdge = computeEdgeAutoScrollVelocity(0f, viewport, 150f, 150f, 200f, 800f)
        assertTrue(topGentle < 0f)
        assertTrue(topEdge < topGentle)
        assertEquals(-800f, topEdge, 0.01f)
        // 靠近底部向下滚动（正值）且越近越快
        val bottomGentle = computeEdgeAutoScrollVelocity(880f, viewport, 150f, 150f, 200f, 800f)
        val bottomEdge = computeEdgeAutoScrollVelocity(1000f, viewport, 150f, 150f, 200f, 800f)
        assertTrue(bottomGentle > 0f)
        assertTrue(bottomEdge > bottomGentle)
        assertEquals(800f, bottomEdge, 0.01f)
    }

    @Test
    fun defaultVideoSectionRoundTripMatchesAllModules() {
        assertEquals(DefaultVideoSection.ALL_VIDEOS, PlayerPreferences().defaultVideoSection)
        assertEquals(VideoSectionTab.AllVideos, DefaultVideoSection.ALL_VIDEOS.toUiVideoSection())
        assertEquals(VideoSectionTab.Folders, DefaultVideoSection.FOLDERS.toUiVideoSection())
        assertEquals(VideoSectionTab.Playlists, DefaultVideoSection.PLAYLISTS.toUiVideoSection())

        for (tab in VideoSectionTab.entries) {
            assertEquals(tab, tab.toDataDefaultVideoSection().toUiVideoSection())
        }
    }

    @Test
    fun externalUriHelpersClassifyMediaStoreLocalAndEphemeralUrisAccurately() {
        assertEquals(12345L, extractMediaStoreVideoId("content://media/external/video/media/12345"))
        assertEquals(98765L, extractMediaStoreVideoId("content://media/external_primary/video/media/98765?foo=1"))
        assertNull(extractMediaStoreVideoId("content://com.tencent.mm.external.fileprovider/external/video.mp4"))
        assertNull(extractMediaStoreVideoId("content://media/external/images/media/100"))

        assertEquals(42L, extractMediaDocumentVideoId("video:42"))
        assertNull(extractMediaDocumentVideoId("image:42"))
        assertNull(extractMediaDocumentVideoId("video:abc"))

        assertEquals(
            "/storage/emulated/0/Download/clip.mp4",
            extractPrimaryStoragePathFromDocumentId("primary:Download/clip.mp4", "/storage/emulated/0"),
        )
        assertNull(extractPrimaryStoragePathFromDocumentId("home:Download/clip.mp4", "/storage/emulated/0"))

        assertTrue(isSharedStorageFilePath("/storage/emulated/0/Movies/demo.mp4"))
        assertFalse(isSharedStorageFilePath("/data/user/0/com.example/cache/temp.mp4"))
        assertFalse(isSharedStorageFilePath("/storage/emulated/0/Android/data/com.example/cache/temp.mp4"))
        assertFalse(isSharedStorageFilePath("/storage/emulated/0/.LiquidPlayer/.privateFolder/secret.mp4"))

        val persisted = setOf("content://com.android.externalstorage.documents/document/primary%3AMovies%2Fdemo.mp4")
        assertTrue(
            isEphemeralExternalContentUriString(
                "content://com.tencent.mm.external.fileprovider/external/clip.mp4",
                persisted,
            )
        )
        assertFalse(
            isEphemeralExternalContentUriString(
                "content://media/external/video/media/12345",
                persisted,
            )
        )
        assertFalse(
            isEphemeralExternalContentUriString(
                "content://com.android.externalstorage.documents/document/primary%3AMovies%2Fdemo.mp4",
                persisted,
            )
        )
        assertFalse(
            isEphemeralExternalContentUriString(
                "file:///storage/emulated/0/Movies/demo.mp4",
                persisted,
            )
        )
    }

    @Test
    fun filterRecentPlaysExcludesEphemeralExternalBlacklistedAndMissingEntries() {
        val visibleLocalKey = "content://media/external/video/media/10"
        val hiddenOrDeletedLocalKey = "content://media/external/video/media/20"
        val blacklistedLocalKey = "content://media/external/video/media/30"
        val ephemeralExternalUri = "content://com.tencent.mm.external.fileprovider/external/tmp.mp4"
        val persistedExternalUri = "content://com.example.docprovider/document/77"

        val histories = listOf(
            PlayHistoryEntity(
                mediaKey = ephemeralExternalUri,
                contentUri = ephemeralExternalUri,
                displayName = "tmp.mp4",
                lastPlayedAtMs = 5000L,
            ),
            PlayHistoryEntity(
                mediaKey = visibleLocalKey,
                contentUri = visibleLocalKey,
                displayName = "movie.mp4",
                folderPath = "/storage/emulated/0/Movies",
                lastPlayedAtMs = 4000L,
            ),
            PlayHistoryEntity(
                mediaKey = blacklistedLocalKey,
                contentUri = blacklistedLocalKey,
                displayName = "blocked.mp4",
                folderPath = "/storage/emulated/0/Secret/Sub",
                lastPlayedAtMs = 3000L,
            ),
            PlayHistoryEntity(
                mediaKey = hiddenOrDeletedLocalKey,
                contentUri = hiddenOrDeletedLocalKey,
                displayName = "deleted.mp4",
                folderPath = "/storage/emulated/0/Movies",
                lastPlayedAtMs = 2000L,
            ),
            PlayHistoryEntity(
                mediaKey = persistedExternalUri,
                contentUri = persistedExternalUri,
                displayName = "persisted.mkv",
                lastPlayedAtMs = 1000L,
            ),
        )

        val filtered = VideoLibraryRepository.filterRecentPlaysForDisplay(
            histories = histories,
            visibleMediaKeys = setOf(visibleLocalKey, blacklistedLocalKey),
            blacklistFolders = setOf("/storage/emulated/0/Secret"),
            persistedReadUris = setOf(persistedExternalUri),
            limit = 20,
        )

        assertEquals(
            listOf(visibleLocalKey, persistedExternalUri),
            filtered.map { it.mediaKey },
        )
    }
}
