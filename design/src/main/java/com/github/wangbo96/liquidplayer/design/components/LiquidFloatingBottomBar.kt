package com.github.wangbo96.liquidplayer.design.components

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.github.wangbo96.liquidplayer.design.glass.ChromeOpticalSample
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.glass.LiquidDropletTrack
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.LiquidMotionSpecs
import com.github.wangbo96.liquidplayer.design.glass.LocalChromeOpticalState
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.rememberLiquidDropletState
import com.github.wangbo96.liquidplayer.design.glass.toClipPath
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.PlaylistPlay
import com.github.wangbo96.liquidplayer.design.icons.outlined.VideoLibrary
import com.github.wangbo96.liquidplayer.design.icons.rounded.Folder
import com.github.wangbo96.liquidplayer.design.icons.rounded.FolderOpen
import com.github.wangbo96.liquidplayer.design.icons.rounded.Headphones
import com.github.wangbo96.liquidplayer.design.icons.rounded.Pause
import com.github.wangbo96.liquidplayer.design.icons.rounded.VideoLibrary
import com.github.wangbo96.liquidplayer.design.model.BackgroundAudioUi
import com.github.wangbo96.liquidplayer.design.model.MainDestination
import com.github.wangbo96.liquidplayer.design.model.MainTab
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val BottomNavBarHeight = 58.dp
private val BottomSearchOrbSize = 56.dp
private val BottomSplitGap = 10.dp
private val BottomNavBarHorizontalMargin = 16.dp
private val BottomNavBarMinBottomMargin = 16.dp
private val BottomNavBarGestureGap = 10.dp
private val BottomNavBarInnerPadding = 5.dp
private val BottomNavBarMinCornerRadius = 24.dp
private val BottomNavBarMaxCornerRadius = BottomNavBarHeight / 2
private val BottomNavBarExtraBreathing = 16.dp

val MainBottomNavBarClearance: Dp =
    BottomNavBarHeight + BottomNavBarMinBottomMargin + BottomNavBarExtraBreathing

val LocalMainBottomBarClearance: ProvidableCompositionLocal<Dp> =
    compositionLocalOf { MainBottomNavBarClearance }

/**
 * 1:1 iOS 26 分离式悬浮液态玻璃底栏（Split Bottom Floating Chrome）：
 * - **页签指示器方向与色彩（`01:25` / `02:11` / `07:21`）**：静止态为安静极薄内胶囊 + 冰晶蓝高亮选中项（浅色 `#0A84FF` / 深色 `#409CFF`）；
 *   按压、拖拽或跨页滑行时反向浮起膨胀为 `70dp` 越界透明放大凸透镜胶囊（无外框裁剪）；
 * - **共面水银融球形变（Metaball Coalescence，`01:58-02:00` / `03:08`）**：点击右侧 `🔍` 玻璃球时，搜索球本身向左连续跨越 `10dp` 间隙吞并主胶囊宽度，
 *   并在两枚玻璃边缘交汇分离瞬间拉出内凹三次贝塞尔液态水银桥颈（Metaball Liquid Neck）；
 * - **动态海报溢色与亮度感知（`01:13-01:20` / `03:32-04:07`）**：自动读取 [LocalChromeOpticalState] 实时调节彩色透光底影与阴影分离度。
 */
