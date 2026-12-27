package com.github.wangbo96.liquidplayer.design.glass

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.wangbo96.liquidplayer.design.theme.LiquidGlassPalette
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidColors
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidPalette
import com.github.wangbo96.liquidplayer.design.theme.LocalMotionSpecularAngle
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh

/**
 * 单个 iOS 26 四层液态玻璃表面的完整光学参数配置。
 */
@Immutable
data class LiquidGlassSpec(
    val refractionHeight: Dp = 14.dp,
    val refractionAmount: Dp = 32.dp,
    val depthEffect: Boolean = true,
    val chromaticAberration: Boolean = true,
    val surfaceAlphaScale: Float = 0.20f,
    val highlightWidth: Dp = 0.80.dp,
    val highlightAlpha: Float = 0.62f,
    val shadowRadius: Dp = 16.dp,
    val shadowAlpha: Float = 0.10f,
    val drawDomeGloss: Boolean = true,
    val drawInnerCaustic: Boolean = true,
    val drawFresnelRim: Boolean = true,
    val tintOverlay: Color = Color.Unspecified,
    val backingAlpha: Float = 0.12f,
    val blurRadius: Dp = 3.dp,
    val enableVibrancy: Boolean = true,
    val brightnessOffset: Float = 0f,
    val contrastScale: Float = 1.04f,
    val saturationScale: Float = 1.18f,
    val highlightBlurRadius: Dp = 1.0.dp,
    val specularIntensity: Float = 0.82f,
    val specularFalloff: Float = 1.65f,
    val shadowOffsetY: Dp = 4.dp,
    val innerShadowRadius: Dp = 2.5.dp,
    val innerShadowAlpha: Float = 0.20f,
    val localizedHaloAlpha: Float = 0f,
    val localizedHaloSpread: Dp = 34.dp,
    val allowMotionSpecular: Boolean = true,
)

/**
 * Liquid Player 官方 iOS 26 液态玻璃材质预设集。
 */
object LiquidGlassSpecs {
    val RegularThin = LiquidGlassSpec(
        refractionHeight = 15.dp,
        refractionAmount = 34.dp,
        depthEffect = true,
        chromaticAberration = true,
        surfaceAlphaScale = 0.18f,
        highlightWidth = 0.80.dp,
        highlightAlpha = 0.62f,
        shadowRadius = 16.dp,
        shadowOffsetY = 4.dp,
        shadowAlpha = 0.10f,
        backingAlpha = 0.12f,
        blurRadius = 3.dp,
        enableVibrancy = true,
        contrastScale = 1.04f,
        saturationScale = 1.18f,
        specularIntensity = 0.82f,
        specularFalloff = 1.65f,
        innerShadowRadius = 2.5.dp,
        innerShadowAlpha = 0.20f,
        allowMotionSpecular = true,
    )

    val RegularThick = LiquidGlassSpec(
        refractionHeight = 20.dp,
        refractionAmount = 40.dp,
        depthEffect = true,
        chromaticAberration = true,
        surfaceAlphaScale = 0.22f,
        highlightWidth = 0.90.dp,
        highlightAlpha = 0.68f,
        shadowRadius = 28.dp,
        shadowOffsetY = 8.dp,
        shadowAlpha = 0.18f,
        backingAlpha = 0.24f,
        blurRadius = 20.dp,
        enableVibrancy = true,
        contrastScale = 1.05f,
        saturationScale = 1.28f,
        highlightBlurRadius = 1.2.dp,
        specularIntensity = 0.88f,
        specularFalloff = 1.55f,
        innerShadowRadius = 4.dp,
        innerShadowAlpha = 0.24f,
        allowMotionSpecular = false,
    )

    val Clear = LiquidGlassSpec(
        refractionHeight = 14.dp,
        refractionAmount = 32.dp,
        depthEffect = true,
        chromaticAberration = true,
        surfaceAlphaScale = 0.18f,
        highlightWidth = 0.85.dp,
        highlightAlpha = 0.66f,
        shadowRadius = 0.dp,
        shadowOffsetY = 0.dp,
        shadowAlpha = 0f,
        backingAlpha = 0.14f,
        blurRadius = 0.dp,
        enableVibrancy = true,
        contrastScale = 1.02f,
        saturationScale = 1.10f,
        specularIntensity = 0.86f,
        specularFalloff = 1.65f,
        innerShadowRadius = 2.5.dp,
        innerShadowAlpha = 0.22f,
        localizedHaloAlpha = 0f,
        localizedHaloSpread = 34.dp,
        allowMotionSpecular = false,
    )

    val Card = RegularThin.copy(
        refractionHeight = 15.dp,
        refractionAmount = 30.dp,
        surfaceAlphaScale = 0.22f,
        shadowRadius = 14.dp,
        shadowAlpha = 0.08f,
    )

    val ClearLiquidBar = RegularThin.copy(
        refractionHeight = 16.dp,
        refractionAmount = 36.dp,
        shadowRadius = 18.dp,
    )

    val ChromeBar = ClearLiquidBar

    val ClearLiquidControl = RegularThin.copy(
        refractionHeight = 13.dp,
        refractionAmount = 28.dp,
        shadowRadius = 12.dp,
        shadowAlpha = 0.08f,
    )

    val FloatingButton = RegularThin.copy(
        refractionHeight = 12.dp,
        refractionAmount = 26.dp,
        shadowRadius = 12.dp,
        shadowAlpha = 0.09f,
    )

    val Toast = RegularThick.copy(
        refractionHeight = 14.dp,
        refractionAmount = 30.dp,
        shadowRadius = 22.dp,
        shadowOffsetY = 6.dp,
        shadowAlpha = 0.16f,
        backingAlpha = 0.26f,
    )

    val Modal = RegularThick

    val DropletLens = LiquidGlassSpec(
        refractionHeight = 14.dp,
        refractionAmount = 28.dp,
        depthEffect = true,
        chromaticAberration = true,
        surfaceAlphaScale = 0.04f,
        highlightWidth = 0.90.dp,
        highlightAlpha = 0.86f,
        shadowRadius = 12.dp,
        shadowAlpha = 0.18f,
        backingAlpha = 0f,
        blurRadius = 0.dp,
        enableVibrancy = false,
    )

    val PlayerHud = Clear
}

internal fun resolveSpecForVariant(
    variant: LiquidGlassVariant?,
    fallbackSpec: LiquidGlassSpec,
    isNight: Boolean,
): LiquidGlassSpec {
    return when (variant) {
        null -> fallbackSpec
        LiquidGlassVariant.RegularThin -> LiquidGlassSpecs.RegularThin.copy(
            backingAlpha = if (isNight) 0.14f else 0.12f,
        )
        LiquidGlassVariant.RegularThick -> LiquidGlassSpecs.RegularThick.copy(
            backingAlpha = if (isNight) 0.26f else 0.24f,
        )
        LiquidGlassVariant.Clear -> LiquidGlassSpecs.Clear
        is LiquidGlassVariant.Tinted -> LiquidGlassSpecs.RegularThin.copy(
            refractionHeight = 13.dp,
            refractionAmount = 28.dp,
            blurRadius = 3.dp,
            backingAlpha = 0f,
            surfaceAlphaScale = 0f,
            drawDomeGloss = true,
            highlightWidth = 0.85.dp,
            highlightAlpha = 0.78f,
            specularIntensity = 0.90f,
            specularFalloff = 1.50f,
            shadowRadius = 14.dp,
            shadowOffsetY = 3.dp,
            shadowAlpha = 0.22f,
            innerShadowRadius = 3.dp,
            innerShadowAlpha = 0.28f,
            allowMotionSpecular = false,
        )
    }
}

