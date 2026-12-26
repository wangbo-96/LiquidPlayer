package com.github.wangbo96.liquidplayer.design.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.github.wangbo96.liquidplayer.design.components.LiquidSliderPhysicsState
import com.github.wangbo96.liquidplayer.design.components.SwitchPointerMoveDecision
import com.github.wangbo96.liquidplayer.design.components.classifySwitchPointerMove
import com.github.wangbo96.liquidplayer.design.components.computeAnchoredMenuMorphMetrics
import com.github.wangbo96.liquidplayer.design.components.computeAnchoredMenuPivotOrigin
import com.github.wangbo96.liquidplayer.design.components.computeLiquidSliderVisualMetrics
import com.github.wangbo96.liquidplayer.design.components.computeLiquidSwitchVisualMetrics
import com.github.wangbo96.liquidplayer.design.components.computeNavBarAdaptiveScrim
import com.github.wangbo96.liquidplayer.design.components.computeSelectionBarAdaptiveScrim
import com.github.wangbo96.liquidplayer.design.components.executeLiquidSwitchChoreography
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * iOS 26 四层液态玻璃核心光学算法、放大凸透镜几何、彩色透光底影与无障碍/体感状态机单元测试。
 */
class LiquidGlassOpticsUnitTest {

    @Test
    fun adaptiveTintedGlass_maintainsWcagContrastAndLuminanceAdaptation() {
        val seeds = listOf(
            LiquidGlassVariant.Tinted.IceBlue,
            LiquidGlassVariant.Tinted.DangerRed,
        )
        val luminances = listOf(0.08f, 0.25f, 0.50f, 0.78f, 0.94f)

        for (seed in seeds) {
            val darkSample = computeAdaptiveTintedGlassColors(
                seedColor = seed,
                backgroundLuminance = 0.10f,
                isNight = true,
            )
            val brightSample = computeAdaptiveTintedGlassColors(
                seedColor = seed,
                backgroundLuminance = 0.90f,
                isNight = false,
            )

            assertTrue(brightSample.effectiveSaturationScale > darkSample.effectiveSaturationScale)
            assertTrue(brightSample.fillMid.alpha >= darkSample.fillMid.alpha)

            for (bgLum in luminances) {
                val sample = computeAdaptiveTintedGlassColors(
                    seedColor = seed,
                    backgroundLuminance = bgLum,
                    isNight = bgLum < 0.4f,
                )
                val bgColor = Color(bgLum, bgLum, bgLum, 1f)
                val composited = compositeOver(sample.fillMid, bgColor)
                val ratio = calculateContrastRatio(sample.onTintContent, composited)
                assertTrue("Expected contrast >= 4.5, actual=$ratio for seed=$seed bg=$bgLum", ratio >= 4.5f)
            }
        }
    }

    @Test
    fun adaptiveTintedGlass_reduceTransparency_producesFrostedHighContrastSurface() {
        val reduced = computeAdaptiveTintedGlassColors(
            seedColor = LiquidGlassVariant.Tinted.DangerRed,
            backgroundLuminance = 0.88f,
            isNight = false,
            increaseContrast = true,
            reduceTransparency = true,
        )
        assertTrue(reduced.fillMid.alpha >= 0.84f)
        val composited = compositeOver(reduced.fillMid, Color(0.88f, 0.88f, 0.88f, 1f))
        assertTrue(calculateContrastRatio(reduced.onTintContent, composited) >= 4.5f)
    }

    @Test
    fun motionSpecularFilter_throttles30Hz_sleepsWhenIdle_andWakesOnTilt() {
        val machine = MotionSpecularFilterStateMachine(
            baseAngleDeg = 45f,
            minFrameIntervalNanos = 33_000_000L,
            lowPassAlpha = 0.25f,
            deadzoneDeg = 0.8f,
            wakeThresholdDeg = 1.2f,
            idleSleepTimeoutNanos = 2_500_000_000L,
        )

        val initial = machine.onOrientationSample(pitchDeg = 20f, rollDeg = 0f, timestampNanos = 0L)
        assertEquals(45f, initial ?: -1f, 0.01f)
        assertFalse(machine.isSleeping)

        val throttled = machine.onOrientationSample(pitchDeg = 20f, rollDeg = 18f, timestampNanos = 12_000_000L)
        assertNull(throttled)

        val moved = machine.onOrientationSample(pitchDeg = 20f, rollDeg = 25f, timestampNanos = 35_000_000L)
        assertNotNull(moved)
        assertTrue(moved!! > 45.8f && moved <= 100f)

        var t = 70_000_000L
        val frozenPitch = 20f
        val frozenRoll = (machine.currentAngleDeg - 45f) / 1.6f
        while (t <= 3_000_000_000L) {
            machine.onOrientationSample(pitchDeg = frozenPitch, rollDeg = frozenRoll, timestampNanos = t)
            t += 40_000_000L
        }
        assertTrue("Expected idle sleep after 2.5s of stillness", machine.isSleeping)

        val microShake = machine.onOrientationSample(
            pitchDeg = frozenPitch,
            rollDeg = frozenRoll + 0.15f,
            timestampNanos = 3_100_000_000L,
        )
        assertNull(microShake)
        assertTrue(machine.isSleeping)

        val woken = machine.onOrientationSample(
            pitchDeg = frozenPitch,
            rollDeg = frozenRoll + 22f,
            timestampNanos = 3_150_000_000L,
        )
        assertFalse(machine.isSleeping)
        assertNotNull(woken)

        var holdTime = 3_200_000_000L
        while (holdTime <= 7_000_000_000L) {
            machine.onOrientationSample(
                pitchDeg = frozenPitch,
                rollDeg = frozenRoll + 22f,
                timestampNanos = holdTime,
            )
            holdTime += 40_000_000L
        }
        assertTrue("Expected tilted stationary device to enter idle sleep", machine.isSleeping)
    }

