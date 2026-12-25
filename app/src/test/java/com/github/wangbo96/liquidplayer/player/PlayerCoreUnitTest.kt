package com.github.wangbo96.liquidplayer.player

import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.model.AspectRatioMode
import com.github.wangbo96.liquidplayer.design.model.PlayerGestureHintUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

/**
 * 播放器纯状态机、字幕解析、音效频段插值与截图命名的本地 JVM 单元测试。
 */
class PlayerCoreUnitTest {

    @Test
    fun `SRT 字幕解析支持标准时间戳与 HTML 标签清洗`() {
        val srt = """
            1
            00:00:01,500 --> 00:00:04,250
            <i>第一行台词</i>
            {\an8}第二行 &amp; 测试

            2
            00:00:05,000 --> 00:00:08,000
            <b>第二句台词</b>
        """.trimIndent()

        val cues = SubtitleParser.parseSrt(srt)
        assertEquals(2, cues.size)
        assertEquals(1500L, cues[0].startMs)
        assertEquals(4250L, cues[0].endMs)
        assertEquals("第一行台词\n第二行 & 测试", cues[0].text)
        assertEquals(5000L, cues[1].startMs)
        assertEquals("第二句台词", cues[1].text)
    }

    @Test
    fun `VTT 字幕解析自动跳过 NOTE 与 STYLE 块并忽略排版尾巴`() {
        val vtt = """
            WEBVTT

            NOTE
            这是注释内容不应被解析

            STYLE
            ::cue { color: white; }

            cue-1
            00:01.200 --> 00:03.500 align:middle line:90%
            <v 旁白>欢迎观看

            01:02:03.400 --> 01:02:05.900
            完整小时时间戳
        """.trimIndent()

        val cues = SubtitleParser.parseVtt(vtt)
        assertEquals(2, cues.size)
        assertEquals(1200L, cues[0].startMs)
        assertEquals(3500L, cues[0].endMs)
        assertEquals("欢迎观看", cues[0].text)
        assertEquals(3_723_400L, cues[1].startMs)
        assertEquals(3_725_900L, cues[1].endMs)
    }

    @Test
    fun `ASS 字幕解析正确清洗特效标签、保留文本逗号并跳过矢量绘图`() {
        val ass = """
            [Script Info]
            Title: Demo

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:10.50,0:00:14.00,Default,,0,0,0,,{\pos(320,400)}你好，世界\NHello, World
            Dialogue: 0,0:00:15.00,0:00:16.00,Draw,,0,0,0,,{\p1}m 0 0 l 100 0 100 100{\p0}
        """.trimIndent()

        val cues = SubtitleParser.parseAss(ass)
        assertEquals(1, cues.size)
        assertEquals(10_500L, cues[0].startMs)
        assertEquals(14_000L, cues[0].endMs)
        assertEquals("你好，世界\nHello, World", cues[0].text)
    }

    @Test
    fun `外挂字幕编码识别支持 GB18030 与 UTF-8 BOM`() {
        val chineseText = "1\n00:00:01,000 --> 00:00:03,000\n中文字幕编码测试\n"
        val gbkBytes = chineseText.toByteArray(Charset.forName("GB18030"))
        assertEquals(chineseText, SubtitleParser.decodeSubtitleBytes(gbkBytes))

        val bomBytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            chineseText.toByteArray(Charsets.UTF_8)
        assertEquals(chineseText, SubtitleParser.decodeSubtitleBytes(bomBytes))
    }

    @Test
    fun `字幕重叠双语条目与时间轴偏移检索准确`() {
        val cues = listOf(
            SubtitleCue(1000L, 4000L, "中文字幕"),
            SubtitleCue(1500L, 3500L, "English Subtitle"),
            SubtitleCue(5000L, 7000L, "下一句"),
        )
        val maxDuration = 3000L

        // 正偏移 +500ms：在视频 2000ms 时对应字幕原时间轴 1500ms，双语同时生效
        val offsetMs = 500L
        val effectiveAt2000 = 2000L - offsetMs
        val active = SubtitleParser.findActiveCues(cues, effectiveAt2000, maxDuration)
        assertEquals(listOf("中文字幕", "English Subtitle"), active.map { it.text })

        // 视频 1200ms 时有效时间 700ms，尚未开始
        assertTrue(SubtitleParser.findActiveCues(cues, 1200L - offsetMs, maxDuration).isEmpty())
    }