@Composable
fun LiquidSplitFloatingBottomBar(
    selectedDestination: MainDestination,
    onSelectDestination: (MainDestination) -> Unit,
    onReselectDestination: (MainDestination) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    isSearchActive: Boolean = false,
    searchQuery: String = "",
    onSearchActiveChange: (Boolean) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    backgroundAudio: BackgroundAudioUi? = null,
    onOpenBackgroundPlayer: (() -> Unit)? = null,
    onToggleBackgroundPlayPause: (() -> Unit)? = null,
    onCloseBackgroundAudio: (() -> Unit)? = null,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
    onTotalHeightMeasured: ((Int) -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val bottomOptical = LocalChromeOpticalState.current?.bottomSample
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }
    val activeAccentBlue = if (isNight) Color(0xFF409CFF) else Color(0xFF0A84FF)

    val labels = listOf(
        liquidText("全部", "Videos"),
        liquidText("文件夹", "Folders"),
        liquidText("片单", "Playlists"),
        liquidText("设置", "Settings"),
    )
    val inactiveIcons = remember {
        listOf(
            Icons.Outlined.VideoLibrary,
            Icons.Rounded.Folder,
            Icons.AutoMirrored.Rounded.PlaylistPlay,
            Icons.Outlined.Settings,
        )
    }
    val activeIcons = remember {
        listOf(
            Icons.Rounded.VideoLibrary,
            Icons.Rounded.FolderOpen,
            Icons.AutoMirrored.Rounded.PlaylistPlay,
            Icons.Rounded.Settings,
        )
    }

    val density = LocalDensity.current
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)
    val navBarBottomDp = with(density) { navBarBottomPx.toDp() }
    val extraBottomPadding = resolveBottomNavExtraPadding(navBarBottomDp)
    val barCornerRadius = rememberBottomNavBarCornerRadius(navBarBottomPx = navBarBottomPx)
    val innerCornerRadius = (barCornerRadius - BottomNavBarInnerPadding).coerceAtLeast(12.dp)
    val barShape = remember(barCornerRadius) {
        ContinuousRoundedCornerShape(barCornerRadius)
    }

    val dropletState = rememberLiquidDropletState(
        restInsetVertical = BottomNavBarInnerPadding,
        maxCornerRadius = innerCornerRadius,
    )

    // 持久稳定分配毛玻璃底栏表面 LayerBackdrop，使按压越界大水滴折射真实底栏毛玻璃与白色外边框（绝不凿穿出深色生视频孔洞）
    val context = LocalContext.current
    val usesLensRefraction = LocalGlassRenderTier.current.resolve(context).usesLensRefraction
    val navBarSurfaceBackdrop = if (usesLensRefraction) rememberLayerBackdrop() else null
    val dropletBackdrop: Backdrop = when {
        navBarSurfaceBackdrop != null && backdrop !== emptyBackdrop() ->
            rememberCombinedBackdrop(backdrop, navBarSurfaceBackdrop)
        navBarSurfaceBackdrop != null -> navBarSurfaceBackdrop
        else -> backdrop
    }

    val isSearchHidden = selectedDestination == MainDestination.Settings
    val searchMorph by animateFloatAsState(
        targetValue = if (isSearchActive) 1f else 0f,
        animationSpec = if (a11y.reduceMotion) {
            tween(durationMillis = 150)
        } else {
            LiquidMotionSpecs.ButtonSwitchGlideSpring
        },
        label = "split_bottom_metaball_morph",
    )
    val searchHideMorph by animateFloatAsState(
        targetValue = if (isSearchHidden) 1f else 0f,
        animationSpec = if (a11y.reduceMotion) {
            tween(durationMillis = 150)
        } else {
            LiquidMotionSpecs.ButtonSwitchGlideSpring
        },
        label = "split_bottom_search_hide_morph",
    )

    // 仅在由非搜索态主动切入搜索态时请求焦点；
    // 关闭底部弹出菜单等导致底栏重新挂载（初始即为搜索态）时，不再自动将焦点放回搜索输入框。
    var previousSearchActive by remember { mutableStateOf(isSearchActive) }
    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            if (!previousSearchActive) {
                runCatching { searchFocusRequester.requestFocus() }
            }
        } else {
            focusManager.clearFocus()
        }
        previousSearchActive = isSearchActive
    }

    BackHandler(enabled = isSearchActive) {
        onSearchQueryChange("")
        onSearchActiveChange(false)
    }

    val overlapFrac = bottomOptical?.contentOverlapFraction ?: 0f
    val shadowTint = bottomOptical?.ambientShadowTint ?: Color.Unspecified
    val bgLum = bottomOptical?.backdropLuminance ?: Float.NaN

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = BottomNavBarHorizontalMargin)
            .padding(bottom = extraBottomPadding)
            .onSizeChanged { size ->
                onTotalHeightMeasured?.invoke(size.height)
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 1. 同心后台伴音迷你液态玻璃浮条
        AnimatedVisibility(
            visible = backgroundAudio?.isVisible == true && !isSearchActive,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom) + slideInVertically { it / 2 },
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom) + slideOutVertically { it / 2 },
        ) {
            if (backgroundAudio != null) {
                BackgroundAudioMiniBar(
                    audio = backgroundAudio,
                    backdrop = backdrop,
                    onClick = { onOpenBackgroundPlayer?.invoke() },
                    onTogglePlayPause = { onToggleBackgroundPlayPause?.invoke() },
                    onClose = { onCloseBackgroundAudio?.invoke() },
                    thumbnailContent = thumbnailContent,
                    modifier = Modifier
                        .widthIn(max = 432.dp)
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                )
            }
        }

        // 2. 共面水银融球底栏容器（无 .clip()，确保 70dp 越界放大凸透镜与凝胶拖拽完整舒展）
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 432.dp)
                .fillMaxWidth()
                .height(BottomNavBarHeight),
        ) {
            val totalWidthDp = maxWidth
            val totalWidthPx = with(density) { totalWidthDp.toPx() }.coerceAtLeast(1f)
            val m = searchMorph.coerceIn(0f, 1f)
            val h = searchHideMorph.coerceIn(0f, 1f)
            // 保留弹簧越过 0f / 1f 的过冲分量驱动果冻形变（透明度与光学显影仍使用安全裁剪后的 m / h）
            val mOvershoot = if (a11y.reduceMotion) 0f else (searchMorph - m).coerceIn(-0.18f, 0.18f)
            val hOvershoot = if (a11y.reduceMotion) 0f else (searchHideMorph - h).coerceIn(-0.18f, 0.18f)

            val splitMainWidthDp = (totalWidthDp - BottomSearchOrbSize - BottomSplitGap).coerceAtLeast(120.dp)
            val restMainWidthDp = lerpDp(splitMainWidthDp, totalWidthDp, h)
            // 主胶囊在搜索球向左扩张吞并时平滑收缩退让；进入设置页时向右伸展占满整行宽度
            val mainShrink = ((m - 0.08f) / 0.62f).coerceIn(0f, 1f)
            val curMainWidthDp = restMainWidthDp * (1f - 0.42f * mainShrink)
            val mainOpticalReveal = (1f - ((m - 0.24f) / 0.56f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
            val mainItemsAlpha = (1f - m * 2.15f).coerceIn(0f, 1f)
            val mainBarJellyScaleX = if (a11y.reduceMotion) 1f else {
                (1f - mOvershoot * 0.25f + hOvershoot * 0.28f).coerceIn(0.90f, 1.08f)
            }
            val mainBarJellyScaleY = if (a11y.reduceMotion) 1f else {
                (1f - mOvershoot * 0.42f + hOvershoot * 0.45f).coerceIn(0.90f, 1.08f)
            }

            // 搜索玻璃球作为同一个持久节点连续向左拉伸：从右侧 56dp 正圆跨越 10dp 缝隙吞并至全宽搜索输入舱；
            // 进入设置页时原地缩小并光学淡出收起
            val restSearchLeftDp = totalWidthDp - BottomSearchOrbSize
            val closeOrbReservedDp = 48.dp + 8.dp
            val smoothLeftProgress = smoothStep(0f, 0.88f, m)
            val smoothRightProgress = smoothStep(0.32f, 1.0f, m)
            val curSearchLeftDp = restSearchLeftDp * (1f - smoothLeftProgress)
            val curSearchRightDp = totalWidthDp - closeOrbReservedDp * smoothRightProgress
            val curSearchWidthDp = (curSearchRightDp - curSearchLeftDp).coerceAtLeast(BottomSearchOrbSize)
            val curSearchHeightDp = 56.dp - 2.dp * m
            val searchOrbReveal = (1f - (1f - m) * h * 1.45f).coerceIn(0f, 1f)
            val searchOrbBaseScale = if (a11y.reduceMotion) {
                1f
            } else {
                (1f - (1f - m) * h * 0.45f - hOvershoot * 0.45f).coerceIn(0.45f, 1.12f)
            }
            val searchOrbScaleX = if (a11y.reduceMotion) 1f else {
                (searchOrbBaseScale * (1f + mOvershoot * 0.45f)).coerceIn(0.45f, 1.12f)
            }
            val searchOrbScaleY = if (a11y.reduceMotion) 1f else {
                (searchOrbBaseScale * (1f + mOvershoot * 0.78f)).coerceIn(0.45f, 1.12f)
            }

            // 2a. 左侧四槽主导航胶囊（独立兄弟毛玻璃背景层 + 上层无裁剪 78dp 越界晶莹水滴轨道；激活期提升 zIndex 跨越 10dp 间隙不被右侧搜索球遮挡）
            if (mainOpticalReveal > 0.01f) {
                val barSwell = if (a11y.reduceMotion || isSearchActive) {
                    0f
                } else {
                    dropletState.beadFactor.coerceIn(0f, 1f)
                }
                val mainBarZIndex = when {
                    dropletState.beadFactor > 0.01f && !isSearchActive -> 2f
                    h > 0.01f && m < 0.05f -> 1f
                    else -> 0f
                }
                Box(
                    modifier = Modifier
                        .width(curMainWidthDp)
                        .height(BottomNavBarHeight)
                        .align(Alignment.CenterStart)
                        .zIndex(mainBarZIndex)
                        .graphicsLayer {
                            scaleX = mainBarJellyScaleX
                            scaleY = mainBarJellyScaleY
                        },
                ) {
                    SiblingFrostedNavBarBackground(
                        shape = barShape,
                        backdrop = backdrop,
                        surfaceBackdrop = navBarSurfaceBackdrop,
                        opticalReveal = mainOpticalReveal,
                        swellFactor = barSwell,
                        contentOverlapFraction = overlapFrac,
                        ambientShadowTint = shadowTint,
                        backdropLuminance = bgLum,
                        modifier = Modifier.fillMaxSize(),
                    )

                    LiquidDropletTrack(
                        itemCount = MainDestination.entries.size,
                        selectedIndex = selectedDestination.ordinal,
                        onSelect = { index ->
                            if (!isSearchActive) onSelectDestination(MainDestination.entries[index])
                        },
                        onReselect = { index ->
                            if (!isSearchActive) onReselectDestination(MainDestination.entries[index])
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = mainItemsAlpha },
                        state = dropletState,
                        emphasized = false,
                        horizontalPadding = BottomNavBarInnerPadding,
                        backdrop = dropletBackdrop,
                        enableNestedLensRefraction = true,
                        itemContentDescriptions = { idx -> labels[idx] },
                    ) { index, proximity, swell ->
                        val filled = proximity >= 0.5f
                        val inactiveColor = colors.textSecondary.copy(alpha = 0.78f)
                        // 1:1 iOS 26 图二：页签图标与文字直接悬浮于晶莹大水滴上方，100% 锐利无重影，随 swell 轻盈抬升约 1.08x / 1.04x
                        val itemColor = lerp(inactiveColor, activeAccentBlue, proximity)
                        val iconScale = if (a11y.reduceMotion) {
                            1f
                        } else {
                            1f + proximity * (0.02f + 0.06f * swell)
                        }
                        val labelScale = if (a11y.reduceMotion) {
                            1f
                        } else {
                            1f + proximity * (0.01f + 0.03f * swell)
                        }

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (filled) activeIcons[index] else inactiveIcons[index],
                                contentDescription = null,
                                tint = itemColor,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = labels[index],
                                color = itemColor,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (filled) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = labelScale
                                    scaleY = labelScale
                                },
                            )
                        }
                    }
                }
            }

            // 2b. 水银融球液态桥颈（Metaball Coalescence Bridge，01:58-02:00 / 03:08）：在跨越 10dp 缝隙融合与拉断瞬间绘制内凹弯月面液桥
            if (!a11y.reduceMotion && m in 0.03f..0.48f && h < 0.25f) {
                val bridgePhase = ((m - 0.03f) / 0.45f).coerceIn(0f, 1f)
                val bridgeStrength = sin(bridgePhase * PI).toFloat()
                val mainRightPx = with(density) { curMainWidthDp.toPx() }
                val searchLeftPx = with(density) { curSearchLeftDp.toPx() }
                MetaballLiquidBridgeCanvas(
                    mainRightPx = mainRightPx,
                    searchLeftPx = searchLeftPx,
                    totalWidthPx = totalWidthPx,
                    bridgeStrength = bridgeStrength,
                    isNight = isNight,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // 2c. 连续共面变形的搜索球 <-> 搜索输入胶囊（同步主底栏的 iOS 26 自适应泛白/压暗护眼遮罩；设置页收起隐藏）
            if (searchOrbReveal > 0.01f) {
                val searchInteraction = remember { MutableInteractionSource() }
                val isCollapsedOrb = m < 0.12f && !isSearchHidden
                val fieldAlpha = ((m - 0.28f) / 0.56f).coerceIn(0f, 1f)
                val searchAdaptiveScrim = computeNavBarAdaptiveScrim(
                    isNight = isNight,
                    contentOverlapFraction = overlapFrac,
                    backdropLuminance = bgLum,
                    reduceTransparency = a11y.reduceTransparency,
                )
                val searchOrbSpec = remember(searchAdaptiveScrim) {
                    LiquidGlassSpecs.RegularThin.copy(
                        blurRadius = searchAdaptiveScrim.blurRadiusDp.dp,
                        backingAlpha = searchAdaptiveScrim.backingAlpha,
                        tintOverlay = searchAdaptiveScrim.tintOverlay,
                    )
                }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = with(density) { curSearchLeftDp.roundToPx() },
                                y = 0,
                            )
                        }
                        .align(Alignment.CenterStart)
                        .width(curSearchWidthDp)
                        .height(curSearchHeightDp)
                        .graphicsLayer {
                            scaleX = searchOrbScaleX
                            scaleY = searchOrbScaleY
                        }
                        .liquidTouchFeedback(
                            enabled = isCollapsedOrb,
                            expandScale = 1.07f,
                            interactionSource = searchInteraction,
                        )
                        .liquidGlass(
                            shape = ContinuousCapsuleShape,
                            backdrop = backdrop,
                            spec = searchOrbSpec,
                            contentOverlapFraction = overlapFrac,
                            ambientShadowTint = shadowTint,
                            backdropLuminance = bgLum,
                            opticalReveal = searchOrbReveal,
                        )
                        .then(
                            if (!isSearchActive && !isSearchHidden && m < 0.35f && searchOrbReveal > 0.5f) {
                                Modifier.clickable(
                                    role = Role.Button,
                                    interactionSource = searchInteraction,
                                    indication = null,
                                    onClick = { onSearchActiveChange(true) },
                                )
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = (16.5.dp - 1.5.dp * m),
                                end = if (m > 0.35f) 6.dp else 0.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = if (!isSearchActive && !isSearchHidden) {
                                liquidText("全局搜索视频", "Search Videos")
                            } else {
                                null
                            },
                            tint = lerp(colors.textPrimary, colors.textSecondary, m),
                            modifier = Modifier
                                .size(lerpDp(23.dp, 19.dp, m))
                                .graphicsLayer { alpha = searchOrbReveal },
                        )

                        if (m > 0.22f) {
                            Spacer(modifier = Modifier.width(9.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer { alpha = fieldAlpha },
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { focusManager.clearFocus() },
                                    ),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                    ),
                                    cursorBrush = SolidColor(LiquidGlassVariant.Tinted.IceBlue),
                                    decorationBox = { inner ->
                                        Box(contentAlignment = Alignment.CenterStart) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = liquidText("搜索本地视频名称或目录…", "Search local videos…"),
                                                    color = colors.textSecondary,
                                                    fontSize = 14.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester),
                                )
                            }

                            if (searchQuery.isNotEmpty() && fieldAlpha > 0.6f) {
                                LiquidIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = liquidText("清空输入", "Clear Query"),
                                    onClick = { onSearchQueryChange("") },
                                    size = 32.dp,
                                    touchMinSize = 38.dp,
                                    iconSize = 17.dp,
                                    tint = colors.textSecondary,
                                    useGlassBackground = false,
                                )
                            }
                        }
                    }
                }
            }

            // 2d. 右侧分芽浮出的独立 48dp 退出搜索玻璃球
            if (m > 0.34f) {
                val closeReveal = ((m - 0.34f) / 0.66f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .graphicsLayer {
                            val s = if (a11y.reduceMotion) 1f else {
                                (0.62f + 0.38f * closeReveal + mOvershoot * 0.90f).coerceIn(0.50f, 1.14f)
                            }
                            scaleX = s
                            scaleY = s
                        },
                ) {
                    LiquidIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = liquidText("退出搜索", "Close Search"),
                        onClick = {
                            onSearchQueryChange("")
                            onSearchActiveChange(false)
                        },
                        size = 48.dp,
                        touchMinSize = 48.dp,
                        iconSize = 20.dp,
                        useGlassBackground = true,
                        backdrop = backdrop,
                        variant = LiquidGlassVariant.RegularThin,
                        opticalReveal = closeReveal,
                        contentOverlapFraction = overlapFrac,
                        ambientShadowTint = shadowTint,
                        backdropLuminance = bgLum,
                    )
                }
            }
        }
    }
}