    @Test
    fun accessibilityOpticalRevealAndShadowMatrix_matchesIos26VideoSpecs() {
        val baseThin = resolveLiquidGlassOptics(
            variant = LiquidGlassVariant.RegularThin,
            tier = GlassRenderTier.FullRefraction,
            isNight = false,
            accessibility = LiquidAccessibilitySpec(),
            windowFocused = true,
            opticalReveal = 1f,
        )

        // 1. Reduce Transparency (07:11)：保持实时 Backdrop 激活 + 32dp 重度磨砂模糊 + 0.54f 半透磨砂底衬，关闭透镜折射
        val reduceTransLight = resolveLiquidGlassOptics(
            variant = LiquidGlassVariant.RegularThick,
            tier = GlassRenderTier.FullRefraction,
            isNight = false,
            accessibility = LiquidAccessibilitySpec(reduceTransparency = true),
        )
        val reduceTransDark = resolveLiquidGlassOptics(
            variant = LiquidGlassVariant.Clear,
            tier = GlassRenderTier.FullRefraction,
            isNight = true,
            accessibility = LiquidAccessibilitySpec(reduceTransparency = true),
        )
        assertTrue(reduceTransLight.useRealtimeBackdrop)
        assertFalse(reduceTransLight.useLensRefraction)
        assertFalse(reduceTransLight.chromaticAberration)
        assertEquals(32f, reduceTransLight.blurRadiusDp, 0.01f)
        assertEquals(0.54f, reduceTransLight.backingAlpha, 0.01f)
        assertEquals(0.60f, reduceTransDark.backingAlpha, 0.01f)
        assertTrue(reduceTransLight.enableSpringMorph)

        // 2. Increase Contrast (07:16)：保留透镜折射与模糊散射，叠加 1.6dp 醒目高对比轮廓边
        val highContrast = resolveLiquidGlassOptics(
            variant = LiquidGlassVariant.RegularThin,
            tier = GlassRenderTier.FullRefraction,
            isNight = false,
            accessibility = LiquidAccessibilitySpec(increaseContrast = true),
        )
        assertTrue(highContrast.useLensRefraction)
        assertEquals(1.60f, highContrast.highlightWidthDp, 0.01f)
        assertTrue(highContrast.highlightAlpha >= 0.88f)

        // 3. 真实光学显影（00:50-00:58）：reveal = 0.5 时画布 layerAlpha 已达 1.0，透镜高度与折射度连续插值至 50%
        val halfRevealed = resolveLiquidGlassOptics(
            variant = LiquidGlassVariant.RegularThin,
            tier = GlassRenderTier.FullRefraction,
            isNight = false,
            accessibility = LiquidAccessibilitySpec(),
            windowFocused = true,
            opticalReveal = 0.5f,
        )
        assertEquals(1.0f, halfRevealed.layerAlpha, 0.01f)
        assertEquals(baseThin.refractionHeightDp * 0.5f, halfRevealed.refractionHeightDp, 0.01f)
        assertEquals(baseThin.refractionAmountDp * 0.5f, halfRevealed.refractionAmountDp, 0.01f)

        // 4. 彩色海报透光底影（01:13-01:20）与背景亮度自适应阴影（03:32-04:07）
        val posterCyan = Color(0xFF00D4FF)
        val (darkMediaShadowColor, darkMediaAlpha) = computeAdaptiveShadowColorAndAlpha(
            baseShadowAlpha = 0.12f,
            isNight = false,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.10f,
            ambientShadowTint = posterCyan,
        )
        val (_, brightPlainAlpha) = computeAdaptiveShadowColorAndAlpha(
            baseShadowAlpha = 0.12f,
            isNight = false,
            contentOverlapFraction = 0f,
            backdropLuminance = 0.95f,
            ambientShadowTint = Color.Unspecified,
        )
        assertTrue(darkMediaAlpha > brightPlainAlpha * 1.6f)
        assertTrue(darkMediaShadowColor.blue > 0.20f)
    }