    @Test
    fun `手势状态机正确处理左滑亮度、右滑音量、横滑快进提交与防误触锁屏`() {
        val controller = PlayerGestureController(
            PlayerGestureConfig(
                brightnessEnabled = true,
                volumeEnabled = true,
                seekEnabled = true,
                doubleTapMode = DoubleTapActionMode.SEEK_AND_PLAY_PAUSE,
                seekStepSeconds = 15,
                longPress2xEnabled = true,
                pinchZoomEnabled = true,
                edgeExclusionPx = 40f,
            )
        )

        var lastBrightness = 0.5f
        var lastVolumeIndex = 7
        var committedSeekMs = -1L
        var seekByDeltaMs = 0L
        var playPauseToggled = 0
        var longPressSpeed = 1.0f

        val callbacks = object : PlayerGestureCallbacks {
            override fun onSingleTap() = Unit
            override fun onTogglePlayPause() {
                playPauseToggled++
            }
            override fun onSeekTo(positionMs: Long) {
                committedSeekMs = positionMs
            }
            override fun onSeekBy(deltaMs: Long) {
                seekByDeltaMs += deltaMs
            }
            override fun onBrightnessChange(brightness: Float) {
                lastBrightness = brightness
            }
            override fun onVolumeChange(volumeFraction: Float, volumeIndex: Int, maxVolume: Int) {
                lastVolumeIndex = volumeIndex
            }
            override fun onLongPressSpeedStart(speed: Float) {
                longPressSpeed = speed
            }
            override fun onLongPressSpeedEnd() {
                longPressSpeed = 1.0f
            }
            override fun getCurrentPositionMs(): Long = 60_000L
            override fun getDurationMs(): Long = 300_000L
            override fun getCurrentBrightness(): Float = lastBrightness
            override fun getCurrentVolume(): Pair<Int, Int> = lastVolumeIndex to 15
        }

        // 1. 左侧上滑调亮度
        controller.onDragStart(startX = 200f, startY = 500f, viewportHeight = 1000f, callbacks = callbacks)
        controller.onDragUpdate(deltaX = 0f, deltaY = -130f, viewportWidth = 1000f, viewportHeight = 1000f, touchSlopPx = 12f, callbacks = callbacks)
        assertTrue(controller.state.value.indicator is GestureIndicator.Brightness)
        assertTrue(lastBrightness > 0.5f)
        controller.onDragEnd(commitSeek = true, callbacks = callbacks)

        // 2. 右侧下滑调音量
        controller.onDragStart(startX = 800f, startY = 500f, viewportHeight = 1000f, callbacks = callbacks)
        controller.onDragUpdate(deltaX = 0f, deltaY = 130f, viewportWidth = 1000f, viewportHeight = 1000f, touchSlopPx = 12f, callbacks = callbacks)
        assertTrue(controller.state.value.indicator is GestureIndicator.Volume)
        assertTrue(lastVolumeIndex < 7)
        controller.onDragEnd(commitSeek = true, callbacks = callbacks)

        // 3. 横滑快进预览并在松手时提交
        controller.onDragStart(startX = 500f, startY = 500f, viewportHeight = 1000f, callbacks = callbacks)
        controller.onDragUpdate(deltaX = 100f, deltaY = 4f, viewportWidth = 1000f, viewportHeight = 1000f, touchSlopPx = 12f, callbacks = callbacks)
        val preview = controller.state.value.indicator as GestureIndicator.SeekPreview
        assertEquals(78_000L, preview.targetPositionMs)
        assertEquals(-1L, committedSeekMs)
        controller.onDragEnd(commitSeek = true, callbacks = callbacks)
        assertEquals(78_000L, committedSeekMs)

        // 4. 双击左中右分区
        controller.onDoubleTap(tapX = 100f, viewportWidth = 1000f, callbacks = callbacks)
        assertEquals(-15_000L, seekByDeltaMs)
        controller.onDoubleTap(tapX = 900f, viewportWidth = 1000f, callbacks = callbacks)
        assertEquals(0L, seekByDeltaMs)
        controller.onDoubleTap(tapX = 500f, viewportWidth = 1000f, callbacks = callbacks)
        assertEquals(1, playPauseToggled)

        // 5. 长按 2x 倍速开始与松手恢复
        controller.onLongPressStart(callbacks)
        assertEquals(2.0f, longPressSpeed, 0.001f)
        assertTrue(controller.state.value.isLongPressSpeedActive)
        controller.onLongPressEnd(callbacks)
        assertEquals(1.0f, longPressSpeed, 0.001f)
        assertFalse(controller.state.value.isLongPressSpeedActive)

        // 6. 双指缩放限幅（0.5x - 4.0x）与缩小时自动归零平移
        controller.onPinchZoomAndPan(zoomFactor = 2.0f, panX = 120f, panY = -80f, viewportWidth = 1000f, viewportHeight = 600f)
        assertEquals(2.0f, controller.state.value.transform.scale, 0.001f)
        assertEquals(120f, controller.state.value.transform.translationX, 0.01f)
        controller.onPinchZoomAndPan(zoomFactor = 0.4f, panX = 50f, panY = 50f, viewportWidth = 1000f, viewportHeight = 600f)
        assertEquals(0.8f, controller.state.value.transform.scale, 0.001f)
        assertEquals(0f, controller.state.value.transform.translationX, 0.01f)

        // 7. 锁屏后屏蔽一切调节手势，单击仅给出解锁提示
        controller.setLocked(true)
        controller.onSingleTap(callbacks)
        assertEquals(GestureIndicator.ScreenLockedHint, controller.state.value.indicator)
        controller.onLongPressStart(callbacks)
        assertEquals(1.0f, longPressSpeed, 0.001f)
    }