/**
 * 绘制两枚共面液态玻璃胶囊跨越间隙融合/拉断时的内凹三次贝塞尔水银液桥（`01:58-02:00` / `03:08`）。
 */
@Composable
private fun MetaballLiquidBridgeCanvas(
    mainRightPx: Float,
    searchLeftPx: Float,
    totalWidthPx: Float,
    bridgeStrength: Float,
    isNight: Boolean,
    modifier: Modifier = Modifier,
) {
    val bridgePath = remember { Path() }
    val topRimPath = remember { Path() }
    val bottomRimPath = remember { Path() }

    Canvas(modifier = modifier) {
        val h = size.height
        if (h <= 4f || bridgeStrength <= 0.01f) return@Canvas

        val centerY = h * 0.5f
        val midX = ((mainRightPx + searchLeftPx) * 0.5f).coerceIn(24f, (totalWidthPx - 24f).coerceAtLeast(24f))
        val spanHalf = (22.dp.toPx() + kotlin.math.abs(searchLeftPx - mainRightPx) * 0.5f)
            .coerceIn(16.dp.toPx(), 42.dp.toPx())
        val leftShoulderX = (midX - spanHalf).coerceAtLeast(8f)
        val rightShoulderX = (midX + spanHalf).coerceAtMost(size.width - 8f)
        if (rightShoulderX <= leftShoulderX + 4f) return@Canvas

        val shoulderHalfH = (h * 0.44f).coerceAtLeast(10f)
        val neckHalfH = (4.dp.toPx() + (h * 0.31f) * bridgeStrength).coerceAtMost(shoulderHalfH * 0.92f)
        val ctrlDx = (rightShoulderX - leftShoulderX) * 0.28f

        bridgePath.reset()
        bridgePath.moveTo(leftShoulderX, centerY - shoulderHalfH)
        bridgePath.cubicTo(
            leftShoulderX + ctrlDx, centerY - shoulderHalfH * 0.92f,
            midX - ctrlDx * 0.85f, centerY - neckHalfH,
            midX, centerY - neckHalfH,
        )
        bridgePath.cubicTo(
            midX + ctrlDx * 0.85f, centerY - neckHalfH,
            rightShoulderX - ctrlDx, centerY - shoulderHalfH * 0.92f,
            rightShoulderX, centerY - shoulderHalfH,
        )
        bridgePath.lineTo(rightShoulderX, centerY + shoulderHalfH)
        bridgePath.cubicTo(
            rightShoulderX - ctrlDx, centerY + shoulderHalfH * 0.92f,
            midX + ctrlDx * 0.85f, centerY + neckHalfH,
            midX, centerY + neckHalfH,
        )
        bridgePath.cubicTo(
            midX - ctrlDx * 0.85f, centerY + neckHalfH,
            leftShoulderX + ctrlDx, centerY + shoulderHalfH * 0.92f,
            leftShoulderX, centerY + shoulderHalfH,
        )
        bridgePath.close()

        val bodyColor = if (isNight) {
            Color(0xFF1A2230).copy(alpha = 0.34f * bridgeStrength)
        } else {
            Color.White.copy(alpha = 0.46f * bridgeStrength)
        }
        drawPath(path = bridgePath, color = bodyColor)

        topRimPath.reset()
        topRimPath.moveTo(leftShoulderX, centerY - shoulderHalfH)
        topRimPath.cubicTo(
            leftShoulderX + ctrlDx, centerY - shoulderHalfH * 0.92f,
            midX - ctrlDx * 0.85f, centerY - neckHalfH,
            midX, centerY - neckHalfH,
        )
        topRimPath.cubicTo(
            midX + ctrlDx * 0.85f, centerY - neckHalfH,
            rightShoulderX - ctrlDx, centerY - shoulderHalfH * 0.92f,
            rightShoulderX, centerY - shoulderHalfH,
        )

        bottomRimPath.reset()
        bottomRimPath.moveTo(leftShoulderX, centerY + shoulderHalfH)
        bottomRimPath.cubicTo(
            leftShoulderX + ctrlDx, centerY + shoulderHalfH * 0.92f,
            midX - ctrlDx * 0.85f, centerY + neckHalfH,
            midX, centerY + neckHalfH,
        )
        bottomRimPath.cubicTo(
            midX + ctrlDx * 0.85f, centerY + neckHalfH,
            rightShoulderX - ctrlDx, centerY + shoulderHalfH * 0.92f,
            rightShoulderX, centerY + shoulderHalfH,
        )

        val rimBrush = Brush.horizontalGradient(
            0.0f to Color.Transparent,
            0.30f to Color.White.copy(alpha = 0.72f * bridgeStrength),
            0.50f to Color.White.copy(alpha = 0.92f * bridgeStrength),
            0.70f to Color.White.copy(alpha = 0.72f * bridgeStrength),
            1.0f to Color.Transparent,
            startX = leftShoulderX,
            endX = rightShoulderX,
        )
        val stroke = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round)
        drawPath(path = topRimPath, brush = rimBrush, style = stroke)
        drawPath(path = bottomRimPath, brush = rimBrush, style = stroke)
    }
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpDp(start: Dp, stop: Dp, fraction: Float): Dp {
    return start + (stop - start) * fraction.coerceIn(0f, 1f)
}