    @Test
    fun switchSliderAndTabDropletMagnifyingLens_matchesIos26OverflowOptics() {
        // 1. 开关静止态 39x24dp -> 浮起 50x38dp 越界 5dp
        val restOff = computeLiquidSwitchVisualMetrics(fraction = 0f, liftProgress = 0f)
        assertEquals(39f, restOff.thumbWidthDp, 0.01f)
        assertEquals(24f, restOff.thumbHeightDp, 0.01f)

        val liftedLeft = computeLiquidSwitchVisualMetrics(fraction = 0f, liftProgress = 1f)
        assertEquals(50f, liftedLeft.thumbWidthDp, 0.01f)
        assertEquals(38f, liftedLeft.thumbHeightDp, 0.01f)
        assertEquals(5f, liftedLeft.trackTopDp - liftedLeft.thumbTopDp, 0.01f)
        assertEquals(0.02f, liftedLeft.whiteFillAlpha, 0.005f)

        // 2. 滑块静止态 28x18dp -> 浮起驻停 43.5x31.5dp（垂直居中零偏移、全透 0.00f 中心、按最小边比例折射防底部糊块）
        val sliderRest = computeLiquidSliderVisualMetrics(liftProgress = 0f)
        val sliderLifted = computeLiquidSliderVisualMetrics(liftProgress = 1f)
        val sliderStretched = computeLiquidSliderVisualMetrics(liftProgress = 1f, jellyStretch = 0.85f)
        val sliderSquished = computeLiquidSliderVisualMetrics(liftProgress = 1f, jellyStretch = -0.85f)
        assertEquals(28f, sliderRest.thumbWidthDp, 0.01f)
        assertEquals(18f, sliderRest.thumbHeightDp, 0.01f)
        assertEquals(1.0f, sliderRest.whiteFillAlpha, 0.005f)
        assertEquals(43.5f, sliderLifted.thumbWidthDp, 0.01f)
        assertEquals(31.5f, sliderLifted.thumbHeightDp, 0.01f)
        assertEquals(0f, sliderLifted.liftOffsetYDp, 0.001f)
        assertEquals(0f, sliderLifted.whiteFillAlpha, 0.005f)
        assertTrue(sliderLifted.refractionAmountDp <= sliderLifted.thumbHeightDp * 0.51f)
        // 面积近似守恒的拉伸（更宽更扁）与挤压（更窄更高且保持横扁胶囊形态）
        assertTrue(sliderStretched.thumbWidthDp > sliderLifted.thumbWidthDp + 4f)
        assertTrue(sliderStretched.thumbHeightDp < sliderLifted.thumbHeightDp - 2f)
        assertTrue(sliderSquished.thumbWidthDp < sliderLifted.thumbWidthDp - 2f)
        assertTrue(sliderSquished.thumbHeightDp > sliderLifted.thumbHeightDp + 2f)
        assertTrue(sliderSquished.thumbWidthDp > sliderSquished.thumbHeightDp)

        // 3. 底部页签晶莹越界大水滴（1:1 对齐 iOS 26 图二）：静止 48px 安静内胶囊 -> 按压/拖拽/跨页膨胀至 78px 高（上下各越出 58px 底栏 10px），首尾页签左右越出底栏端头 >= 7.5px
        val tabRest = computeDropletLensGeometry(
            trackWidthPx = 280f,
            trackHeightPx = 58f,
            centerX = 105f,
            slotWidthPx = 68f,
            liftFactor = 0f,
            density = 1f,
            restInsetVerticalDp = 5f,
            allowOversizedLift = true,
        )
        val tabLiftedMid = computeDropletLensGeometry(
            trackWidthPx = 280f,
            trackHeightPx = 58f,
            centerX = 105f,
            slotWidthPx = 68f,
            liftFactor = 1f,
            density = 1f,
            restInsetVerticalDp = 5f,
            allowOversizedLift = true,
        )
        val tabLiftedLeftEdge = computeDropletLensGeometry(
            trackWidthPx = 280f,
            trackHeightPx = 58f,
            centerX = 39f, // Slot 0 ("全部") center
            slotWidthPx = 68f,
            liftFactor = 1f,
            density = 1f,
            restInsetVerticalDp = 5f,
            allowOversizedLift = true,
        )
        val tabLiftedRightEdge = computeDropletLensGeometry(
            trackWidthPx = 280f,
            trackHeightPx = 58f,
            centerX = 241f, // Slot 3 ("设置") center
            slotWidthPx = 68f,
            liftFactor = 1f,
            density = 1f,
            restInsetVerticalDp = 5f,
            allowOversizedLift = true,
        )
        assertEquals(48f, tabRest.heightPx, 0.01f)
        assertEquals(68f, tabRest.widthPx, 0.01f)
        assertEquals(78f, tabLiftedMid.heightPx, 0.01f)
        assertEquals(-10f, tabLiftedMid.topPx, 0.01f)
        assertEquals(68f, tabLiftedMid.bottomPx, 0.01f)
        assertEquals(39f, tabLiftedMid.cornerRadiusPx, 0.01f)
        assertEquals(96f, tabLiftedMid.widthPx, 0.01f)
        // 首尾页签按压时水滴必须显著越出底栏左右半圆端头（约 9px）
        assertEquals(-9f, tabLiftedLeftEdge.leftPx, 0.05f)
        assertEquals(289f, tabLiftedRightEdge.rightPx, 0.05f)
    }

