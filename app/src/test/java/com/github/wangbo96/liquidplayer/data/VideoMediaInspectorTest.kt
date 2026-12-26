package com.github.wangbo96.liquidplayer.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 智能预览封面时间点计算、暗帧检测与 FFmpeg 编码名映射单元测试。
 */
class VideoMediaInspectorTest {

    @Test
    fun `computePreviewFramePositionsMs 正确计算未知时长、短视频、常规视频与超长视频候选时间点`() {
        // 未知时长：跳过第 0 帧，先试 1s 再回退 0ms
        assertEquals(listOf(1_000L, 0L), VideoMediaInspector.computePreviewFramePositionsMs(0L))

        // 短视频（1.5s）：取 1/3 处 500ms，回退 0ms
        assertEquals(listOf(500L, 0L), VideoMediaInspector.computePreviewFramePositionsMs(1_500L))

        // 常规视频（100s）：12% = 12s，28% = 28s，45% = 45s
        assertEquals(
            listOf(12_000L, 28_000L, 45_000L),
            VideoMediaInspector.computePreviewFramePositionsMs(100_000L),
        )

        // 超长电影（2 小时 = 7_200_000ms）：首帧上限钳制在 60s
        val moviePositions = VideoMediaInspector.computePreviewFramePositionsMs(7_200_000L)
        assertEquals(60_000L, moviePositions.first())
        assertTrue(moviePositions.size == 3)
        assertTrue(moviePositions[1] > moviePositions[0] && moviePositions[2] > moviePositions[1])
    }

    @Test
    fun `toFfmpegFramePositionUs 正确转换毫秒至微秒并保留负值哨兵`() {
        assertEquals(-1L, VideoMediaInspector.toFfmpegFramePositionUs(-1L))
        assertEquals(0L, VideoMediaInspector.toFfmpegFramePositionUs(0L))
        assertEquals(12_000_000L, VideoMediaInspector.toFfmpegFramePositionUs(12_000L))
        assertEquals(60_000_000L, VideoMediaInspector.toFfmpegFramePositionUs(60_000L))
    }

    @Test
    fun `isDarkOrFlatLuma 正确识别纯黑与暗淡纯色帧并放行正常画面`() {
        // 纯黑帧
        val blackPixels = IntArray(144) { 0xFF000000.toInt() }
        val (blackMean, blackStd) = VideoMediaInspector.analyzeFrameLuma(blackPixels)
        assertTrue(VideoMediaInspector.isDarkOrFlatLuma(blackMean, blackStd))

        // 暗灰纯色淡入帧（RGB = 35, 35, 35）
        val darkFlatPixels = IntArray(144) { 0xFF232323.toInt() }
        val (flatMean, flatStd) = VideoMediaInspector.analyzeFrameLuma(darkFlatPixels)
        assertTrue(VideoMediaInspector.isDarkOrFlatLuma(flatMean, flatStd))

        // 硬件解码异常产生的纯暗绿帧（实机复现 RGB = 0, 77, 0，亮度 45.2、标准差 0）
        val greenFlatPixels = IntArray(144) { 0xFF004D00.toInt() }
        val (greenMean, greenStd) = VideoMediaInspector.analyzeFrameLuma(greenFlatPixels)
        assertTrue(VideoMediaInspector.isDarkOrFlatLuma(greenMean, greenStd))

        // 异常纯白闪帧
        val whiteFlatPixels = IntArray(144) { 0xFFFFFFFF.toInt() }
        val (whiteMean, whiteStd) = VideoMediaInspector.analyzeFrameLuma(whiteFlatPixels)
        assertTrue(VideoMediaInspector.isDarkOrFlatLuma(whiteMean, whiteStd))

        // 正常对比度明暗分布画面
        val richPixels = IntArray(144) { idx ->
            if (idx % 2 == 0) 0xFF202020.toInt() else 0xFFD0D0D0.toInt()
        }
        val (richMean, richStd) = VideoMediaInspector.analyzeFrameLuma(richPixels)
        assertFalse(VideoMediaInspector.isDarkOrFlatLuma(richMean, richStd))
    }

    @Test
    fun `formatFfmpegCodecName 友好映射常见音视频编码`() {
        assertEquals("H.264 (AVC)", VideoMediaInspector.formatFfmpegCodecName("h264"))
        assertEquals("H.265 (HEVC)", VideoMediaInspector.formatFfmpegCodecName("HEVC"))
        assertEquals("MPEG-4", VideoMediaInspector.formatFfmpegCodecName("xvid"))
        assertEquals("AC-3 (Dolby)", VideoMediaInspector.formatFfmpegCodecName("ac3"))
        assertEquals("MP3", VideoMediaInspector.formatFfmpegCodecName("mp3float"))
        assertEquals("WMA", VideoMediaInspector.formatFfmpegCodecName("wmav2"))
        assertEquals("", VideoMediaInspector.formatFfmpegCodecName("  "))
    }