/**
 * 为可组合项挂载 iOS 26 四层液态玻璃渲染管线：
 * - 真实光学显影（[opticalReveal]）：画布在首段 `22%` 显形，全程连续插值透镜曲率、散射模糊、高光与阴影；
 * - 彩色海报透光阴影与亮度自适应（[ambientShadowTint]、[backdropLuminance]）：混入约 `26%` 海报色相并随底层亮度动态加深分离阴影；
 * - 真实无障碍「降低透明度」（`32dp` 重度磨砂模糊透出柔和背景色）与「增强对比度」（`1.6dp` 醒目高对比轮廓边）。
 */
fun Modifier.liquidGlass(
    shape: Shape = ContinuousRoundedCornerShape(22.dp),
    backdrop: Backdrop? = null,
    tier: GlassRenderTier? = null,
    palette: LiquidGlassPalette? = null,
    spec: LiquidGlassSpec = LiquidGlassSpecs.Card,
    forceDarkGlass: Boolean = false,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    exportedBackdrop: LayerBackdrop? = null,
    variant: LiquidGlassVariant? = null,
    opticalReveal: Float = 1f,
    contentOverlapFraction: Float = 0f,
    ambientShadowTint: Color = Color.Unspecified,
    backdropLuminance: Float = Float.NaN,
): Modifier = composed {
    val context = LocalContext.current
    val contentBackdrop = LocalContentBackdrop.current
    val wallBackdrop = LocalWallBackdrop.current
    val resolvedBackdrop = backdrop
        ?: if (contentBackdrop !== emptyBackdrop()) contentBackdrop else wallBackdrop
    val resolvedTier = (tier ?: LocalGlassRenderTier.current).resolve(context)
    val a11y = LocalLiquidAccessibility.current
    val isNight = forceDarkGlass || LocalIsNight.current
    val effectiveSpec = remember(variant, spec, isNight) {
        resolveSpecForVariant(variant = variant, fallbackSpec = spec, isNight = isNight)
    }

    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    val focusFactor by animateFloatAsState(
        targetValue = if (isWindowFocused) 1f else 0f,
        animationSpec = if (a11y.reduceMotion) tween(durationMillis = 0) else tween(durationMillis = 220),
        label = "liquid_glass_window_focus",
    )

    val reveal = opticalReveal.coerceIn(0f, 1f)
    // 光学显影：画布前 22% 即达到不透明承载态，0..1 全程依靠透镜曲率与散射强度从平直空气凝聚成形
    val layerAlpha = (reveal / 0.22f).coerceIn(0f, 1f)
    val overlap = contentOverlapFraction.coerceIn(0f, 1f)

    val basePalette = palette ?: if (forceDarkGlass || variant == LiquidGlassVariant.Clear) {
        remember { LiquidGlassPalette.playerHud() }
    } else {
        LocalLiquidPalette.current
    }
    // 彩色透光焦散溢色：当悬浮栏下方有鲜艳海报滚过时，向底部内焦散边混入 26% 环境色相
    val resolvedPalette = remember(basePalette, ambientShadowTint) {
        if (ambientShadowTint != Color.Unspecified && ambientShadowTint.alpha > 0.01f) {
            basePalette.copy(
                causticBottom = lerp(
                    basePalette.causticBottom,
                    ambientShadowTint.copy(alpha = basePalette.causticBottom.alpha),
                    0.26f,
                ),
                causticMid = lerp(
                    basePalette.causticMid,
                    ambientShadowTint.copy(alpha = basePalette.causticMid.alpha),
                    0.22f,
                ),
            )
        } else {
            basePalette
        }
    }

    val extendedColors = LocalLiquidColors.current
    val surfaceBaseColor = if (forceDarkGlass || variant == LiquidGlassVariant.Clear) {
        Color(0xFF0C1018)
    } else {
        extendedColors.surface
    }

    // 增强对比度（07:16）：1.6dp 醒目高对比轮廓边
    val highContrastBorderColor = when {
        forceDarkGlass || variant == LiquidGlassVariant.Clear || isNight ->
            Color.White.copy(alpha = 0.90f * reveal)
        else ->
            Color(0xFF0F172A).copy(alpha = 0.88f * reveal)
    }
    val solidBorderColor = if (a11y.increaseContrast) {
        highContrastBorderColor
    } else if (forceDarkGlass || variant == LiquidGlassVariant.Clear) {
        Color(0xFF2D3748)
    } else {
        extendedColors.cardBorder
    }

    val effectiveLumHint = if (variant is LiquidGlassVariant.Tinted && !variant.backgroundLuminanceHint.isNaN()) {
        variant.backgroundLuminanceHint
    } else {
        backdropLuminance
    }

    val tintedColors = if (variant is LiquidGlassVariant.Tinted) {
        remember(variant.seedColor, effectiveLumHint, isNight, a11y.increaseContrast, a11y.reduceTransparency, resolvedTier) {
            computeAdaptiveTintedGlassColors(
                seedColor = variant.seedColor,
                backgroundLuminance = effectiveLumHint,
                isNight = isNight,
                increaseContrast = a11y.increaseContrast,
                reduceTransparency = a11y.reduceTransparency || resolvedTier == GlassRenderTier.Off,
            )
        }
    } else {
        null
    }

    val haloAlpha = effectiveSpec.localizedHaloAlpha * reveal
    val localizedHaloModifier = if (haloAlpha > 0.005f && resolvedTier != GlassRenderTier.Off) {
        Modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f) {
                return@drawWithCache onDrawBehind {}
            }
            val spreadPx = effectiveSpec.localizedHaloSpread.toPx()
            val haloW = w + spreadPx * 2f
            val haloH = h + spreadPx * 2f
            val radius = max(haloW, haloH) * 0.52f
            val center = Offset(w * 0.5f, h * 0.5f)
            val haloBrush = Brush.radialGradient(
                0.0f to Color.Black.copy(alpha = haloAlpha),
                0.55f to Color.Black.copy(alpha = haloAlpha * 0.52f),
                0.82f to Color.Black.copy(alpha = haloAlpha * 0.16f),
                1.0f to Color.Transparent,
                center = center,
                radius = radius.coerceAtLeast(1f),
            )
            val haloCorner = (min(haloW, haloH) * 0.5f).coerceAtLeast(12f)
            val haloPath = Path().also { path ->
                buildIosContinuousRoundedRectPath(
                    outPath = path,
                    left = -spreadPx,
                    top = -spreadPx,
                    right = -spreadPx + haloW,
                    bottom = -spreadPx + haloH,
                    topLeftRadius = haloCorner,
                )
            }
            onDrawBehind {
                drawPath(
                    path = haloPath,
                    brush = haloBrush,
                )
            }
        }
    } else {
        Modifier
    }

    val combinedLayerBlock: (GraphicsLayerScope.() -> Unit)? = if (layerBlock != null || layerAlpha < 0.999f) {
        {
            if (layerAlpha < 0.999f) {
                alpha = layerAlpha
            }
            layerBlock?.invoke(this)
        }
    } else {
        null
    }

    when {
        resolvedTier == GlassRenderTier.Off -> {
            val solidColor = when {
                tintedColors != null -> tintedColors.fillMid
                effectiveSpec.tintOverlay != Color.Unspecified -> effectiveSpec.tintOverlay
                forceDarkGlass || variant == LiquidGlassVariant.Clear -> Color(0xE6101520)
                else -> surfaceBaseColor
            }
            this
                .then(if (combinedLayerBlock != null) Modifier.graphicsLayer(combinedLayerBlock) else Modifier)
                .clip(shape)
                .drawWithCache {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val borderStroke = Stroke(width = if (a11y.increaseContrast) 1.6.dp.toPx() else 1.dp.toPx())
                    onDrawWithContent {
                        drawOutline(outline = outline, color = solidColor)
                        drawContent()
                        drawOutline(
                            outline = outline,
                            color = if (a11y.increaseContrast) highContrastBorderColor else (tintedColors?.causticRim ?: solidBorderColor),
                            style = borderStroke,
                        )
                    }
                }
        }

        // FullRefraction（含开启 Reduce Transparency 时的 32dp 重度磨砂模糊真透色路径 07:11）
        resolvedTier.usesRealtimeBackdrop && resolvedBackdrop !== emptyBackdrop() -> {
            val useLens = resolvedTier.usesLensRefraction &&
                !a11y.reduceTransparency &&
                shape is CornerBasedShape &&
                effectiveSpec.refractionHeight > 0.dp &&
                effectiveSpec.refractionAmount > 0.dp

            val shadowProvider: (() -> Shadow?)? =
                if (effectiveSpec.shadowRadius > 0.dp && effectiveSpec.shadowAlpha > 0f && reveal > 0.02f) {
                    {
                        val (adaptiveShadowColor, _) = computeAdaptiveShadowColorAndAlpha(
                            baseShadowAlpha = effectiveSpec.shadowAlpha,
                            isNight = isNight,
                            contentOverlapFraction = overlap,
                            backdropLuminance = backdropLuminance,
                            ambientShadowTint = ambientShadowTint,
                            opticalReveal = reveal,
                        )
                        val shadowColor = tintedColors?.shadowColor?.let { tc ->
                            tc.copy(alpha = tc.alpha * reveal)
                        } ?: adaptiveShadowColor
                        Shadow(
                            radius = effectiveSpec.shadowRadius,
                            offset = DpOffset(0.dp, effectiveSpec.shadowOffsetY),
                            color = shadowColor,
                        )
                    }
                } else {
                    null
                }

            val innerShadowProvider: (() -> InnerShadow?)? =
                if (effectiveSpec.innerShadowRadius > 0.dp && effectiveSpec.innerShadowAlpha > 0f && reveal > 0.02f) {
                    {
                        InnerShadow(
                            radius = effectiveSpec.innerShadowRadius,
                            offset = DpOffset(0.dp, 1.dp),
                            color = Color.White.copy(alpha = effectiveSpec.innerShadowAlpha * reveal),
                        )
                    }
                } else {
                    null
                }

            val specularAngle = if (effectiveSpec.allowMotionSpecular && !forceDarkGlass) {
                LocalMotionSpecularAngle.current
            } else {
                LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG
            }

            val effectiveHighlightWidth = if (a11y.increaseContrast) {
                maxOf(effectiveSpec.highlightWidth, 1.60.dp)
            } else {
                effectiveSpec.highlightWidth
            }
            val rawHighlightAlpha = effectiveSpec.highlightAlpha * (0.50f + 0.50f * focusFactor) * reveal
            val effectiveHighlightAlpha = if (a11y.increaseContrast) {
                maxOf(rawHighlightAlpha, 0.88f * reveal).coerceAtMost(1f)
            } else {
                rawHighlightAlpha
            }

            val surfaceCache = remember { CrystalSurfaceCache() }
            val edgeCache = remember { CrystalEdgeCache() }
            val unfocusedBackingBoost = 0.10f * (1f - focusFactor)
            val luminanceBackingDelta = if (!backdropLuminance.isNaN()) {
                val lum = backdropLuminance.coerceIn(0f, 1f)
                if (isNight) (lum * 0.04f) else ((1f - lum) * 0.03f)
            } else {
                0f
            }
            val targetBaseBacking = if (a11y.reduceTransparency) {
                (if (isNight) 0.60f else 0.54f) + 0.06f * (1f - focusFactor)
            } else {
                effectiveSpec.backingAlpha + unfocusedBackingBoost + luminanceBackingDelta
            }
            val backingAlpha = resolveBackingAlpha(
                baseAlpha = targetBaseBacking,
                isNight = isNight,
                isLightweight = false,
            ) * reveal

            val effectiveRefractionHeight = effectiveSpec.refractionHeight * reveal
            val effectiveRefractionAmount = effectiveSpec.refractionAmount *
                (0.65f + 0.35f * focusFactor) * reveal
            val targetBlurDp = if (a11y.reduceTransparency) 32.dp else effectiveSpec.blurRadius
            val effectiveBlurRadius = targetBlurDp * reveal
            val satScale = tintedColors?.effectiveSaturationScale ?: effectiveSpec.saturationScale
            val brightOffset = tintedColors?.brightnessOffset ?: effectiveSpec.brightnessOffset

            this
                .then(localizedHaloModifier)
                .drawBackdrop(
                    backdrop = resolvedBackdrop,
                    shape = { shape },
                    effects = {
                        if (effectiveSpec.enableVibrancy) {
                            vibrancy()
                            colorControls(
                                brightness = brightOffset,
                                contrast = effectiveSpec.contrastScale,
                                saturation = satScale,
                            )
                        }
                        if (effectiveBlurRadius > 0.25.dp) {
                            blur(radius = effectiveBlurRadius.toPx())
                        }
                        if (useLens && effectiveRefractionAmount > 0.5.dp && effectiveRefractionHeight > 0.5.dp) {
                            lens(
                                refractionHeight = effectiveRefractionHeight.toPx(),
                                refractionAmount = effectiveRefractionAmount.toPx(),
                                depthEffect = effectiveSpec.depthEffect,
                                chromaticAberration = effectiveSpec.chromaticAberration,
                            )
                        }
                    },
                    highlight = {
                        if (effectiveHighlightAlpha > 0.01f && !a11y.increaseContrast) {
                            Highlight(
                                width = effectiveHighlightWidth,
                                blurRadius = effectiveSpec.highlightBlurRadius,
                                alpha = effectiveHighlightAlpha,
                                style = HighlightStyle.Default(
                                    intensity = effectiveSpec.specularIntensity,
                                    angle = specularAngle,
                                    falloff = effectiveSpec.specularFalloff,
                                ),
                            )
                        } else {
                            null
                        }
                    },
                    shadow = shadowProvider,
                    innerShadow = innerShadowProvider,
                    layerBlock = combinedLayerBlock,
                    exportedBackdrop = exportedBackdrop,
                    onDrawSurface = {
                        if (tintedColors != null) {
                            drawTintedCrystalSurface(
                                tinted = tintedColors,
                                density = density,
                                drawDome = effectiveSpec.drawDomeGloss,
                                alphaScale = reveal,
                            )
                        } else {
                            surfaceCache.draw(
                                drawScope = this,
                                shape = shape,
                                palette = resolvedPalette,
                                spec = effectiveSpec,
                                isNight = isNight,
                                surfaceBaseColor = surfaceBaseColor,
                                backingAlpha = backingAlpha,
                                alphaMultiplier = effectiveSpec.surfaceAlphaScale * reveal,
                            )
                        }
                    },
                    onDrawFront = {
                        if (a11y.increaseContrast) {
                            val outline = shape.createOutline(size, layoutDirection, this)
                            val clipPath = outline.toClipPath()
                            clipPath(clipPath) {
                                drawOutline(
                                    outline = outline,
                                    color = highContrastBorderColor,
                                    style = Stroke(width = 1.6.dp.toPx() * 2f),
                                )
                            }
                        } else if (tintedColors != null) {
                            val outline = shape.createOutline(size, layoutDirection, this)
                            val clipPath = outline.toClipPath()
                            clipPath(clipPath) {
                                drawOutline(
                                    outline = outline,
                                    color = tintedColors.causticRim.copy(alpha = tintedColors.causticRim.alpha * reveal),
                                    style = Stroke(width = effectiveHighlightWidth.toPx() * 2f),
                                )
                            }
                        } else if (effectiveSpec.drawInnerCaustic && reveal > 0.05f) {
                            edgeCache.draw(
                                drawScope = this,
                                shape = shape,
                                palette = resolvedPalette,
                                highlightWidth = effectiveHighlightWidth,
                                highlightAlpha = effectiveHighlightAlpha * 0.58f,
                                drawInnerCaustic = true,
                                drawOuterFresnel = false,
                            )
                        }
                    },
                )
        }

        else -> {
            // Lightweight 降级分支（API 24-32 或无可用 Backdrop）
            val fallbackAlphaMultiplier = (if (a11y.reduceTransparency) {
                0.24f
            } else {
                effectiveSpec.surfaceAlphaScale.coerceIn(0.28f, 0.82f)
            }) * reveal
            val fallbackBackingAlpha = (when {
                a11y.reduceTransparency -> if (isNight) 0.90f else 0.86f
                else -> resolveBackingAlpha(
                    baseAlpha = (effectiveSpec.backingAlpha * 2.1f).coerceAtLeast(0.34f),
                    isNight = isNight,
                    isLightweight = true,
                )
            }) * reveal

            val shadowModifier = if (effectiveSpec.shadowRadius > 0.dp && effectiveSpec.shadowAlpha > 0f && reveal > 0.02f) {
                Modifier.drawWithCache {
                    val w = size.width
                    val h = size.height
                    if (w <= 2f || h <= 2f) {
                        return@drawWithCache onDrawBehind {}
                    }
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val interiorPath = outline.toClipPath()
                    val (adaptiveShadowColor, effectiveAlpha) = computeAdaptiveShadowColorAndAlpha(
                        baseShadowAlpha = effectiveSpec.shadowAlpha,
                        isNight = isNight,
                        contentOverlapFraction = overlap,
                        backdropLuminance = backdropLuminance,
                        ambientShadowTint = ambientShadowTint,
                        opticalReveal = reveal,
                    )
                    val blurRadiusPx = (effectiveSpec.shadowRadius.toPx() * 0.65f).coerceIn(2f, 20.dp.toPx())
                    val offsetYPx = effectiveSpec.shadowOffsetY.toPx().coerceIn(1.dp.toPx(), 8.dp.toPx())

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val androidPath = interiorPath.asAndroidPath()
                        val shadowColorArgb = (tintedColors?.shadowColor?.copy(alpha = effectiveAlpha) ?: adaptiveShadowColor).toArgb()
                        val shadowPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                            style = AndroidPaint.Style.FILL
                            color = shadowColorArgb
                            maskFilter = BlurMaskFilter(blurRadiusPx, BlurMaskFilter.Blur.NORMAL)
                        }
                        onDrawBehind {
                            clipPath(interiorPath, clipOp = ClipOp.Difference) {
                                translate(top = offsetYPx) {
                                    drawIntoCanvas { canvas ->
                                        canvas.nativeCanvas.drawPath(androidPath, shadowPaint)
                                    }
                                }
                            }
                        }
                    } else {
                        val outerColor = adaptiveShadowColor.copy(alpha = effectiveAlpha * 0.42f)
                        val innerColor = adaptiveShadowColor.copy(alpha = effectiveAlpha * 0.58f)
                        val outerStroke = Stroke(width = (blurRadiusPx * 0.55f).coerceAtLeast(2f))
                        val innerStroke = Stroke(width = (blurRadiusPx * 0.25f).coerceAtLeast(1f))
                        onDrawBehind {
                            clipPath(interiorPath, clipOp = ClipOp.Difference) {
                                translate(top = offsetYPx) {
                                    drawOutline(outline = outline, color = outerColor, style = outerStroke)
                                    drawOutline(outline = outline, color = innerColor, style = innerStroke)
                                }
                            }
                        }
                    }
                }
            } else {
                Modifier
            }

            this
                .then(localizedHaloModifier)
                .then(if (combinedLayerBlock != null) Modifier.graphicsLayer(combinedLayerBlock) else Modifier)
                .then(shadowModifier)
                .clip(shape)
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) {
                        return@drawWithCache onDrawWithContent { drawContent() }
                    }

                    val outline = shape.createOutline(size, layoutDirection, this)
                    val clipBoundary = outline.toClipPath()
                    val contrastStroke = if (a11y.increaseContrast) {
                        Stroke(width = 1.60.dp.toPx() * 2f)
                    } else {
                        null
                    }

                    val surfaceParams = if (tintedColors == null) {
                        buildCrystalSurfaceDrawData(
                            width = w,
                            height = h,
                            density = density,
                            palette = resolvedPalette,
                            spec = effectiveSpec,
                            isNight = isNight,
                            surfaceBaseColor = surfaceBaseColor,
                            backingAlpha = fallbackBackingAlpha,
                            alphaMultiplier = fallbackAlphaMultiplier,
                        )
                    } else {
                        null
                    }

                    val edgeParams = if (tintedColors == null && !a11y.increaseContrast && (effectiveSpec.drawInnerCaustic || effectiveSpec.drawFresnelRim)) {
                        buildCrystalEdgeDrawData(
                            size = size,
                            layoutDirection = layoutDirection,
                            density = density,
                            shape = shape,
                            palette = resolvedPalette,
                            highlightWidth = effectiveSpec.highlightWidth,
                            highlightAlpha = effectiveSpec.highlightAlpha * reveal,
                            drawInnerCaustic = effectiveSpec.drawInnerCaustic,
                            drawOuterFresnel = effectiveSpec.drawFresnelRim,
                            densityScope = this,
                        )
                    } else {
                        null
                    }

                    onDrawWithContent {
                        if (tintedColors != null) {
                            drawTintedCrystalSurface(
                                tinted = tintedColors,
                                density = density,
                                drawDome = effectiveSpec.drawDomeGloss,
                                alphaScale = reveal,
                            )
                        } else if (surfaceParams != null) {
                            drawCrystalSurface(surfaceParams)
                        }
                        drawContent()
                        if (contrastStroke != null) {
                            clipPath(clipBoundary) {
                                drawOutline(
                                    outline = outline,
                                    color = highContrastBorderColor,
                                    style = contrastStroke,
                                )
                            }
                        } else if (tintedColors != null) {
                            clipPath(clipBoundary) {
                                drawOutline(
                                    outline = outline,
                                    color = tintedColors.causticRim.copy(alpha = tintedColors.causticRim.alpha * reveal),
                                    style = Stroke(width = 0.9.dp.toPx() * 2f),
                                )
                            }
                        } else if (edgeParams != null) {
                            drawCrystalEdge(edgeParams)
                        }
                    }
                }
        }
    }
}