    @Test
    fun dropletLensRefraction_preservesNavBarBorderAndClearOuterBevelVisibility() {
        val leftSlotGeom = computeDropletLensGeometry(
            trackWidthPx = 280f,
            trackHeightPx = 58f,
            centerX = 39f,
            slotWidthPx = 68f,
            liftFactor = 1f,
            density = 1f,
            restInsetVerticalDp = 5f,
            allowOversizedLift = true,
        )
        val rightSlotGeom = computeDropletLensGeometry(
            trackWidthPx = 280f,
            trackHeightPx = 58f,
            centerX = 241f,
            slotWidthPx = 68f,
            liftFactor = 1f,
            density = 1f,
            restInsetVerticalDp = 5f,
            allowOversizedLift = true,
        )
        val topOverhangDp = -leftSlotGeom.topPx // 10dp
        val bottomOverhangDp = leftSlotGeom.bottomPx - 58f // 10dp
        val leftOverhangDp = -leftSlotGeom.leftPx // 9dp
        val rightOverhangDp = rightSlotGeom.rightPx - 280f // 9dp
        val minOverhangDp = minOf(topOverhangDp, bottomOverhangDp, leftOverhangDp, rightOverhangDp)

        val sampleAtOuterLip = evaluateDropletLensInwardSampleDp(0f)
        var minSampleDp = Float.MAX_VALUE
        var crossesHorizontalBarEdge = false
        var crossesVerticalBarEdge = false
        var s = 0f
        while (s <= DROPLET_LENS_REFRACTION_HEIGHT_DP + 0.001f) {
            val sampled = evaluateDropletLensInwardSampleDp(s)
            if (sampled < minSampleDp) {
                minSampleDp = sampled
            }
            if (s > 2f && kotlin.math.abs(sampled - leftOverhangDp) < 0.15f) {
                crossesHorizontalBarEdge = true
            }
            if (s > 2f && kotlin.math.abs(sampled - topOverhangDp) < 0.15f) {
                crossesVerticalBarEdge = true
            }
            s += 0.05f
        }

        // 1. 外唇边捕捉明亮弯月面折光（s_sample(0) >= minOverhangDp）
        assertTrue(
            "Outer lip sample ($sampleAtOuterLip) must wrap >= minOverhangDp ($minOverhangDp)",
            sampleAtOuterLip >= minOverhangDp,
        )
        // 2. 最小采样深度必须显著小于越界宽度（min(s_sample) < minOverhangDp - 1.5f），确保栏外清透背景与导航栏边框 100% 清晰可见
        assertTrue(
            "minSampleDp ($minSampleDp) must be < minOverhangDp - 1.5f (${minOverhangDp - 1.5f}) so nav bar border never vanishes",
            minSampleDp < minOverhangDp - 1.5f,
        )
        assertTrue(crossesHorizontalBarEdge)
        assertTrue(crossesVerticalBarEdge)
    }