    @Test
    fun `横向滑动快进退松手时先提交目标进度再清除预览提示避免进度条回弹`() {
        val controller = PlayerGestureController(PlayerGestureConfig(seekEnabled = true))
        var indicatorDuringSeekCallback: GestureIndicator? = null
        var committedPositionMs = -1L

        val callbacks = object : PlayerGestureCallbacks {
            override fun onSingleTap() = Unit
            override fun onTogglePlayPause() = Unit
            override fun onSeekTo(positionMs: Long) {
                committedPositionMs = positionMs
                indicatorDuringSeekCallback = controller.state.value.indicator
            }
            override fun onSeekBy(deltaMs: Long) = Unit
            override fun onBrightnessChange(brightness: Float) = Unit
            override fun onVolumeChange(volumeFraction: Float, volumeIndex: Int, maxVolume: Int) = Unit
            override fun onLongPressSpeedStart(speed: Float) = Unit
            override fun onLongPressSpeedEnd() = Unit
            override fun getCurrentPositionMs(): Long = 30_000L
            override fun getDurationMs(): Long = 120_000L
            override fun getCurrentBrightness(): Float = 0.5f
            override fun getCurrentVolume(): Pair<Int, Int> = 5 to 15
        }

        controller.onDragStart(startX = 200f, startY = 400f, viewportHeight = 1000f, callbacks = callbacks)
        controller.onDragUpdate(
            deltaX = 250f,
            deltaY = 0f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            touchSlopPx = 12f,
            callbacks = callbacks,
        )

        val seekHint = controller.state.value.indicator.toPlayerGestureHintUi() as PlayerGestureHintUi.SeekDelta
        assertEquals(60_000L, seekHint.targetPositionMs)
        assertEquals(120_000L, seekHint.durationMs)
        assertEquals(30_000L, seekHint.deltaMs)

        controller.onDragEnd(commitSeek = true, callbacks = callbacks)
        assertEquals(60_000L, committedPositionMs)
        assertTrue(indicatorDuringSeekCallback is GestureIndicator.SeekPreview)
        assertEquals(GestureIndicator.None, controller.state.value.indicator)
    }

