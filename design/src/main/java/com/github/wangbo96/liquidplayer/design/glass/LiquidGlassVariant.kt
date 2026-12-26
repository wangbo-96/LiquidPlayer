package com.github.wangbo96.liquidplayer.design.glass

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/**
 * 顶/底悬浮液态玻璃对底层滚动媒体海报的实时环境光学采样快照：
 * - [contentOverlapFraction]：海报内容滚入悬浮栏下方的重叠度（`0f..1f`）；
 * - [backdropLuminance]：重叠区域海报归一化平均亮度（`0f..1f`，未知时为 `Float.NaN`）；
 * - [ambientShadowTint]：重叠区域海报提取的高饱和环境主色，用于产生彩色透光阴影（Colored Shadow Light Bleed）。
 */
@Immutable
data class ChromeOpticalSample(
    val contentOverlapFraction: Float = 0f,
    val backdropLuminance: Float = Float.NaN,
    val ambientShadowTint: Color = Color.Unspecified,
)

/**
 * 主壳级共享环境光学状态容器，供滚动媒体列表无阻塞推送顶栏与底栏下方的亮度与溢色采样。
 */
@Stable
class ChromeOpticalState {
    var topSample by mutableStateOf(ChromeOpticalSample())
    var bottomSample by mutableStateOf(ChromeOpticalSample())
}

val LocalChromeOpticalState: ProvidableCompositionLocal<ChromeOpticalState?> =
    compositionLocalOf { null }

/**
 * iOS 26 官方四大液态玻璃材质变体。
 */
@Immutable
sealed interface LiquidGlassVariant {
    data object RegularThin : LiquidGlassVariant

    data object RegularThick : LiquidGlassVariant

    data object Clear : LiquidGlassVariant

    @Immutable
    data class Tinted(
        val seedColor: Color,
        val backgroundLuminanceHint: Float = Float.NaN,
    ) : LiquidGlassVariant {
        companion object {
            /** iOS 26 冰晶蓝：仅用于唯一主操作 CTA（确认、保存、授权、重新扫描） */
            val IceBlue = Color(0xFF0A84FF)

            /** iOS 26 警示红：仅用于破坏性操作确认（删除视频、彻底清理、断开） */
            val DangerRed = Color(0xFFFF453A)
        }
    }
}

/**
 * 三项正交解耦的无障碍视觉辅助规格：
 * - [reduceTransparency]：保留 `drawBackdrop` 并施加 `32.dp` 重度磨砂模糊 + `0.54f/0.60f` 半透磨砂底衬（关闭透镜扭曲），让柔和背景色彩自然透出；
 * - [increaseContrast]：围绕玻璃轮廓叠加 `1.6.dp` 醒目高对比实线描边（浅色 `#0F172A 0.88f` / 深色 `#FFFFFF 0.90f`）并提亮次级文本；
 * - [reduceMotion]：消除凝胶拉伸、液滴膨胀与体感轮询，保留静态水晶折射材质。
 */
@Immutable
data class LiquidAccessibilitySpec(
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val reduceMotion: Boolean = false,
)

/**
 * 背景亮度自适应着色液态玻璃计算结果。
 */
@Immutable
data class AdaptiveTintedGlassColors(
    val fillTop: Color,
    val fillMid: Color,
    val fillBottom: Color,
    val causticRim: Color,
    val onTintContent: Color,
    val shadowColor: Color,
    val effectiveSaturationScale: Float,
    val brightnessOffset: Float,
)

/**
 * 根据基准色 [seedColor] 与底层估计归一化亮度 [backgroundLuminance] 动态解算着色液态玻璃参数。
 */