/**
 * 兼容版双页签悬浮液态玻璃导航栏。
 */
@Composable
fun LiquidFloatingBottomBar(
    selectedTab: MainTab,
    onTabSelect: (MainTab) -> Unit,
    onTabReselect: (MainTab) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    backgroundAudio: BackgroundAudioUi? = null,
    onOpenBackgroundPlayer: (() -> Unit)? = null,
    onToggleBackgroundPlayPause: (() -> Unit)? = null,
    onCloseBackgroundAudio: (() -> Unit)? = null,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
    onTotalHeightMeasured: ((Int) -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val activeAccentBlue = if (isNight) Color(0xFF409CFF) else Color(0xFF0A84FF)
    val labels = listOf(
        liquidText("视频", "Videos"),
        liquidText("设置", "Settings"),
    )
    val outlineIcons = remember {
        listOf(Icons.Outlined.VideoLibrary, Icons.Outlined.Settings)
    }
    val filledIcons = remember {
        listOf(Icons.Rounded.VideoLibrary, Icons.Rounded.Settings)
    }

    val density = LocalDensity.current
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)
    val navBarBottomDp = with(density) { navBarBottomPx.toDp() }
    val extraBottomPadding = resolveBottomNavExtraPadding(navBarBottomDp)
    val barCornerRadius = rememberBottomNavBarCornerRadius(navBarBottomPx = navBarBottomPx)
    val innerCornerRadius = (barCornerRadius - BottomNavBarInnerPadding).coerceAtLeast(12.dp)
    val barShape = remember(barCornerRadius) {
        ContinuousRoundedCornerShape(barCornerRadius)
    }

    val dropletState = rememberLiquidDropletState(
        restInsetVertical = BottomNavBarInnerPadding,
        maxCornerRadius = innerCornerRadius,
    )
    val context = LocalContext.current
    val a11y = LocalLiquidAccessibility.current
    val bottomOptical = LocalChromeOpticalState.current?.bottomSample
    val usesLensRefraction = LocalGlassRenderTier.current.resolve(context).usesLensRefraction
    val navBarSurfaceBackdrop = if (usesLensRefraction) rememberLayerBackdrop() else null
    val dropletBackdrop: Backdrop = when {
        navBarSurfaceBackdrop != null && backdrop !== emptyBackdrop() ->
            rememberCombinedBackdrop(backdrop, navBarSurfaceBackdrop)
        navBarSurfaceBackdrop != null -> navBarSurfaceBackdrop
        else -> backdrop
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()
            .padding(horizontal = BottomNavBarHorizontalMargin)
            .padding(bottom = extraBottomPadding)
            .onSizeChanged { size ->
                onTotalHeightMeasured?.invoke(size.height)
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = backgroundAudio?.isVisible == true,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom) + slideInVertically { it / 2 },
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom) + slideOutVertically { it / 2 },
        ) {
            if (backgroundAudio != null) {
                BackgroundAudioMiniBar(
                    audio = backgroundAudio,
                    backdrop = backdrop,
                    onClick = { onOpenBackgroundPlayer?.invoke() },
                    onTogglePlayPause = { onToggleBackgroundPlayPause?.invoke() },
                    onClose = { onCloseBackgroundAudio?.invoke() },
                    thumbnailContent = thumbnailContent,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                )
            }
        }

        val barSwell = if (a11y.reduceMotion) 0f else dropletState.beadFactor.coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth()
                .height(BottomNavBarHeight),
        ) {
            SiblingFrostedNavBarBackground(
                shape = barShape,
                backdrop = backdrop,
                surfaceBackdrop = navBarSurfaceBackdrop,
                swellFactor = barSwell,
                contentOverlapFraction = bottomOptical?.contentOverlapFraction ?: 0f,
                ambientShadowTint = bottomOptical?.ambientShadowTint ?: Color.Unspecified,
                backdropLuminance = bottomOptical?.backdropLuminance ?: Float.NaN,
                modifier = Modifier.fillMaxSize(),
            )

            LiquidDropletTrack(
                itemCount = MainTab.entries.size,
                selectedIndex = selectedTab.ordinal,
                onSelect = { index -> onTabSelect(MainTab.entries[index]) },
                onReselect = { index -> onTabReselect(MainTab.entries[index]) },
                modifier = Modifier.fillMaxSize(),
                state = dropletState,
                emphasized = false,
                horizontalPadding = BottomNavBarInnerPadding,
                backdrop = dropletBackdrop,
                enableNestedLensRefraction = true,
                itemContentDescriptions = { idx -> labels[idx] },
            ) { index, proximity, swell ->
                val filled = proximity >= 0.5f
                val inactiveColor = colors.textSecondary.copy(alpha = 0.76f)
                val itemColor = lerp(inactiveColor, activeAccentBlue, proximity)
                val iconScale = if (a11y.reduceMotion) 1f else 1f + proximity * (0.02f + 0.06f * swell)
                val labelScale = if (a11y.reduceMotion) 1f else 1f + proximity * (0.01f + 0.03f * swell)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (filled) filledIcons[index] else outlineIcons[index],
                        contentDescription = null,
                        tint = itemColor,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = labels[index],
                        color = itemColor,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = if (filled) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            scaleX = labelScale
                            scaleY = labelScale
                        },
                    )
                }
            }
        }
    }
}