    @Test
    fun `横向滑动快进退在拖动过程中实时触发画面预览并在松手或取消时正确收尾`() {
        val controller = PlayerGestureController(PlayerGestureConfig(seekEnabled = true))
        var scrubStartCount = 0
        val scrubUpdates = mutableListOf<Long>()
        var scrubEndResult: Pair<Long, Boolean>? = null

        val callbacks = object : PlayerGestureCallbacks {
            override fun onSingleTap() = Unit
            override fun onTogglePlayPause() = Unit
            override fun onSeekTo(positionMs: Long) = Unit
            override fun onSeekBy(deltaMs: Long) = Unit
            override fun onBrightnessChange(brightness: Float) = Unit
            override fun onVolumeChange(volumeFraction: Float, volumeIndex: Int, maxVolume: Int) = Unit
            override fun onLongPressSpeedStart(speed: Float) = Unit
            override fun onLongPressSpeedEnd() = Unit
            override fun getCurrentPositionMs(): Long = 40_000L
            override fun getDurationMs(): Long = 200_000L
            override fun getCurrentBrightness(): Float = 0.5f
            override fun getCurrentVolume(): Pair<Int, Int> = 5 to 15

            override fun onSeekScrubStart() {
                scrubStartCount++
            }

            override fun onSeekScrubUpdate(positionMs: Long) {
                scrubUpdates.add(positionMs)
            }

            override fun onSeekScrubEnd(positionMs: Long, commit: Boolean) {
                scrubEndResult = positionMs to commit
            }
        }

        // 1. 连续两次横滑更新：只启动一次 Scrubbing，每次移动都实时下发目标进度
        controller.onDragStart(startX = 300f, startY = 400f, viewportHeight = 1000f, callbacks = callbacks)
        controller.onDragUpdate(
            deltaX = 100f,
            deltaY = 2f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            touchSlopPx = 12f,
            callbacks = callbacks,
        )
        controller.onDragUpdate(
            deltaX = 150f,
            deltaY = 0f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            touchSlopPx = 12f,
            callbacks = callbacks,
        )

        assertEquals(1, scrubStartCount)
        assertEquals(listOf(58_000L, 85_000L), scrubUpdates)
        assertEquals(null, scrubEndResult)

        // 正常松手提交
        controller.onDragEnd(commitSeek = true, callbacks = callbacks)
        assertEquals(85_000L to true, scrubEndResult)
        assertEquals(GestureIndicator.None, controller.state.value.indicator)

        // 2. 拖动中途被取消（例如切到双指缩放）：应以 commit=false 通知播放器退出预览并回退起点
        scrubStartCount = 0
        scrubUpdates.clear()
        scrubEndResult = null
        controller.onDragStart(startX = 300f, startY = 400f, viewportHeight = 1000f, callbacks = callbacks)
        controller.onDragUpdate(
            deltaX = -100f,
            deltaY = 0f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            touchSlopPx = 12f,
            callbacks = callbacks,
        )
        controller.onDragEnd(commitSeek = false, callbacks = callbacks)
        assertEquals(1, scrubStartCount)
        assertEquals(listOf(22_000L), scrubUpdates)
        assertEquals(22_000L to false, scrubEndResult)
    }

    @Test
    fun `拖动预览位置钳制与步长去抖动正确保护片尾并过滤微小抖动`() {
        // 1. 普通时长视频拖到片尾时保留 250ms 安全边距，避免触发 STATE_ENDED 卡住预览出帧
        assertEquals(59_750L, LiquidPlayerController.computeScrubPreviewPositionMs(60_000L, 60_000L))
        assertEquals(30_000L, LiquidPlayerController.computeScrubPreviewPositionMs(30_000L, 60_000L))
        assertEquals(0L, LiquidPlayerController.computeScrubPreviewPositionMs(-500L, 60_000L))

        // 极短视频按 10% 尾边距保护，不会出现负数
        assertEquals(720L, LiquidPlayerController.computeScrubPreviewPositionMs(800L, 800L))

        // 2. 首帧必派发；极小抖动被过滤；达到最小步长或触及起止边界时立即派发
        assertTrue(LiquidPlayerController.shouldDispatchScrubSeek(10_000L, -1L, 60_000L))
        assertFalse(LiquidPlayerController.shouldDispatchScrubSeek(10_000L, 10_000L, 60_000L))
        assertFalse(LiquidPlayerController.shouldDispatchScrubSeek(10_050L, 10_000L, 60_000L))
        assertTrue(LiquidPlayerController.shouldDispatchScrubSeek(10_150L, 10_000L, 60_000L))
        assertTrue(LiquidPlayerController.shouldDispatchScrubSeek(0L, 20L, 60_000L))
        assertTrue(LiquidPlayerController.shouldDispatchScrubSeek(59_750L, 59_720L, 60_000L))
    }