    @Test
    fun dropletPressTapCancelAndInterrupt_consistentlyReachesFullOversizedLiftAndSettles() {
        val state = LiquidDropletState(density = 1f, restInsetVerticalDp = 5f, maxCornerRadiusDp = 24f)
        state.snapTo(left = 5f, right = 73f) // Slot 0 ("全部")
        assertEquals(0f, state.beadFactor, 0.001f)

        var nowNanos = 1_000_000_000L
        fun advanceFrames(maxFrames: Int = 120): Float {
            var peakLift = state.beadFactor
            repeat(maxFrames) {
                if (!state.isAnimating) return peakLift
                nowNanos += 16_000_000L
                state.stepFrame(nowNanos)
                peakLift = max(peakLift, state.beadFactor)
            }
            return peakLift
        }

        // 1. 按压当前选中槽位（Slot 0）：必须冲顶至完整 1.0f（78dp 越界尺寸，绝不缩水停在 0.86f）
        state.pressAt(left = 5f, right = 73f)
        assertTrue(state.isPressing)
        advanceFrames(80)
        assertEquals(1f, state.beadFactor, 0.005f)
        assertEquals(39f, state.currentCenterX, 0.25f)
        val pressedSlot0Geom = state.computeGeometry(trackWidthPx = 280f, trackHeightPx = 58f)
        assertEquals(78f, pressedSlot0Geom.heightPx, 0.05f)
        assertTrue(pressedSlot0Geom.leftPx <= -7.5f)

        // 长按到位后松手：直接平滑沉降回静止态 0f
        state.animateTo(left = 5f, right = 73f)
        advanceFrames(80)
        assertEquals(0f, state.beadFactor, 0.001f)

        // 2. 按压未选中的最右槽位（Slot 3 "设置"）：水滴必须直接滑至指尖下方并同样冲顶至完整 1.0f 越界尺寸
        state.pressAt(left = 207f, right = 275f)
        advanceFrames(80)
        assertEquals(1f, state.beadFactor, 0.005f)
        assertEquals(241f, state.currentCenterX, 0.25f)
        val pressedSlot3Geom = state.computeGeometry(trackWidthPx = 280f, trackHeightPx = 58f)
        assertEquals(78f, pressedSlot3Geom.heightPx, 0.05f)
        assertTrue(pressedSlot3Geom.rightPx >= 287.5f)

        // 3. 手势被纵向滚动取消（cancelToSlot 回 Slot 0）：必须顺滑归位至 Slot 0 且 beadFactor 精确归零
        state.cancelToSlot(left = 5f, right = 73f)
        advanceFrames(80)
        assertEquals(39f, state.currentCenterX, 0.05f)
        assertEquals(0f, state.beadFactor, 0.001f)

        // 4. 极速轻点（仅按压 2 帧即松手）：松手后必须继续完整冲顶至 >= 0.98f 大水滴再平滑归零，绝不半途腰斩
        state.pressAt(left = 5f, right = 73f)
        repeat(2) {
            nowNanos += 16_000_000L
            state.stepFrame(nowNanos)
        }
        assertTrue(state.beadFactor in 0.1f..0.75f)
        state.animateTo(left = 5f, right = 73f)
        val quickTapPeak = advanceFrames(90)
        assertTrue("Quick tap must swell to full 1.0f droplet! Peak was $quickTapPeak", quickTapPeak >= 0.98f)
        assertEquals(0f, state.beadFactor, 0.001f)

        // 5. 跨槽滑行动画中途再次按下另一槽位（Slot 1）：必须无死锁立即打断并冲顶锁定至 Slot 1 的 1.0f
        state.animateTo(left = 207f, right = 275f)
        repeat(8) {
            nowNanos += 16_000_000L
            state.stepFrame(nowNanos)
        }
        state.pressAt(left = 73f, right = 141f) // 中途按住 Slot 1 ("文件夹")
        advanceFrames(80)
        assertEquals(1f, state.beadFactor, 0.005f)
        assertEquals(107f, state.currentCenterX, 0.25f)
    }

    @Test
    fun switchChoreographyAndAngleClassifier_neverFreezeInLiftedGlassOrDeadZone() = runBlocking {
        var peakObservedLift = 0f
        var activeLiftRef: Animatable<Float, *>? = null
        val yieldingClock = object : MonotonicFrameClock {
            private var nowNanos = 0L
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                // 每帧让渡协程调度器，确保任何未等待子协程竞态都会在测试中被真实暴露
                yield()
                activeLiftRef?.let { peakObservedLift = max(peakObservedLift, it.value) }
                nowNanos += 16_000_000L
                return onFrame(nowNanos)
            }
        }