/**
 * iOS 26 底部浮动导航栏自适应「泛白 / 压暗」光学遮罩快照（便于单元测试校验）：
 * - 浅色模式经过暗色海报时自动叠入乳白微霜（泛白），经过高亮卡片时轻度压暗增强边界分离；
 * - 深色模式经过高亮海报时自动叠入深晶暗纱（压暗），经过极暗画面时柔和提亮维持轮廓。
 */
@Immutable
internal data class NavBarAdaptiveScrim(
    val blurRadiusDp: Float,
    val backingAlpha: Float,
    val tintOverlay: Color,
)

internal fun computeNavBarAdaptiveScrim(
    isNight: Boolean,
    contentOverlapFraction: Float,
    backdropLuminance: Float,
    reduceTransparency: Boolean = false,
): NavBarAdaptiveScrim {
    if (reduceTransparency) {
        return NavBarAdaptiveScrim(
            blurRadiusDp = 3f,
            backingAlpha = if (isNight) 0.14f else 0.12f,
            tintOverlay = Color.Unspecified,
        )
    }

    val overlap = contentOverlapFraction.coerceIn(0f, 1f)
    val hasLum = !backdropLuminance.isNaN() && overlap > 0.02f
    val lum = if (hasLum) backdropLuminance.coerceIn(0f, 1f) else Float.NaN

    return if (!isNight) {
        when {
            overlap <= 0.01f -> NavBarAdaptiveScrim(
                blurRadiusDp = 4.5f,
                backingAlpha = 0.18f,
                tintOverlay = Color.Unspecified,
            )
            hasLum && lum < 0.50f -> {
                // 暗/中暗海报滚动至浅色导航栏下方：iOS 26 自适应「泛白」乳霜护眼层
                val darkness = ((0.50f - lum) / 0.50f).coerceIn(0f, 1f) * overlap
                NavBarAdaptiveScrim(
                    blurRadiusDp = 5.5f + 5.0f * darkness,
                    backingAlpha = 0.22f + 0.14f * darkness,
                    tintOverlay = Color.White.copy(alpha = 0.24f * darkness),
                )
            }
            hasLum && lum > 0.58f -> {
                // 亮色/白底卡片滚动至浅色导航栏下方：iOS 26 自适应轻度「压暗」分离轮廓
                val brightness = ((lum - 0.58f) / 0.42f).coerceIn(0f, 1f) * overlap
                NavBarAdaptiveScrim(
                    blurRadiusDp = 5.5f + 2.0f * brightness,
                    backingAlpha = 0.18f + 0.06f * brightness,
                    tintOverlay = Color(0xFF0F172A).copy(alpha = 0.085f * brightness),
                )
            }
            else -> NavBarAdaptiveScrim(
                blurRadiusDp = 5.5f + 1.5f * overlap,
                backingAlpha = 0.18f + 0.05f * overlap,
                tintOverlay = Color.White.copy(alpha = 0.06f * overlap),
            )
        }
    } else {
        when {
            overlap <= 0.01f -> NavBarAdaptiveScrim(
                blurRadiusDp = 5.0f,
                backingAlpha = 0.18f,
                tintOverlay = Color.Unspecified,
            )
            hasLum && lum > 0.42f -> {
                // 高亮海报滚动至深色导航栏下方：自适应「压暗」护眼层保证白色图标清晰
                val brightness = ((lum - 0.42f) / 0.58f).coerceIn(0f, 1f) * overlap
                NavBarAdaptiveScrim(
                    blurRadiusDp = 6.0f + 5.0f * brightness,
                    backingAlpha = 0.22f + 0.16f * brightness,
                    tintOverlay = Color(0xFF06090F).copy(alpha = 0.26f * brightness),
                )
            }
            hasLum && lum < 0.24f -> {
                // 极暗海报滚动至深色导航栏下方：柔和提亮冰晶轮廓防止融入纯黑背景
                val darkness = ((0.24f - lum) / 0.24f).coerceIn(0f, 1f) * overlap
                NavBarAdaptiveScrim(
                    blurRadiusDp = 5.5f + 2.0f * darkness,
                    backingAlpha = 0.18f + 0.06f * darkness,
                    tintOverlay = Color(0xFFE2E8F0).copy(alpha = 0.07f * darkness),
                )
            }
            else -> NavBarAdaptiveScrim(
                blurRadiusDp = 5.5f + 1.5f * overlap,
                backingAlpha = 0.18f + 0.06f * overlap,
                tintOverlay = Color(0xFF06090F).copy(alpha = 0.06f * overlap),
            )
        }
    }
}

/**
 * 独立兄弟毛玻璃底栏背景层（与上层 [LiquidDropletTrack] 解耦）：
 * - 消除父级 `.liquidGlass` 的 `onDrawFront` 白色边框横切浮起大水滴的图层遮挡问题；
 * - 接入 iOS 26 自适应「泛白 / 压暗」背景护眼遮罩与切页时胶囊本体微幅弹性呼吸膨胀（[swellFactor]）；
 * - 外扩 `16.dp` 透明边距持久录制进 [surfaceBackdrop]，使上层 `78dp` 越界水滴在栏内折射真实呼吸中的底栏毛玻璃与边框。
 */