    @Test
    fun `均衡器频段对数插值在锚点与中间频率处输出平滑合理`() {
        val rockCurve = intArrayOf(500, 300, -100, 300, 500)
        assertEquals(500, PlayerAudioEffects.interpolateGainMb(60, rockCurve))
        assertEquals(-100, PlayerAudioEffects.interpolateGainMb(910, rockCurve))
        assertEquals(500, PlayerAudioEffects.interpolateGainMb(14000, rockCurve))

        val midGain = PlayerAudioEffects.interpolateGainMb(450, rockCurve)
        assertTrue(midGain in -100..300)
    }

    @Test
    fun `视频截图文件名生成支持两种规则并自动过滤非法字符`() {
        val byVideo = VideoScreenshotHelper.buildFileName(
            videoTitle = "My:Demo/Video *01.mkv",
            positionMs = 3_725_000L,
            namingRule = ScreenshotNamingRule.VIDEO_NAME_AND_TIME,
            format = ScreenshotFormat.PNG,
        )
        assertEquals("My_Demo_Video_01_01-02-05.png", byVideo)

        val bySystem = VideoScreenshotHelper.buildFileName(
            videoTitle = "ignored.mp4",
            positionMs = 10_000L,
            namingRule = ScreenshotNamingRule.SYSTEM_TIME,
            format = ScreenshotFormat.JPEG,
            nowMillis = 1_700_000_000_000L,
        )
        assertTrue(bySystem.startsWith("LiquidPlayer_"))
        assertTrue(bySystem.endsWith(".jpg"))
    }

    @Test
    fun `自适应视频载体按液态玻璃档位与画面变换正确选择 TextureView 或 SurfaceView`() {
        val defaultTransform = VideoTransformState()
        assertTrue(shouldUseTextureViewSurface(GlassRenderTier.FullRefraction, false, defaultTransform))
        assertFalse(shouldUseTextureViewSurface(GlassRenderTier.FullRefraction, true, defaultTransform))
        assertFalse(shouldUseTextureViewSurface(GlassRenderTier.Lightweight, false, defaultTransform))
        assertFalse(shouldUseTextureViewSurface(GlassRenderTier.Off, false, defaultTransform))

        // 开启镜像或缩放时即使在省电/轻量模式下也强制升级 TextureView 以保证变换生效
        assertTrue(shouldUseTextureViewSurface(GlassRenderTier.Lightweight, true, VideoTransformState(isMirrored = true)))
        assertTrue(shouldUseTextureViewSurface(GlassRenderTier.Off, true, VideoTransformState(scale = 1.5f)))
    }

    @Test
    fun `视频画面比例计算覆盖适应、填充、拉伸、原始及固定宽高比`() {
        // 2400x1080 宽屏容器播放 1920x1080（16:9）视频
        assertEquals(1920 to 1080, computeVideoViewportSize(2400, 1080, 1920, 1080, 1f, AspectRatioMode.Fit))
        assertEquals(2400 to 1350, computeVideoViewportSize(2400, 1080, 1920, 1080, 1f, AspectRatioMode.Fill))
        assertEquals(2400 to 1080, computeVideoViewportSize(2400, 1080, 1920, 1080, 1f, AspectRatioMode.Stretch))
        assertEquals(1280 to 720, computeVideoViewportSize(2400, 1080, 1280, 720, 1f, AspectRatioMode.Original))
        assertEquals(1440 to 1080, computeVideoViewportSize(2400, 1080, 1920, 1080, 1f, AspectRatioMode.Ratio4x3))
    }
}