fun computeAdaptiveTintedGlassColors(
    seedColor: Color,
    backgroundLuminance: Float = Float.NaN,
    isNight: Boolean = false,
    increaseContrast: Boolean = false,
    reduceTransparency: Boolean = false,
): AdaptiveTintedGlassColors {
    val bgLum = if (backgroundLuminance.isNaN()) {
        if (isNight) 0.12f else 0.88f
    } else {
        backgroundLuminance.coerceIn(0f, 1f)
    }

    val hsv = rgbToHsv(seedColor.red, seedColor.green, seedColor.blue)
    val satBoost = (0.90f + 0.22f * bgLum).coerceIn(0.86f, 1.14f)
    val targetSat = (hsv[1] * satBoost).coerceIn(0f, 1f)
    val maxValForContrast = if (bgLum > 0.55f || reduceTransparency) 0.78f else 0.90f
    val targetVal = (hsv[2] * (0.96f - 0.12f * bgLum)).coerceIn(0.48f, maxValForContrast)
    val adaptedBase = hsvToColor(hsv[0], targetSat, targetVal)

    if (reduceTransparency) {
        val frostedFillAlpha = if (increaseContrast) 0.92f else 0.84f
        val frostedColor = ensureContrastWithWhite(adaptedBase, backgroundLuminance = bgLum, fillAlpha = frostedFillAlpha)
        val rim = blendColor(frostedColor, Color.White, if (increaseContrast) 0.68f else 0.42f)
            .copy(alpha = if (increaseContrast) 0.96f else 0.76f)
        return AdaptiveTintedGlassColors(
            fillTop = blendColor(frostedColor, Color.White, 0.10f).copy(alpha = frostedFillAlpha),
            fillMid = frostedColor.copy(alpha = frostedFillAlpha),
            fillBottom = blendColor(frostedColor, Color.Black, 0.10f).copy(alpha = (frostedFillAlpha + 0.04f).coerceAtMost(0.98f)),
            causticRim = rim,
            onTintContent = Color.White,
            shadowColor = blendColor(frostedColor, Color.Black, 0.52f).copy(alpha = 0.28f),
            effectiveSaturationScale = 1.08f,
            brightnessOffset = 0f,
        )
    }

    val baseFillAlpha = (0.54f + 0.14f * bgLum + if (increaseContrast) 0.14f else 0f)
        .coerceIn(0.50f, 0.86f)
    val contrastSafeBase = ensureContrastWithWhite(
        tint = adaptedBase,
        backgroundLuminance = bgLum,
        fillAlpha = baseFillAlpha,
    )

    val topHighlightMix = if (isNight) 0.18f else 0.10f
    val bottomDepthMix = if (isNight) 0.08f else 0.15f

    val fillTop = blendColor(contrastSafeBase, Color.White, topHighlightMix)
        .copy(alpha = (baseFillAlpha * 0.96f).coerceIn(0.46f, 0.90f))
    val fillMid = contrastSafeBase.copy(alpha = baseFillAlpha)
    val fillBottom = blendColor(contrastSafeBase, Color.Black, bottomDepthMix)
        .copy(alpha = (baseFillAlpha * 1.06f).coerceIn(0.52f, 0.92f))

    val causticRim = blendColor(contrastSafeBase, Color.White, 0.54f)
        .copy(alpha = if (increaseContrast) 0.94f else 0.78f)
    val shadowColor = blendColor(contrastSafeBase, Color.Black, 0.52f)
        .copy(alpha = if (isNight) 0.32f else 0.22f)

    return AdaptiveTintedGlassColors(
        fillTop = fillTop,
        fillMid = fillMid,
        fillBottom = fillBottom,
        causticRim = causticRim,
        onTintContent = Color.White,
        shadowColor = shadowColor,
        effectiveSaturationScale = 1.18f + 0.10f * bgLum,
        brightnessOffset = if (bgLum > 0.6f) -0.04f else 0.02f,
    )
}

/**
 * 计算自适应浮空阴影色彩与不透明度（支持彩色海报溢光 Colored Shadow Light Bleed 与背景亮度自适应阴影强度）：
 * - 当 [ambientShadowTint] 有效时，向阴影基底混入约 `26%` 海报环境色相，呈现彩色玻璃透光底影；
 * - 当 [backdropLuminance] 有效时，深色/高饱和复杂媒体背景最高增强阴影 `+40%`，纯亮浅背景柔和收敛 `-25%`。
 */
