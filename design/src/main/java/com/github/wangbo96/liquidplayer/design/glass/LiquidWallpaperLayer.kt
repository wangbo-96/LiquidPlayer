package com.github.wangbo96.liquidplayer.design.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.max

/**
 * 全屏全局壁纸层（Layer 0）：
 * - 渲染纯净无色日夜流光渐变底图与柔和环境光晕；
 * - 若传入 [wallBackdrop]，自动挂载 `Modifier.layerBackdrop(wallBackdrop)` 供上层卡片实时光学折射采样。
 */
@Composable
fun LiquidWallpaperLayer(
    modifier: Modifier = Modifier,
    isNight: Boolean = LocalIsNight.current,
    frostedForTextPage: Boolean = false,
    wallBackdrop: LayerBackdrop? = null,
) {
    val windowBgColor = LiquidPlayerTheme.colors.windowBackground

    val backdropModifier = if (wallBackdrop != null) {
        modifier.fillMaxSize().layerBackdrop(wallBackdrop)
    } else {
        modifier.fillMaxSize()
    }

    Box(modifier = backdropModifier.background(windowBgColor)) {
        DefaultLiquidWallpaper(
            isNight = isNight,
            frostedForTextPage = frostedForTextPage,
        )
    }
}

@Composable
private fun DefaultLiquidWallpaper(
    isNight: Boolean,
    frostedForTextPage: Boolean,
) {
    // 日夜纯净流光渐变底图（浅色冰晶 #F2F5F9 / 深色暗晶 #090C12）
    val paletteColors = remember(isNight) {
        if (isNight) {
            listOf(Color(0xFF0B0F17), Color(0xFF111826), Color(0xFF080B10))
        } else {
            listOf(Color(0xFFEDF2F8), Color(0xFFF6F9FC), Color(0xFFE6EEF7))
        }
    }
    val topGlowColor = remember(isNight) {
        if (isNight) Color(0x38CBD5E1) else Color(0xB8FFFFFF)
    }
    val midAccentGlowColor = remember(isNight) {
        if (isNight) Color(0x20E2E8F0) else Color(0x52FFFFFF)
    }
    val bottomGlowColor = remember(isNight) {
        if (isNight) Color(0x2E94A3B8) else Color(0x58C5D2E6)
    }
    val textVeilColor = if (isNight) Color(0x2E0B0E14) else Color(0x38FFFFFF)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        drawRect(
            brush = Brush.linearGradient(
                colors = paletteColors,
                start = Offset.Zero,
                end = Offset(w, h),
            )
        )

        val radius = max(w, h) * 0.62f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(topGlowColor, Color.Transparent),
                center = Offset(w * 0.18f, h * 0.14f),
                radius = radius,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(midAccentGlowColor, Color.Transparent),
                center = Offset(w * 0.78f, h * 0.28f),
                radius = radius * 0.78f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(bottomGlowColor, Color.Transparent),
                center = Offset(w * 0.85f, h * 0.82f),
                radius = radius,
            )
        )

        if (frostedForTextPage) {
            drawRect(color = textVeilColor)
        }
    }
}

/**
 * 标准三层 Backdrop 液态玻璃根容器：
 * - Layer 0：全局壁纸层（挂载 `wallBackdrop`，供页面卡片独立采样壁纸）；
 * - Layer 1：页面内容层（与壁纸共同包裹进 `contentBackdrop`，供上层悬浮 Chrome 与浮层实时光学折射）；
 * - Layer 2/3：[overlay] 浮层插槽（底部导航栏、迷你播放条、Toast、模态弹窗），直接通过
 *   [LocalWallBackdrop] 与 [LocalContentBackdrop] 读取采样源，彻底杜绝自采样递归。
 */
@Composable
fun LiquidBackdropContainer(
    modifier: Modifier = Modifier,
    frostedForTextPage: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val usesRealtimeBackdrop = LocalGlassRenderTier.current.usesRealtimeBackdrop
    val wallLayerBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null
    val contentLayerBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null

    val providedWallBackdrop = wallLayerBackdrop ?: emptyBackdrop()
    val providedContentBackdrop = contentLayerBackdrop ?: emptyBackdrop()

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 0 + Layer 1：content() 位于 contentLayerBackdrop 录制子树内，
        // 将其 LocalContentBackdrop 收敛为已录制完成的 wallBackdrop，彻底杜绝自采样递归
        CompositionLocalProvider(
            LocalWallBackdrop provides providedWallBackdrop,
            LocalContentBackdrop provides providedWallBackdrop,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (contentLayerBackdrop != null) {
                            Modifier.layerBackdrop(contentLayerBackdrop)
                        } else {
                            Modifier
                        }
                    ),
            ) {
                LiquidWallpaperLayer(
                    frostedForTextPage = frostedForTextPage,
                    wallBackdrop = wallLayerBackdrop,
                )
                content()
            }
        }

        // Layer 2 & Layer 3：悬浮底栏、Toast 与模态弹窗，安全采样完整 contentBackdrop
        CompositionLocalProvider(
            LocalWallBackdrop provides providedWallBackdrop,
            LocalContentBackdrop provides providedContentBackdrop,
        ) {
            overlay()
        }
    }
}