/**
 * iOS 26 跨控件近距边缘镜面追光修饰符（`02:01` 菜单外框流光 & `02:03` PIN 键盘邻键照亮）：
 * 实时将根坐标系指尖触点 [globalTouchRootOffset] 映射至当前控件局部坐标，在朝向手指一侧的玻璃边缘点亮高锐度径向反光弧。
 */
fun Modifier.liquidProximityRimGlow(
    globalTouchRootOffset: Offset?,
    shape: Shape,
    radius: Dp = 118.dp,
    maxAlpha: Float = 0.80f,
): Modifier = composed {
    val a11y = LocalLiquidAccessibility.current
    if (a11y.reduceMotion) return@composed this

    var nodeRootTopLeft by remember { mutableStateOf(Offset.Unspecified) }
    var lastValidTouchRoot by remember { mutableStateOf(Offset.Unspecified) }
    if (globalTouchRootOffset != null && globalTouchRootOffset != Offset.Unspecified) {
        lastValidTouchRoot = globalTouchRootOffset
    }

    val glowVisibility by animateFloatAsState(
        targetValue = if (globalTouchRootOffset != null && globalTouchRootOffset != Offset.Unspecified) 1f else 0f,
        animationSpec = tween(durationMillis = if (globalTouchRootOffset != null) 45 else 150),
        label = "liquid_proximity_rim_glow",
    )

    val reusableClipPath = remember { Path() }

    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                nodeRootTopLeft = coords.positionInRoot()
            }
        }
        .drawWithContent {
            drawContent()
            if (glowVisibility > 0.01f &&
                nodeRootTopLeft != Offset.Unspecified &&
                lastValidTouchRoot != Offset.Unspecified &&
                size.width > 2f &&
                size.height > 2f
            ) {
                val localCenter = lastValidTouchRoot - nodeRootTopLeft
                val nearestX = localCenter.x.coerceIn(0f, size.width)
                val nearestY = localCenter.y.coerceIn(0f, size.height)
                val distToBox = hypot(localCenter.x - nearestX, localCenter.y - nearestY)
                val radiusPx = radius.toPx().coerceAtLeast(16f)

                if (distToBox < radiusPx) {
                    val peakAlpha = (maxAlpha * glowVisibility).coerceIn(0f, 1f)
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val clipBoundary = outline.toClipPath(reusableClipPath)
                    val rimBrush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = peakAlpha),
                        0.46f to Color.White.copy(alpha = peakAlpha * 0.52f),
                        0.80f to Color.White.copy(alpha = peakAlpha * 0.16f),
                        1.0f to Color.Transparent,
                        center = localCenter,
                        radius = radiusPx,
                    )
                    val washBrush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = peakAlpha * 0.16f),
                        0.72f to Color.Transparent,
                        center = localCenter,
                        radius = radiusPx * 0.88f,
                    )
                    clipPath(clipBoundary) {
                        drawRect(brush = washBrush)
                        drawOutline(
                            outline = outline,
                            brush = rimBrush,
                            style = Stroke(width = 1.65.dp.toPx() * 2f),
                        )
                    }
                }
            }
        }
}