fun computeAdaptiveShadowColorAndAlpha(
    baseShadowAlpha: Float,
    isNight: Boolean,
    contentOverlapFraction: Float = 0f,
    backdropLuminance: Float = Float.NaN,
    ambientShadowTint: Color = Color.Unspecified,
    opticalReveal: Float = 1f,
): Pair<Color, Float> {
    val reveal = opticalReveal.coerceIn(0f, 1f)
    val overlap = contentOverlapFraction.coerceIn(0f, 1f)
    val nightScale = if (isNight) 1.45f else 1.0f
    val overlapScale = 1f + 0.25f * overlap
    val luminanceScale = if (backdropLuminance.isNaN()) {
        1f
    } else {
        // lum = 0f -> 1.40x (+40%)；lum = 1f -> 0.75x (-25%)
        val lum = backdropLuminance.coerceIn(0f, 1f)
        1.40f - 0.65f * lum
    }

    val maxCap = if (isNight) 0.54f else 0.38f
    val effectiveAlpha = (baseShadowAlpha * nightScale * overlapScale * luminanceScale)
        .coerceIn(0f, maxCap) * reveal

    val baseShadowRgb = if (ambientShadowTint != Color.Unspecified && ambientShadowTint.alpha > 0.01f) {
        blendColor(Color.Black, ambientShadowTint.copy(alpha = 1f), 0.26f)
    } else {
        Color.Black
    }
    return baseShadowRgb.copy(alpha = effectiveAlpha) to effectiveAlpha
}

/**
 * 计算前景与背景色的 WCAG 2.1 相对亮度对比度（范围 1.0 - 21.0）。
 */
fun calculateContrastRatio(foreground: Color, background: Color): Float {
    val fgLum = foreground.luminance()
    val bgLum = background.luminance()
    val lighter = max(fgLum, bgLum)
    val darker = min(fgLum, bgLum)
    return (lighter + 0.05f) / (darker + 0.05f)
}

/**
 * 解析材质变体、渲染档位、窗口焦点、光学显影与三项无障碍开关后的有效光学参数快照。
 */
@Immutable
data class ResolvedLiquidGlassOptics(
    val useRealtimeBackdrop: Boolean,
    val useLensRefraction: Boolean,
    val chromaticAberration: Boolean,
    val blurRadiusDp: Float,
    val refractionHeightDp: Float,
    val refractionAmountDp: Float,
    val backingAlpha: Float,
    val highlightWidthDp: Float,
    val highlightAlpha: Float,
    val layerAlpha: Float,
    val enableSpringMorph: Boolean,
)