@Composable
internal fun SiblingFrostedNavBarBackground(
    shape: Shape,
    backdrop: Backdrop,
    surfaceBackdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    forceDarkGlass: Boolean = false,
    variant: LiquidGlassVariant = LiquidGlassVariant.RegularThin,
    opticalReveal: Float = 1f,
    swellFactor: Float = 0f,
    contentOverlapFraction: Float = 0f,
    ambientShadowTint: Color = Color.Unspecified,
    backdropLuminance: Float = Float.NaN,
) {
    val isNight = forceDarkGlass || LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val clampedSwell = if (a11y.reduceMotion) 0f else swellFactor.coerceIn(0f, 1f)
    val adaptiveScrim = computeNavBarAdaptiveScrim(
        isNight = isNight,
        contentOverlapFraction = contentOverlapFraction,
        backdropLuminance = backdropLuminance,
        reduceTransparency = a11y.reduceTransparency,
    )
    // 关闭底栏自身的色散伪影（色散仅保留给上层晶莹越界水滴），并叠加 iOS 26 自适应泛白/压暗
    val cleanBarSpec = remember(variant, isNight, adaptiveScrim) {
        when (variant) {
            LiquidGlassVariant.RegularThin -> LiquidGlassSpecs.RegularThin.copy(
                blurRadius = adaptiveScrim.blurRadiusDp.dp,
                backingAlpha = adaptiveScrim.backingAlpha,
                tintOverlay = adaptiveScrim.tintOverlay,
                chromaticAberration = false,
            )
            LiquidGlassVariant.Clear -> LiquidGlassSpecs.Clear.copy(
                chromaticAberration = false,
            )
            else -> LiquidGlassSpecs.RegularThin.copy(
                blurRadius = adaptiveScrim.blurRadiusDp.dp,
                backingAlpha = adaptiveScrim.backingAlpha,
                tintOverlay = adaptiveScrim.tintOverlay,
                chromaticAberration = false,
            )
        }
    }
    val passthroughVariant = when (variant) {
        LiquidGlassVariant.RegularThin, LiquidGlassVariant.Clear -> null
        else -> variant
    }

    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                if (surfaceBackdrop == null) {
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        placeable.place(0, 0)
                    }
                } else {
                    val padPx = 16.dp.roundToPx()
                    val expandedW = constraints.maxWidth + padPx * 2
                    val expandedH = constraints.maxHeight + padPx * 2
                    val placeable = measurable.measure(Constraints.fixed(expandedW, expandedH))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(-padPx, -padPx)
                    }
                }
            }
            .then(
                if (surfaceBackdrop != null) {
                    Modifier
                        .layerBackdrop(surfaceBackdrop)
                        .padding(16.dp)
                } else {
                    Modifier
                }
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // 对齐 iOS 26 切页水滴升起时外层导航胶囊本体的微幅弹性呼吸膨胀（宽 +2.2% / 高 +3.6%）
                    if (clampedSwell > 0.001f) {
                        scaleX = 1f + 0.022f * clampedSwell
                        scaleY = 1f + 0.036f * clampedSwell
                    }
                }
                .drawWithCache {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val clipPath = outline.toClipPath()
                    val outerStrokePx = 0.75.dp.toPx()
                    val innerInsetPx = 0.75.dp.toPx()
                    val innerStrokePx = 0.95.dp.toPx()
                    val innerSize = Size(
                        width = (size.width - innerInsetPx * 2f).coerceAtLeast(1f),
                        height = (size.height - innerInsetPx * 2f).coerceAtLeast(1f),
                    )
                    val innerOutline = shape.createOutline(innerSize, layoutDirection, this)
                    onDrawWithContent {
                        drawContent()
                        val reveal = opticalReveal.coerceIn(0f, 1f)
                        if (reveal > 0.02f && !a11y.increaseContrast) {
                            // 1. 细腻外轮廓分离边 + 2. 内侧明亮高光白边：录制于 surfaceBackdrop 内，使静止态与按压水滴斜切环内均清晰呈现底栏物理边框（1:1 图二）
                            val outerContourColor = if (isNight) {
                                Color.White.copy(alpha = 0.24f * reveal)
                            } else {
                                Color(0xFF0F172A).copy(alpha = 0.14f * reveal)
                            }
                            drawOutline(
                                outline = outline,
                                color = outerContourColor,
                                style = Stroke(width = outerStrokePx),
                            )
                            clipPath(clipPath) {
                                translate(left = innerInsetPx, top = innerInsetPx) {
                                    drawOutline(
                                        outline = innerOutline,
                                        color = Color.White.copy(
                                            alpha = (if (isNight) 0.38f else 0.88f) * reveal,
                                        ),
                                        style = Stroke(width = innerStrokePx),
                                    )
                                }
                            }
                        }
                    }
                }
                .liquidGlass(
                    shape = shape,
                    backdrop = backdrop,
                    spec = cleanBarSpec,
                    forceDarkGlass = forceDarkGlass,
                    variant = passthroughVariant,
                    opticalReveal = opticalReveal,
                    contentOverlapFraction = contentOverlapFraction,
                    ambientShadowTint = ambientShadowTint,
                    backdropLuminance = backdropLuminance,
                ),
        )
    }
}

/**
 * 同心后台伴音迷你液态玻璃浮条（接入 [LocalChromeOpticalState] 实时响应底层海报溢色与阴影加深）。
 */
