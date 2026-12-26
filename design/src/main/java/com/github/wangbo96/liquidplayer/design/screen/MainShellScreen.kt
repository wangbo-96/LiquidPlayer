package com.github.wangbo96.liquidplayer.design.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.github.wangbo96.liquidplayer.design.components.LiquidFloatingBottomBar
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHost
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LiquidToastHost
import com.github.wangbo96.liquidplayer.design.components.LiquidToastHostState
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidToastHostState
import com.github.wangbo96.liquidplayer.design.components.LocalMainBottomBarClearance
import com.github.wangbo96.liquidplayer.design.components.MainBottomNavBarClearance
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidToastHostState
import com.github.wangbo96.liquidplayer.design.glass.LiquidBackdropContainer
import com.github.wangbo96.liquidplayer.design.model.BackgroundAudioUi
import com.github.wangbo96.liquidplayer.design.model.MainTab
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * Liquid Player 双页签液态玻璃主壳：
 * - 内置三层 Backdrop 根容器（Layer 0 全局壁纸、Layer 1 双页签 HorizontalPager、Layer 2 悬浮胶囊底栏与迷你伴音条、Layer 3 全局 Modal/Toast 宿主）；
 * - 双页签仅保留【视频】与【设置】，底部液态胶囊实时采样底层滚动内容做 AGSL 边缘折射；
 * - 当后台伴音激活时，在底部胶囊上方平滑展开迷你液态玻璃播控条，并自动递增 [LocalMainBottomBarClearance]。
 */
@Composable
fun MainShellScreen(
    currentTab: MainTab,
    onTabSelect: (MainTab) -> Unit,
    videoTab: @Composable () -> Unit,
    settingsTab: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    showBottomBar: Boolean = true,
    onTabReselect: (MainTab) -> Unit = {},
    backgroundAudio: BackgroundAudioUi? = null,
    onOpenBackgroundPlayer: (() -> Unit)? = null,
    onToggleBackgroundPlayPause: (() -> Unit)? = null,
    onCloseBackgroundAudio: (() -> Unit)? = null,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
    modalHostState: LiquidModalHostState = rememberLiquidModalHostState(),
    toastHostState: LiquidToastHostState = rememberLiquidToastHostState(),
) {
    val density = LocalDensity.current
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    var measuredBottomAreaDp by remember { mutableStateOf(MainBottomNavBarClearance) }

    CompositionLocalProvider(
        LocalLiquidModalHostState provides modalHostState,
        LocalLiquidToastHostState provides toastHostState,
    ) {
        LiquidBackdropContainer(
            modifier = modifier.fillMaxSize(),
            overlay = {
                // Layer 3：全局树内液态玻璃模态弹窗与悬浮 Toast，直接采样完整 contentBackdrop
                val contentBackdrop = LocalContentBackdrop.current
                LiquidToastHost(
                    hostState = toastHostState,
                    bottomOffset = if (showBottomBar) {
                        (measuredBottomAreaDp - navBarBottomDp).coerceAtLeast(88.dp)
                    } else {
                        104.dp
                    },
                    backdrop = contentBackdrop,
                )
                LiquidModalHost(
                    hostState = modalHostState,
                    backdrop = contentBackdrop,
                )
            },
        ) {
            MainShellPagerAndBottomBar(
                currentTab = currentTab,
                onTabSelect = onTabSelect,
                onTabReselect = onTabReselect,
                showBottomBar = showBottomBar,
                videoTab = videoTab,
                settingsTab = settingsTab,
                backgroundAudio = backgroundAudio,
                onOpenBackgroundPlayer = onOpenBackgroundPlayer,
                onToggleBackgroundPlayPause = onToggleBackgroundPlayPause,
                onCloseBackgroundAudio = onCloseBackgroundAudio,
                thumbnailContent = thumbnailContent,
                onBottomAreaHeightChanged = { totalPx ->
                    if (totalPx > 0) {
                        val nextClearance = with(density) { totalPx.toDp() } - navBarBottomDp + 16.dp
                        val safeClearance = nextClearance.coerceAtLeast(MainBottomNavBarClearance)
                        if (safeClearance != measuredBottomAreaDp) {
                            measuredBottomAreaDp = safeClearance
                        }
                    }
                },
                bottomClearanceDp = measuredBottomAreaDp,
            )
        }
    }
}

@Composable
private fun MainShellPagerAndBottomBar(
    currentTab: MainTab,
    onTabSelect: (MainTab) -> Unit,
    onTabReselect: (MainTab) -> Unit,
    showBottomBar: Boolean,
    videoTab: @Composable () -> Unit,
    settingsTab: @Composable () -> Unit,
    backgroundAudio: BackgroundAudioUi?,
    onOpenBackgroundPlayer: (() -> Unit)?,
    onToggleBackgroundPlayPause: (() -> Unit)?,
    onCloseBackgroundAudio: (() -> Unit)?,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onBottomAreaHeightChanged: (Int) -> Unit,
    bottomClearanceDp: androidx.compose.ui.unit.Dp,
) {
    val pagerState = rememberPagerState(
        initialPage = currentTab.ordinal,
        pageCount = { MainTab.entries.size },
    )

    LaunchedEffect(currentTab) {
        val target = currentTab.ordinal
        if (pagerState.currentPage != target) {
            pagerState.animateScrollToPage(target)
        }
    }

    val usesRealtimeBackdrop = LocalGlassRenderTier.current.usesRealtimeBackdrop
    val wallBackdrop = LocalWallBackdrop.current
    val pagerBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null
    val bottomBarBackdrop: Backdrop = if (pagerBackdrop != null) {
        rememberCombinedBackdrop(wallBackdrop, pagerBackdrop)
    } else {
        emptyBackdrop()
    }

    CompositionLocalProvider(LocalMainBottomBarClearance provides bottomClearanceDp) {
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = false,
                beyondViewportPageCount = 1,
                key = { page -> page },
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (pagerBackdrop != null) {
                            Modifier.layerBackdrop(pagerBackdrop)
                        } else {
                            Modifier
                        }
                    ),
            ) { page ->
                when (page) {
                    MainTab.Video.ordinal -> Box(modifier = Modifier.fillMaxSize()) { videoTab() }
                    MainTab.Settings.ordinal -> Box(modifier = Modifier.fillMaxSize()) { settingsTab() }
                }
            }

            // Layer 2：双页签悬浮液态胶囊底栏 + 可展开后台伴音迷你条（多选批量操作时自动让位隐藏）
            AnimatedVisibility(
                visible = showBottomBar,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                LiquidFloatingBottomBar(
                    selectedTab = currentTab,
                    onTabSelect = onTabSelect,
                    onTabReselect = onTabReselect,
                    backdrop = bottomBarBackdrop,
                    backgroundAudio = backgroundAudio,
                    onOpenBackgroundPlayer = onOpenBackgroundPlayer,
                    onToggleBackgroundPlayPause = onToggleBackgroundPlayPause,
                    onCloseBackgroundAudio = onCloseBackgroundAudio,
                    thumbnailContent = thumbnailContent,
                    onTotalHeightMeasured = onBottomAreaHeightChanged,
                )
            }
        }
    }
}
