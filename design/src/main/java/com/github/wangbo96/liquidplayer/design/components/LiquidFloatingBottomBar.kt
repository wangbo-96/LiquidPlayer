package com.github.wangbo96.liquidplayer.design.components

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import com.github.wangbo96.liquidplayer.design.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Close
import com.github.wangbo96.liquidplayer.design.icons.rounded.Headphones
import com.github.wangbo96.liquidplayer.design.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import com.github.wangbo96.liquidplayer.design.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidDropletTrack
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.rememberLiquidDropletState
import com.github.wangbo96.liquidplayer.design.model.BackgroundAudioUi
import com.github.wangbo96.liquidplayer.design.model.MainTab
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import kotlin.math.min

private val BottomNavBarHeight = 62.dp
private val BottomNavBarHorizontalMargin = 20.dp
private val BottomNavBarMinBottomMargin = 18.dp
private val BottomNavBarGestureGap = 12.dp
private val BottomNavBarInnerPadding = 6.dp
private val BottomNavBarMinCornerRadius = 24.dp
private val BottomNavBarMaxCornerRadius = BottomNavBarHeight / 2
private val BottomNavBarExtraBreathing = 18.dp

/**
 * 主壳底部悬浮双页签胶囊导航栏默认安全留白高度。
 */
val MainBottomNavBarClearance: Dp =
    BottomNavBarHeight + BottomNavBarMinBottomMargin + BottomNavBarExtraBreathing

/**
 * 主壳底部区域实时实测留白高度（包含可选后台伴音迷你播放条高度，不含系统导航栏 inset），
 * 供【视频】和【设置】内嵌列表在底部留出呼吸空间避免被底栏遮挡。
 */
val LocalMainBottomBarClearance: ProvidableCompositionLocal<Dp> =
    compositionLocalOf { MainBottomNavBarClearance }

/**
 * 底部悬浮液态玻璃双页签导航栏（【视频】+【设置】）及上方可展开的后台伴音迷你液态播放条：
 * - 实时采样底层 [backdrop]（壁纸 + 当前页签内容）执行 AGSL 边缘折射；
 * - 内部挂载 [LiquidDropletTrack] 呈现三段三次贝塞尔液滴滚滑与按住横向拖拽切页；
 * - 当正在后台听音时，在双页签胶囊正上方丝滑浮起一枚独立的液态玻璃迷你播控胶囊。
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
        // 1. 后台伴音迷你液态玻璃播放条（位于双页签底栏正上方）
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
                        .padding(bottom = 10.dp),
                )
            }
        }

        // 2. 双页签悬浮液态玻璃胶囊底栏：【视频】+【设置】
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth()
                .height(BottomNavBarHeight)
                .liquidGlass(
                    shape = barShape,
                    backdrop = backdrop,
                    spec = LiquidGlassSpecs.ClearLiquidBar,
                ),
        ) {
            LiquidDropletTrack(
                itemCount = MainTab.entries.size,
                selectedIndex = selectedTab.ordinal,
                onSelect = { index -> onTabSelect(MainTab.entries[index]) },
                onReselect = { index -> onTabReselect(MainTab.entries[index]) },
                modifier = Modifier.fillMaxSize(),
                state = dropletState,
                emphasized = false,
                horizontalPadding = BottomNavBarInnerPadding,
                backdrop = backdrop,
                enableNestedLensRefraction = true,
                itemContentDescriptions = { idx -> labels[idx] },
            ) { index, proximity, swell ->
                val filled = proximity >= 0.5f
                val inactiveColor = colors.textSecondary.copy(alpha = 0.70f)
                val itemColor = lerp(inactiveColor, colors.textPrimary, proximity)
                val iconScale = 1f + proximity * (0.06f + 0.08f * swell)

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
                    )
                }
            }
        }
    }
}

/**
 * 后台伴音迷你液态玻璃浮条：展示封面/耳机图标、标题、实时播放进度与暂停/继续/关闭按钮，点击可回到全屏播放页。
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
    val shape = remember { ContinuousRoundedCornerShape(22.dp) }
    val thumbShape = remember { ContinuousRoundedCornerShape(12.dp) }
    val barSpec = remember {
        LiquidGlassSpecs.ClearLiquidBar.copy(
            backingAlpha = 0.42f,
            surfaceAlphaScale = 0.34f,
        )
    }

    Column(
        modifier = modifier
            .liquidGlass(
                shape = shape,
                backdrop = backdrop,
                spec = barSpec,
            )
            .clip(shape)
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
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 封面或伴音图标
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(thumbShape)
                    .background(colors.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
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

            // 标题与时间进度信息
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = audio.title.ifBlank { liquidText("正在后台播放伴音", "Background Audio") },
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(1.dp))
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

        // 底部细进度指示条
        LiquidGlassProgressBar(
            progress = audio.progressFraction,
            height = 2.5.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 4.dp),
        )
    }
}

internal fun resolveBottomNavExtraPadding(navBarBottom: Dp): Dp {
    return (BottomNavBarMinBottomMargin - navBarBottom).coerceAtLeast(BottomNavBarGestureGap)
}

private data class BottomCornerRadiusSample(
    val hasWindowInsets: Boolean,
    val windowBottomRadiusPx: Int,
    val displayBottomRadiusPx: Int,
)

/**
 * 读取 Android 12+ 屏幕物理圆角并计算与屏幕同心的底栏圆角半径。
 */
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