        withContext(yieldingClock) {
            // 1. 复现实机根因：拖拽至右边缘 1.0f 零初速度松手，必须平滑回落至 lift == 0f 实心白胶囊，绝不可被子协程卡死在 1.0f
            val thumb1 = Animatable(0f)
            val lift1 = Animatable(1f)
            var dragCleared1 = false
            executeLiquidSwitchChoreography(
                thumbFractionAnimatable = thumb1,
                liftAnimatable = lift1,
                onClearDragFraction = { dragCleared1 = true },
                isPointerHeldProvider = { false },
                targetChecked = true,
                handoffFraction = 1f,
                wasDragged = true,
                initialFracVelocity = 0f,
            )
            assertTrue(dragCleared1)
            assertEquals(1f, thumb1.value, 0.001f)
            assertEquals(0f, lift1.value, 0.001f)

            // 2. 反向拖拽至左边缘 0.0f 零初速度松手，同样必须完整收敛回 lift == 0f
            val thumb2 = Animatable(1f)
            val lift2 = Animatable(1f)
            var dragCleared2 = false
            executeLiquidSwitchChoreography(
                thumbFractionAnimatable = thumb2,
                liftAnimatable = lift2,
                onClearDragFraction = { dragCleared2 = true },
                isPointerHeldProvider = { false },
                targetChecked = false,
                handoffFraction = 0f,
                wasDragged = true,
                initialFracVelocity = 0f,
            )
            assertTrue(dragCleared2)
            assertEquals(0f, thumb2.value, 0.001f)
            assertEquals(0f, lift2.value, 0.001f)

            // 3. 半程拖拽 + 快速轻拂释放（handoff = 0.35f, lift = 0.65f, velocity = +6f），抵达 1.0f 后必须收敛至 lift == 0f
            val thumb3 = Animatable(0f)
            val lift3 = Animatable(0.65f)
            executeLiquidSwitchChoreography(
                thumbFractionAnimatable = thumb3,
                liftAnimatable = lift3,
                onClearDragFraction = {},
                isPointerHeldProvider = { false },
                targetChecked = true,
                handoffFraction = 0.35f,
                wasDragged = true,
                initialFracVelocity = 6f,
            )
            assertEquals(1f, thumb3.value, 0.005f)
            assertEquals(0f, lift3.value, 0.001f)

            // 4. 快速单击开关（起始 lift = 0.15f），中段必须升至 >= 0.82f 透明玻璃态，终点收敛至 thumb = 1f, lift = 0f
            val thumb4 = Animatable(0f)
            val lift4 = Animatable(0.15f)
            peakObservedLift = 0f
            activeLiftRef = lift4
            executeLiquidSwitchChoreography(
                thumbFractionAnimatable = thumb4,
                liftAnimatable = lift4,
                onClearDragFraction = {},
                isPointerHeldProvider = { false },
                targetChecked = true,
                wasDragged = false,
                awaitFrame = { yieldingClock.withFrameNanos { } },
            )
            activeLiftRef = null
            assertTrue(peakObservedLift >= 0.82f)
            assertEquals(1f, thumb4.value, 0.005f)
            assertEquals(0f, lift4.value, 0.001f)

            // 5. 高抬态（lift = 0.96f >= 0.86f）下取消手势归位或单击，同样不得被浮起子任务抢占卡死
            val thumb5 = Animatable(1f)
            val lift5 = Animatable(0.96f)
            executeLiquidSwitchChoreography(
                thumbFractionAnimatable = thumb5,
                liftAnimatable = lift5,
                onClearDragFraction = {},
                isPointerHeldProvider = { false },
                targetChecked = true,
                handoffFraction = 1f,
                wasDragged = false,
            )
            assertEquals(1f, thumb5.value, 0.001f)
            assertEquals(0f, lift5.value, 0.001f)
        }

