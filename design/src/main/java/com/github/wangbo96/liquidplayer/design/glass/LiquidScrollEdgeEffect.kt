package com.github.wangbo96.liquidplayer.design.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy

/**
 * iOS 26 顶部/底部滚动边缘渐进模糊与羽化遮罩（`ScrollEdgeEffect`）：
 * - 列表静止在顶部（[scrollFraction] <= 0.005f）时零绘制开销，保持无框大标题清透呼吸感；
 * - 缩略图向上滚入顶栏下方时，在 `FullRefraction` 下采样 [backdrop] 施加最高 `14dp` 柔光散射，
 *   并通过 `BlendMode.DstIn` 纵向线性透明度遮罩平滑羽化消隐，彻底消除传统硬横线顶栏断层。
 */
@Composable
fun LiquidScrollEdgeEffect(
    scrollFraction: Float,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalContentBackdrop.current,
    height: Dp = 96.dp,
    isTop: Boolean = true,
) {
    val clamped = scrollFraction.coerceIn(0f, 1f)
    if (clamped <= 0.005f) {
        Spacer(modifier = modifier.fillMaxWidth().height(0.dp))
        return
    }

    val context = LocalContext.current
    val resolvedTier = LocalGlassRenderTier.current.resolve(context)
    val a11y = LocalLiquidAccessibility.current
    val isNight = LocalIsNight.current
    val baseColor = LiquidPlayerTheme.colors.windowBackground

    val useRealtimeBlur = resolvedTier.usesRealtimeBackdrop &&
        backdrop !== emptyBackdrop() &&
        !a11y.reduceTransparency

    if (useRealtimeBlur) {
        val blurDp = 14.dp * clamped
        val veilAlpha = (if (isNight) 0.36f else 0.42f) * clamped
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RectangleShape },
                    effects = {
                        vibrancy()
                        if (blurDp > 0.3.dp) {
                            blur(radius = blurDp.toPx())
                        }
                    },
                    highlight = null,
                    shadow = null,
                    onDrawSurface = {
                        drawRect(color = baseColor.copy(alpha = veilAlpha))
                    },
                )
                .drawWithContent {
                    drawContent()
                    val maskStops = if (isTop) {
                        arrayOf(
                            0.0f to Color.White,
                            0.55f to Color.White.copy(alpha = 0.82f),
                            0.85f to Color.White.copy(alpha = 0.28f),
                            1.0f to Color.Transparent,
                        )
                    } else {
                        arrayOf(
                            0.0f to Color.Transparent,
                            0.15f to Color.White.copy(alpha = 0.28f),
                            0.45f to Color.White.copy(alpha = 0.82f),
                            1.0f to Color.White,
                        )
                    }
                    drawRect(
                        brush = Brush.verticalGradient(colorStops = maskStops),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
    } else {
        val peakAlpha = when {
            resolvedTier == GlassRenderTier.Off || a11y.reduceTransparency -> 0.95f
            isNight -> 0.86f
            else -> 0.84f
        } * clamped

        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .drawWithContent {
                    val stops = if (isTop) {
                        arrayOf(
                            0.0f to baseColor.copy(alpha = peakAlpha),
                            0.56f to baseColor.copy(alpha = peakAlpha * 0.72f),
                            0.86f to baseColor.copy(alpha = peakAlpha * 0.22f),
                            1.0f to Color.Transparent,
                        )
                    } else {
                        arrayOf(
                            0.0f to Color.Transparent,
                            0.14f to baseColor.copy(alpha = peakAlpha * 0.22f),
                            0.44f to baseColor.copy(alpha = peakAlpha * 0.72f),
                            1.0f to baseColor.copy(alpha = peakAlpha),
                        )
                    }
                    drawRect(brush = Brush.verticalGradient(colorStops = stops))
                },
        )
    }
}
