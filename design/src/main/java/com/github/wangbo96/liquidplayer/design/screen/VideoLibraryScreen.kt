package com.github.wangbo96.liquidplayer.design.screen

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.Build
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.BitmapImage
import coil3.Image as CoilImage
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.github.wangbo96.liquidplayer.design.components.InsetGroupedSectionCard
import com.github.wangbo96.liquidplayer.design.components.LiquidAlertResult
import com.github.wangbo96.liquidplayer.design.components.LiquidAnchoredMenuDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidAnchoredMenuHeader
import com.github.wangbo96.liquidplayer.design.components.LiquidAnchoredMenuItem
import com.github.wangbo96.liquidplayer.design.components.LiquidAnchoredMenuOverlay
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassCheckbox
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.components.LiquidLargeTitleTopBar
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LiquidSelectionActionBar
import com.github.wangbo96.liquidplayer.design.components.LiquidTextInputResult
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LocalMainBottomBarClearance
import com.github.wangbo96.liquidplayer.design.components.SelectionActionBarDivider
import com.github.wangbo96.liquidplayer.design.components.SelectionActionBarItem
import com.github.wangbo96.liquidplayer.design.components.lazyGridDragSelect
import com.github.wangbo96.liquidplayer.design.components.lazyListDragSelect
import com.github.wangbo96.liquidplayer.design.components.liquidPressHighlight
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.ChromeOpticalSample
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.LiquidMotionSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidScrollEdgeEffect
import com.github.wangbo96.liquidplayer.design.glass.LocalChromeOpticalState
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.thinOverlayFill
import com.github.wangbo96.liquidplayer.design.glass.toClipPath
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.PlaylistAdd
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.PlaylistPlay
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.PlaylistRemove
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.ViewList
import com.github.wangbo96.liquidplayer.design.icons.rounded.CameraAlt
import com.github.wangbo96.liquidplayer.design.icons.rounded.Cast
import com.github.wangbo96.liquidplayer.design.icons.rounded.Checklist
import com.github.wangbo96.liquidplayer.design.icons.rounded.DeleteOutline
import com.github.wangbo96.liquidplayer.design.icons.rounded.DriveFileRenameOutline
import com.github.wangbo96.liquidplayer.design.icons.rounded.EnhancedEncryption
import com.github.wangbo96.liquidplayer.design.icons.rounded.ExpandLess
import com.github.wangbo96.liquidplayer.design.icons.rounded.ExpandMore
import com.github.wangbo96.liquidplayer.design.icons.rounded.Folder
import com.github.wangbo96.liquidplayer.design.icons.rounded.FolderOff
import com.github.wangbo96.liquidplayer.design.icons.rounded.GridView
import com.github.wangbo96.liquidplayer.design.icons.rounded.Headphones
import com.github.wangbo96.liquidplayer.design.icons.rounded.History
import com.github.wangbo96.liquidplayer.design.icons.rounded.LockOutline
import com.github.wangbo96.liquidplayer.design.icons.rounded.Movie
import com.github.wangbo96.liquidplayer.design.icons.rounded.SelectAll
import com.github.wangbo96.liquidplayer.design.icons.rounded.VisibilityOff
import com.github.wangbo96.liquidplayer.design.model.FolderItemUi
import com.github.wangbo96.liquidplayer.design.model.PlaylistUi
import com.github.wangbo96.liquidplayer.design.model.RecentPlayUi
import com.github.wangbo96.liquidplayer.design.model.SortDirection
import com.github.wangbo96.liquidplayer.design.model.VideoItemUi
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.model.VideoSortField
import com.github.wangbo96.liquidplayer.design.model.VideoViewMode
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.model.formatFileSize
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * 视频海报 `5x5` 极轻量光学采样 LRU 缓存（key = 缩略图 URI，value = 归一化亮度 `0f..1f` 与高饱和环境渗色）：
 * - 在 Coil 解码完成时对软件位图直接做 25 点稀疏取样（耗时 `< 0.03ms`，零 GPU 帧回读开销）；
 * - 驱动顶栏操作胶囊与底部分离式导航栏实时呈现海报色彩漫射投影与亮度自适应阴影加深。
 */
private val PosterOpticalSampleCache = object : LruCache<String, Pair<Float, Color>>(512) {}

private var posterOpticalCacheRevision by mutableIntStateOf(0)