fun resolveLiquidGlassOptics(
    variant: LiquidGlassVariant,
    tier: GlassRenderTier,
    isNight: Boolean,
    accessibility: LiquidAccessibilitySpec,
    windowFocused: Boolean = true,
    opticalReveal: Float = 1f,
): ResolvedLiquidGlassOptics {
    val reveal = opticalReveal.coerceIn(0f, 1f)
    val focusFactor = if (windowFocused) 1f else 0f
    // 光学显影：画布在首段 22% 即完全可见，全周期靠折射曲率与散射模糊从 0->100% 凝聚成形（避免沦为线性透明度淡入）
    val layerAlpha = (reveal / 0.22f).coerceIn(0f, 1f)

    val baseBlur: Float
    val baseRefractionH: Float
    val baseRefractionAmt: Float
    val baseBacking: Float
    val baseHighlightW: Float
    val baseHighlightAlpha: Float

    when (variant) {
        LiquidGlassVariant.RegularThin -> {
            baseBlur = 3f
            baseRefractionH = 14f
            baseRefractionAmt = 32f
            baseBacking = if (isNight) 0.14f else 0.12f
            baseHighlightW = 0.80f
            baseHighlightAlpha = 0.62f
        }
        LiquidGlassVariant.RegularThick -> {
            baseBlur = 20f
            baseRefractionH = 20f
            baseRefractionAmt = 40f
            baseBacking = if (isNight) 0.26f else 0.24f
            baseHighlightW = 0.90f
            baseHighlightAlpha = 0.68f
        }
        LiquidGlassVariant.Clear -> {
            baseBlur = 0f
            baseRefractionH = 14f
            baseRefractionAmt = 32f
            baseBacking = 0.14f
            baseHighlightW = 0.85f
            baseHighlightAlpha = 0.66f
        }
        is LiquidGlassVariant.Tinted -> {
            baseBlur = 3f
            baseRefractionH = 13f
            baseRefractionAmt = 28f
            baseBacking = if (isNight) 0.54f else 0.64f
            baseHighlightW = 0.85f
            baseHighlightAlpha = 0.76f
        }
    }

    // Reduce Transparency (07:11)：在 FullRefraction 下继续保持 drawBackdrop 激活并启用 32dp 重度磨砂模糊，关闭透镜扭曲
    val realtimeAllowed = tier.usesRealtimeBackdrop
    val lensAllowed = tier.usesLensRefraction && !accessibility.reduceTransparency

    val effectiveRefractionH = if (lensAllowed) baseRefractionH * reveal else 0f
    val effectiveRefractionAmt = if (lensAllowed) {
        baseRefractionAmt * (0.65f + 0.35f * focusFactor) * reveal
    } else {
        0f
    }
    val targetBlur = if (accessibility.reduceTransparency) 32f else baseBlur
    val effectiveBlur = if (realtimeAllowed) targetBlur * reveal else 0f

    val unfocusedBackingBoost = 0.10f * (1f - focusFactor)
    val targetBacking = when {
        tier == GlassRenderTier.Off -> 1f
        accessibility.reduceTransparency && realtimeAllowed ->
            (if (isNight) 0.60f else 0.54f) + 0.06f * (1f - focusFactor)
        accessibility.reduceTransparency ->
            if (isNight) 0.90f else 0.86f
        else -> (baseBacking + unfocusedBackingBoost).coerceIn(0f, 0.94f)
    }
    val effectiveBacking = if (tier == GlassRenderTier.Off) 1f else targetBacking * reveal

    // Increase Contrast (07:16)：鲜明 1.6dp 高对比玻璃轮廓边
    val contrastWidth = if (accessibility.increaseContrast) max(baseHighlightW, 1.60f) else baseHighlightW
    val rawHighlightAlpha = baseHighlightAlpha * (0.50f + 0.50f * focusFactor) * reveal
    val effectiveHighlightAlpha = if (accessibility.increaseContrast) {
        (max(rawHighlightAlpha, 0.88f * reveal)).coerceAtMost(1f)
    } else {
        rawHighlightAlpha
    }

    return ResolvedLiquidGlassOptics(
        useRealtimeBackdrop = realtimeAllowed,
        useLensRefraction = lensAllowed,
        chromaticAberration = lensAllowed,
        blurRadiusDp = effectiveBlur,
        refractionHeightDp = effectiveRefractionH,
        refractionAmountDp = effectiveRefractionAmt,
        backingAlpha = effectiveBacking,
        highlightWidthDp = contrastWidth,
        highlightAlpha = effectiveHighlightAlpha,
        layerAlpha = layerAlpha,
        enableSpringMorph = !accessibility.reduceMotion,
    )
}

private fun ensureContrastWithWhite(
    tint: Color,
    backgroundLuminance: Float,
    fillAlpha: Float,
): Color {
    val bg = Color(backgroundLuminance, backgroundLuminance, backgroundLuminance, 1f)
    var candidate = tint
    var step = 0
    while (step < 8) {
        val composited = compositeOver(candidate.copy(alpha = fillAlpha), bg)
        if (calculateContrastRatio(Color.White, composited) >= 4.55f) {
            return candidate
        }
        candidate = blendColor(candidate, Color.Black, 0.12f)
        step++
    }
    return candidate
}

internal fun compositeOver(fg: Color, bg: Color): Color {
    val a = fg.alpha.coerceIn(0f, 1f)
    val inv = 1f - a
    return Color(
        red = (fg.red * a + bg.red * inv).coerceIn(0f, 1f),
        green = (fg.green * a + bg.green * inv).coerceIn(0f, 1f),
        blue = (fg.blue * a + bg.blue * inv).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

private fun blendColor(a: Color, b: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    val inv = 1f - t
    return Color(
        red = (a.red * inv + b.red * t).coerceIn(0f, 1f),
        green = (a.green * inv + b.green * t).coerceIn(0f, 1f),
        blue = (a.blue * inv + b.blue * t).coerceIn(0f, 1f),
        alpha = (a.alpha * inv + b.alpha * t).coerceIn(0f, 1f),
    )
}

private fun rgbToHsv(r: Float, g: Float, b: Float): FloatArray {
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val delta = maxC - minC
    val h = when {
        delta <= 1e-5f -> 0f
        maxC == r -> 60f * (((g - b) / delta) % 6f)
        maxC == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = if (maxC <= 1e-5f) 0f else (delta / maxC)
    return floatArrayOf(h, s, maxC)
}

private fun hsvToColor(hDeg: Float, s: Float, v: Float): Color {
    val h = ((hDeg % 360f) + 360f) % 360f
    val c = v * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}