/**
 * 全局统一的按钮与控件弹性动画参数（对齐锚定菜单 `1.074x` 干脆微弹手感）：
 * - 几何/缩放类属性统一使用低阻尼弹簧，产生一次清晰的自然过冲与柔和余振；
 * - 颜色与透明度类属性使用无过冲平滑曲线，避免 `alpha` 截断或闪烁。
 */
object LiquidMotionSpecs {
    /** 按钮按压回弹、状态弹跳与触发缩放的默认弹簧（对齐锚定菜单弹性节奏）。 */
    val ButtonElasticSpring = spring<Float>(dampingRatio = 0.56f, stiffness = 500f)

    /** 勾选框、单选圆点、图标切换等小尺寸状态变化的弹性弹簧。 */
    val ButtonBounceSpring = spring<Float>(dampingRatio = 0.58f, stiffness = 480f)

    /** 开关滑块、搜索球形变等位移/形态切换的柔和回弹弹簧。 */
    val ButtonSwitchGlideSpring = spring<Float>(dampingRatio = 0.62f, stiffness = 420f)

    /** 按钮禁用/按压高亮等透明度过渡曲线（平滑无过冲）。 */
    val ButtonSmoothFadeSpec = tween<Float>(durationMillis = 150)

    /** 按钮文字/图标颜色状态切换曲线（平滑无过冲）。 */
    val ButtonStateColorSpec = tween<Color>(durationMillis = 180)
}