        // 6. 实机斜向拖拽死区回归验证（480dpi: dragStart = 6px, touchSlop = 24px）
        // 实机复现坐标 dx = -35px, dy = +52px (56° 自然拇指斜拉) 必须果断锁定横向拖拽
        assertEquals(
            SwitchPointerMoveDecision.LockHorizontalDrag,
            classifySwitchPointerMove(
                dx = -35f,
                dy = 52f,
                dragStartThresholdPx = 6f,
                touchSlopPx = 24f,
                isChangeConsumed = false,
            ),
        )
        // 陡峭纵向滑动 (dx = -6f, dy = 21f) 必须在 LazyColumn 24px touchSlop 前主动让渡纵向滚动
        assertEquals(
            SwitchPointerMoveDecision.YieldToVerticalScroll,
            classifySwitchPointerMove(
                dx = -6f,
                dy = 21f,
                dragStartThresholdPx = 6f,
                touchSlopPx = 24f,
                isChangeConsumed = false,
            ),
        )
        // 0°..90° 全角度扫描（半径 22px < 24px touchSlop）：不得存在任何 Undecided 死区！
        for (deg in 0..90) {
            val rad = deg * PI / 180.0
            val dx = (22.0 * cos(rad)).toFloat()
            val dy = (22.0 * sin(rad)).toFloat()
            val decision = classifySwitchPointerMove(
                dx = dx,
                dy = dy,
                dragStartThresholdPx = 6f,
                touchSlopPx = 24f,
                isChangeConsumed = false,
            )
            assertFalse("Angle $deg° fell into dead zone!", decision == SwitchPointerMoveDecision.Undecided)
        }
    }

    @Test
    fun sliderViscoelasticPhysics_stretchesOnGlide_squishesOnReversalAndStop_andSleepsAtRest() {
        val physics = LiquidSliderPhysicsState()
        val dt = 1f / 60f

        // 1. 按住向右匀速滑动：浮起并呈现正向横向拉伸 + 轻微左滞后惯性
        physics.setActive(true)
        var peakStretch = 0f
        var minLagX = 0f
        repeat(24) {
            physics.onPositionMoved(deltaXDp = 9f, dtSec = dt)
            physics.step(dt)
            peakStretch = max(peakStretch, physics.jellyStretch)
            minLagX = kotlin.math.min(minLagX, physics.centerLagXDp)
        }
        assertTrue("Expected lift near 1.0 during drag, actual=${physics.lift}", physics.lift > 0.85f)
        assertTrue("Expected positive horizontal stretch while gliding, peak=$peakStretch", peakStretch > 0.35f)
        assertTrue("Expected slight negative center lag while dragging right, minLag=$minLagX", minLagX < -0.5f)

        // 2. 突然反向折返 + 急停：应产生明显的负向果冻挤压膨高（jellyStretch < -0.20）
        physics.onPositionMoved(deltaXDp = -11f, dtSec = dt)
        var minSquish = 0f
        repeat(16) {
            physics.step(dt)
            minSquish = kotlin.math.min(minSquish, physics.jellyStretch)
        }
        assertTrue("Expected negative squish bounce on reversal/stop, minSquish=$minSquish", minSquish < -0.20f)

        // 3. 松手后应完整收敛归零并自动休眠（0% 闲置 CPU 开销）
        physics.setActive(false)
        var frames = 0
        while (physics.isRunning && frames < 180) {
            physics.step(dt)
            frames++
        }
        assertFalse("Expected physics loop to settle and sleep after release", physics.isRunning)
        assertEquals(0f, physics.lift, 0.001f)
        assertEquals(0f, physics.jellyStretch, 0.001f)
        assertEquals(0f, physics.centerLagXDp, 0.001f)

        // 4. 快速轻点（33ms 内按下并抬起）：应保留最小浮起脉冲让用户看到清晰液态轻弹，随后自动归零休眠
        physics.setActive(true)
        physics.step(dt)
        physics.step(dt)
        physics.setActive(false)
        var peakTapLift = 0f
        frames = 0
        while (physics.isRunning && frames < 180) {
            physics.step(dt)
            peakTapLift = max(peakTapLift, physics.lift)
            frames++
        }
        assertTrue("Expected quick tap to reach clear lift pulse, peak=$peakTapLift", peakTapLift > 0.60f)
        assertFalse(physics.isRunning)
        assertEquals(0f, physics.lift, 0.001f)

        // 5. 减弱动态效果模式下始终保持静止归零
        physics.setActive(true, reduceMotion = true)
        physics.onPositionMoved(deltaXDp = 12f, dtSec = dt, reduceMotion = true)
        assertFalse(physics.isRunning)
        assertEquals(0f, physics.lift, 0.001f)
        assertEquals(0f, physics.jellyStretch, 0.001f)
    }

    @Test
    fun navBarAdaptiveScrim_matchesIos26FrostAndDimBehavior() {
        // 1. 浅色模式经过暗色海报：自动「泛白」提高乳霜底衬与模糊半径，叠加白色护眼罩
        val lightOverDark = computeNavBarAdaptiveScrim(
            isNight = false,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.12f,
        )
        val lightClean = computeNavBarAdaptiveScrim(
            isNight = false,
            contentOverlapFraction = 0f,
            backdropLuminance = Float.NaN,
        )
        assertTrue(lightOverDark.blurRadiusDp > lightClean.blurRadiusDp + 3f)
        assertTrue(lightOverDark.backingAlpha > lightClean.backingAlpha + 0.10f)
        assertTrue(lightOverDark.tintOverlay.red > 0.95f && lightOverDark.tintOverlay.alpha > 0.14f)

        // 2. 浅色模式经过高亮白底卡片：轻度「压暗」分离胶囊外沿
        val lightOverBright = computeNavBarAdaptiveScrim(
            isNight = false,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.94f,
        )
        assertTrue(lightOverBright.tintOverlay.red < 0.2f && lightOverBright.tintOverlay.alpha > 0.05f)

        // 3. 深色模式经过高亮海报：明显「压暗」保护白色图标可读性
        val darkOverBright = computeNavBarAdaptiveScrim(
            isNight = true,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.90f,
        )
        assertTrue(darkOverBright.blurRadiusDp >= 9.5f)
        assertTrue(darkOverBright.backingAlpha >= 0.32f)
        assertTrue(darkOverBright.tintOverlay.red < 0.1f && darkOverBright.tintOverlay.alpha > 0.18f)

        // 4. 降低透明度无障碍模式不覆写重度磨砂路径
        val reduced = computeNavBarAdaptiveScrim(
            isNight = false,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.10f,
            reduceTransparency = true,
        )
        assertEquals(Color.Unspecified, reduced.tintOverlay)
    }

    @Test
    fun selectionBarAdaptiveScrim_maintainsLegibilityAndRespectsAccessibilityAndGlassOff() {
        val lightOverDark = computeSelectionBarAdaptiveScrim(
            isNight = false,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.12f,
        )
        val lightOverBright = computeSelectionBarAdaptiveScrim(
            isNight = false,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.92f,
        )
        assertTrue(lightOverDark.blurRadiusDp >= 14f)
        assertTrue(lightOverDark.backingAlpha >= 0.45f)
        assertTrue(lightOverDark.tintOverlay.red > 0.95f && lightOverDark.tintOverlay.alpha >= 0.34f)
        assertTrue(lightOverBright.blurRadiusDp >= 12f)
        assertTrue(lightOverBright.tintOverlay.red > 0.95f && lightOverBright.tintOverlay.alpha >= 0.22f)

        val darkOverBright = computeSelectionBarAdaptiveScrim(
            isNight = true,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.90f,
        )
        assertTrue(darkOverBright.blurRadiusDp >= 15f)
        assertTrue(darkOverBright.backingAlpha >= 0.46f)
        assertTrue(darkOverBright.tintOverlay.red < 0.1f && darkOverBright.tintOverlay.alpha >= 0.36f)

        val reduced = computeSelectionBarAdaptiveScrim(
            isNight = false,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.10f,
            reduceTransparency = true,
        )
        val glassOff = computeSelectionBarAdaptiveScrim(
            isNight = false,
            contentOverlapFraction = 1f,
            backdropLuminance = 0.10f,
            glassOff = true,
        )
        assertEquals(Color.Unspecified, reduced.tintOverlay)
        assertEquals(Color.Unspecified, glassOff.tintOverlay)
    }

    @Test
    fun anchoredMenuMorph_expandsDiagonallyFromAnchorWithBezierOvershootAndShrink() {
        // 1. 枢轴点精确锚定在右上角点击按钮中心（向对角线左下展开，绝非中轴线 0.5f）
        val topRightAnchor = Rect(left = 304f, top = 56f, right = 344f, bottom = 96f)
        val pivot = computeAnchoredMenuPivotOrigin(
            anchorBoundsInRoot = topRightAnchor,
            menuX = 104f,
            menuY = 56f,
            fullW = 240f,
            fullH = 480f,
            anchorRight = true,
            openedUpward = false,
        )
        assertTrue("Expected pivot X near right button (>0.85), actual=${pivot.pivotFractionX}", pivot.pivotFractionX > 0.85f)
        assertTrue("Expected pivot Y near top button (<0.10), actual=${pivot.pivotFractionY}", pivot.pivotFractionY < 0.10f)

        // 2. 起手（t = 0.0 -> 0.10）：从点击按钮小圆球起步并快速显影，人眼完整看到对角展开
        val start = computeAnchoredMenuMorphMetrics(progress = 0.0f)
        val early = computeAnchoredMenuMorphMetrics(progress = 0.10f)
        assertEquals(0.12f, start.scale, 0.001f)
        assertEquals(0f, start.alpha, 0.001f)
        assertTrue(early.scale in 0.35f..0.55f)
        assertTrue("Early alpha should ramp quickly so diagonal launch is visible, actual=${early.alpha}", early.alpha > 0.60f)

        // 3. 超调峰值（t = 0.55）：明显展开超过原本 1.00x 尺寸（约 1.074x）
        val peak = computeAnchoredMenuMorphMetrics(progress = 0.55f)
        assertTrue("Expected clear overshoot > 1.06x, actual=${peak.scale}", peak.scale > 1.06f)
        assertEquals(1f, peak.alpha, 0.001f)

        // 4. 单次收缩回落（t = 0.80 -> 1.00）：从峰值单调平滑收缩回 1.00x
        val shrinking = computeAnchoredMenuMorphMetrics(progress = 0.80f)
        val settled = computeAnchoredMenuMorphMetrics(progress = 1.0f)
        assertTrue(shrinking.scale in 1.01f..(peak.scale - 0.01f))
        assertEquals(1f, settled.scale, 0.001f)
        assertEquals(1f, settled.alpha, 0.001f)

        // 5. 收起阶段（isCollapsing = true）：单调沿对角线缩回点击按钮，无反向鼓胀
        val collapsing = computeAnchoredMenuMorphMetrics(progress = 0.50f, isCollapsing = true)
        assertTrue(collapsing.scale < 0.90f)

        // 6. 减弱动态效果模式跳过缩放超调
        val reduced = computeAnchoredMenuMorphMetrics(progress = 0.55f, reduceMotion = true)
        assertEquals(1f, reduced.scale, 0.001f)
    }
}