private fun samplePosterOptics5x5(bitmap: Bitmap): Pair<Float, Color>? {
    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
    val w = bitmap.width
    val h = bitmap.height
    var lumSum = 0f
    var weightedR = 0f
    var weightedG = 0f
    var weightedB = 0f
    var weightSum = 0f

    for (row in 0 until 5) {
        val py = (((row + 0.5f) * h) / 5f).toInt().coerceIn(0, h - 1)
        for (col in 0 until 5) {
            val px = (((col + 0.5f) * w) / 5f).toInt().coerceIn(0, w - 1)
            val argb = bitmap.getPixel(px, py)
            val r = ((argb ushr 16) and 0xFF) / 255f
            val g = ((argb ushr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            lumSum += lum

            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            val sat = if (maxC > 0.02f) (maxC - minC) / maxC else 0f
            val midToneBias = 0.30f + 0.70f * (1f - abs(lum - 0.52f) * 1.45f).coerceIn(0f, 1f)
            val weight = sat * sat * midToneBias
            weightedR += r * weight
            weightedG += g * weight
            weightedB += b * weight
            weightSum += weight
        }
    }

    val avgLuminance = (lumSum / 25f).coerceIn(0f, 1f)
    val vibrantColor = if (weightSum > 0.035f) {
        val baseR = weightedR / weightSum
        val baseG = weightedG / weightSum
        val baseB = weightedB / weightSum
        val baseLum = 0.2126f * baseR + 0.7152f * baseG + 0.0722f * baseB
        val chromaBoost = 1.18f
        Color(
            red = (baseLum + (baseR - baseLum) * chromaBoost).coerceIn(0.06f, 0.96f),
            green = (baseLum + (baseG - baseLum) * chromaBoost).coerceIn(0.06f, 0.96f),
            blue = (baseLum + (baseB - baseLum) * chromaBoost).coerceIn(0.06f, 0.96f),
            alpha = 1f,
        )
    } else {
        Color.Unspecified
    }
    return avgLuminance to vibrantColor
}

private fun recordPosterOpticsFromCoil(
    uri: String?,
    image: CoilImage,
    coroutineScope: CoroutineScope,
) {
    val cacheKey = uri?.takeIf { it.isNotBlank() } ?: return
    if (PosterOpticalSampleCache.get(cacheKey) != null) return

    if (image is BitmapImage) {
        val bmp = image.bitmap
        if (bmp.isRecycled) return
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            bmp.config == Bitmap.Config.HARDWARE
        if (!isHardware) {
            val sample = runCatching { samplePosterOptics5x5(bmp) }.getOrNull() ?: return
            PosterOpticalSampleCache.put(cacheKey, sample)
            posterOpticalCacheRevision += 1
        } else {
            coroutineScope.launch {
                val sample = withContext(Dispatchers.Default) {
                    runCatching {
                        val soft = bmp.copy(Bitmap.Config.ARGB_8888, false) ?: return@runCatching null
                        try {
                            samplePosterOptics5x5(soft)
                        } finally {
                            soft.recycle()
                        }
                    }.getOrNull()
                } ?: return@launch
                if (PosterOpticalSampleCache.get(cacheKey) == null) {
                    PosterOpticalSampleCache.put(cacheKey, sample)
                    posterOpticalCacheRevision += 1
                }
            }
        }
        return
    }

    if (image.width > 0 && image.height > 0) {
        val sample = runCatching {
            val tiny = Bitmap.createBitmap(5, 5, Bitmap.Config.ARGB_8888)
            try {
                val canvas = AndroidCanvas(tiny)
                canvas.scale(5f / image.width.toFloat(), 5f / image.height.toFloat())
                image.draw(canvas)
                samplePosterOptics5x5(tiny)
            } finally {
                tiny.recycle()
            }
        }.getOrNull() ?: return
        PosterOpticalSampleCache.put(cacheKey, sample)
        posterOpticalCacheRevision += 1
    }
}

/**
 * 【视频】媒体库页面不可变 UI 状态。
 */
@Immutable
data class VideoLibraryUiState(
    val sectionTab: VideoSectionTab = VideoSectionTab.AllVideos,
    val viewMode: VideoViewMode = VideoViewMode.List,
    val sortField: VideoSortField = VideoSortField.DateModified,
    val sortDirection: SortDirection = SortDirection.Descending,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isLoading: Boolean = false,
    val hasStoragePermission: Boolean = true,
    val recentPlays: List<RecentPlayUi> = emptyList(),
    val recentSectionExpanded: Boolean = true,
    val videos: List<VideoItemUi> = emptyList(),
    val folders: List<FolderItemUi> = emptyList(),
    val currentFolderPath: String? = null,
    val currentFolderName: String? = null,
    val currentFolderVideos: List<VideoItemUi> = emptyList(),
    val playlists: List<PlaylistUi> = emptyList(),
    val selectedPlaylist: PlaylistUi? = null,
    val selectedPlaylistVideos: List<VideoItemUi> = emptyList(),
)

/**
 * 【视频】媒体库页面交互回调集合（纯事件回调，无业务硬依赖）。
 */
data class VideoLibraryCallbacks(
    val onSelectSection: (VideoSectionTab) -> Unit = {},
    val onChangeViewMode: (VideoViewMode) -> Unit = {},
    val onChangeSort: (VideoSortField, SortDirection) -> Unit = { _, _ -> },
    val onSearchActiveChange: (Boolean) -> Unit = {},
    val onSearchQueryChange: (String) -> Unit = {},
    val onToggleRecentExpanded: () -> Unit = {},
    val onPlayRecentVideo: ((video: VideoItemUi, queue: List<VideoItemUi>) -> Unit)? = null,
    val onRemoveRecentPlay: (mediaKey: String) -> Unit = {},
    val onClearRecentPlays: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRequestStoragePermission: () -> Unit = {},
    val onOpenPrivateVault: () -> Unit = {},
    val onPlayVideo: (video: VideoItemUi, queue: List<VideoItemUi>) -> Unit = { _, _ -> },
    val onPlayInBackgroundAudio: (VideoItemUi) -> Unit = {},
    val onCastVideo: (VideoItemUi) -> Unit = {},
    val onRenameVideo: (video: VideoItemUi, newName: String) -> Unit = { _, _ -> },
    val onEditCover: (VideoItemUi) -> Unit = {},
    val onDeleteVideo: (VideoItemUi) -> Unit = {},
    val onDeleteVideos: (List<VideoItemUi>) -> Unit = {},
    val onShareVideo: (VideoItemUi) -> Unit = {},
    val onShareVideos: (List<VideoItemUi>) -> Unit = {},
    val onMoveToPrivateVault: (VideoItemUi) -> Unit = {},
    val onMoveVideosToPrivateVault: (List<VideoItemUi>) -> Unit = {},
    val onAddVideoToPlaylist: (video: VideoItemUi, playlistId: Long) -> Unit = { _, _ -> },
    val onAddVideosToPlaylist: (videos: List<VideoItemUi>, playlistId: Long) -> Unit = { _, _ -> },
    val onCreatePlaylistAndAddVideos: (name: String, videos: List<VideoItemUi>) -> Unit = { _, _ -> },
    val onRemoveVideoFromPlaylist: (playlistId: Long, mediaKey: String) -> Unit = { _, _ -> },
    val onRemoveVideosFromPlaylist: (playlistId: Long, mediaKeys: List<String>) -> Unit = { _, _ -> },
    val onSelectionModeChange: (Boolean) -> Unit = {},
    val onOpenFolder: (FolderItemUi) -> Unit = {},
    val onNavigateFolderUp: () -> Unit = {},
    val onMoveFolderToPrivateVault: (FolderItemUi) -> Unit = {},
    val onMoveFoldersToPrivateVault: (List<FolderItemUi>) -> Unit = { folders ->
        folders.forEach(onMoveFolderToPrivateVault)
    },
    val onBlacklistFolder: (FolderItemUi) -> Unit = {},
    val onBlacklistFolders: (List<FolderItemUi>) -> Unit = { folders ->
        folders.forEach(onBlacklistFolder)
    },
    val onCreatePlaylist: (name: String) -> Unit = {},
    val onRenamePlaylist: (playlist: PlaylistUi, newName: String) -> Unit = { _, _ -> },
    val onDeletePlaylist: (PlaylistUi) -> Unit = {},
    val onDeletePlaylists: (List<PlaylistUi>) -> Unit = { playlists ->
        playlists.forEach(onDeletePlaylist)
    },
    val onOpenPlaylist: (PlaylistUi) -> Unit = {},
    val onClosePlaylist: () -> Unit = {},
)

/**
 * iOS 26 空间媒体库主界面：
 * - 彻底消灭顶部冗余分段横条与旧搜索栏（一级模块切换与跟键盘搜索统一移交底部分离式悬浮胶囊）；
 * - 顶部采用呼吸感大标题 [LiquidLargeTitleTopBar] + 渐进滚动羽化层 [LiquidScrollEdgeEffect]，完整保留大标题静默长按唤醒私密保险箱，右上紧凑 `RegularThin` 胶囊一键切换视图并原地零间距共面展开 8 维排序与多选菜单；
 * - 内容层剥离全部 `LightweightGlassCard` 伪玻璃白框，升级为纯净无框 `14dp` / `12dp` G2 连续圆角高饱和海报画布，滑过悬浮玻璃下方时释放强烈的透镜折射光彩，并保持 120Hz 零离屏满帧滚动。
 */
@Composable
fun VideoLibraryScreen(
    state: VideoLibraryUiState,
    callbacks: VideoLibraryCallbacks,
    modifier: Modifier = Modifier,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
) {
    val modalHost = LocalLiquidModalHostState.current
    val bottomClearance = LocalMainBottomBarClearance.current
    val reduceMotion = LocalLiquidAccessibility.current.reduceMotion
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val statusBarTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val collapseRangePx = with(density) { 56.dp.toPx() }.coerceAtLeast(1f)

    val usesRealtimeBackdrop = LocalGlassRenderTier.current.usesRealtimeBackdrop
    val wallBackdrop = LocalWallBackdrop.current
    val listBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null
    val chromeBackdrop: Backdrop = if (listBackdrop != null) {
        rememberCombinedBackdrop(wallBackdrop, listBackdrop)
    } else {
        emptyBackdrop()
    }

    var sortMenuExpanded by remember { mutableStateOf(false) }
    var sortMenuAnchor by remember { mutableStateOf<Rect?>(null) }

    val selectedKeys = remember { mutableStateListOf<String>() }
    var selectionMode by remember { mutableStateOf(false) }

    val inFolderDetail = state.sectionTab == VideoSectionTab.Folders && state.currentFolderPath != null && !state.isSearchActive
    val inPlaylistDetail = state.sectionTab == VideoSectionTab.Playlists && state.selectedPlaylist != null && !state.isSearchActive
    val inFoldersList = state.hasStoragePermission && !state.isSearchActive && state.sectionTab == VideoSectionTab.Folders && !inFolderDetail
    val inPlaylistsList = state.hasStoragePermission && !state.isSearchActive && state.sectionTab == VideoSectionTab.Playlists && !inPlaylistDetail

    // 三个一级子页面（全部 / 文件夹 / 片单）共用 HorizontalPager 实现平滑平移切换与离屏保活，避免切页销毁重建封面与列表
    val sectionPagerState = rememberPagerState(
        initialPage = state.sectionTab.ordinal,
        pageCount = { VideoSectionTab.entries.size },
    )
    LaunchedEffect(state.sectionTab, reduceMotion) {
        val target = state.sectionTab.ordinal
        if (sectionPagerState.currentPage != target) {
            if (reduceMotion) {
                sectionPagerState.scrollToPage(target)
            } else {
                sectionPagerState.animateScrollToPage(target)
            }
        }
    }

    // 提升各模块滚动状态：既保留底栏液滴切页时的滚动记忆，又实时驱动顶栏大标题折叠与 ScrollEdgeEffect
    val allVideosListState = rememberLazyListState()
    val allVideosGridState = rememberLazyGridState()
    val foldersListState = rememberLazyListState()
    val foldersGridState = rememberLazyGridState()
    val playlistsListState = rememberLazyListState()
    val playlistsGridState = rememberLazyGridState()
    val folderDetailListState = remember(state.currentFolderPath) { LazyListState() }
    val folderDetailGridState = remember(state.currentFolderPath) { LazyGridState() }
    val playlistDetailListState = remember(state.selectedPlaylist?.id) { LazyListState() }
    val playlistDetailGridState = remember(state.selectedPlaylist?.id) { LazyGridState() }

    val displayedVideos = when {
        !state.hasStoragePermission -> emptyList()
        state.isSearchActive -> state.videos
        inFolderDetail -> state.currentFolderVideos
        inPlaylistDetail -> state.selectedPlaylistVideos
        state.sectionTab == VideoSectionTab.AllVideos -> state.videos
        else -> emptyList()
    }
    val displayedFolders = if (inFoldersList) state.folders else emptyList()
    val displayedPlaylists = if (inPlaylistsList) state.playlists else emptyList()

    val selectedKeySet = selectedKeys.toSet()
    val selectedVideos = if (selectionMode && !inFoldersList && !inPlaylistsList && selectedKeySet.isNotEmpty()) {
        displayedVideos.filter { it.mediaKey in selectedKeySet }
    } else {
        emptyList()
    }
    val selectedFolders = if (selectionMode && inFoldersList && selectedKeySet.isNotEmpty()) {
        displayedFolders.filter { it.path in selectedKeySet }
    } else {
        emptyList()
    }
    val selectedPlaylists = if (selectionMode && inPlaylistsList && selectedKeySet.isNotEmpty()) {
        displayedPlaylists.filter { it.id.toString() in selectedKeySet }
    } else {
        emptyList()
    }
    val selectedTotalSizeBytes = when {
        inFoldersList -> selectedFolders.sumOf { it.totalSizeBytes }
        inPlaylistsList -> 0L
        else -> selectedVideos.sumOf { it.sizeBytes }
    }
    val currentDisplayedCount = when {
        inFoldersList -> displayedFolders.size
        inPlaylistsList -> displayedPlaylists.size
        else -> displayedVideos.size
    }
    val currentSelectedCount = when {
        inFoldersList -> selectedFolders.size
        inPlaylistsList -> selectedPlaylists.size
        else -> selectedVideos.size
    }
    val allSelected = currentDisplayedCount > 0 && currentSelectedCount == currentDisplayedCount

    fun exitSelectionMode() {
        selectionMode = false
        selectedKeys.clear()
    }

    fun toggleSelect(mediaKey: String) {
        if (mediaKey in selectedKeys) {
            selectedKeys.remove(mediaKey)
        } else {
            selectedKeys.add(mediaKey)
        }
    }

    fun enterSelectionMode() {
        if (!selectionMode) {
            selectionMode = true
        }
    }

    fun replaceSelection(newKeys: Set<String>) {
        selectedKeys.clear()
        selectedKeys.addAll(newKeys)
    }

    fun promptCreatePlaylist() {
        coroutineScope.launch {
            val res = modalHost.requestTextInput(
                title = "新建片单",
                confirmLabel = "创建",
                dismissLabel = "取消",
                placeholder = "请输入片单名称",
                validator = { if (it.isBlank()) "片单名称不能为空" else null },
            )
            if (res is LiquidTextInputResult.Confirmed) {
                callbacks.onCreatePlaylist(res.value.trim())
            }
        }
    }

    // 切换分段、目录层级、片单或搜索状态时自动退出多选，避免跨列表残留选中项
    LaunchedEffect(state.sectionTab, state.currentFolderPath, state.selectedPlaylist?.id, state.isSearchActive) {
        if (selectionMode) {
            exitSelectionMode()
        }
    }

    // 当前列表变更时（删除、移入保险箱或被黑名单过滤），及时剔除失效的选中项
    LaunchedEffect(displayedVideos, displayedFolders, displayedPlaylists, inFoldersList, inPlaylistsList) {
        if (selectionMode) {
            val validKeys = when {
                inFoldersList -> displayedFolders.mapTo(HashSet()) { it.path }
                inPlaylistsList -> displayedPlaylists.mapTo(HashSet()) { it.id.toString() }
                else -> displayedVideos.mapTo(HashSet()) { it.mediaKey }
            }
            selectedKeys.removeAll { it !in validKeys }
            if (validKeys.isEmpty()) {
                selectionMode = false
            }
        }
    }

    // 通知主壳在多选模式下同平面让位底部四格批量操作胶囊
    LaunchedEffect(selectionMode) {
        callbacks.onSelectionModeChange(selectionMode)
    }
    DisposableEffect(Unit) {
        onDispose {
            callbacks.onSelectionModeChange(false)
        }
    }

    // 多选态优先响应系统返回键退出多选
    BackHandler(enabled = selectionMode) {
        exitSelectionMode()
    }

    val rawScrollCollapseFraction by remember(
        state.hasStoragePermission,
        state.isLoading,
        state.viewMode,
        state.sectionTab,
        state.isSearchActive,
        inFolderDetail,
        inPlaylistDetail,
        state.videos.isEmpty(),
        state.folders.isEmpty(),
        state.currentFolderVideos.isEmpty(),
        state.selectedPlaylistVideos.isEmpty(),
        folderDetailListState,
        folderDetailGridState,
        playlistDetailListState,
        playlistDetailGridState,
        collapseRangePx,
    ) {
        derivedStateOf {
            when {
                !state.hasStoragePermission -> 0f
                state.isLoading && state.videos.isEmpty() && state.folders.isEmpty() -> 0f
                state.isSearchActive || state.sectionTab == VideoSectionTab.AllVideos -> {
                    if (state.videos.isEmpty()) {
                        0f
                    } else if (state.viewMode == VideoViewMode.Grid) {
                        allVideosGridState.scrollCollapseFraction(collapseRangePx)
                    } else {
                        allVideosListState.scrollCollapseFraction(collapseRangePx)
                    }
                }
                inFolderDetail -> {
                    if (state.currentFolderVideos.isEmpty()) {
                        0f
                    } else if (state.viewMode == VideoViewMode.Grid) {
                        folderDetailGridState.scrollCollapseFraction(collapseRangePx)
                    } else {
                        folderDetailListState.scrollCollapseFraction(collapseRangePx)
                    }
                }
                inPlaylistDetail -> {
                    if (state.selectedPlaylistVideos.isEmpty()) {
                        0f
                    } else if (state.viewMode == VideoViewMode.Grid) {
                        playlistDetailGridState.scrollCollapseFraction(collapseRangePx)
                    } else {
                        playlistDetailListState.scrollCollapseFraction(collapseRangePx)
                    }
                }
                state.sectionTab == VideoSectionTab.Folders -> {
                    if (state.folders.isEmpty()) {
                        0f
                    } else if (state.viewMode == VideoViewMode.Grid) {
                        foldersGridState.scrollCollapseFraction(collapseRangePx)
                    } else {
                        foldersListState.scrollCollapseFraction(collapseRangePx)
                    }
                }
                state.sectionTab == VideoSectionTab.Playlists -> {
                    if (state.viewMode == VideoViewMode.Grid) {
                        playlistsGridState.scrollCollapseFraction(collapseRangePx)
                    } else {
                        playlistsListState.scrollCollapseFraction(collapseRangePx)
                    }
                }
                else -> 0f
            }
        }
    }

    // 多选态收敛为紧凑内联顶栏，确保返回球、已选计数与全选胶囊在一行内高对比呈现
    val effectiveCollapseFraction = if (selectionMode) 1f else rawScrollCollapseFraction

    // 实时感知滚入顶栏与底栏下方的可见海报亮度与主色调，驱动悬浮玻璃阴影自适应加深与色彩渗光（01:13-01:20, 03:32-04:07）
    val isNight = LocalIsNight.current
    val gridColumnCount = rememberResponsiveGridColumns()
    val topZoneHeightPx = with(density) { (statusBarTopDp + 64.dp).toPx() }.coerceAtLeast(1f)
    val bottomZoneSpanPx = with(density) {
        ((if (selectionMode) 88.dp else bottomClearance) + navBarBottomDp + 8.dp).toPx()
    }.coerceAtLeast(1f)

    val posterUriByItemKey = remember(
        state.isSearchActive,
        state.sectionTab,
        inFolderDetail,
        inPlaylistDetail,
        state.videos,
        state.recentPlays,
        state.currentFolderVideos,
        state.selectedPlaylistVideos,
        state.folders,
        state.playlists,
    ) {
        HashMap<Any, String>(128).apply {
            when {
                state.isSearchActive || state.sectionTab == VideoSectionTab.AllVideos -> {
                    state.videos.forEach { v ->
                        val u = v.thumbnailUri ?: v.contentUri
                        if (u.isNotBlank()) put(v.mediaKey, u)
                    }
                    val firstRecentUri = state.recentPlays.firstOrNull()?.let {
                        it.video.thumbnailUri ?: it.video.contentUri
                    }
                    if (!firstRecentUri.isNullOrBlank()) {
                        put("recent_strip_grid", firstRecentUri)
                        put("recent_strip_list", firstRecentUri)
                    }
                }
                inFolderDetail -> {
                    state.currentFolderVideos.forEach { v ->
                        val u = v.thumbnailUri ?: v.contentUri
                        if (u.isNotBlank()) put(v.mediaKey, u)
                    }
                }
                inPlaylistDetail -> {
                    state.selectedPlaylistVideos.forEach { v ->
                        val u = v.thumbnailUri ?: v.contentUri
                        if (u.isNotBlank()) put(v.mediaKey, u)
                    }
                }
                state.sectionTab == VideoSectionTab.Folders -> {
                    state.folders.forEach { f ->
                        val u = f.coverVideoUri
                        if (!u.isNullOrBlank()) put(f.path, u)
                    }
                }
                state.sectionTab == VideoSectionTab.Playlists -> {
                    state.playlists.forEach { p ->
                        val u = p.coverVideoUri
                        if (!u.isNullOrBlank()) put(p.id, u)
                    }
                }
            }
        }
    }

    val rawOpticalTargets by remember(
        state.hasStoragePermission,
        state.isLoading,
        state.viewMode,
        state.sectionTab,
        state.isSearchActive,
        inFolderDetail,
        inPlaylistDetail,
        posterUriByItemKey,
        folderDetailListState,
        folderDetailGridState,
        playlistDetailListState,
        playlistDetailGridState,
        topZoneHeightPx,
        bottomZoneSpanPx,
        gridColumnCount,
    ) {
        derivedStateOf {
            // 订阅新解码海报缓存版本号，使首屏缩略图加载完成后即时刷新色彩渗光
            val cacheEpoch = posterOpticalCacheRevision
            if (cacheEpoch < 0 || !state.hasStoragePermission) {
                return@derivedStateOf ChromeOpticalSample() to ChromeOpticalSample()
            }

            if (state.viewMode == VideoViewMode.Grid) {
                val activeGrid = when {
                    state.isSearchActive || state.sectionTab == VideoSectionTab.AllVideos -> allVideosGridState
                    inFolderDetail -> folderDetailGridState
                    inPlaylistDetail -> playlistDetailGridState
                    state.sectionTab == VideoSectionTab.Folders -> foldersGridState
                    state.sectionTab == VideoSectionTab.Playlists -> playlistsGridState
                    else -> null
                }
                if (activeGrid == null) {
                    ChromeOpticalSample() to ChromeOpticalSample()
                } else {
                    sampleGridChromeOptics(
                        gridState = activeGrid,
                        uriByKey = posterUriByItemKey,
                        topZoneHeightPx = topZoneHeightPx,
                        bottomZoneSpanPx = bottomZoneSpanPx,
                        expectedColumns = gridColumnCount,
                        scrollCollapseFraction = rawScrollCollapseFraction,
                    )
                }
            } else {
                val activeList = when {
                    state.isSearchActive || state.sectionTab == VideoSectionTab.AllVideos -> allVideosListState
                    inFolderDetail -> folderDetailListState
                    inPlaylistDetail -> playlistDetailListState
                    state.sectionTab == VideoSectionTab.Folders -> foldersListState
                    state.sectionTab == VideoSectionTab.Playlists -> playlistsListState
                    else -> null
                }
                if (activeList == null) {
                    ChromeOpticalSample() to ChromeOpticalSample()
                } else {
                    sampleListChromeOptics(
                        listState = activeList,
                        uriByKey = posterUriByItemKey,
                        topZoneHeightPx = topZoneHeightPx,
                        bottomZoneSpanPx = bottomZoneSpanPx,
                        scrollCollapseFraction = rawScrollCollapseFraction,
                    )
                }
            }
        }
    }

    val smoothedTopOpticalSample = rememberSmoothedChromeOpticalSample(
        target = rawOpticalTargets.first,
        isNight = isNight,
    )
    val smoothedBottomOpticalSample = rememberSmoothedChromeOpticalSample(
        target = rawOpticalTargets.second,
        isNight = isNight,
    )

    val chromeOpticalState = LocalChromeOpticalState.current
    SideEffect {
        if (chromeOpticalState != null) {
            chromeOpticalState.topSample = smoothedTopOpticalSample
            chromeOpticalState.bottomSample = smoothedBottomOpticalSample
        }
    }

    val topTitle = when {
        selectionMode -> liquidText("已选择 ${currentSelectedCount} 项", "$currentSelectedCount Selected")
        state.isSearchActive -> if (state.searchQuery.isNotBlank()) {
            liquidText("搜索结果", "Search Results")
        } else {
            liquidText("搜索视频", "Search Videos")
        }
        inFolderDetail -> state.currentFolderName ?: liquidText("文件夹", "Folder")
        inPlaylistDetail -> state.selectedPlaylist?.name ?: liquidText("片单", "Playlist")
        state.sectionTab == VideoSectionTab.Folders -> liquidText("文件夹", "Folders")
        state.sectionTab == VideoSectionTab.Playlists -> liquidText("片单", "Playlists")
        else -> liquidText("视频", "Videos")
    }
    val topSubtitle = when {
        selectionMode -> if (currentSelectedCount > 0) {
            when {
                inPlaylistsList -> {
                    val totalVideos = selectedPlaylists.sumOf { it.videoCount }
                    liquidText(
                        "共 $currentDisplayedCount 项 · 包含 $totalVideos 个视频",
                        "$currentDisplayedCount total · $totalVideos videos",
                    )
                }
                else -> liquidText(
                    "共 $currentDisplayedCount 项 · ${formatFileSize(selectedTotalSizeBytes)}",
                    "$currentDisplayedCount total · ${formatFileSize(selectedTotalSizeBytes)}",
                )
            }
        } else if (state.viewMode == VideoViewMode.Grid) {
            liquidText(
                "横向滑动或长按拖动可连续多选",
                "Swipe across or hold & drag to multi-select",
            )
        } else {
            liquidText(
                "沿左侧复选框滑动或长按拖动可连选",
                "Slide checkboxes or hold & drag to multi-select",
            )
        }
        state.isSearchActive && state.searchQuery.isNotBlank() -> liquidText(
            "${displayedVideos.size} 个匹配视频",
            "${displayedVideos.size} matching videos",
        )
        inFolderDetail -> liquidText(
            "${state.currentFolderVideos.size} 个视频",
            "${state.currentFolderVideos.size} videos",
        )
        inPlaylistDetail -> liquidText(
            "${state.selectedPlaylistVideos.size} 个视频",
            "${state.selectedPlaylistVideos.size} videos",
        )
        // 严守防窥隐蔽性：绝不外露“长按标题打开私密保险箱”提示文字
        else -> null
    }

    // 弹出「最近播放」单条记录操作底抽屉（仅移除历史，绝不误删本地视频文件）
    fun openRecentPlayActionsSheet(recent: RecentPlayUi) {
        val video = recent.video
        val isLocalLibraryVideo = state.videos.any { it.mediaKey == video.mediaKey }
        val subtitle = if (recent.lastPositionMs > 0L && video.durationMs > 0L) {
            "已观看 ${formatDurationMs(recent.lastPositionMs)} / ${formatDurationMs(video.durationMs)}"
        } else if (video.durationMs > 0L) {
            formatDurationMs(video.durationMs)
        } else {
            null
        }
        val playRecent = callbacks.onPlayRecentVideo ?: callbacks.onPlayVideo
        modalHost.showBottomSheet(
            title = video.title,
            subtitle = subtitle,
        ) { dismiss ->
            VideoActionRow(
                icon = Icons.Rounded.PlayArrow,
                label = if (recent.lastPositionMs > 0L) {
                    liquidText("继续播放", "Resume Playback")
                } else {
                    liquidText("立即播放", "Play Now")
                },
                onClick = {
                    dismiss()
                    playRecent(video, state.videos)
                },
            )
            if (isLocalLibraryVideo) {
                VideoActionRow(
                    icon = Icons.Rounded.Headphones,
                    label = liquidText("后台听音播放", "Play as Background Audio"),
                    onClick = {
                        dismiss()
                        callbacks.onPlayInBackgroundAudio(video)
                    },
                )
            }
            LiquidGlassDivider(horizontalPadding = 4.dp, modifier = Modifier.padding(vertical = 4.dp))
            VideoActionRow(
                icon = Icons.Rounded.DeleteOutline,
                label = liquidText("从最近播放移除", "Remove from Recent Plays"),
                danger = true,
                onClick = {
                    dismiss()
                    callbacks.onRemoveRecentPlay(video.mediaKey)
                },
            )
        }
    }

    fun confirmClearRecentPlays() {
        coroutineScope.launch {
            val confirm = modalHost.showAlert(
                title = "清空最近播放",
                message = "将清空全部最近播放记录与断点续播进度，不会删除本地视频文件，也不影响私密保险箱。",
                confirmLabel = "清空",
                dismissLabel = "取消",
                destructiveConfirm = true,
            )
            if (confirm == LiquidAlertResult.Confirmed) {
                callbacks.onClearRecentPlays()
            }
        }
    }

    // 弹出视频操作 RegularThick 底抽屉（内部行严守零 Glass-on-Glass）
    fun openVideoActionsSheet(video: VideoItemUi, activeQueue: List<VideoItemUi>, playlistIdContext: Long? = null) {
        val actionTitle = video.title
        val actionSub = "${formatDurationMs(video.durationMs)} · ${formatFileSize(video.sizeBytes)}"
        modalHost.showBottomSheet(
            title = actionTitle,
            subtitle = actionSub,
        ) { dismiss ->
            VideoActionRow(
                icon = Icons.Rounded.PlayArrow,
                label = liquidText("立即播放", "Play Now"),
                onClick = {
                    dismiss()
                    callbacks.onPlayVideo(video, activeQueue)
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.Headphones,
                label = liquidText("后台听音播放", "Play as Background Audio"),
                onClick = {
                    dismiss()
                    callbacks.onPlayInBackgroundAudio(video)
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.Cast,
                label = liquidText("DLNA 无线投屏", "Cast via DLNA"),
                onClick = {
                    dismiss()
                    callbacks.onCastVideo(video)
                },
            )
            LiquidGlassDivider(horizontalPadding = 4.dp, modifier = Modifier.padding(vertical = 4.dp))
            if (playlistIdContext != null) {
                VideoActionRow(
                    icon = Icons.Rounded.Close,
                    label = liquidText("移出当前片单", "Remove from Playlist"),
                    onClick = {
                        dismiss()
                        callbacks.onRemoveVideoFromPlaylist(playlistIdContext, video.mediaKey)
                    },
                )
            } else {
                VideoActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = liquidText("添加到片单", "Add to Playlist"),
                    onClick = {
                        dismiss()
                        openAddToPlaylistSheet(
                            modalHost = modalHost,
                            playlists = state.playlists,
                            onSelectPlaylist = { pid -> callbacks.onAddVideoToPlaylist(video, pid) },
                            onCreateNew = {
                                coroutineScope.launch {
                                    val res = modalHost.requestTextInput(
                                        title = "新建片单",
                                        confirmLabel = "创建并加入",
                                        dismissLabel = "取消",
                                        placeholder = "请输入片单名称",
                                        validator = { if (it.isBlank()) "名称不能为空" else null },
                                    )
                                    if (res is LiquidTextInputResult.Confirmed) {
                                        callbacks.onCreatePlaylistAndAddVideos(res.value.trim(), listOf(video))
                                    }
                                }
                            },
                        )
                    },
                )
            }
            VideoActionRow(
                icon = Icons.Rounded.EnhancedEncryption,
                label = liquidText("移入私密保险箱", "Move to Private Vault"),
                onClick = {
                    dismiss()
                    callbacks.onMoveToPrivateVault(video)
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.CameraAlt,
                label = liquidText("调整封面", "Adjust Cover"),
                onClick = {
                    dismiss()
                    callbacks.onEditCover(video)
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.DriveFileRenameOutline,
                label = liquidText("重命名", "Rename"),
                onClick = {
                    dismiss()
                    coroutineScope.launch {
                        val res = modalHost.requestTextInput(
                            title = "重命名视频",
                            initialValue = video.title,
                            confirmLabel = "确定",
                            dismissLabel = "取消",
                            validator = { if (it.isBlank()) "文件名不能为空" else null },
                        )
                        if (res is LiquidTextInputResult.Confirmed) {
                            callbacks.onRenameVideo(video, res.value.trim())
                        }
                    }
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.Share,
                label = liquidText("分享视频", "Share"),
                onClick = {
                    dismiss()
                    callbacks.onShareVideo(video)
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.Info,
                label = liquidText("视频属性与详情", "Video Properties"),
                onClick = {
                    dismiss()
                    openVideoPropertiesDialog(modalHost = modalHost, video = video)
                },
            )
            LiquidGlassDivider(horizontalPadding = 4.dp, modifier = Modifier.padding(vertical = 4.dp))
            VideoActionRow(
                icon = Icons.Rounded.DeleteOutline,
                label = liquidText("删除视频", "Delete Video"),
                danger = true,
                onClick = {
                    dismiss()
                    coroutineScope.launch {
                        val confirm = modalHost.showAlert(
                            title = "确认删除视频",
                            message = "即将删除「${video.fileName}」，此操作不可撤销。",
                            confirmLabel = "删除",
                            dismissLabel = "取消",
                            destructiveConfirm = true,
                        )
                        if (confirm == LiquidAlertResult.Confirmed) {
                            callbacks.onDeleteVideo(video)
                        }
                    }
                },
            )
        }
    }

    // 弹出文件夹操作底抽屉
    fun openFolderActionsSheet(folder: FolderItemUi) {
        modalHost.showBottomSheet(
            title = folder.name,
            subtitle = folder.path,
        ) { dismiss ->
            VideoActionRow(
                icon = Icons.Rounded.Folder,
                label = liquidText("打开文件夹", "Open Folder"),
                onClick = {
                    dismiss()
                    callbacks.onOpenFolder(folder)
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.Lock,
                label = liquidText("移入私密文件夹", "Move to Private Folder"),
                onClick = {
                    dismiss()
                    callbacks.onMoveFolderToPrivateVault(folder)
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.VisibilityOff,
                label = liquidText("加入黑名单（隐藏文件夹）", "Hide Folder (Blacklist)"),
                danger = true,
                onClick = {
                    dismiss()
                    callbacks.onBlacklistFolder(folder)
                },
            )
        }
    }

    // 弹出片单操作底抽屉
    fun openPlaylistActionsSheet(playlist: PlaylistUi) {
        modalHost.showBottomSheet(
            title = playlist.name,
            subtitle = "${playlist.videoCount} 个视频 · ${formatDurationMs(playlist.totalDurationMs)}",
        ) { dismiss ->
            VideoActionRow(
                icon = Icons.Rounded.DriveFileRenameOutline,
                label = liquidText("重命名片单", "Rename Playlist"),
                onClick = {
                    dismiss()
                    coroutineScope.launch {
                        val res = modalHost.requestTextInput(
                            title = "重命名片单",
                            initialValue = playlist.name,
                            confirmLabel = "保存",
                            dismissLabel = "取消",
                            validator = { if (it.isBlank()) "片单名称不能为空" else null },
                        )
                        if (res is LiquidTextInputResult.Confirmed) {
                            callbacks.onRenamePlaylist(playlist, res.value.trim())
                        }
                    }
                },
            )
            VideoActionRow(
                icon = Icons.Rounded.DeleteOutline,
                label = liquidText("删除片单", "Delete Playlist"),
                danger = true,
                onClick = {
                    dismiss()
                    coroutineScope.launch {
                        val confirm = modalHost.showAlert(
                            title = "确认删除片单",
                            message = "仅删除片单「${playlist.name}」，不会删除本地视频文件。",
                            confirmLabel = "删除",
                            dismissLabel = "取消",
                            destructiveConfirm = true,
                        )
                        if (confirm == LiquidAlertResult.Confirmed) {
                            callbacks.onDeletePlaylist(playlist)
                        }
                    }
                },
            )
        }
    }

    val topContentPad = statusBarTopDp + if (inFolderDetail || inPlaylistDetail) 70.dp else 104.dp
    val bottomContentPad = if (selectionMode) navBarBottomDp + 100.dp else bottomClearance + 24.dp

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Layer 1 纯净无框海报画布（120Hz 零离屏绘制，录制进 listBackdrop 供顶/底悬浮玻璃实时折射）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier),
        ) {
            when {
                !state.hasStoragePermission -> {
                    PermissionGuideContent(
                        onRequestPermission = callbacks.onRequestStoragePermission,
                        topPadding = topContentPad,
                        bottomPadding = bottomContentPad,
                        backdrop = wallBackdrop,
                    )
                }

                state.isLoading && state.videos.isEmpty() && state.folders.isEmpty() -> {
                    LibraryLoadingContent(topPadding = topContentPad)
                }

                state.isSearchActive -> {
                    AllVideosSectionContent(
                        state = state,
                        listState = allVideosListState,
                        gridState = allVideosGridState,
                        selectionMode = selectionMode,
                        selectedKeys = selectedKeySet,
                        topPadding = topContentPad,
                        bottomPadding = bottomContentPad,
                        backdrop = wallBackdrop,
                        thumbnailContent = thumbnailContent,
                        onToggleRecentExpanded = callbacks.onToggleRecentExpanded,
                        onPlayVideo = { video -> callbacks.onPlayVideo(video, state.videos) },
                        onPlayRecentVideo = { video ->
                            (callbacks.onPlayRecentVideo ?: callbacks.onPlayVideo)(video, state.videos)
                        },
                        onRecentLongClick = ::openRecentPlayActionsSheet,
                        onClearRecentPlays = ::confirmClearRecentPlays,
                        onVideoMore = { video -> openVideoActionsSheet(video, state.videos) },
                        onToggleSelect = { video -> toggleSelect(video.mediaKey) },
                        onEnterSelectionMode = ::enterSelectionMode,
                        onExitSelectionMode = ::exitSelectionMode,
                        onSelectionChange = ::replaceSelection,
                        onRefresh = callbacks.onRefresh,
                    )
                }

                else -> {
                    HorizontalPager(
                        state = sectionPagerState,
                        userScrollEnabled = false,
                        beyondViewportPageCount = 2,
                        key = { page -> page },
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        when (page) {
                            VideoSectionTab.AllVideos.ordinal -> {
                                AllVideosSectionContent(
                                    state = state,
                                    listState = allVideosListState,
                                    gridState = allVideosGridState,
                                    selectionMode = selectionMode && state.sectionTab == VideoSectionTab.AllVideos,
                                    selectedKeys = selectedKeySet,
                                    topPadding = topContentPad,
                                    bottomPadding = bottomContentPad,
                                    backdrop = wallBackdrop,
                                    thumbnailContent = thumbnailContent,
                                    onToggleRecentExpanded = callbacks.onToggleRecentExpanded,
                                    onPlayVideo = { video -> callbacks.onPlayVideo(video, state.videos) },
                                    onPlayRecentVideo = { video ->
                                        (callbacks.onPlayRecentVideo ?: callbacks.onPlayVideo)(video, state.videos)
                                    },
                                    onRecentLongClick = ::openRecentPlayActionsSheet,
                                    onClearRecentPlays = ::confirmClearRecentPlays,
                                    onVideoMore = { video -> openVideoActionsSheet(video, state.videos) },
                                    onToggleSelect = { video -> toggleSelect(video.mediaKey) },
                                    onEnterSelectionMode = ::enterSelectionMode,
                                    onExitSelectionMode = ::exitSelectionMode,
                                    onSelectionChange = ::replaceSelection,
                                    onRefresh = callbacks.onRefresh,
                                )
                            }

                            VideoSectionTab.Folders.ordinal -> {
                                if (state.currentFolderPath != null) {
                                    FolderDetailContent(
                                        videos = state.currentFolderVideos,
                                        viewMode = state.viewMode,
                                        listState = folderDetailListState,
                                        gridState = folderDetailGridState,
                                        selectionMode = selectionMode && state.sectionTab == VideoSectionTab.Folders,
                                        selectedKeys = selectedKeySet,
                                        topPadding = topContentPad,
                                        bottomPadding = bottomContentPad,
                                        backdrop = wallBackdrop,
                                        thumbnailContent = thumbnailContent,
                                        onPlayVideo = { video -> callbacks.onPlayVideo(video, state.currentFolderVideos) },
                                        onVideoMore = { video -> openVideoActionsSheet(video, state.currentFolderVideos) },
                                        onToggleSelect = { video -> toggleSelect(video.mediaKey) },
                                        onEnterSelectionMode = ::enterSelectionMode,
                                        onExitSelectionMode = ::exitSelectionMode,
                                        onSelectionChange = ::replaceSelection,
                                    )
                                } else {
                                    FoldersSectionContent(
                                        folders = state.folders,
                                        viewMode = state.viewMode,
                                        listState = foldersListState,
                                        gridState = foldersGridState,
                                        selectionMode = selectionMode && inFoldersList,
                                        selectedKeys = selectedKeySet,
                                        topPadding = topContentPad,
                                        bottomPadding = bottomContentPad,
                                        backdrop = wallBackdrop,
                                        thumbnailContent = thumbnailContent,
                                        onOpenFolder = callbacks.onOpenFolder,
                                        onFolderMore = { folder -> openFolderActionsSheet(folder) },
                                        onToggleSelect = { folder -> toggleSelect(folder.path) },
                                        onEnterSelectionMode = ::enterSelectionMode,
                                        onExitSelectionMode = ::exitSelectionMode,
                                        onSelectionChange = ::replaceSelection,
                                        onRefresh = callbacks.onRefresh,
                                    )
                                }
                            }

                            VideoSectionTab.Playlists.ordinal -> {
                                val playlist = state.selectedPlaylist
                                if (playlist != null) {
                                    PlaylistDetailContent(
                                        videos = state.selectedPlaylistVideos,
                                        viewMode = state.viewMode,
                                        listState = playlistDetailListState,
                                        gridState = playlistDetailGridState,
                                        selectionMode = selectionMode && state.sectionTab == VideoSectionTab.Playlists,
                                        selectedKeys = selectedKeySet,
                                        topPadding = topContentPad,
                                        bottomPadding = bottomContentPad,
                                        backdrop = wallBackdrop,
                                        thumbnailContent = thumbnailContent,
                                        onPlayVideo = { video -> callbacks.onPlayVideo(video, state.selectedPlaylistVideos) },
                                        onVideoMore = { video ->
                                            openVideoActionsSheet(video, state.selectedPlaylistVideos, playlistIdContext = playlist.id)
                                        },
                                        onToggleSelect = { video -> toggleSelect(video.mediaKey) },
                                        onEnterSelectionMode = ::enterSelectionMode,
                                        onExitSelectionMode = ::exitSelectionMode,
                                        onSelectionChange = ::replaceSelection,
                                    )
                                } else {
                                    PlaylistsSectionContent(
                                        playlists = state.playlists,
                                        viewMode = state.viewMode,
                                        listState = playlistsListState,
                                        gridState = playlistsGridState,
                                        selectionMode = selectionMode && inPlaylistsList,
                                        selectedKeys = selectedKeySet,
                                        topPadding = topContentPad,
                                        bottomPadding = bottomContentPad,
                                        thumbnailContent = thumbnailContent,
                                        onOpenPlaylist = callbacks.onOpenPlaylist,
                                        onPlaylistMore = { pl -> openPlaylistActionsSheet(pl) },
                                        onToggleSelect = { pl -> toggleSelect(pl.id.toString()) },
                                        onEnterSelectionMode = ::enterSelectionMode,
                                        onExitSelectionMode = ::exitSelectionMode,
                                        onSelectionChange = ::replaceSelection,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. 顶部渐进滚动边缘羽化层 + 呼吸感大标题顶栏（右上紧凑 RegularThin 双键胶囊）
        LiquidScrollEdgeEffect(
            scrollFraction = rawScrollCollapseFraction,
            backdrop = chromeBackdrop,
            height = statusBarTopDp + 64.dp,
            isTop = true,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        LiquidLargeTitleTopBar(
            title = topTitle,
            subtitle = topSubtitle,
            collapseFraction = effectiveCollapseFraction,
            onTitleLongClick = if (!selectionMode && !inFolderDetail && !inPlaylistDetail) {
                callbacks.onOpenPrivateVault
            } else {
                null
            },
            onBackClick = when {
                selectionMode -> ::exitSelectionMode
                inFolderDetail -> callbacks.onNavigateFolderUp
                inPlaylistDetail -> callbacks.onClosePlaylist
                else -> null
            },
            actions = {
                if (selectionMode) {
                    SelectAllTopBarAction(
                        allSelected = allSelected,
                        onClick = {
                            if (allSelected) {
                                selectedKeys.clear()
                            } else {
                                selectedKeys.clear()
                                when {
                                    inFoldersList -> selectedKeys.addAll(displayedFolders.map { it.path })
                                    inPlaylistsList -> selectedKeys.addAll(displayedPlaylists.map { it.id.toString() })
                                    else -> selectedKeys.addAll(displayedVideos.map { it.mediaKey })
                                }
                            }
                        },
                    )
                } else if (state.hasStoragePermission) {
                    if (state.sectionTab == VideoSectionTab.Playlists && !inPlaylistDetail && !state.isSearchActive) {
                        LiquidIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = liquidText("新建片单", "Create Playlist"),
                            onClick = ::promptCreatePlaylist,
                            size = 38.dp,
                            touchMinSize = 40.dp,
                            iconSize = 20.dp,
                            useGlassBackground = false,
                        )
                    }
                    LiquidIconButton(
                        icon = if (state.viewMode == VideoViewMode.Grid) {
                            Icons.AutoMirrored.Rounded.ViewList
                        } else {
                            Icons.Rounded.GridView
                        },
                        contentDescription = if (state.viewMode == VideoViewMode.Grid) {
                            liquidText("切换为列表视图", "Switch to List View")
                        } else {
                            liquidText("切换为网格视图", "Switch to Grid View")
                        },
                        onClick = {
                            val nextMode = if (state.viewMode == VideoViewMode.Grid) {
                                VideoViewMode.List
                            } else {
                                VideoViewMode.Grid
                            }
                            callbacks.onChangeViewMode(nextMode)
                        },
                        size = 38.dp,
                        touchMinSize = 40.dp,
                        iconSize = 19.dp,
                        useGlassBackground = false,
                    )
                    val moreTriggerAlpha by animateFloatAsState(
                        targetValue = if (sortMenuExpanded) 0f else 1f,
                        animationSpec = tween(durationMillis = if (sortMenuExpanded) 75 else 140),
                        label = "sort_menu_trigger_alpha",
                    )
                    val moreTriggerScale by animateFloatAsState(
                        targetValue = if (sortMenuExpanded && !reduceMotion) 0.72f else 1f,
                        animationSpec = if (reduceMotion) tween(0) else LiquidMotionSpecs.ButtonElasticSpring,
                        label = "sort_menu_trigger_scale",
                    )
                    LiquidIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = liquidText("排序与更多操作", "Sort & More"),
                        onClick = { sortMenuExpanded = true },
                        size = 38.dp,
                        touchMinSize = 40.dp,
                        iconSize = 19.dp,
                        pressExpandScale = 1.12f,
                        useGlassBackground = false,
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                if (coords.isAttached && !sortMenuExpanded) {
                                    sortMenuAnchor = coords.boundsInRoot()
                                }
                            }
                            .graphicsLayer {
                                alpha = moreTriggerAlpha
                                scaleX = moreTriggerScale
                                scaleY = moreTriggerScale
                            },
                    )
                }
            },
            backdrop = chromeBackdrop,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // 3. 底部同平面共面形变四格多选批量操作胶囊：[片单 | 保险箱 | 分享 | 删除 (#FF453A)]
        val batchEnterTransition = remember(reduceMotion) {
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
        val batchExitTransition = remember(reduceMotion) {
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

        AnimatedVisibility(
            visible = selectionMode,
            enter = batchEnterTransition,
            exit = batchExitTransition,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            when {
                inFoldersList -> {
                    val hasSelection = selectedFolders.isNotEmpty()
                    FolderSelectionActionBar(
                        actionsEnabled = hasSelection,
                        backdrop = chromeBackdrop,
                        opticalSample = smoothedBottomOpticalSample,
                        onMoveToVault = {
                            val targets = selectedFolders
                            if (targets.isEmpty()) return@FolderSelectionActionBar
                            callbacks.onMoveFoldersToPrivateVault(targets)
                            exitSelectionMode()
                        },
                        onBlacklist = {
                            val targets = selectedFolders
                            if (targets.isEmpty()) return@FolderSelectionActionBar
                            coroutineScope.launch {
                                val confirm = modalHost.showAlert(
                                    title = "确认隐藏文件夹",
                                    message = "即将把选中的 ${targets.size} 个文件夹加入黑名单，可在设置中恢复。",
                                    confirmLabel = "隐藏",
                                    dismissLabel = "取消",
                                    destructiveConfirm = true,
                                )
                                if (confirm == LiquidAlertResult.Confirmed) {
                                    callbacks.onBlacklistFolders(targets)
                                    exitSelectionMode()
                                }
                            }
                        },
                    )
                }

                inPlaylistsList -> {
                    val hasSelection = selectedPlaylists.isNotEmpty()
                    PlaylistSelectionActionBar(
                        actionsEnabled = hasSelection,
                        backdrop = chromeBackdrop,
                        opticalSample = smoothedBottomOpticalSample,
                        onDelete = {
                            val targets = selectedPlaylists
                            if (targets.isEmpty()) return@PlaylistSelectionActionBar
                            coroutineScope.launch {
                                val confirm = modalHost.showAlert(
                                    title = "确认删除片单",
                                    message = "仅删除选中的 ${targets.size} 个片单，不会删除本地视频文件。",
                                    confirmLabel = "删除",
                                    dismissLabel = "取消",
                                    destructiveConfirm = true,
                                )
                                if (confirm == LiquidAlertResult.Confirmed) {
                                    callbacks.onDeletePlaylists(targets)
                                    exitSelectionMode()
                                }
                            }
                        },
                    )
                }

                else -> {
                    val activePlaylistId = if (inPlaylistDetail) state.selectedPlaylist?.id else null
                    val hasSelection = selectedVideos.isNotEmpty()
                    val addToPlaylistSubtitle = liquidText(
                        "已选择 ${selectedVideos.size} 个视频",
                        "${selectedVideos.size} videos selected",
                    )
                    VideoSelectionActionBar(
                        inPlaylistDetail = activePlaylistId != null,
                        actionsEnabled = hasSelection,
                        backdrop = chromeBackdrop,
                        opticalSample = smoothedBottomOpticalSample,
                        onPlaylistAction = {
                            val targets = selectedVideos
                            if (targets.isEmpty()) return@VideoSelectionActionBar
                            if (activePlaylistId != null) {
                                callbacks.onRemoveVideosFromPlaylist(activePlaylistId, targets.map { it.mediaKey })
                                exitSelectionMode()
                            } else {
                                openAddToPlaylistSheet(
                                    modalHost = modalHost,
                                    playlists = state.playlists,
                                    subtitle = addToPlaylistSubtitle,
                                    onSelectPlaylist = { pid ->
                                        callbacks.onAddVideosToPlaylist(targets, pid)
                                        exitSelectionMode()
                                    },
                                    onCreateNew = {
                                        coroutineScope.launch {
                                            val res = modalHost.requestTextInput(
                                                title = "新建片单",
                                                confirmLabel = "创建并加入",
                                                dismissLabel = "取消",
                                                placeholder = "请输入片单名称",
                                                validator = { if (it.isBlank()) "名称不能为空" else null },
                                            )
                                            if (res is LiquidTextInputResult.Confirmed) {
                                                callbacks.onCreatePlaylistAndAddVideos(res.value.trim(), targets)
                                                exitSelectionMode()
                                            }
                                        }
                                    },
                                )
                            }
                        },
                        onMoveToVault = {
                            val targets = selectedVideos
                            if (targets.isEmpty()) return@VideoSelectionActionBar
                            callbacks.onMoveVideosToPrivateVault(targets)
                            exitSelectionMode()
                        },
                        onShare = {
                            val targets = selectedVideos
                            if (targets.isEmpty()) return@VideoSelectionActionBar
                            callbacks.onShareVideos(targets)
                            exitSelectionMode()
                        },
                        onDelete = {
                            val targets = selectedVideos
                            if (targets.isEmpty()) return@VideoSelectionActionBar
                            coroutineScope.launch {
                                val confirm = modalHost.showAlert(
                                    title = "确认删除视频",
                                    message = "即将删除选中的 ${targets.size} 个视频，此操作不可撤销。",
                                    confirmLabel = "删除",
                                    dismissLabel = "取消",
                                    destructiveConfirm = true,
                                )
                                if (confirm == LiquidAlertResult.Confirmed) {
                                    callbacks.onDeleteVideos(targets)
                                    exitSelectionMode()
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    // 右上角 ⋯ 零间距原地共面展开菜单（首项与触发点热区对齐：批量多选 + 重新扫描 + 8 维排序与升降序）
    LiquidAnchoredMenuOverlay(
        expanded = sortMenuExpanded,
        anchorBounds = sortMenuAnchor,
        minWidth = 236.dp,
        maxWidth = 276.dp,
        onDismiss = { sortMenuExpanded = false },
    ) { dismiss ->
        if (currentDisplayedCount > 0) {
            LiquidAnchoredMenuItem(
                text = when {
                    inFoldersList -> liquidText("批量多选", "Select Folders")
                    inPlaylistsList -> liquidText("批量多选", "Select Playlists")
                    else -> liquidText("批量多选", "Select Videos")
                },
                leadingIcon = { tint ->
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = {
                    dismiss()
                    selectionMode = true
                },
            )
        }
        if (state.sectionTab == VideoSectionTab.Playlists && !inPlaylistDetail && !state.isSearchActive) {
            LiquidAnchoredMenuItem(
                text = liquidText("新建片单", "New Playlist"),
                leadingIcon = { tint ->
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = {
                    dismiss()
                    promptCreatePlaylist()
                },
            )
        }
        LiquidAnchoredMenuItem(
            text = liquidText("重新扫描媒体库", "Rescan Library"),
            leadingIcon = { tint ->
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = {
                dismiss()
                callbacks.onRefresh()
            },
        )
        LiquidAnchoredMenuDivider()
        LiquidAnchoredMenuHeader(title = liquidText("排序依据", "Sort By"))
        VideoSortField.entries.forEach { field ->
            LiquidAnchoredMenuItem(
                text = sortFieldLabel(field),
                selected = state.sortField == field,
                onClick = {
                    dismiss()
                    callbacks.onChangeSort(field, state.sortDirection)
                },
            )
        }
        LiquidAnchoredMenuDivider()
        LiquidAnchoredMenuHeader(title = liquidText("排序方向", "Order"))
        LiquidAnchoredMenuItem(
            text = liquidText("升序（A-Z / 从小到大）", "Ascending"),
            selected = state.sortDirection == SortDirection.Ascending,
            onClick = {
                dismiss()
                callbacks.onChangeSort(state.sortField, SortDirection.Ascending)
            },
        )
        LiquidAnchoredMenuItem(
            text = liquidText("降序（Z-A / 最新优先）", "Descending"),
            selected = state.sortDirection == SortDirection.Descending,
            onClick = {
                dismiss()
                callbacks.onChangeSort(state.sortField, SortDirection.Descending)
            },
        )
    }
}

internal fun LazyListState.scrollCollapseFraction(rangePx: Float): Float =
    if (firstVisibleItemIndex > 0) 1f else (firstVisibleItemScrollOffset / rangePx).coerceIn(0f, 1f)

internal fun LazyGridState.scrollCollapseFraction(rangePx: Float): Float =
    if (firstVisibleItemIndex > 0) 1f else (firstVisibleItemScrollOffset / rangePx).coerceIn(0f, 1f)

private class RegionOpticalAccumulator(
    private val zoneTopPx: Float,
    private val zoneBottomPx: Float,
    private val expectedColumns: Int,
) {
    private var overlapSum = 0f
    private var lumWeightedSum = 0f
    private var lumWeight = 0f
    private var colorR = 0f
    private var colorG = 0f
    private var colorB = 0f
    private var colorWeight = 0f

    fun accept(itemTopPx: Float, itemBottomPx: Float, posterUri: String?) {
        val overlap = (minOf(itemBottomPx, zoneBottomPx) - maxOf(itemTopPx, zoneTopPx)).coerceAtLeast(0f)
        if (overlap <= 1f) return
        overlapSum += overlap
        val sample = posterUri?.let { PosterOpticalSampleCache.get(it) } ?: return
        val (lum, accent) = sample
        lumWeightedSum += lum * overlap
        lumWeight += overlap
        if (accent != Color.Unspecified) {
            colorR += accent.red * overlap
            colorG += accent.green * overlap
            colorB += accent.blue * overlap
            colorWeight += overlap
        }
    }

    fun build(minOverlapFloor: Float = 0f): ChromeOpticalSample {
        val zoneSpan = (zoneBottomPx - zoneTopPx).coerceAtLeast(1f)
        val rawFraction = (overlapSum / (zoneSpan * expectedColumns.coerceAtLeast(1))).coerceIn(0f, 1f)
        val overlapFraction = maxOf(rawFraction, minOverlapFloor).coerceIn(0f, 1f)
        val avgLum = if (lumWeight > 0f) (lumWeightedSum / lumWeight).coerceIn(0f, 1f) else Float.NaN
        val avgColor = if (colorWeight > 0f) {
            Color(
                red = (colorR / colorWeight).coerceIn(0f, 1f),
                green = (colorG / colorWeight).coerceIn(0f, 1f),
                blue = (colorB / colorWeight).coerceIn(0f, 1f),
                alpha = 1f,
            )
        } else {
            Color.Unspecified
        }
        return ChromeOpticalSample(
            contentOverlapFraction = overlapFraction,
            backdropLuminance = avgLum,
            ambientShadowTint = avgColor,
        )
    }
}

private fun sampleListChromeOptics(
    listState: LazyListState,
    uriByKey: Map<Any, String>,
    topZoneHeightPx: Float,
    bottomZoneSpanPx: Float,
    scrollCollapseFraction: Float,
): Pair<ChromeOpticalSample, ChromeOpticalSample> {
    val layoutInfo = listState.layoutInfo
    val viewportH = layoutInfo.viewportSize.height.toFloat()
    val visibleItems = layoutInfo.visibleItemsInfo
    if (viewportH <= 1f || visibleItems.isEmpty()) {
        return ChromeOpticalSample(contentOverlapFraction = scrollCollapseFraction) to ChromeOpticalSample()
    }
    val viewportStart = layoutInfo.viewportStartOffset
    val topAcc = RegionOpticalAccumulator(0f, topZoneHeightPx, expectedColumns = 1)
    val bottomTop = (viewportH - bottomZoneSpanPx).coerceAtLeast(0f)
    val bottomAcc = RegionOpticalAccumulator(bottomTop, viewportH, expectedColumns = 1)

    for (item in visibleItems) {
        val top = (item.offset - viewportStart).toFloat()
        val bottom = top + item.size.toFloat()
        val posterUri = uriByKey[item.key]
        topAcc.accept(top, bottom, posterUri)
        bottomAcc.accept(top, bottom, posterUri)
    }
    return topAcc.build(minOverlapFloor = scrollCollapseFraction) to bottomAcc.build()
}

private fun sampleGridChromeOptics(
    gridState: LazyGridState,
    uriByKey: Map<Any, String>,
    topZoneHeightPx: Float,
    bottomZoneSpanPx: Float,
    expectedColumns: Int,
    scrollCollapseFraction: Float,
): Pair<ChromeOpticalSample, ChromeOpticalSample> {
    val layoutInfo = gridState.layoutInfo
    val viewportH = layoutInfo.viewportSize.height.toFloat()
    val visibleItems = layoutInfo.visibleItemsInfo
    if (viewportH <= 1f || visibleItems.isEmpty()) {
        return ChromeOpticalSample(contentOverlapFraction = scrollCollapseFraction) to ChromeOpticalSample()
    }
    val viewportStart = layoutInfo.viewportStartOffset
    val topAcc = RegionOpticalAccumulator(0f, topZoneHeightPx, expectedColumns = expectedColumns)
    val bottomTop = (viewportH - bottomZoneSpanPx).coerceAtLeast(0f)
    val bottomAcc = RegionOpticalAccumulator(bottomTop, viewportH, expectedColumns = expectedColumns)

    for (item in visibleItems) {
        val top = (item.offset.y - viewportStart).toFloat()
        // 网格卡片上半区（约 76% 高度）为高饱和海报区，聚焦采样真实海报重叠区间
        val posterBottom = top + item.size.height.toFloat() * 0.78f
        val posterUri = uriByKey[item.key]
        topAcc.accept(top, posterBottom, posterUri)
        bottomAcc.accept(top, posterBottom, posterUri)
    }
    return topAcc.build(minOverlapFloor = scrollCollapseFraction) to bottomAcc.build()
}

@Composable
private fun rememberSmoothedChromeOpticalSample(
    target: ChromeOpticalSample,
    isNight: Boolean,
): ChromeOpticalSample {
    val defaultCanvasLum = if (isNight) 0.08f else 0.92f
    val animatedOverlap by animateFloatAsState(
        targetValue = target.contentOverlapFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 180),
        label = "chrome_optics_overlap",
    )

    val hasValidLum = !target.backdropLuminance.isNaN() && target.contentOverlapFraction > 0.02f
    var lastValidLum by remember(isNight) { mutableStateOf(defaultCanvasLum) }
    if (hasValidLum) {
        lastValidLum = target.backdropLuminance.coerceIn(0f, 1f)
    }
    val animatedLum by animateFloatAsState(
        targetValue = lastValidLum,
        animationSpec = tween(durationMillis = 220),
        label = "chrome_optics_lum",
    )
    val lumPresence by animateFloatAsState(
        targetValue = if (hasValidLum) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "chrome_optics_lum_presence",
    )

    val hasValidTint = target.ambientShadowTint != Color.Unspecified && target.contentOverlapFraction > 0.04f
    var lastValidTint by remember { mutableStateOf(Color.Black) }
    if (hasValidTint) {
        lastValidTint = target.ambientShadowTint
    }
    val animatedTint by animateColorAsState(
        targetValue = lastValidTint,
        animationSpec = tween(durationMillis = 240),
        label = "chrome_optics_tint",
    )
    val tintPresence by animateFloatAsState(
        targetValue = if (hasValidTint) 1f else 0f,
        animationSpec = tween(durationMillis = 240),
        label = "chrome_optics_tint_presence",
    )

    val resolvedLum = if (lumPresence <= 0.03f) {
        Float.NaN
    } else {
        (defaultCanvasLum + (animatedLum - defaultCanvasLum) * lumPresence).coerceIn(0f, 1f)
    }
    val resolvedTint = if (tintPresence <= 0.03f) {
        Color.Unspecified
    } else {
        lerp(Color.Black, animatedTint, tintPresence).copy(alpha = 1f)
    }

    return ChromeOpticalSample(
        contentOverlapFraction = animatedOverlap,
        backdropLuminance = resolvedLum,
        ambientShadowTint = resolvedTint,
    )
}

@Composable
private fun rememberResponsiveGridColumns(): Int {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    return when {
        screenWidthDp >= 900 -> 4
        screenWidthDp >= 600 -> 3
        else -> 2
    }
}

@Composable
private fun sortFieldLabel(field: VideoSortField): String = when (field) {
    VideoSortField.Title -> liquidText("名称", "Title")
    VideoSortField.DateAdded -> liquidText("添加时间", "Date Added")
    VideoSortField.DateModified -> liquidText("修改时间", "Date Modified")
    VideoSortField.Duration -> liquidText("时长", "Duration")
    VideoSortField.Size -> liquidText("文件大小", "File Size")
    VideoSortField.Resolution -> liquidText("分辨率", "Resolution")
    VideoSortField.PlayCount -> liquidText("播放次数", "Play Count")
    VideoSortField.LastPlayed -> liquidText("最近播放", "Last Played")
}

@Composable
private fun AllVideosSectionContent(
    state: VideoLibraryUiState,
    listState: LazyListState,
    gridState: LazyGridState,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    topPadding: Dp,
    bottomPadding: Dp,
    backdrop: Backdrop,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onToggleRecentExpanded: () -> Unit,
    onPlayVideo: (VideoItemUi) -> Unit,
    onPlayRecentVideo: (VideoItemUi) -> Unit,
    onRecentLongClick: (RecentPlayUi) -> Unit,
    onClearRecentPlays: () -> Unit,
    onVideoMore: (VideoItemUi) -> Unit,
    onToggleSelect: (VideoItemUi) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onExitSelectionMode: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
    onRefresh: () -> Unit,
) {
    if (state.videos.isEmpty()) {
        EmptyLibraryPlaceholder(
            icon = Icons.Rounded.Movie,
            title = if (state.isSearchActive) {
                liquidText("未找到匹配视频", "No Matching Videos")
            } else {
                liquidText("暂未发现本地视频", "No Local Videos Found")
            },
            subtitle = if (state.isSearchActive) {
                liquidText("试试在底部搜索栏更换其他关键词", "Try another keyword in the bottom search bar")
            } else {
                liquidText("可点击下方按钮重新扫描设备存储", "Tap rescan below to scan device storage")
            },
            actionLabel = if (!state.isSearchActive) liquidText("重新扫描", "Rescan") else null,
            onAction = if (!state.isSearchActive) onRefresh else null,
            topPadding = topPadding,
            backdrop = backdrop,
        )
        return
    }

    val showRecentStrip = state.recentPlays.isNotEmpty() && !state.isSearchActive
    val orderedKeys = remember(state.videos) { state.videos.map { it.mediaKey } }
    if (state.viewMode == VideoViewMode.Grid) {
        val columns = rememberResponsiveGridColumns()
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topPadding,
                bottom = bottomPadding,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyGridDragSelect(
                    gridState = gridState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            if (showRecentStrip) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "recent_strip_grid") {
                    CollapsibleRecentPlaysSection(
                        recentPlays = state.recentPlays,
                        expanded = state.recentSectionExpanded,
                        selectionMode = selectionMode,
                        onToggleExpanded = onToggleRecentExpanded,
                        onClearAll = onClearRecentPlays,
                        onPlay = onPlayRecentVideo,
                        onLongClick = onRecentLongClick,
                        thumbnailContent = thumbnailContent,
                    )
                }
            }
            items(items = state.videos, key = { it.mediaKey }) { video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoGridCard(
                    video = video,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    thumbnailContent = thumbnailContent,
                    onClick = {
                        if (selectionMode) onToggleSelect(video) else onPlayVideo(video)
                    },
                    onMoreClick = { onVideoMore(video) },
                    onToggleSelect = { onToggleSelect(video) },
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topPadding,
                bottom = bottomPadding,
            ),
            modifier = Modifier
                .fillMaxSize()
                .lazyListDragSelect(
                    listState = listState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            if (showRecentStrip) {
                item(key = "recent_strip_list") {
                    CollapsibleRecentPlaysSection(
                        recentPlays = state.recentPlays,
                        expanded = state.recentSectionExpanded,
                        selectionMode = selectionMode,
                        onToggleExpanded = onToggleRecentExpanded,
                        onClearAll = onClearRecentPlays,
                        onPlay = onPlayRecentVideo,
                        onLongClick = onRecentLongClick,
                        thumbnailContent = thumbnailContent,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            itemsIndexed(items = state.videos, key = { _, video -> video.mediaKey }) { index, video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoListCard(
                    video = video,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    showBottomDivider = index < state.videos.lastIndex,
                    thumbnailContent = thumbnailContent,
                    onClick = {
                        if (selectionMode) onToggleSelect(video) else onPlayVideo(video)
                    },
                    onMoreClick = { onVideoMore(video) },
                    onToggleSelect = { onToggleSelect(video) },
                )
            }
        }
    }
}

/**
 * 纯净无框「最近播放」12dp 圆角海报横条（支持折叠状态记忆、长按单条移出与标题栏一键清空）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CollapsibleRecentPlaysSection(
    recentPlays: List<RecentPlayUi>,
    expanded: Boolean,
    selectionMode: Boolean,
    onToggleExpanded: () -> Unit,
    onClearAll: () -> Unit,
    onPlay: (VideoItemUi) -> Unit,
    onLongClick: (RecentPlayUi) -> Unit,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LiquidPlayerTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(ContinuousRoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleExpanded,
                    )
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = liquidText("最近播放", "Recent Plays"),
                    color = colors.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (expanded && recentPlays.isNotEmpty() && !selectionMode) {
                val clearInteraction = remember { MutableInteractionSource() }
                val clearShape = remember { ContinuousRoundedCornerShape(8.dp) }
                Text(
                    text = liquidText("清空", "Clear"),
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(clearShape)
                        .liquidPressHighlight(clearInteraction, clearShape)
                        .clickable(
                            role = Role.Button,
                            interactionSource = clearInteraction,
                            indication = null,
                            onClick = onClearAll,
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            Box(
                modifier = Modifier
                    .clip(ContinuousRoundedCornerShape(8.dp))
                    .clickable(
                        role = Role.Button,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleExpanded,
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) {
                        liquidText("收起最近播放", "Collapse Recent Plays")
                    } else {
                        liquidText("展开最近播放", "Expand Recent Plays")
                    },
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
            ) {
                items(items = recentPlays, key = { "recent_${it.video.mediaKey}" }) { recent ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val itemShape = remember { ContinuousRoundedCornerShape(12.dp) }
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .liquidPressHighlight(interactionSource, itemShape)
                            .combinedClickable(
                                role = Role.Button,
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onPlay(recent.video) },
                                onLongClick = if (!selectionMode) {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongClick(recent)
                                    }
                                } else {
                                    null
                                },
                            )
                            .padding(bottom = 2.dp),
                    ) {
                        VideoThumbnailBox(
                            uri = recent.video.thumbnailUri ?: recent.video.contentUri,
                            durationMs = recent.video.durationMs,
                            progressFraction = recent.progressFraction,
                            resolutionLabel = recent.video.resolutionLabel,
                            cornerRadius = 12.dp,
                            thumbnailContent = thumbnailContent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = recent.video.title,
                            color = colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${formatDurationMs(recent.lastPositionMs)} / ${formatDurationMs(recent.video.durationMs)}",
                            color = colors.textSecondary,
                            style = TextStyle(
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 纯净无框 iOS 26 媒体列表行：左侧 116dp × 65dp (12dp G2 圆角) 高清海报，右侧排版 + 左缩进 0.5dp 发丝分割线。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoListCard(
    video: VideoItemUi,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    showBottomDivider: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onToggleSelect: (() -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val rowShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val selectedBg = if (selected) {
        LiquidGlassVariant.Tinted.IceBlue.copy(alpha = if (isNight) 0.16f else 0.09f)
    } else {
        Color.Transparent
    }
    val clickModifier = if (!selectionMode && onLongClick != null) {
        Modifier.combinedClickable(
            role = Role.Button,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            role = Role.Button,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
    }

    val thumbWidth = if (selectionMode) 104.dp else 116.dp
    val dividerStartIndent = if (selectionMode) {
        36.dp + 6.dp + thumbWidth + 12.dp
    } else {
        thumbWidth + 12.dp
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rowShape)
                .background(selectedBg)
                .liquidPressHighlight(interactionSource, rowShape)
                .then(clickModifier)
                .padding(horizontal = 4.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                LiquidGlassCheckbox(
                    checked = selected,
                    onCheckedChange = { onToggleSelect?.invoke() },
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            VideoThumbnailBox(
                uri = video.thumbnailUri ?: video.contentUri,
                durationMs = video.durationMs,
                progressFraction = video.progressFraction,
                resolutionLabel = video.resolutionLabel,
                cornerRadius = 12.dp,
                thumbnailContent = thumbnailContent,
                modifier = Modifier
                    .width(thumbWidth)
                    .aspectRatio(16f / 9f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    color = colors.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (video.isNew) {
                        NewMediaDotBadge()
                    }
                    Text(
                        text = buildString {
                            append(formatFileSize(video.sizeBytes))
                            if (video.folderName.isNotBlank()) {
                                append(" · ")
                                append(video.folderName)
                            }
                        },
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!selectionMode) {
                Spacer(modifier = Modifier.width(4.dp))
                BorderlessMoreActionButton(
                    contentDescription = liquidText("更多操作", "More"),
                    onClick = onMoreClick,
                )
            }
        }
        if (showBottomDivider && !selected) {
            InsetRowHairlineDivider(startIndent = dividerStartIndent + 4.dp)
        }
    }
}

/**
 * 纯净无框 14dp G2 连续圆角双列/多列海报网格卡（零 `LightweightGlassCard` 伪玻璃外框）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoGridCard(
    video: VideoItemUi,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onToggleSelect: (() -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val cardTouchShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val posterShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val clickModifier = if (!selectionMode && onLongClick != null) {
        Modifier.combinedClickable(
            role = Role.Button,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            role = Role.Button,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardTouchShape)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            LiquidGlassVariant.Tinted.IceBlue.copy(
                                alpha = if (isNight) 0.16f else 0.09f,
                            )
                        )
                        .padding(3.dp)
                } else {
                    Modifier
                }
            )
            .liquidPressHighlight(interactionSource, cardTouchShape)
            .then(clickModifier),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (selected) {
                        Modifier.border(
                            width = 1.75.dp,
                            color = LiquidGlassVariant.Tinted.IceBlue,
                            shape = posterShape,
                        )
                    } else {
                        Modifier
                    }
                ),
        ) {
            VideoThumbnailBox(
                uri = video.thumbnailUri ?: video.contentUri,
                durationMs = video.durationMs,
                progressFraction = video.progressFraction,
                resolutionLabel = video.resolutionLabel,
                cornerRadius = 14.dp,
                thumbnailContent = thumbnailContent,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
            if (selectionMode) {
                // 右上角复选框位置与 lazyGridDragSelect 热区严格对齐
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!selected) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isNight) Color.Black.copy(alpha = 0.46f)
                                    else Color.White.copy(alpha = 0.76f),
                                ),
                        )
                    }
                    LiquidGlassCheckbox(
                        checked = selected,
                        onCheckedChange = { onToggleSelect?.invoke() },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (video.isNew) {
                        NewMediaDotBadge()
                    }
                    Text(
                        text = formatFileSize(video.sizeBytes),
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!selectionMode) {
                BorderlessMoreActionButton(
                    contentDescription = liquidText("更多操作", "More"),
                    onClick = onMoreClick,
                    size = 28.dp,
                    iconSize = 16.dp,
                )
            }
        }
    }
}

@Composable
private fun NewMediaDotBadge() {
    Box(
        modifier = Modifier
            .clip(ContinuousRoundedCornerShape(5.dp))
            .background(LiquidGlassVariant.Tinted.IceBlue.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = "NEW",
            color = LiquidGlassVariant.Tinted.IceBlue,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun FoldersSectionContent(
    folders: List<FolderItemUi>,
    viewMode: VideoViewMode,
    listState: LazyListState,
    gridState: LazyGridState,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    topPadding: Dp,
    bottomPadding: Dp,
    backdrop: Backdrop,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onOpenFolder: (FolderItemUi) -> Unit,
    onFolderMore: (FolderItemUi) -> Unit,
    onToggleSelect: (FolderItemUi) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onExitSelectionMode: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
    onRefresh: () -> Unit,
) {
    if (folders.isEmpty()) {
        EmptyLibraryPlaceholder(
            icon = Icons.Rounded.FolderOff,
            title = liquidText("暂无视频文件夹", "No Video Folders"),
            subtitle = liquidText("可将视频存入手机任意目录后点击刷新", "Add videos to device storage and refresh"),
            actionLabel = liquidText("刷新目录", "Refresh"),
            onAction = onRefresh,
            topPadding = topPadding,
            backdrop = backdrop,
        )
        return
    }

    val orderedKeys = remember(folders) { folders.map { it.path } }

    if (viewMode == VideoViewMode.Grid) {
        val columns = rememberResponsiveGridColumns()
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyGridDragSelect(
                    gridState = gridState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            items(items = folders, key = { it.path }) { folder ->
                val isSelected = folder.path in selectedKeys
                FolderGridCard(
                    folder = folder,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    thumbnailContent = thumbnailContent,
                    onClick = {
                        if (selectionMode) onToggleSelect(folder) else onOpenFolder(folder)
                    },
                    onMoreClick = { onFolderMore(folder) },
                    onToggleSelect = { onToggleSelect(folder) },
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            modifier = Modifier
                .fillMaxSize()
                .lazyListDragSelect(
                    listState = listState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            itemsIndexed(items = folders, key = { _, folder -> folder.path }) { index, folder ->
                val isSelected = folder.path in selectedKeys
                FolderRowCard(
                    folder = folder,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    showBottomDivider = index < folders.lastIndex,
                    thumbnailContent = thumbnailContent,
                    onClick = {
                        if (selectionMode) onToggleSelect(folder) else onOpenFolder(folder)
                    },
                    onMoreClick = { onFolderMore(folder) },
                    onToggleSelect = { onToggleSelect(folder) },
                )
            }
        }
    }
}

@Composable
private fun FolderRowCard(
    folder: FolderItemUi,
    showBottomDivider: Boolean,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val showRelativePath = folder.relativePath.isNotBlank() &&
        !folder.relativePath.equals(folder.name, ignoreCase = true)
    val rowShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val thumbShape = remember { ContinuousRoundedCornerShape(12.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val coroutineScope = rememberCoroutineScope()
    val selectedBg = if (selected) {
        LiquidGlassVariant.Tinted.IceBlue.copy(alpha = if (isNight) 0.16f else 0.09f)
    } else {
        Color.Transparent
    }
    val thumbWidth = if (selectionMode) 88.dp else 96.dp
    val dividerStartIndent = if (selectionMode) 36.dp + 6.dp + thumbWidth + 16.dp else 112.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rowShape)
                .background(selectedBg)
                .liquidPressHighlight(interactionSource, rowShape)
                .clickable(
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 4.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                LiquidGlassCheckbox(
                    checked = selected,
                    onCheckedChange = { onToggleSelect?.invoke() },
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Box(
                modifier = Modifier
                    .width(thumbWidth)
                    .aspectRatio(16f / 9f)
                    .clip(thumbShape)
                    .background(colors.surfaceVariant)
                    .posterInnerHairline(shape = thumbShape, isNight = isNight),
                contentAlignment = Alignment.Center,
            ) {
                if (!folder.coverVideoUri.isNullOrBlank()) {
                    if (thumbnailContent != null) {
                        thumbnailContent(folder.coverVideoUri, Modifier.fillMaxSize())
                    } else {
                        LiquidPosterAsyncImage(
                            uri = folder.coverVideoUri,
                            coroutineScope = coroutineScope,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.24f)),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = if (!folder.coverVideoUri.isNullOrBlank()) {
                        Color.White
                    } else {
                        colors.textSecondary
                    },
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showRelativePath) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = folder.relativePath,
                        color = colors.textSecondary.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                val info = buildString {
                    append(liquidText("${folder.videoCount} 个视频", "${folder.videoCount} videos"))
                    if (folder.totalSizeBytes > 0L) {
                        append(" · ")
                        append(formatFileSize(folder.totalSizeBytes))
                    }
                }
                Text(
                    text = info,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!selectionMode) {
                BorderlessMoreActionButton(
                    contentDescription = liquidText("文件夹选项", "Folder Options"),
                    onClick = onMoreClick,
                )
            }
        }
        if (showBottomDivider && !selected) {
            InsetRowHairlineDivider(startIndent = dividerStartIndent)
        }
    }
}

@Composable
private fun FolderGridCard(
    folder: FolderItemUi,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val hasCover = !folder.coverVideoUri.isNullOrBlank()
    val showRelativePath = folder.relativePath.isNotBlank() &&
        !folder.relativePath.equals(folder.name, ignoreCase = true)
    val posterShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(posterShape)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            LiquidGlassVariant.Tinted.IceBlue.copy(
                                alpha = if (isNight) 0.16f else 0.09f,
                            )
                        )
                        .padding(3.dp)
                } else {
                    Modifier
                }
            )
            .liquidPressHighlight(interactionSource, posterShape)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(posterShape)
                .background(colors.surfaceVariant)
                .posterInnerHairline(shape = posterShape, isNight = isNight),
        ) {
            if (hasCover) {
                if (thumbnailContent != null) {
                    thumbnailContent(folder.coverVideoUri, Modifier.fillMaxSize())
                } else {
                    LiquidPosterAsyncImage(
                        uri = folder.coverVideoUri,
                        coroutineScope = coroutineScope,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.24f)),
                )
            }
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = if (hasCover) Color.White.copy(alpha = 0.92f) else colors.textSecondary,
                modifier = Modifier
                    .size(26.dp)
                    .align(Alignment.Center),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(ContinuousRoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = liquidText("${folder.videoCount} 个视频", "${folder.videoCount} videos"),
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!selected) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isNight) Color.Black.copy(alpha = 0.46f)
                                    else Color.White.copy(alpha = 0.76f),
                                ),
                        )
                    }
                    LiquidGlassCheckbox(
                        checked = selected,
                        onCheckedChange = { onToggleSelect?.invoke() },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = when {
                    showRelativePath -> folder.relativePath
                    folder.totalSizeBytes > 0L -> formatFileSize(folder.totalSizeBytes)
                    else -> formatDurationMs(folder.totalDurationMs)
                }
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!selectionMode) {
                BorderlessMoreActionButton(
                    contentDescription = liquidText("文件夹选项", "Folder Options"),
                    onClick = onMoreClick,
                    size = 28.dp,
                    iconSize = 16.dp,
                )
            }
        }
    }
}

@Composable
private fun FolderDetailContent(
    videos: List<VideoItemUi>,
    viewMode: VideoViewMode,
    listState: LazyListState,
    gridState: LazyGridState,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    topPadding: Dp,
    bottomPadding: Dp,
    backdrop: Backdrop,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onPlayVideo: (VideoItemUi) -> Unit,
    onVideoMore: (VideoItemUi) -> Unit,
    onToggleSelect: (VideoItemUi) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onExitSelectionMode: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
) {
    if (videos.isEmpty()) {
        EmptyLibraryPlaceholder(
            icon = Icons.Rounded.FolderOff,
            title = liquidText("该文件夹内暂无视频", "No Videos in Folder"),
            subtitle = liquidText("当前目录下没有可播放的视频文件", "No playable videos found here"),
            actionLabel = null,
            onAction = null,
            topPadding = topPadding,
            backdrop = backdrop,
        )
        return
    }

    val orderedKeys = remember(videos) { videos.map { it.mediaKey } }
    if (viewMode == VideoViewMode.Grid) {
        val columns = rememberResponsiveGridColumns()
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyGridDragSelect(
                    gridState = gridState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            items(items = videos, key = { it.mediaKey }) { video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoGridCard(
                    video = video,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    thumbnailContent = thumbnailContent,
                    onClick = {
                        if (selectionMode) onToggleSelect(video) else onPlayVideo(video)
                    },
                    onMoreClick = { onVideoMore(video) },
                    onToggleSelect = { onToggleSelect(video) },
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            modifier = Modifier
                .fillMaxSize()
                .lazyListDragSelect(
                    listState = listState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            itemsIndexed(items = videos, key = { _, video -> video.mediaKey }) { index, video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoListCard(
                    video = video,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    showBottomDivider = index < videos.lastIndex,
                    thumbnailContent = thumbnailContent,
                    onClick = {
                        if (selectionMode) onToggleSelect(video) else onPlayVideo(video)
                    },
                    onMoreClick = { onVideoMore(video) },
                    onToggleSelect = { onToggleSelect(video) },
                )
            }
        }
    }
}

@Composable
private fun PlaylistRowCard(
    playlist: PlaylistUi,
    showBottomDivider: Boolean,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val rowShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val thumbShape = remember { ContinuousRoundedCornerShape(12.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val coroutineScope = rememberCoroutineScope()
    val selectedBg = if (selected) {
        LiquidGlassVariant.Tinted.IceBlue.copy(alpha = if (isNight) 0.16f else 0.09f)
    } else {
        Color.Transparent
    }
    val thumbWidth = if (selectionMode) 88.dp else 96.dp
    val dividerStartIndent = if (selectionMode) 36.dp + 6.dp + thumbWidth + 16.dp else 112.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rowShape)
                .background(selectedBg)
                .liquidPressHighlight(interactionSource, rowShape)
                .clickable(
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 4.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                LiquidGlassCheckbox(
                    checked = selected,
                    onCheckedChange = { onToggleSelect?.invoke() },
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Box(
                modifier = Modifier
                    .width(thumbWidth)
                    .aspectRatio(16f / 9f)
                    .clip(thumbShape)
                    .background(colors.surfaceVariant)
                    .posterInnerHairline(shape = thumbShape, isNight = isNight),
                contentAlignment = Alignment.Center,
            ) {
                if (!playlist.coverVideoUri.isNullOrBlank()) {
                    if (thumbnailContent != null) {
                        thumbnailContent(playlist.coverVideoUri, Modifier.fillMaxSize())
                    } else {
                        LiquidPosterAsyncImage(
                            uri = playlist.coverVideoUri,
                            coroutineScope = coroutineScope,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.24f)),
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = if (!playlist.coverVideoUri.isNullOrBlank()) Color.White else colors.textSecondary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = liquidText(
                        "${playlist.videoCount} 个视频 · ${formatDurationMs(playlist.totalDurationMs)}",
                        "${playlist.videoCount} videos · ${formatDurationMs(playlist.totalDurationMs)}",
                    ),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            if (!selectionMode) {
                BorderlessMoreActionButton(
                    contentDescription = liquidText("片单操作", "Playlist Options"),
                    onClick = onMoreClick,
                )
            }
        }
        if (showBottomDivider && !selected) {
            InsetRowHairlineDivider(startIndent = dividerStartIndent)
        }
    }
}

@Composable
private fun PlaylistGridCard(
    playlist: PlaylistUi,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val hasCover = !playlist.coverVideoUri.isNullOrBlank()
    val posterShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(posterShape)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            LiquidGlassVariant.Tinted.IceBlue.copy(
                                alpha = if (isNight) 0.16f else 0.09f,
                            )
                        )
                        .padding(3.dp)
                } else {
                    Modifier
                }
            )
            .liquidPressHighlight(interactionSource, posterShape)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(posterShape)
                .background(colors.surfaceVariant)
                .posterInnerHairline(shape = posterShape, isNight = isNight),
        ) {
            if (hasCover) {
                if (thumbnailContent != null) {
                    thumbnailContent(playlist.coverVideoUri, Modifier.fillMaxSize())
                } else {
                    LiquidPosterAsyncImage(
                        uri = playlist.coverVideoUri,
                        coroutineScope = coroutineScope,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.24f)),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                contentDescription = null,
                tint = if (hasCover) Color.White.copy(alpha = 0.92f) else colors.textSecondary,
                modifier = Modifier
                    .size(28.dp)
                    .align(Alignment.Center),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(ContinuousRoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = liquidText("${playlist.videoCount} 个视频", "${playlist.videoCount} videos"),
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!selected) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isNight) Color.Black.copy(alpha = 0.46f)
                                    else Color.White.copy(alpha = 0.76f),
                                ),
                        )
                    }
                    LiquidGlassCheckbox(
                        checked = selected,
                        onCheckedChange = { onToggleSelect?.invoke() },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (playlist.totalDurationMs > 0L) {
                        formatDurationMs(playlist.totalDurationMs)
                    } else {
                        liquidText("暂无视频", "Empty")
                    },
                    color = colors.textSecondary,
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
            }
            if (!selectionMode) {
                BorderlessMoreActionButton(
                    contentDescription = liquidText("片单操作", "Playlist Options"),
                    onClick = onMoreClick,
                    size = 28.dp,
                    iconSize = 16.dp,
                )
            }
        }
    }
}

@Composable
private fun PlaylistsSectionContent(
    playlists: List<PlaylistUi>,
    viewMode: VideoViewMode,
    listState: LazyListState,
    gridState: LazyGridState,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    topPadding: Dp,
    bottomPadding: Dp,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onOpenPlaylist: (PlaylistUi) -> Unit,
    onPlaylistMore: (PlaylistUi) -> Unit,
    onToggleSelect: (PlaylistUi) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onExitSelectionMode: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val orderedKeys = remember(playlists) { playlists.map { it.id.toString() } }
    if (viewMode == VideoViewMode.Grid) {
        val columns = rememberResponsiveGridColumns()
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyGridDragSelect(
                    gridState = gridState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            if (playlists.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "playlist_empty_grid") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = liquidText("还没有自建片单，点右上角 + 新建一个吧", "No playlists yet. Tap + in the top right to create one."),
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            } else {
                items(items = playlists, key = { it.id.toString() }) { playlist ->
                    val isSelected = playlist.id.toString() in selectedKeys
                    PlaylistGridCard(
                        playlist = playlist,
                        selectionMode = selectionMode,
                        selected = isSelected,
                        thumbnailContent = thumbnailContent,
                        onClick = {
                            if (selectionMode) onToggleSelect(playlist) else onOpenPlaylist(playlist)
                        },
                        onMoreClick = { onPlaylistMore(playlist) },
                        onToggleSelect = { onToggleSelect(playlist) },
                    )
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            modifier = Modifier
                .fillMaxSize()
                .lazyListDragSelect(
                    listState = listState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            if (playlists.isEmpty()) {
                item(key = "playlist_empty") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = liquidText("还没有自建片单，点右上角 + 新建一个吧", "No playlists yet. Tap + in the top right to create one."),
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            } else {
                itemsIndexed(items = playlists, key = { _, playlist -> playlist.id.toString() }) { index, playlist ->
                    val isSelected = playlist.id.toString() in selectedKeys
                    PlaylistRowCard(
                        playlist = playlist,
                        selectionMode = selectionMode,
                        selected = isSelected,
                        showBottomDivider = index < playlists.lastIndex,
                        thumbnailContent = thumbnailContent,
                        onClick = {
                            if (selectionMode) onToggleSelect(playlist) else onOpenPlaylist(playlist)
                        },
                        onMoreClick = { onPlaylistMore(playlist) },
                        onToggleSelect = { onToggleSelect(playlist) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    videos: List<VideoItemUi>,
    viewMode: VideoViewMode,
    listState: LazyListState,
    gridState: LazyGridState,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    topPadding: Dp,
    bottomPadding: Dp,
    backdrop: Backdrop,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onPlayVideo: (VideoItemUi) -> Unit,
    onVideoMore: (VideoItemUi) -> Unit,
    onToggleSelect: (VideoItemUi) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onExitSelectionMode: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
) {
    if (videos.isEmpty()) {
        EmptyLibraryPlaceholder(
            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
            title = liquidText("片单内暂无视频", "Playlist Is Empty"),
            subtitle = liquidText("可在全部视频列表点击更多按钮将视频添加到此片单", "Add videos from the All Videos destination"),
            actionLabel = null,
            onAction = null,
            topPadding = topPadding,
            backdrop = backdrop,
        )
        return
    }
    val orderedKeys = remember(videos) { videos.map { it.mediaKey } }
    if (viewMode == VideoViewMode.Grid) {
        val columns = rememberResponsiveGridColumns()
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyGridDragSelect(
                    gridState = gridState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            items(items = videos, key = { it.mediaKey }) { video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoGridCard(
                    video = video,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    thumbnailContent = thumbnailContent,
                    onClick = {
                        if (selectionMode) onToggleSelect(video) else onPlayVideo(video)
                    },
                    onMoreClick = { onVideoMore(video) },
                    onToggleSelect = { onToggleSelect(video) },
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            modifier = Modifier
                .fillMaxSize()
                .lazyListDragSelect(
                    listState = listState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onExitSelectionMode = onExitSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            itemsIndexed(items = videos, key = { _, video -> video.mediaKey }) { index, video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoListCard(
                    video = video,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    showBottomDivider = index < videos.lastIndex,
                    thumbnailContent = thumbnailContent,
                    onClick = {
                        if (selectionMode) onToggleSelect(video) else onPlayVideo(video)
                    },
                    onMoreClick = { onVideoMore(video) },
                    onToggleSelect = { onToggleSelect(video) },
                )
            }
        }
    }
}

/**
 * 为海报缩略图绘制 `0.5dp` 极微弱防融边内轮廓（日间 Black 0.06f / 夜间 White 0.08f），零离屏开销。
 */
internal fun Modifier.posterInnerHairline(
    shape: ContinuousRoundedCornerShape,
    isNight: Boolean,
): Modifier = this.drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val clipBoundary = outline.toClipPath()
    val hairlineColor = if (isNight) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }
    val hairlineStroke = Stroke(width = 0.5.dp.toPx() * 2f)
    onDrawWithContent {
        drawContent()
        clipPath(clipBoundary) {
            drawOutline(
                outline = outline,
                color = hairlineColor,
                style = hairlineStroke,
            )
        }
    }
}

/**
 * 统一稳定缓存键的海报加载组件：
 * 固定 `memoryCacheKey` / `diskCacheKey` / `placeholderMemoryCacheKey`，
 * 避免「全部 (116dp)」「文件夹/片单 (96dp)」与网格视图之间因尺寸差异导致 Coil 缓存未命中并重复抽帧。
 */
@Composable
private fun LiquidPosterAsyncImage(
    uri: String?,
    coroutineScope: CoroutineScope,
    modifier: Modifier = Modifier,
) {
    val safeUri = uri?.takeIf { it.isNotBlank() } ?: return
    val context = LocalPlatformContext.current
    val request = remember(context, safeUri) {
        ImageRequest.Builder(context)
            .data(safeUri)
            .memoryCacheKey(safeUri)
            .diskCacheKey(safeUri)
            .placeholderMemoryCacheKey(safeUri)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onSuccess = { success ->
            recordPosterOpticsFromCoil(
                uri = safeUri,
                image = success.result.image,
                coroutineScope = coroutineScope,
            )
        },
        modifier = modifier,
    )
}

/**
 * 统一纯净无框视频海报容器：
 * - 采用 G2 连续曲率圆角（网格 `14.dp`，列表与最近播放 `12.dp`）与 `0.5dp` 防融边内轮廓；
 * - 右下角内嵌高可读等宽数字时长角标（`Color.Black.copy(alpha = 0.62f)`），底沿内贴 `2.5dp` 播放进度细线。
 */
@Composable
fun VideoThumbnailBox(
    uri: String?,
    durationMs: Long,
    progressFraction: Float,
    modifier: Modifier = Modifier,
    resolutionLabel: String = "",
    cornerRadius: Dp = 12.dp,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
) {
    val isNight = LocalIsNight.current
    val thumbShape = remember(cornerRadius) { ContinuousRoundedCornerShape(cornerRadius) }
    val coroutineScope = rememberCoroutineScope()
    Box(
        modifier = modifier
            .clip(thumbShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A)),
                )
            )
            .posterInnerHairline(shape = thumbShape, isNight = isNight),
    ) {
        Icon(
            imageVector = Icons.Rounded.Movie,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.34f),
            modifier = Modifier
                .size(26.dp)
                .align(Alignment.Center),
        )
        if (!uri.isNullOrBlank()) {
            if (thumbnailContent != null) {
                thumbnailContent(uri, Modifier.fillMaxSize())
            } else {
                LiquidPosterAsyncImage(
                    uri = uri,
                    coroutineScope = coroutineScope,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (resolutionLabel.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(ContinuousRoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .padding(horizontal = 5.dp, vertical = 1.5.dp),
            ) {
                Text(
                    text = resolutionLabel,
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(ContinuousRoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 5.5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = formatDurationMs(durationMs),
                    color = Color.White,
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }

        if (progressFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .align(Alignment.BottomCenter)
                    .background(Color.White.copy(alpha = 0.24f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(Color.White.copy(alpha = 0.96f)),
                )
            }
        }
    }
}

/**
 * 纯净内容画布专用的无框 `⋯` 更多按钮（彻底剥离列表项上的伪玻璃描边圆圈）。
 */
@Composable
internal fun BorderlessMoreActionButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    iconSize: Dp = 18.dp,
) {
    val colors = LiquidPlayerTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .sizeIn(minWidth = 36.dp, minHeight = 36.dp)
            .size(size)
            .clip(CircleShape)
            .liquidPressHighlight(interactionSource, CircleShape)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = contentDescription,
            tint = colors.textSecondary,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * iOS 26 媒体列表左缩进 `0.5dp` 发丝分割线。
 */
@Composable
internal fun InsetRowHairlineDivider(
    startIndent: Dp,
    modifier: Modifier = Modifier,
) {
    val isNight = LocalIsNight.current
    val increaseContrast = LocalLiquidAccessibility.current.increaseContrast
    val baseAlpha = if (isNight) 0.09f else 0.07f
    val color = if (isNight) {
        Color.White.copy(alpha = if (increaseContrast) baseAlpha * 2f else baseAlpha)
    } else {
        Color(0xFF0F172A).copy(alpha = if (increaseContrast) baseAlpha * 2f else baseAlpha)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startIndent, end = 4.dp)
            .height(0.5.dp)
            .background(color),
    )
}

@Composable
private fun PermissionGuideContent(
    onRequestPermission: () -> Unit,
    topPadding: Dp,
    bottomPadding: Dp,
    backdrop: Backdrop,
) {
    val colors = LiquidPlayerTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = topPadding, bottom = bottomPadding),
        contentAlignment = Alignment.Center,
    ) {
        InsetGroupedSectionCard(
            shape = ContinuousRoundedCornerShape(22.dp),
            contentPadding = PaddingValues(24.dp),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = LiquidGlassVariant.Tinted.IceBlue,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = liquidText("需要视频访问权限", "Video Storage Permission Required"),
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = liquidText(
                        "Liquid Player 是纯本地播放器，仅在您的设备本地扫描和播放视频文件，不上传任何数据。",
                        "Liquid Player is a local-only player. It only scans and plays videos stored on your device.",
                    ),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(20.dp))
                LiquidCapsuleButton(
                    text = liquidText("授予视频读取权限", "Grant Video Access"),
                    onClick = onRequestPermission,
                    emphasized = true,
                    tintVariant = LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.IceBlue),
                    backdrop = backdrop,
                )
            }
        }
    }
}

@Composable
private fun LibraryLoadingContent(topPadding: Dp) {
    val colors = LiquidPlayerTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .padding(top = topPadding + 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = liquidText("正在扫描本地视频…", "Scanning local videos…"),
            color = colors.textSecondary,
            fontSize = 14.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        LiquidGlassProgressBar(progress = null, modifier = Modifier.width(180.dp))
    }
}

@Composable
private fun EmptyLibraryPlaceholder(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    topPadding: Dp,
    backdrop: Backdrop,
) {
    val colors = LiquidPlayerTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .padding(top = topPadding + 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textSecondary.copy(alpha = 0.65f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(18.dp))
            LiquidCapsuleButton(
                text = actionLabel,
                icon = Icons.Rounded.Refresh,
                onClick = onAction,
                emphasized = true,
                tintVariant = LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.IceBlue),
                backdrop = backdrop,
            )
        }
    }
}

@Composable
private fun VideoActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val colors = LiquidPlayerTheme.colors
    val tint = if (danger) LiquidGlassVariant.Tinted.DangerRed else colors.textPrimary
    val rowShape = ContinuousRoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val highlightModifier = if (pressed) {
        Modifier.thinOverlayFill(
            shape = rowShape,
            pressed = true,
            danger = danger,
        )
    } else {
        Modifier.clip(rowShape)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(highlightModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SelectAllTopBarAction(
    allSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val tint = if (allSelected) LiquidGlassVariant.Tinted.IceBlue else colors.textPrimary
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .liquidTouchFeedback(
                expandScale = 1.06f,
                interactionSource = interactionSource,
            )
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.SelectAll,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = if (allSelected) {
                liquidText("取消全选", "Deselect")
            } else {
                liquidText("全选", "Select All")
            },
            color = tint,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun VideoSelectionActionBar(
    inPlaylistDetail: Boolean,
    actionsEnabled: Boolean,
    backdrop: Backdrop,
    onPlaylistAction: () -> Unit,
    onMoveToVault: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    opticalSample: ChromeOpticalSample = ChromeOpticalSample(),
) {
    LiquidSelectionActionBar(
        backdrop = backdrop,
        opticalSample = opticalSample,
        modifier = modifier,
    ) {
        SelectionActionBarItem(
            icon = if (inPlaylistDetail) {
                Icons.AutoMirrored.Rounded.PlaylistRemove
            } else {
                Icons.AutoMirrored.Rounded.PlaylistAdd
            },
            label = if (inPlaylistDetail) {
                liquidText("移出", "Remove")
            } else {
                liquidText("片单", "Playlist")
            },
            enabled = actionsEnabled,
            onClick = onPlaylistAction,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarItem(
            icon = Icons.Rounded.LockOutline,
            label = liquidText("保险箱", "Vault"),
            enabled = actionsEnabled,
            onClick = onMoveToVault,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarItem(
            icon = Icons.Rounded.Share,
            label = liquidText("分享", "Share"),
            enabled = actionsEnabled,
            onClick = onShare,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarDivider()
        SelectionActionBarItem(
            icon = Icons.Rounded.DeleteOutline,
            label = liquidText("删除", "Delete"),
            enabled = actionsEnabled,
            danger = true,
            onClick = onDelete,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FolderSelectionActionBar(
    actionsEnabled: Boolean,
    backdrop: Backdrop,
    onMoveToVault: () -> Unit,
    onBlacklist: () -> Unit,
    modifier: Modifier = Modifier,
    opticalSample: ChromeOpticalSample = ChromeOpticalSample(),
) {
    LiquidSelectionActionBar(
        backdrop = backdrop,
        opticalSample = opticalSample,
        modifier = modifier,
    ) {
        SelectionActionBarItem(
            icon = Icons.Rounded.LockOutline,
            label = liquidText("保险箱", "Vault"),
            enabled = actionsEnabled,
            onClick = onMoveToVault,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarDivider()
        SelectionActionBarItem(
            icon = Icons.Rounded.VisibilityOff,
            label = liquidText("隐藏", "Hide"),
            enabled = actionsEnabled,
            danger = true,
            onClick = onBlacklist,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PlaylistSelectionActionBar(
    actionsEnabled: Boolean,
    backdrop: Backdrop,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    opticalSample: ChromeOpticalSample = ChromeOpticalSample(),
) {
    LiquidSelectionActionBar(
        backdrop = backdrop,
        opticalSample = opticalSample,
        modifier = modifier,
    ) {
        SelectionActionBarItem(
            icon = Icons.Rounded.DeleteOutline,
            label = liquidText("删除片单", "Delete"),
            enabled = actionsEnabled,
            danger = true,
            onClick = onDelete,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun openAddToPlaylistSheet(
    modalHost: LiquidModalHostState,
    playlists: List<PlaylistUi>,
    subtitle: String? = null,
    onSelectPlaylist: (Long) -> Unit,
    onCreateNew: () -> Unit,
) {
    modalHost.showBottomSheet(
        title = "添加到片单",
        subtitle = subtitle,
    ) { dismiss ->
        VideoActionRow(
            icon = Icons.Rounded.Add,
            label = "新建片单",
            onClick = {
                dismiss()
                onCreateNew()
            },
        )
        if (playlists.isNotEmpty()) {
            LiquidGlassDivider(horizontalPadding = 4.dp, modifier = Modifier.padding(vertical = 4.dp))
            playlists.forEach { pl ->
                VideoActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    label = "${pl.name} (${pl.videoCount})",
                    onClick = {
                        dismiss()
                        onSelectPlaylist(pl.id)
                    },
                )
            }
        }
    }
}

private fun openVideoPropertiesDialog(
    modalHost: LiquidModalHostState,
    video: VideoItemUi,
) {
    val dateStr = if (video.dateModifiedSec > 0L) {
        runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .format(Date(video.dateModifiedSec * 1000L))
        }.getOrDefault("-")
    } else {
        "-"
    }
    val resText = if (video.width > 0 && video.height > 0) "${video.width} x ${video.height}" else "未知"

    modalHost.showBottomSheet(
        title = "视频属性",
        subtitle = video.fileName,
    ) { dismiss ->
        PropertyDetailLine(label = "文件路径", value = video.filePath.ifBlank { video.contentUri })
        PropertyDetailLine(label = "分辨率", value = resText)
        PropertyDetailLine(label = "时长", value = formatDurationMs(video.durationMs))
        PropertyDetailLine(label = "大小", value = formatFileSize(video.sizeBytes))
        PropertyDetailLine(label = "格式", value = video.mimeType.ifBlank { "video/*" })
        if (video.videoCodec.isNotBlank()) {
            PropertyDetailLine(label = "视频编码", value = video.videoCodec)
        }
        if (video.audioCodec.isNotBlank()) {
            PropertyDetailLine(label = "音频编码", value = video.audioCodec)
        }
        if (video.bitrateBps > 0L) {
            val bitrateText = if (video.bitrateBps >= 1_000_000L) {
                String.format(Locale.US, "%.2f Mbps", video.bitrateBps / 1_000_000.0)
            } else {
                String.format(Locale.US, "%.0f Kbps", video.bitrateBps / 1_000.0)
            }
            PropertyDetailLine(label = "码率", value = bitrateText)
        }
        PropertyDetailLine(label = "修改时间", value = dateStr)
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            LiquidCapsuleButton(
                text = "关闭",
                onClick = dismiss,
                emphasized = false,
                useThinOverlayOnly = true,
            )
        }
    }
}

@Composable
private fun PropertyDetailLine(label: String, value: String) {
    val colors = LiquidPlayerTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = colors.textPrimary,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
        )
    }
}