/**
 * iOS 26 流体凝胶触控反馈与玻璃底焦散溢光修饰符（`01:50-01:56`、`07:28`）：
 * - 非消费式 `PointerEventPass.Initial` 追踪按下原点与实时位移，绝不拦截点击或滚动事件；
 * - **玻璃底焦散光池（Under-Glass Caustic Spill）**：在玻璃下方未裁剪阴影区（`+4dp` Y 偏移、外扩 `14dp`）投射柔和冰青白透光焦散光斑；
 * - **凝胶阻尼拖拽与守恒拉伸（Gel Squash & Stretch）**：拖拽时产生 `±6dp` 双曲正切阻尼跟手位移，并沿拖拽向量方向做体积守恒长轴拉伸与短轴微收，松手以低阻尼弹性回弹。
 */
fun Modifier.liquidTouchFeedback(
    enabled: Boolean = true,
    expandScale: Float = 1.06f,
    interactionSource: MutableInteractionSource? = null,
    enableGelDrag: Boolean = true,
    maxDragOffset: Dp = 6.dp,
): Modifier = composed {
    if (!enabled) return@composed this

    val a11y = LocalLiquidAccessibility.current
    val density = LocalDensity.current
    val externalPressed = interactionSource?.collectIsPressedAsState()?.value ?: false
    var pointerPressed by remember { mutableStateOf(false) }
    var downOffset by remember { mutableStateOf(Offset.Unspecified) }
    var touchOffset by remember { mutableStateOf(Offset.Unspecified) }
    val activePressed = externalPressed || pointerPressed

    val maxDragPx = with(density) { maxDragOffset.toPx() }
    val dampingSpanPx = with(density) { 36.dp.toPx().coerceAtLeast(1f) }

    var rawTargetTx = 0f
    var rawTargetTy = 0f
    var targetScaleX = if (activePressed && !a11y.reduceMotion) expandScale else 1f
    var targetScaleY = if (activePressed && !a11y.reduceMotion) expandScale else 1f

    if (activePressed && enableGelDrag && !a11y.reduceMotion &&
        downOffset != Offset.Unspecified && touchOffset != Offset.Unspecified
    ) {
        val dx = touchOffset.x - downOffset.x
        val dy = touchOffset.y - downOffset.y
        val dist = hypot(dx, dy)
        val dampedX = tanh(dx / dampingSpanPx)
        val dampedY = tanh(dy / dampingSpanPx)
        rawTargetTx = dampedX * maxDragPx
        rawTargetTy = dampedY * maxDragPx

        if (dist > 1.5f) {
            val stretch = hypot(dampedX, dampedY).coerceIn(0f, 1f)
            val nx = dx / dist
            val ny = dy / dist
            val majorBoost = 0.065f * stretch
            val minorSquash = 0.042f * stretch
            targetScaleX = expandScale + majorBoost * (nx * nx) - minorSquash * (ny * ny)
            targetScaleY = expandScale + majorBoost * (ny * ny) - minorSquash * (nx * nx)
        }
    }

    val elasticSpring = LiquidMotionSpecs.ButtonElasticSpring
    val scaleX by animateFloatAsState(
        targetValue = targetScaleX,
        animationSpec = if (a11y.reduceMotion) tween(0) else elasticSpring,
        label = "liquid_gel_scale_x",
    )
    val scaleY by animateFloatAsState(
        targetValue = targetScaleY,
        animationSpec = if (a11y.reduceMotion) tween(0) else elasticSpring,
        label = "liquid_gel_scale_y",
    )
    val tx by animateFloatAsState(
        targetValue = rawTargetTx,
        animationSpec = if (a11y.reduceMotion) tween(0) else elasticSpring,
        label = "liquid_gel_tx",
    )
    val ty by animateFloatAsState(
        targetValue = rawTargetTy,
        animationSpec = if (a11y.reduceMotion) tween(0) else elasticSpring,
        label = "liquid_gel_ty",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (activePressed) 1f else 0f,
        animationSpec = if (a11y.reduceMotion) {
            tween(durationMillis = 90)
        } else {
            spring(dampingRatio = 0.78f, stiffness = 600f)
        },
        label = "liquid_touch_glow_alpha",
    )

    this
        .pointerInput(enabled) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val activeChange = event.changes.firstOrNull { it.pressed }
                    if (activeChange != null) {
                        if (!pointerPressed) {
                            downOffset = activeChange.position
                        }
                        pointerPressed = true
                        touchOffset = activeChange.position
                    } else {
                        pointerPressed = false
                    }
                }
            }
        }
        .drawBehind {
            // 玻璃底透光焦散溢光（01:51 / 07:28）：取消硬路径裁剪，改用无边界椭圆多节点高斯羽化，彻底消除外圈截止环
            if (glowAlpha > 0.01f && size.width > 2f && size.height > 2f) {
                val dropYPx = 4.dp.toPx()
                val focusX = if (touchOffset != Offset.Unspecified) {
                    touchOffset.x.coerceIn(0f, size.width)
                } else {
                    size.width * 0.5f
                }
                val causticCenter = Offset(focusX + tx * 0.6f, size.height * 0.62f + dropYPx + ty * 0.6f)
                val radiusY = max(size.height * 0.5f + 22.dp.toPx(), 42.dp.toPx())
                val radiusX = max(radiusY, min(size.width * 0.46f + 24.dp.toPx(), 136.dp.toPx()))
                val scaleXFactor = (radiusX / radiusY).coerceAtLeast(1f)
                scale(scaleX = scaleXFactor, scaleY = 1f, pivot = causticCenter) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.00f to Color(0xFFEAF7FF).copy(alpha = 0.30f * glowAlpha),
                            0.24f to Color(0xFFD5F0FF).copy(alpha = 0.22f * glowAlpha),
                            0.48f to Color(0xFFB8E4FF).copy(alpha = 0.11f * glowAlpha),
                            0.70f to Color(0xFFB8E4FF).copy(alpha = 0.04f * glowAlpha),
                            0.88f to Color(0xFFB8E4FF).copy(alpha = 0.008f * glowAlpha),
                            1.00f to Color.Transparent,
                            center = causticCenter,
                            radius = radiusY,
                        ),
                        radius = radiusY,
                        center = causticCenter,
                    )
                }
            }
        }
        .graphicsLayer {
            this.scaleX = scaleX
            this.scaleY = scaleY
            this.translationX = tx
            this.translationY = ty
        }
        .drawWithContent {
            drawContent()
            if (glowAlpha > 0.01f && size.width > 2f && size.height > 2f) {
                val center = if (touchOffset != Offset.Unspecified) {
                    Offset(
                        x = touchOffset.x.coerceIn(0f, size.width),
                        y = touchOffset.y.coerceIn(0f, size.height),
                    )
                } else {
                    Offset(size.width * 0.5f, size.height * 0.5f)
                }
                val glowRadius = max(54.dp.toPx(), max(size.width, size.height) * 0.68f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color.White.copy(alpha = 0.24f * glowAlpha),
                        0.55f to Color.White.copy(alpha = 0.08f * glowAlpha),
                        1f to Color.Transparent,
                        center = center,
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = center,
                )
            }
        }
}

