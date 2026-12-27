package com.github.wangbo96.liquidplayer.design.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHost
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LiquidModalRequest
import com.github.wangbo96.liquidplayer.design.components.LiquidSplitFloatingBottomBar
import com.github.wangbo96.liquidplayer.design.components.LiquidToastHost
import com.github.wangbo96.liquidplayer.design.components.LiquidToastHostState
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidToastHostState
import com.github.wangbo96.liquidplayer.design.components.LocalMainBottomBarClearance
import com.github.wangbo96.liquidplayer.design.components.MainBottomNavBarClearance
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidToastHostState
import com.github.wangbo96.liquidplayer.design.glass.ChromeOpticalSample
import com.github.wangbo96.liquidplayer.design.glass.ChromeOpticalState
import com.github.wangbo96.liquidplayer.design.glass.LiquidBackdropContainer
import com.github.wangbo96.liquidplayer.design.glass.LocalChromeOpticalState
import com.github.wangbo96.liquidplayer.design.model.BackgroundAudioUi
import com.github.wangbo96.liquidplayer.design.model.MainDestination
import com.github.wangbo96.liquidplayer.design.model.MainTab
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * Liquid Player iOS 26 空间分离式液态玻璃主壳：
 * - 内置四层 Backdrop 根容器（Layer 0 全局壁纸、Layer 1 内容页 HorizontalPager、
 *   Layer 2 iOS 26 分离式悬浮底栏 [LiquidSplitFloatingBottomBar] 与同心迷你伴音条、Layer 3 全局 RegularThick 弹窗/Toast 宿主）；
 * - 将四项一级目的地（`全部` / `文件夹` / `片单` / `设置`）统一收纳至底部分离式胶囊，右侧独立 `🔍` 搜索球原地共面形变为跟键盘液态搜索框；
 * - 宽屏视口（`screenWidthDp >= 600`）自适应紧凑浮岛/侧栏导航，释放纵向海报画布空间。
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
    currentSection: VideoSectionTab = VideoSectionTab.AllVideos,
    onSelectSection: (VideoSectionTab) -> Unit = {},
    isSearchActive: Boolean = false,
    searchQuery: String = "",
    onSearchActiveChange: (Boolean) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    backgroundAudio: BackgroundAudioUi? = null,
    onOpenBackgroundPlayer: (() -> Unit)? = null,
    onToggleBackgroundPlayPause: (() -> Unit)? = null,
    onCloseBackgroundAudio: (() -> Unit)? = null,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
    modalHostState: LiquidModalHostState = rememberLiquidModalHostState(),
    toastHostState: LiquidToastHostState = rememberLiquidToastHostState(),
) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 600
    val reduceMotion = LocalLiquidAccessibility.current.reduceMotion
    val bottomBarExitDurationMs = if (reduceMotion) 120 else 140
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val minClearance = if (isWideScreen) 24.dp else MainBottomNavBarClearance
    var measuredBottomAreaDp by remember(isWideScreen) { mutableStateOf(minClearance) }
    var hasBottomSheetEntry by remember { mutableStateOf(false) }
    val chromeOpticalState = remember { ChromeOpticalState() }

    val hasBottomSheetInStack = modalHostState.modals.any { it is LiquidModalRequest.BottomSheet }
    val effectiveShowBottomBar = showBottomBar && !hasBottomSheetInStack && !hasBottomSheetEntry

    // 切换至【设置】纯净分组画布时重置/柔化顶底海报光学采样，避免残留媒体库海报染色投影
    LaunchedEffect(currentTab) {
        if (currentTab == MainTab.Settings) {
            chromeOpticalState.topSample = ChromeOpticalSample()
            chromeOpticalState.bottomSample = ChromeOpticalSample()
        }
    }

    CompositionLocalProvider(
        LocalLiquidModalHostState provides modalHostState,
        LocalLiquidToastHostState provides toastHostState,
        LocalChromeOpticalState provides chromeOpticalState,
    ) {
        LiquidBackdropContainer(
            modifier = modifier.fillMaxSize(),
            overlay = {
                // Layer 3：全局树内 RegularThick 液态玻璃模态弹窗与悬浮 Toast，共享采样完整 contentBackdrop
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
                    bottomSheetEnterDelayMs = if (showBottomBar) bottomBarExitDurationMs else 0,
                    onBottomSheetVisibilityChange = { visible ->
                        hasBottomSheetEntry = visible
                    },
                )
            },
        ) {
            MainShellPagerAndBottomBar(
                currentTab = currentTab,
                currentSection = currentSection,
                onTabSelect = onTabSelect,
                onTabReselect = onTabReselect,
                onSelectSection = onSelectSection,
                isSearchActive = isSearchActive,
                searchQuery = searchQuery,
                onSearchActiveChange = onSearchActiveChange,
                onSearchQueryChange = onSearchQueryChange,
                showBottomBar = effectiveShowBottomBar,
                hasActiveModal = modalHostState.currentModal != null,
                videoTab = videoTab,
                settingsTab = settingsTab,
                backgroundAudio = backgroundAudio,
                onOpenBackgroundPlayer = onOpenBackgroundPlayer,
                onToggleBackgroundPlayPause = onToggleBackgroundPlayPause,
                onCloseBackgroundAudio = onCloseBackgroundAudio,
                thumbnailContent = thumbnailContent,
                onBottomAreaHeightChanged = { totalPx ->
                    val fallbackWideClearance = if (backgroundAudio?.isVisible == true) 96.dp else 28.dp
                    val safeClearance = if (totalPx <= 0) {
                        if (isWideScreen) fallbackWideClearance else MainBottomNavBarClearance
                    } else {
                        val rawDp = with(density) { totalPx.toDp() }
                        // 宽屏侧栏/顶栏模式下若容器占满全屏高度，避免把整屏高度误算为底部列表留白
                        if (isWideScreen && rawDp > 260.dp) {
                            fallbackWideClearance
                        } else {
                            (rawDp - navBarBottomDp + 16.dp).coerceIn(minClearance, 260.dp)
                        }
                    }
                    if (safeClearance != measuredBottomAreaDp) {
                        measuredBottomAreaDp = safeClearance
                    }
                },
                bottomClearanceDp = measuredBottomAreaDp,
            )
        }
    }
}

