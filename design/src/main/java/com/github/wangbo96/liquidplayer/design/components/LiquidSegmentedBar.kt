package com.github.wangbo96.liquidplayer.design.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.glass.LiquidDropletTrack
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.rememberLiquidDropletState
import com.github.wangbo96.liquidplayer.design.glass.thinOverlayFill
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * 通用等宽分段胶囊切换条：
 * - [useThinOverlayTrack] 默认为 `true`（在弹窗、字幕样式面板、播放页共面抽屉内使用时采用极薄填充轨道，彻底杜绝 Glass-on-Glass）；
 * - 若独立悬浮于页面画布上方，可将 [useThinOverlayTrack] 设为 `false` 启用 `RegularThin` 折射轨道。
 */
@Composable
fun LiquidSegmentedBar(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onReselect: ((Int) -> Unit)? = null,
    height: Dp = 42.dp,
    backdrop: Backdrop = LocalContentBackdrop.current,
    forceDarkGlass: Boolean = false,
    useThinOverlayTrack: Boolean = true,
) {
    if (items.isEmpty()) return

    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off && !forceDarkGlass

    val activeTextColor = when {
        forceDarkGlass -> Color.White
        isGlassOff -> colors.onPrimaryContainer
        isNight -> Color.White
        else -> colors.textPrimary
    }
    val inactiveTextColor = if (forceDarkGlass) {
        Color.White.copy(alpha = 0.65f)
    } else {
        colors.textSecondary.copy(alpha = if (isNight) 0.74f else 0.70f)
    }

    val dropletState = rememberLiquidDropletState(
        restInsetVertical = 3.5.dp,
        maxCornerRadius = (height / 2 - 3.5.dp).coerceAtLeast(12.dp),
    )

    val context = LocalContext.current
    val usesLensRefraction = !useThinOverlayTrack &&
        !isGlassOff &&
        LocalGlassRenderTier.current.resolve(context).usesLensRefraction
    val segSurfaceBackdrop = if (usesLensRefraction) rememberLayerBackdrop() else null
    val dropletBackdrop: Backdrop = when {
        segSurfaceBackdrop != null && backdrop !== emptyBackdrop() ->
            rememberCombinedBackdrop(backdrop, segSurfaceBackdrop)
        segSurfaceBackdrop != null -> segSurfaceBackdrop
        else -> backdrop
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        if (useThinOverlayTrack) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .thinOverlayFill(
                        shape = ContinuousCapsuleShape,
                        forceDarkGlass = forceDarkGlass,
                    ),
            )
        } else {
            SiblingFrostedNavBarBackground(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                surfaceBackdrop = segSurfaceBackdrop,
                forceDarkGlass = forceDarkGlass,
                variant = if (forceDarkGlass) LiquidGlassVariant.Clear else LiquidGlassVariant.RegularThin,
                swellFactor = if (a11y.reduceMotion) 0f else dropletState.beadFactor.coerceIn(0f, 1f),
                modifier = Modifier.fillMaxSize(),
            )
        }

        LiquidDropletTrack(
            itemCount = items.size,
            selectedIndex = selectedIndex.coerceIn(0, items.lastIndex),
            onSelect = onSelect,
            onReselect = onReselect,
            modifier = Modifier.fillMaxSize(),
            state = dropletState,
            emphasized = false,
            horizontalPadding = 4.dp,
            backdrop = dropletBackdrop,
            enableNestedLensRefraction = !useThinOverlayTrack && !isGlassOff,
            itemContentDescriptions = { idx -> items[idx] },
        ) { index, proximity, swell ->
            val textColor = lerp(inactiveTextColor, activeTextColor, proximity)
            val textScale = if (isGlassOff || a11y.reduceMotion) {
                1f
            } else {
                1f + proximity * (0.02f + 0.04f * swell)
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = items[index],
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = if (proximity >= 0.5f) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        scaleX = textScale
                        scaleY = textScale
                    },
                )
            }
        }
    }
}

/**
 * 兼容保留的分段组件（重构后一级视频分段已整合进底部分离式 `LiquidSplitFloatingBottomBar`）。
 */
@Composable
fun VideoSectionSegmentedBar(
    selectedSection: VideoSectionTab,
    onSelectSection: (VideoSectionTab) -> Unit,
    modifier: Modifier = Modifier,
    onReselectSection: ((VideoSectionTab) -> Unit)? = null,
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    val labels = listOf(
        liquidText("全部视频", "All Videos"),
        liquidText("文件夹", "Folders"),
        liquidText("片单", "Playlists"),
    )
    LiquidSegmentedBar(
        items = labels,
        selectedIndex = selectedSection.ordinal,
        onSelect = { index -> onSelectSection(VideoSectionTab.entries[index]) },
        onReselect = onReselectSection?.let { callback ->
            { index -> callback(VideoSectionTab.entries[index]) }
        },
        modifier = modifier,
        backdrop = backdrop,
        useThinOverlayTrack = false,
    )
}