/**
 * 极薄半透明填充层（Thin Overlay Fill）：杜绝 Glass-on-Glass 嵌套折射。
 */
fun Modifier.thinOverlayFill(
    shape: Shape = ContinuousCapsuleShape,
    selected: Boolean = false,
    pressed: Boolean = false,
    danger: Boolean = false,
    forceDarkGlass: Boolean = false,
): Modifier = composed {
    val isNight = forceDarkGlass || LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current

    val fillColor = when {
        danger -> LiquidGlassVariant.Tinted.DangerRed.copy(
            alpha = when {
                pressed -> if (isNight) 0.28f else 0.20f
                selected -> if (isNight) 0.22f else 0.14f
                else -> if (isNight) 0.12f else 0.08f
            }
        )
        isNight -> Color.White.copy(
            alpha = when {
                pressed -> 0.18f
                selected -> 0.14f
                else -> 0.07f
            }
        )
        else -> Color(0xFF0F172A).copy(
            alpha = when {
                pressed -> 0.12f
                selected -> 0.09f
                else -> 0.05f
            }
        )
    }

    val borderColor = when {
        danger && (selected || a11y.increaseContrast) ->
            LiquidGlassVariant.Tinted.DangerRed.copy(alpha = if (a11y.increaseContrast) 0.78f else 0.48f)
        selected || a11y.increaseContrast -> if (isNight) {
            Color.White.copy(alpha = if (a11y.increaseContrast) 0.68f else 0.20f)
        } else {
            Color(0xFF0F172A).copy(alpha = if (a11y.increaseContrast) 0.58f else 0.13f)
        }
        else -> Color.Unspecified
    }

    this
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clipBoundary = outline.toClipPath()
            val stroke = if (borderColor != Color.Unspecified) {
                Stroke(width = (if (a11y.increaseContrast) 1.25.dp else 0.75.dp).toPx() * 2f)
            } else {
                null
            }
            onDrawWithContent {
                drawOutline(outline = outline, color = fillColor)
                drawContent()
                if (stroke != null) {
                    clipPath(clipBoundary) {
                        drawOutline(outline = outline, color = borderColor, style = stroke)
                    }
                }
            }
        }
}