    @Test
    fun `Media3PreviewFrameExtractor 正确等比缩放并转换 YUV420 平面与半平面像素`() {
        assertEquals(512 to 288, Media3PreviewFrameExtractor.computeTargetSize(1920, 1080, 512))
        assertEquals(320 to 240, Media3PreviewFrameExtractor.computeTargetSize(320, 240, 512))

        // 4x2 纯白（限幅 Y=235, U=128, V=128），测试 planar I420
        val yWhite = ByteArray(8) { 235.toByte() }
        val uvNeutral = ByteArray(2) { 128.toByte() }
        val whitePixels = Media3PreviewFrameExtractor.yuv420ToScaledArgb(
            yBytes = yWhite,
            uBytes = uvNeutral,
            vBytes = uvNeutral,
            yRowStride = 4,
            yPixelStride = 1,
            uvRowStride = 2,
            uvPixelStride = 1,
            cropLeft = 0,
            cropTop = 0,
            cropWidth = 4,
            cropHeight = 2,
            dstWidth = 2,
            dstHeight = 1,
        )
        assertEquals(2, whitePixels.size)
        for (px in whitePixels) {
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            assertTrue("expected near white RGB, got ($r,$g,$b)", r >= 250 && g >= 250 && b >= 250)
        }

        // 测试带 stride 偏移与 semi-planar UV（pixelStride=2）的纯黑帧（Y=16, U=128, V=128）
        val yBlack = ByteArray(16) { 16.toByte() }
        val uvSemi = ByteArray(4) { 128.toByte() }
        val blackPixels = Media3PreviewFrameExtractor.yuv420ToScaledArgb(
            yBytes = yBlack,
            uBytes = uvSemi,
            vBytes = uvSemi,
            yRowStride = 8,
            yPixelStride = 1,
            uvRowStride = 4,
            uvPixelStride = 2,
            cropLeft = 0,
            cropTop = 0,
            cropWidth = 4,
            cropHeight = 2,
            dstWidth = 2,
            dstHeight = 2,
        )
        assertEquals(4, blackPixels.size)
        for (px in blackPixels) {
            assertEquals(0xFF000000.toInt(), px)
        }

        // 测试色度通道顺序（防止 U/V 颠倒）：BT.601 限幅纯红 Y=82, U=90, V=240
        val redPixels = Media3PreviewFrameExtractor.yuv420ToScaledArgb(
            yBytes = ByteArray(4) { 82.toByte() },
            uBytes = ByteArray(1) { 90.toByte() },
            vBytes = ByteArray(1) { 240.toByte() },
            yRowStride = 2,
            yPixelStride = 1,
            uvRowStride = 1,
            uvPixelStride = 1,
            cropLeft = 0,
            cropTop = 0,
            cropWidth = 2,
            cropHeight = 2,
            dstWidth = 1,
            dstHeight = 1,
        )
        val redPx = redPixels.single()
        val redR = (redPx ushr 16) and 0xFF
        val redG = (redPx ushr 8) and 0xFF
        val redB = redPx and 0xFF
        assertTrue("expected pure red, got ($redR,$redG,$redB)", redR >= 245 && redG <= 10 && redB <= 10)
    }

    @Test
    fun `clampCoverPositionMs 正确钳制手动选帧时间点并预留安全尾部`() {
        assertEquals(0L, VideoMediaInspector.clampCoverPositionMs(-500L, 10_000L))
        assertEquals(5_000L, VideoMediaInspector.clampCoverPositionMs(5_000L, 10_000L))
        assertEquals(9_880L, VideoMediaInspector.clampCoverPositionMs(10_000L, 10_000L))
        assertEquals(9_880L, VideoMediaInspector.clampCoverPositionMs(15_000L, 10_000L))
        assertEquals(200L, VideoMediaInspector.clampCoverPositionMs(500L, 200L))
        assertEquals(3_000L, VideoMediaInspector.clampCoverPositionMs(3_000L, 0L))
    }

    @Test
    fun `buildCustomCoverFileName 生成稳定且不含特殊路径字符的 jpg 文件名`() {
        val nameA1 = VideoMediaInspector.buildCustomCoverFileName("content://media/external/video/media/42")
        val nameA2 = VideoMediaInspector.buildCustomCoverFileName("content://media/external/video/media/42")
        val nameB = VideoMediaInspector.buildCustomCoverFileName("/storage/emulated/0/Movies/a/b.mp4")

        assertEquals(nameA1, nameA2)
        assertTrue(nameA1 != nameB)
        assertTrue(nameA1.endsWith(".jpg"))
        assertEquals(36, nameA1.length)
        assertFalse(nameA1.contains('/') || nameA1.contains('\\') || nameA1.contains(".."))
    }
}