@Composable
fun BackgroundAudioMiniBar(
    audio: BackgroundAudioUi,
    backdrop: Backdrop,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val bottomOptical = LocalChromeOpticalState.current?.bottomSample
    val shape = remember { ContinuousRoundedCornerShape(24.dp) }
    val thumbShape = remember { ContinuousRoundedCornerShape(12.dp) }

    Box(modifier = modifier) {
        // 独立背景玻璃层：避免 DrawBackdropNode 内部 clip 裁掉右侧播放/关闭按钮焦散溢光
        Box(
            modifier = Modifier
                .matchParentSize()
                .liquidGlass(
                    shape = shape,
                    backdrop = backdrop,
                    variant = LiquidGlassVariant.RegularThin,
                    contentOverlapFraction = bottomOptical?.contentOverlapFraction ?: 0f,
                    ambientShadowTint = bottomOptical?.ambientShadowTint ?: Color.Unspecified,
                    backdropLuminance = bottomOptical?.backdropLuminance ?: Float.NaN,
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                ),
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 9.dp, end = 6.dp, top = 6.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(thumbShape)
                    .background(colors.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(19.dp),
                )
                if (!audio.thumbnailUri.isNullOrBlank()) {
                    if (thumbnailContent != null) {
                        thumbnailContent(audio.thumbnailUri, Modifier.fillMaxSize())
                    } else {
                        AsyncImage(
                            model = audio.thumbnailUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = audio.title.ifBlank { liquidText("正在后台播放伴音", "Background Audio") },
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val timeSubtitle = if (audio.subtitle.isNotBlank()) {
                    audio.subtitle
                } else if (audio.durationMs > 0L) {
                    "${formatDurationMs(audio.positionMs)} / ${formatDurationMs(audio.durationMs)}"
                } else {
                    liquidText("后台听音中", "Playing in background")
                }
                Text(
                    text = timeSubtitle,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LiquidIconButton(
                icon = if (audio.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (audio.isPlaying) {
                    liquidText("暂停", "Pause")
                } else {
                    liquidText("播放", "Play")
                },
                onClick = onTogglePlayPause,
                size = 36.dp,
                touchMinSize = 40.dp,
                iconSize = 20.dp,
                useGlassBackground = false,
            )
            LiquidIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = liquidText("关闭后台播放", "Stop background playback"),
                onClick = onClose,
                size = 34.dp,
                touchMinSize = 40.dp,
                iconSize = 18.dp,
                tint = colors.textSecondary,
                useGlassBackground = false,
            )
        }

        LiquidGlassProgressBar(
            progress = audio.progressFraction,
            height = 2.2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 3.dp),
        )
        }
    }
}

internal fun resolveBottomNavExtraPadding(navBarBottom: Dp): Dp {
    return (BottomNavBarMinBottomMargin - navBarBottom).coerceAtLeast(BottomNavBarGestureGap)
}

private val LocalSelectionBarInnerCornerRadius: ProvidableCompositionLocal<Dp> =
    compositionLocalOf { 24.dp }

/**
 * 计算一体式悬浮多选操作胶囊的自适应「泛白 / 压暗」护眼霜层参数（便于单元测试校验）：
 * - 相比导航栏略提高基础磨砂散射与乳霜/暗晶底衬，确保视频列表中深色缩略图与高对比度文件名滚过底栏下方时，
 *   「片单 / 保险箱 / 分享 / 删除」图标与红色警示文案均保持锐利清晰、零透底干扰；
 * - 降低透明度无障碍模式与关闭玻璃档位时保持 `tintOverlay = Color.Unspecified`，交由底座标准路径渲染。
 */
internal fun computeSelectionBarAdaptiveScrim(
    isNight: Boolean,
    contentOverlapFraction: Float,
    backdropLuminance: Float,
    reduceTransparency: Boolean = false,
    glassOff: Boolean = false,
): NavBarAdaptiveScrim {
    if (reduceTransparency || glassOff) {
        return NavBarAdaptiveScrim(
            blurRadiusDp = 3f,
            backingAlpha = if (isNight) 0.14f else 0.12f,
            tintOverlay = Color.Unspecified,
        )
    }

    val overlap = contentOverlapFraction.coerceIn(0f, 1f)
    val hasLum = !backdropLuminance.isNaN() && overlap > 0.02f
    val lum = if (hasLum) backdropLuminance.coerceIn(0f, 1f) else Float.NaN

    return if (!isNight) {
        when {
            overlap <= 0.01f -> NavBarAdaptiveScrim(
                blurRadiusDp = 10.0f,
                backingAlpha = 0.34f,
                tintOverlay = Color.White.copy(alpha = 0.22f),
            )
            hasLum && lum < 0.50f -> {
                val darkness = ((0.50f - lum) / 0.50f).coerceIn(0f, 1f) * overlap
                NavBarAdaptiveScrim(
                    blurRadiusDp = 11.0f + 5.5f * darkness,
                    backingAlpha = 0.36f + 0.14f * darkness,
                    tintOverlay = Color.White.copy(alpha = 0.24f + 0.16f * darkness),
                )
            }
            hasLum && lum > 0.58f -> {
                val brightness = ((lum - 0.58f) / 0.42f).coerceIn(0f, 1f) * overlap
                NavBarAdaptiveScrim(
                    blurRadiusDp = 11.0f + 3.5f * brightness,
                    backingAlpha = 0.34f + 0.08f * brightness,
                    tintOverlay = Color.White.copy(alpha = 0.20f + 0.06f * brightness),
                )
            }
            else -> NavBarAdaptiveScrim(
                blurRadiusDp = 11.0f + 3.0f * overlap,
                backingAlpha = 0.35f + 0.08f * overlap,
                tintOverlay = Color.White.copy(alpha = 0.22f + 0.08f * overlap),
            )
        }
    } else {
        when {
            overlap <= 0.01f -> NavBarAdaptiveScrim(
                blurRadiusDp = 10.5f,
                backingAlpha = 0.34f,
                tintOverlay = Color(0xFF0A0F18).copy(alpha = 0.22f),
            )
            hasLum && lum > 0.42f -> {
                val brightness = ((lum - 0.42f) / 0.58f).coerceIn(0f, 1f) * overlap
                NavBarAdaptiveScrim(
                    blurRadiusDp = 11.5f + 5.5f * brightness,
                    backingAlpha = 0.36f + 0.16f * brightness,
                    tintOverlay = Color(0xFF06090F).copy(alpha = 0.24f + 0.18f * brightness),
                )
            }
            hasLum && lum < 0.24f -> {
                val darkness = ((0.24f - lum) / 0.24f).coerceIn(0f, 1f) * overlap
                NavBarAdaptiveScrim(
                    blurRadiusDp = 11.0f + 2.5f * darkness,
                    backingAlpha = 0.34f + 0.08f * darkness,
                    tintOverlay = Color(0xFFE2E8F0).copy(alpha = 0.06f * darkness),
                )
            }
            else -> NavBarAdaptiveScrim(
                blurRadiusDp = 11.0f + 3.0f * overlap,
                backingAlpha = 0.35f + 0.08f * overlap,
                tintOverlay = Color(0xFF0A0F18).copy(alpha = 0.22f + 0.08f * overlap),
            )
        }
    }
}

/**
 * 一体式纯净液态玻璃多选批量操作胶囊：
 * - 与主导航底栏严格对齐高度（`58dp`）、最大宽度（`432dp`）、同心圆角与底部安全边距，进入/退出多选零跳变；
 * - 接入自适应护眼磨砂与无色散干净轮廓边，消除透底糊字与底边紫绿彩虹色散；
 * - 内部按钮静止态零常驻灰块、零月牙白缝，仅按压时浮现同心柔光水滴反馈。
 */
@Composable
internal fun LiquidSelectionActionBar(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    opticalSample: ChromeOpticalSample = ChromeOpticalSample(),
    content: @Composable RowScope.() -> Unit,
) {
    val context = LocalContext.current
    val isNight = LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val resolvedTier = LocalGlassRenderTier.current.resolve(context)
    val density = LocalDensity.current
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)
    val navBarBottomDp = with(density) { navBarBottomPx.toDp() }
    val extraBottomPadding = resolveBottomNavExtraPadding(navBarBottomDp)
    val barCornerRadius = rememberBottomNavBarCornerRadius(navBarBottomPx = navBarBottomPx)
    val innerCornerRadius = (barCornerRadius - 4.dp).coerceAtLeast(16.dp)
    val barShape = remember(barCornerRadius) {
        ContinuousRoundedCornerShape(barCornerRadius)
    }

    val adaptiveScrim = computeSelectionBarAdaptiveScrim(
        isNight = isNight,
        contentOverlapFraction = opticalSample.contentOverlapFraction,
        backdropLuminance = opticalSample.backdropLuminance,
        reduceTransparency = a11y.reduceTransparency,
        glassOff = resolvedTier == GlassRenderTier.Off,
    )
    val barSpec = remember(adaptiveScrim) {
        LiquidGlassSpecs.RegularThin.copy(
            refractionHeight = 11.dp,
            refractionAmount = 20.dp,
            blurRadius = adaptiveScrim.blurRadiusDp.dp,
            backingAlpha = adaptiveScrim.backingAlpha,
            tintOverlay = adaptiveScrim.tintOverlay,
            chromaticAberration = false,
            shadowRadius = 20.dp,
            shadowOffsetY = 6.dp,
            shadowAlpha = 0.13f,
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()
            .padding(horizontal = BottomNavBarHorizontalMargin)
            .padding(bottom = extraBottomPadding),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalSelectionBarInnerCornerRadius provides innerCornerRadius) {
            Box(
                modifier = Modifier
                    .widthIn(max = 432.dp)
                    .fillMaxWidth()
                    .height(BottomNavBarHeight),
            ) {
                // 独立背景玻璃层：避免 DrawBackdropNode 内部 clip 裁掉多选操作按钮焦散溢光与凝胶拉伸
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val outline = barShape.createOutline(size, layoutDirection, this)
                            val clipPath = outline.toClipPath()
                            val outerStrokePx = 0.75.dp.toPx()
                            val innerInsetPx = 0.75.dp.toPx()
                            val innerStrokePx = 0.95.dp.toPx()
                            val innerSize = Size(
                                width = (size.width - innerInsetPx * 2f).coerceAtLeast(1f),
                                height = (size.height - innerInsetPx * 2f).coerceAtLeast(1f),
                            )
                            val innerOutline = barShape.createOutline(innerSize, layoutDirection, this)
                            onDrawWithContent {
                                drawContent()
                                if (!a11y.increaseContrast && resolvedTier != GlassRenderTier.Off) {
                                    val outerContourColor = if (isNight) {
                                        Color.White.copy(alpha = 0.22f)
                                    } else {
                                        Color(0xFF0F172A).copy(alpha = 0.12f)
                                    }
                                    drawOutline(
                                        outline = outline,
                                        color = outerContourColor,
                                        style = Stroke(width = outerStrokePx),
                                    )
                                    clipPath(clipPath) {
                                        translate(left = innerInsetPx, top = innerInsetPx) {
                                            drawOutline(
                                                outline = innerOutline,
                                                color = Color.White.copy(
                                                    alpha = if (isNight) 0.34f else 0.88f,
                                                ),
                                                style = Stroke(width = innerStrokePx),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        .liquidGlass(
                            shape = barShape,
                            backdrop = backdrop,
                            spec = barSpec,
                            variant = null,
                            contentOverlapFraction = opticalSample.contentOverlapFraction,
                            ambientShadowTint = opticalSample.ambientShadowTint,
                            backdropLuminance = opticalSample.backdropLuminance,
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
            }
        }
    }
}

/**
 * 极细纵向渐变冰晶微分割线，用于在一体式多选胶囊内优雅隔开常规操作与破坏性删除操作。
 */
@Composable
internal fun SelectionActionBarDivider(
    modifier: Modifier = Modifier,
) {
    val isNight = LocalIsNight.current
    val increaseContrast = LocalLiquidAccessibility.current.increaseContrast
    val dividerColor = if (isNight) {
        Color.White.copy(alpha = if (increaseContrast) 0.36f else 0.18f)
    } else {
        Color(0xFF0F172A).copy(alpha = if (increaseContrast) 0.28f else 0.14f)
    }
    Box(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .width(0.75.dp)
            .height(24.dp)
            .drawWithCache {
                val brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.22f to dividerColor,
                    0.78f to dividerColor,
                    1.0f to Color.Transparent,
                )
                onDrawBehind {
                    drawRect(brush = brush)
                }
            },
    )
}

/**
 * 一体式液态玻璃多选操作按钮项：
 * - 静止态零背景色块，图标与短文案直接轻盈悬浮于纯净毛玻璃之上；
 * - 按压时平滑动效浮现同心圆角轻柔高亮底衬，并配合流体微膨胀与指尖追光反馈。
 */
@Composable
internal fun SelectionActionBarItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    tint: Color = Color.Unspecified,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val a11y = LocalLiquidAccessibility.current
    val innerCornerRadius = LocalSelectionBarInnerCornerRadius.current
    val itemShape = remember(innerCornerRadius) {
        ContinuousRoundedCornerShape(innerCornerRadius)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pressHighlightAlphaState = animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = if (a11y.reduceMotion) {
            tween(durationMillis = 0)
        } else {
            tween(durationMillis = if (pressed) 70 else 160)
        },
        label = "selection_bar_item_press",
    )
    val enabledAlphaState = animateFloatAsState(
        targetValue = if (enabled) 1f else 0.36f,
        animationSpec = tween(durationMillis = if (a11y.reduceMotion) 0 else 160),
        label = "selection_bar_item_enabled",
    )

    val dangerColor = when {
        isNight -> LiquidGlassVariant.Tinted.DangerRed
        a11y.increaseContrast -> Color(0xFFD70015)
        else -> colors.error
    }
    val iconTint = when {
        tint != Color.Unspecified -> tint
        danger -> dangerColor
        else -> colors.textPrimary
    }
    val labelTint = when {
        danger || tint != Color.Unspecified || a11y.increaseContrast -> iconTint
        else -> iconTint.copy(alpha = if (isNight) 0.90f else 0.88f)
    }
    val pressBaseColor = when {
        danger -> dangerColor
        isNight -> Color.White
        else -> Color(0xFF0F172A)
    }
    val pressMaxAlpha = when {
        danger -> if (isNight) 0.22f else 0.12f
        isNight -> 0.14f
        else -> 0.08f
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer { alpha = enabledAlphaState.value }
            .liquidTouchFeedback(
                enabled = enabled,
                expandScale = 1.045f,
                interactionSource = interactionSource,
            )
            .clip(itemShape)
            .drawWithCache {
                val outline = itemShape.createOutline(size, layoutDirection, this)
                onDrawBehind {
                    val progress = pressHighlightAlphaState.value
                    if (progress > 0.005f) {
                        drawOutline(
                            outline = outline,
                            color = pressBaseColor.copy(alpha = pressMaxAlpha * progress),
                        )
                    }
                }
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = labelTint,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = if (danger) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class BottomCornerRadiusSample(
    val hasWindowInsets: Boolean,
    val windowBottomRadiusPx: Int,
    val displayBottomRadiusPx: Int,
)

@Composable
private fun rememberBottomNavBarCornerRadius(navBarBottomPx: Int): Dp {
    val configuration = LocalConfiguration.current
    val defaultRadius = if (configuration.screenWidthDp < 600) {
        BottomNavBarMaxCornerRadius
    } else {
        BottomNavBarMinCornerRadius
    }

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return defaultRadius
    }

    val view = LocalView.current
    val density = LocalDensity.current
    var cornerSample by remember(view) {
        mutableStateOf(readBottomCornerRadiusSamplePx(view))
    }

    DisposableEffect(view) {
        fun refresh() {
            val next = readBottomCornerRadiusSamplePx(view)
            if (next != cornerSample) cornerSample = next
        }

        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = refresh()
            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> refresh() }
        view.addOnAttachStateChangeListener(attachListener)
        view.addOnLayoutChangeListener(layoutListener)
        refresh()
        onDispose {
            view.removeOnAttachStateChangeListener(attachListener)
            view.removeOnLayoutChangeListener(layoutListener)
        }
    }

    LaunchedEffect(view, configuration, navBarBottomPx) {
        val next = readBottomCornerRadiusSamplePx(view)
        if (next != cornerSample) cornerSample = next
    }

    if (!cornerSample.hasWindowInsets) return defaultRadius

    if (cornerSample.windowBottomRadiusPx > 0) {
        val screenCornerDp = with(density) { cornerSample.windowBottomRadiusPx.toDp() }
        return (screenCornerDp - BottomNavBarHorizontalMargin).coerceIn(
            BottomNavBarMinCornerRadius,
            BottomNavBarMaxCornerRadius,
        )
    }

    return if (cornerSample.displayBottomRadiusPx > 0) BottomNavBarMinCornerRadius else defaultRadius
}

@RequiresApi(Build.VERSION_CODES.S)
private fun readBottomCornerRadiusSamplePx(view: View): BottomCornerRadiusSample {
    val insets = view.rootWindowInsets
    val windowBottomPx = if (insets != null) {
        minPositiveCornerRadius(
            insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0,
            insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0,
        )
    } else {
        0
    }
    val display = view.display
    val displayBottomPx = if (display != null) {
        minPositiveCornerRadius(
            display.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0,
            display.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0,
        )
    } else {
        0
    }
    return BottomCornerRadiusSample(
        hasWindowInsets = insets != null,
        windowBottomRadiusPx = windowBottomPx,
        displayBottomRadiusPx = displayBottomPx,
    )
}

private fun minPositiveCornerRadius(leftPx: Int, rightPx: Int): Int {
    return when {
        leftPx > 0 && rightPx > 0 -> min(leftPx, rightPx)
        leftPx > 0 -> leftPx
        rightPx > 0 -> rightPx
        else -> 0
    }
}