private fun DrawScope.drawTintedCrystalSurface(
    tinted: AdaptiveTintedGlassColors,
    density: Float,
    drawDome: Boolean,
    alphaScale: Float = 1f,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val s = alphaScale.coerceIn(0f, 1f)

    drawRect(
        brush = Brush.verticalGradient(
            0f to tinted.fillTop.scaleAlpha(s),
            0.52f to tinted.fillMid.scaleAlpha(s),
            1f to tinted.fillBottom.scaleAlpha(s),
        )
    )

    if (drawDome) {
        val domeHeight = min(h * 0.30f, 13f * density)
        val domeInsetX = min(6f * density, w * 0.12f)
        val domeTop = 1f * density
        val domeBottom = (domeTop + domeHeight).coerceAtMost(h)
        if (domeBottom > domeTop && w > domeInsetX * 2f) {
            val radius = min(domeHeight * 0.5f, 8f * density)
            val domePath = Path().also { path ->
                buildIosContinuousRoundedRectPath(
                    outPath = path,
                    left = domeInsetX,
                    top = domeTop,
                    right = w - domeInsetX,
                    bottom = domeBottom,
                    topLeftRadius = radius,
                )
            }
            drawPath(
                path = domePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.26f * s), Color.Transparent),
                    startY = domeTop,
                    endY = domeBottom,
                ),
            )
        }
    }
}

private fun resolveBackingAlpha(
    baseAlpha: Float,
    isNight: Boolean,
    isLightweight: Boolean,
): Float {
    if (baseAlpha <= 0f) return 0f
    val nightAdjust = if (isNight) 1.06f else 1f
    val lightweightAdjust = if (isLightweight) 1.12f else 1f
    return (baseAlpha * nightAdjust * lightweightAdjust).coerceIn(0f, 0.92f)
}

private class CrystalSurfaceDrawData(
    val backingColor: Color,
    val fillBrush: Brush,
    val tintOverlay: Color,
    val spotBrush: Brush,
    val domeBrush: Brush?,
    val domePath: Path?,
)

private fun buildCrystalSurfaceDrawData(
    width: Float,
    height: Float,
    density: Float,
    palette: LiquidGlassPalette,
    spec: LiquidGlassSpec,
    isNight: Boolean,
    surfaceBaseColor: Color,
    backingAlpha: Float,
    alphaMultiplier: Float,
): CrystalSurfaceDrawData {
    val fillScale = alphaMultiplier.coerceIn(0f, 1f)
    val backingColor = if (backingAlpha > 0.001f) {
        surfaceBaseColor.copy(alpha = backingAlpha)
    } else {
        Color.Unspecified
    }

    val fillBrush = Brush.verticalGradient(
        0f to palette.fillTop.scaleAlpha(fillScale),
        0.52f to palette.fillMid.scaleAlpha(fillScale * 0.90f),
        1f to palette.fillBottom.scaleAlpha(fillScale),
    )

    val spotRadius = max(width * 0.48f, height * 0.45f).coerceAtLeast(1f)
    val spotBrush = Brush.radialGradient(
        colors = listOf(palette.ambientSpot.scaleAlpha(0.22f * (fillScale / 0.20f).coerceIn(0f, 1f)), Color.Transparent),
        center = Offset(width * 0.16f, min(height * 0.18f, 20f * density)),
        radius = spotRadius,
    )

    var domeBrush: Brush? = null
    var domePath: Path? = null

    if (spec.drawDomeGloss) {
        val domeHeight = min(height * 0.20f, 12f * density)
        val domeInsetX = min(6f * density, width * 0.08f)
        val domeTop = 1f * density
        val domeBottom = (domeTop + domeHeight).coerceAtMost(height)
        if (domeBottom > domeTop && width > domeInsetX * 2f) {
            val radius = min(domeHeight * 0.5f, 8f * density)
            val domeAlphaScale = (if (isNight) 0.42f else 0.30f) * (fillScale / 0.18f).coerceIn(0f, 1f)
            domeBrush = Brush.verticalGradient(
                colors = listOf(
                    palette.domeGlossTop.scaleAlpha(domeAlphaScale),
                    Color.Transparent,
                ),
                startY = domeTop,
                endY = domeBottom,
            )
            domePath = Path().also { path ->
                buildIosContinuousRoundedRectPath(
                    outPath = path,
                    left = domeInsetX,
                    top = domeTop,
                    right = width - domeInsetX,
                    bottom = domeBottom,
                    topLeftRadius = radius,
                )
            }
        }
    }

    return CrystalSurfaceDrawData(
        backingColor = backingColor,
        fillBrush = fillBrush,
        tintOverlay = spec.tintOverlay,
        spotBrush = spotBrush,
        domeBrush = domeBrush,
        domePath = domePath,
    )
}

private fun DrawScope.drawCrystalSurface(data: CrystalSurfaceDrawData) {
    if (data.backingColor != Color.Unspecified) {
        drawRect(color = data.backingColor)
    }
    drawRect(brush = data.fillBrush)
    if (data.tintOverlay != Color.Unspecified) {
        drawRect(color = data.tintOverlay)
    }
    drawRect(brush = data.spotBrush)
    val domeBrush = data.domeBrush
    val domePath = data.domePath
    if (domeBrush != null && domePath != null) {
        drawPath(
            path = domePath,
            brush = domeBrush,
        )
    }
}

private class CrystalEdgeDrawData(
    val outline: Outline,
    val clipBoundaryPath: Path,
    val causticBrush: Brush?,
    val causticStroke: Stroke?,
    val rimBrush: Brush?,
    val rimStroke: Stroke?,
)

