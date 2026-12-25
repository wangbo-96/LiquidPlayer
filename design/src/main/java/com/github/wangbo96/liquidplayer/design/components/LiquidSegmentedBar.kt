package com.github.wangbo96.liquidplayer.design.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.glass.LiquidDropletTrack
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.rememberLiquidDropletState
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop

/**
 * 顶部液态玻璃分段胶囊切换条（通用等宽分段组件，内含三段贝塞尔液滴滑块与嵌套光学折射）：
 * - 支持点击切换与按住液滴横向拖动切换；
 * - 在 `FullRefraction` 档位下，液滴滑过文字时会对底部列表与标签产生实时折射和微色散。
 */
@Composable
fun LiquidSegmentedBar(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onReselect: ((Int) -> Unit)? = null,
    height: Dp = 44.dp,
    backdrop: Backdrop = LocalContentBackdrop.current,
    forceDarkGlass: Boolean = false,
) {
    if (items.isEmpty()) return

    val colors = LiquidPlayerTheme.colors
    val isNight = forceDarkGlass || LocalIsNight.current
    val isGlassOff = LocalGlassRenderTier.current == GlassRenderTier.Off && !forceDarkGlass

    val activeTextColor = when {
        forceDarkGlass -> Color.White
        isGlassOff -> colors.onPrimaryContainer
        isNight -> lerp(Color.White, colors.onPrimaryContainer, 0.28f)
        else -> colors.textPrimary
    }
    val inactiveTextColor = if (forceDarkGlass) {
        Color.White.copy(alpha = 0.65f)
    } else {
        colors.textSecondary.copy(alpha = if (isNight) 0.72f else 0.68f)
    }

    val spec = remember(isNight) {
        LiquidGlassSpecs.ClearLiquidControl.copy(
            refractionHeight = 12.dp,
            refractionAmount = 26.dp,
            shadowRadius = 10.dp,
            shadowAlpha = if (isNight) 0.14f else 0.06f,
        )
    }
    val dropletState = rememberLiquidDropletState(
        restInsetVertical = 3.5.dp,
        maxCornerRadius = (height / 2 - 3.5.dp).coerceAtLeast(12.dp),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .liquidGlass(
                shape = ContinuousCapsuleShape,
                backdrop = backdrop,
                spec = spec,
                forceDarkGlass = forceDarkGlass,
            ),
    ) {
        LiquidDropletTrack(
            itemCount = items.size,
            selectedIndex = selectedIndex.coerceIn(0, items.lastIndex),
            onSelect = onSelect,
            onReselect = onReselect,
            modifier = Modifier.fillMaxSize(),
            state = dropletState,
            emphasized = false,
            horizontalPadding = 4.dp,
            backdrop = backdrop,
            enableNestedLensRefraction = !isGlassOff,
            itemContentDescriptions = { idx -> items[idx] },
        ) { index, proximity, swell ->
            val textColor = lerp(inactiveTextColor, activeTextColor, proximity)
            val textScale = if (isGlassOff) 1f else 1f + proximity * (0.02f + 0.04f * swell)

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
 * 【视频】页专属顶部分段胶囊切换条：「全部视频 / 文件夹 / 片单」。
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
    )
}