internal fun resolveMainDestination(
    currentTab: MainTab,
    currentSection: VideoSectionTab,
): MainDestination {
    if (currentTab == MainTab.Settings) return MainDestination.Settings
    return when (currentSection) {
        VideoSectionTab.AllVideos -> MainDestination.AllVideos
        VideoSectionTab.Folders -> MainDestination.Folders
        VideoSectionTab.Playlists -> MainDestination.Playlists
    }
}

@Composable
private fun MainShellPagerAndBottomBar(
    currentTab: MainTab,
    currentSection: VideoSectionTab,
    onTabSelect: (MainTab) -> Unit,
    onTabReselect: (MainTab) -> Unit,
    onSelectSection: (VideoSectionTab) -> Unit,
    isSearchActive: Boolean,
    searchQuery: String,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    showBottomBar: Boolean,
    hasActiveModal: Boolean,
    videoTab: @Composable () -> Unit,
    settingsTab: @Composable () -> Unit,
    backgroundAudio: BackgroundAudioUi?,
    onOpenBackgroundPlayer: (() -> Unit)?,
    onToggleBackgroundPlayPause: (() -> Unit)?,
    onCloseBackgroundAudio: (() -> Unit)?,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onBottomAreaHeightChanged: (Int) -> Unit,
    bottomClearanceDp: Dp,
) {
    val reduceMotion = LocalLiquidAccessibility.current.reduceMotion
    val selectedDestination = resolveMainDestination(currentTab, currentSection)

    // 搜索展开态按系统返回键时原地共面收起回分离式导航栏
    BackHandler(enabled = isSearchActive && !hasActiveModal) {
        onSearchQueryChange("")
        onSearchActiveChange(false)
    }

    val pagerState = rememberPagerState(
        initialPage = currentTab.ordinal,
        pageCount = { MainTab.entries.size },
    )

    LaunchedEffect(currentTab, reduceMotion) {
        val target = currentTab.ordinal
        if (pagerState.currentPage != target) {
            if (reduceMotion) {
                pagerState.scrollToPage(target)
            } else {
                pagerState.animateScrollToPage(target)
            }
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

    fun handleSelectDestination(destination: MainDestination) {
        when (destination) {
            MainDestination.AllVideos -> {
                if (isSearchActive) {
                    onSearchQueryChange("")
                    onSearchActiveChange(false)
                }
                onSelectSection(VideoSectionTab.AllVideos)
                if (currentTab != MainTab.Video) {
                    onTabSelect(MainTab.Video)
                }
            }

            MainDestination.Folders -> {
                if (isSearchActive) {
                    onSearchQueryChange("")
                    onSearchActiveChange(false)
                }
                onSelectSection(VideoSectionTab.Folders)
                if (currentTab != MainTab.Video) {
                    onTabSelect(MainTab.Video)
                }
            }

            MainDestination.Playlists -> {
                if (isSearchActive) {
                    onSearchQueryChange("")
                    onSearchActiveChange(false)
                }
                onSelectSection(VideoSectionTab.Playlists)
                if (currentTab != MainTab.Video) {
                    onTabSelect(MainTab.Video)
                }
            }

            MainDestination.Settings -> {
                if (isSearchActive) {
                    onSearchQueryChange("")
                    onSearchActiveChange(false)
                }
                if (currentTab != MainTab.Settings) {
                    onTabSelect(MainTab.Settings)
                }
            }
        }
    }

    fun handleReselectDestination(destination: MainDestination) {
        when (destination) {
            MainDestination.AllVideos -> {
                onSelectSection(VideoSectionTab.AllVideos)
                onTabReselect(MainTab.Video)
            }

            MainDestination.Folders -> {
                onSelectSection(VideoSectionTab.Folders)
                onTabReselect(MainTab.Video)
            }

            MainDestination.Playlists -> {
                onSelectSection(VideoSectionTab.Playlists)
                onTabReselect(MainTab.Video)
            }

            MainDestination.Settings -> {
                onTabReselect(MainTab.Settings)
            }
        }
    }

    val barEnterTransition = remember(reduceMotion) {
        if (reduceMotion) {
            fadeIn(animationSpec = tween(140))
        } else {
            fadeIn(animationSpec = tween(180)) +
                scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 520f),
                )
        }
    }
    val barExitTransition = remember(reduceMotion) {
        if (reduceMotion) {
            fadeOut(animationSpec = tween(120))
        } else {
            fadeOut(animationSpec = tween(140)) +
                scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(140),
                )
        }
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
                val activeChromeOpticalState = LocalChromeOpticalState.current
                when (page) {
                    MainTab.Video.ordinal -> {
                        // Pager 预加载保活（beyondViewportPageCount = 1）期间，仅在视频页处于前台时允许写入共享光学采样
                        CompositionLocalProvider(
                            LocalChromeOpticalState provides if (currentTab == MainTab.Video) {
                                activeChromeOpticalState
                            } else {
                                null
                            },
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) { videoTab() }
                        }
                    }
                    MainTab.Settings.ordinal -> Box(modifier = Modifier.fillMaxSize()) { settingsTab() }
                }
            }

            // Layer 2：iOS 26 分离式悬浮底栏（4 槽主胶囊 + 独立搜索玻璃球 + 同心迷你伴音条；多选时同平面让位批量操作舱）
            AnimatedVisibility(
                visible = showBottomBar,
                enter = barEnterTransition,
                exit = barExitTransition,
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                LiquidSplitFloatingBottomBar(
                    selectedDestination = selectedDestination,
                    onSelectDestination = ::handleSelectDestination,
                    onReselectDestination = ::handleReselectDestination,
                    backdrop = bottomBarBackdrop,
                    isSearchActive = isSearchActive,
                    searchQuery = searchQuery,
                    onSearchActiveChange = { active ->
                        if (active && currentTab != MainTab.Video) {
                            onTabSelect(MainTab.Video)
                        }
                        if (!active) {
                            onSearchQueryChange("")
                        }
                        onSearchActiveChange(active)
                    },
                    onSearchQueryChange = onSearchQueryChange,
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