private fun buildCrystalEdgeDrawData(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Float,
    shape: Shape,
    palette: LiquidGlassPalette,
    highlightWidth: Dp,
    highlightAlpha: Float,
    drawInnerCaustic: Boolean,
    drawOuterFresnel: Boolean,
    densityScope: Density,
    reusableClipPath: Path = Path(),
): CrystalEdgeDrawData? {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return null

    val clampedWidth = highlightWidth.coerceIn(0.dp, 2.5.dp)
    if (clampedWidth <= 0.dp || highlightAlpha <= 0f) return null

    val rimAlphaScale = (highlightAlpha / 0.62f).coerceIn(0f, 1.45f)
    val outline = shape.createOutline(size, layoutDirection, densityScope)
    val clipPath = outline.toClipPath(reusableClipPath)

    val causticBrush: Brush?
    val causticStroke: Stroke?
    if (drawInnerCaustic) {
        val causticAlphaScale = rimAlphaScale * 0.64f
        causticBrush = Brush.linearGradient(
            0f to Color.Transparent,
            0.58f to palette.causticMid.scaleAlpha(causticAlphaScale),
            1f to palette.causticBottom.scaleAlpha(causticAlphaScale),
            start = Offset.Zero,
            end = Offset(w, h),
        )
        causticStroke = Stroke(width = clampedWidth.value * 3.0f * density)
    } else {
        causticBrush = null
        causticStroke = null
    }

    val rimBrush: Brush?
    val rimStroke: Stroke?
    if (drawOuterFresnel) {
        rimBrush = Brush.linearGradient(
            0f to palette.rimTop.scaleAlpha(rimAlphaScale),
            0.5f to palette.rimMid.scaleAlpha(rimAlphaScale),
            1f to palette.rimBottom.scaleAlpha(rimAlphaScale),
            start = Offset.Zero,
            end = Offset(w, h),
        )
        rimStroke = Stroke(width = clampedWidth.value * 2f * density)
    } else {
        rimBrush = null
        rimStroke = null
    }

    return CrystalEdgeDrawData(
        outline = outline,
        clipBoundaryPath = clipPath,
        causticBrush = causticBrush,
        causticStroke = causticStroke,
        rimBrush = rimBrush,
        rimStroke = rimStroke,
    )
}

private fun DrawScope.drawCrystalEdge(data: CrystalEdgeDrawData) {
    if (data.causticBrush == null && data.rimBrush == null) return
    clipPath(data.clipBoundaryPath) {
        if (data.causticBrush != null && data.causticStroke != null) {
            drawOutline(
                outline = data.outline,
                brush = data.causticBrush,
                style = data.causticStroke,
            )
        }
        if (data.rimBrush != null && data.rimStroke != null) {
            drawOutline(
                outline = data.outline,
                brush = data.rimBrush,
                style = data.rimStroke,
            )
        }
    }
}

private class CrystalSurfaceCache {
    private val reusableClipPath = Path()
    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var cachedLayoutDir: LayoutDirection? = null
    private var cachedDensity = -1f
    private var cachedShape: Shape? = null
    private var cachedPalette: LiquidGlassPalette? = null
    private var cachedSpec: LiquidGlassSpec? = null
    private var cachedIsNight = false
    private var cachedSurfaceBase = Color.Unspecified
    private var cachedBackingAlpha = -1f
    private var cachedAlphaScale = -1f
    private var data: CrystalSurfaceDrawData? = null

    fun draw(
        drawScope: DrawScope,
        shape: Shape,
        palette: LiquidGlassPalette,
        spec: LiquidGlassSpec,
        isNight: Boolean,
        surfaceBaseColor: Color,
        backingAlpha: Float,
        alphaMultiplier: Float,
    ) {
        val w = drawScope.size.width
        val h = drawScope.size.height
        if (w <= 0f || h <= 0f) return

        val layoutDir = drawScope.layoutDirection
        val density = drawScope.density
        val geometryChanged = cachedWidth != w ||
            cachedHeight != h ||
            cachedLayoutDir != layoutDir ||
            cachedDensity != density ||
            cachedShape != shape

        if (geometryChanged) {
            val outline = shape.createOutline(drawScope.size, layoutDir, drawScope)
            outline.toClipPath(reusableClipPath)
        }

        val current = data
        if (current == null ||
            geometryChanged ||
            cachedPalette != palette ||
            cachedSpec != spec ||
            cachedIsNight != isNight ||
            cachedSurfaceBase != surfaceBaseColor ||
            cachedBackingAlpha != backingAlpha ||
            cachedAlphaScale != alphaMultiplier
        ) {
            cachedWidth = w
            cachedHeight = h
            cachedLayoutDir = layoutDir
            cachedDensity = density
            cachedShape = shape
            cachedPalette = palette
            cachedSpec = spec
            cachedIsNight = isNight
            cachedSurfaceBase = surfaceBaseColor
            cachedBackingAlpha = backingAlpha
            cachedAlphaScale = alphaMultiplier
            data = buildCrystalSurfaceDrawData(
                width = w,
                height = h,
                density = density,
                palette = palette,
                spec = spec,
                isNight = isNight,
                surfaceBaseColor = surfaceBaseColor,
                backingAlpha = backingAlpha,
                alphaMultiplier = alphaMultiplier,
            )
        }

        data?.let { surfaceData ->
            drawScope.clipPath(reusableClipPath) {
                drawCrystalSurface(surfaceData)
            }
        }
    }
}

private class CrystalEdgeCache {
    private val reusablePath = Path()
    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var cachedLayoutDir: LayoutDirection? = null
    private var cachedDensity = -1f
    private var cachedShape: Shape? = null
    private var cachedPalette: LiquidGlassPalette? = null
    private var cachedHighlightWidth = Dp.Unspecified
    private var cachedHighlightAlpha = -1f
    private var cachedCaustic = false
    private var cachedFresnel = false
    private var data: CrystalEdgeDrawData? = null

    fun draw(
        drawScope: DrawScope,
        shape: Shape,
        palette: LiquidGlassPalette,
        highlightWidth: Dp,
        highlightAlpha: Float,
        drawInnerCaustic: Boolean,
        drawOuterFresnel: Boolean,
    ) {
        val w = drawScope.size.width
        val h = drawScope.size.height
        if (w <= 2f || h <= 2f) return

        val layoutDir = drawScope.layoutDirection
        val density = drawScope.density
        if (cachedWidth != w ||
            cachedHeight != h ||
            cachedLayoutDir != layoutDir ||
            cachedDensity != density ||
            cachedShape != shape ||
            cachedPalette != palette ||
            cachedHighlightWidth != highlightWidth ||
            cachedHighlightAlpha != highlightAlpha ||
            cachedCaustic != drawInnerCaustic ||
            cachedFresnel != drawOuterFresnel
        ) {
            cachedWidth = w
            cachedHeight = h
            cachedLayoutDir = layoutDir
            cachedDensity = density
            cachedShape = shape
            cachedPalette = palette
            cachedHighlightWidth = highlightWidth
            cachedHighlightAlpha = highlightAlpha
            cachedCaustic = drawInnerCaustic
            cachedFresnel = drawOuterFresnel
            data = buildCrystalEdgeDrawData(
                size = drawScope.size,
                layoutDirection = layoutDir,
                density = density,
                shape = shape,
                palette = palette,
                highlightWidth = highlightWidth,
                highlightAlpha = highlightAlpha,
                drawInnerCaustic = drawInnerCaustic,
                drawOuterFresnel = drawOuterFresnel,
                densityScope = drawScope,
                reusableClipPath = reusablePath,
            )
        }

        data?.let { drawScope.drawCrystalEdge(it) }
    }
}

internal fun Color.scaleAlpha(factor: Float): Color {
    return copy(alpha = (alpha * factor).coerceIn(0f, 1f))
}
