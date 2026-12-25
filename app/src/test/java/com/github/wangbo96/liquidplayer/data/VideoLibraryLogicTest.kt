package com.github.wangbo96.liquidplayer.data

import com.github.wangbo96.liquidplayer.data.media.VideoItem
import com.github.wangbo96.liquidplayer.data.media.VideoLibraryRepository
import com.github.wangbo96.liquidplayer.data.prefs.SortOrder
import com.github.wangbo96.liquidplayer.data.prefs.VideoSortBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 验证视频库核心纯逻辑：黑名单目录过滤、8 维排序、平铺文件夹聚合与树状目录构建。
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
    fun buildFlatFoldersAndDirectoryTreeWorkAccurately() {
        val videos = listOf(
            sampleVideo(
                key = "1",
                displayName = "root.mp4",
                folderPath = "/storage/emulated/0",
                relativePath = "",
                durationMs = 10_000L,
                sizeBytes = 100L
            ),
            sampleVideo(
                key = "2",
                displayName = "movie.mp4",
                folderPath = "/storage/emulated/0/Movies",
                relativePath = "Movies",
                durationMs = 20_000L,
                sizeBytes = 200L
            ),
            sampleVideo(
                key = "3",
                displayName = "ep01.mkv",
                folderPath = "/storage/emulated/0/Movies/Anime",
                relativePath = "Movies/Anime",
                durationMs = 30_000L,
                sizeBytes = 300L
            ),
            sampleVideo(
                key = "4",
                displayName = "cam.mp4",
                folderPath = "/storage/emulated/0/DCIM/Camera",
                relativePath = "DCIM/Camera",
                durationMs = 40_000L,
                sizeBytes = 400L
            )
        )

        val flat = VideoLibraryRepository.buildFlatFolders(videos)
        assertEquals(4, flat.size)

        // 根目录：1 个直属视频 + 2 个顶层子目录（DCIM、Movies）
        val rootLevel = VideoLibraryRepository.buildDirectoryTree(videos, "")
        assertNull(rootLevel.parentTreePath)
        assertEquals(1, rootLevel.directVideos.size)
        assertEquals(listOf("DCIM", "Movies"), rootLevel.childFolders.map { it.folderName })
        assertEquals(2, rootLevel.childFolders.first { it.folderName == "Movies" }.videoCount)

        // Movies 层：1 个直属视频（movie.mp4）+ 1 个子目录（Movies/Anime）
        val moviesLevel = VideoLibraryRepository.buildDirectoryTree(videos, "Movies")
        assertEquals("", moviesLevel.parentTreePath)
        assertEquals(listOf("Root", "Movies"), moviesLevel.breadcrumbs.map { it.label })
        assertEquals(listOf("2"), moviesLevel.directVideos.map { it.mediaKey })
        assertEquals(listOf("Movies/Anime"), moviesLevel.childFolders.map { it.folderPath })
    }
}
