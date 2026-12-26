package com.github.wangbo96.liquidplayer.design.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.PlaylistAdd
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.PlaylistPlay
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.Sort
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import com.github.wangbo96.liquidplayer.design.icons.rounded.CameraAlt
import com.github.wangbo96.liquidplayer.design.icons.rounded.Cast
import com.github.wangbo96.liquidplayer.design.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import com.github.wangbo96.liquidplayer.design.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import com.github.wangbo96.liquidplayer.design.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import com.github.wangbo96.liquidplayer.design.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.components.LightweightGlassCard
import com.github.wangbo96.liquidplayer.design.components.LiquidAlertResult
import com.github.wangbo96.liquidplayer.design.components.LiquidAnchoredMenuDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidAnchoredMenuHeader
import com.github.wangbo96.liquidplayer.design.components.LiquidAnchoredMenuItem
import com.github.wangbo96.liquidplayer.design.components.LiquidAnchoredMenuOverlay
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassCard
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassCheckbox
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassCircleActionButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassPillBadge
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.components.LiquidTextInputResult
import com.github.wangbo96.liquidplayer.design.components.LiquidTopBar
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LocalMainBottomBarClearance
import com.github.wangbo96.liquidplayer.design.components.VideoSectionSegmentedBar
import com.github.wangbo96.liquidplayer.design.components.lazyGridDragSelect
import com.github.wangbo96.liquidplayer.design.components.lazyListDragSelect
import com.github.wangbo96.liquidplayer.design.components.liquidPressHighlight
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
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
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val onBlacklistFolder: (FolderItemUi) -> Unit = {},
    val onCreatePlaylist: (name: String) -> Unit = {},
    val onRenamePlaylist: (playlist: PlaylistUi, newName: String) -> Unit = { _, _ -> },
    val onDeletePlaylist: (PlaylistUi) -> Unit = {},
    val onOpenPlaylist: (PlaylistUi) -> Unit = {},
    val onClosePlaylist: () -> Unit = {},
)

/**
 * 【视频】主界面：
 * - 顶部悬浮液态顶栏支持长按标题隐藏唤醒私密保险箱，右上角提供搜索、列表/双列网格一键切换与 8 维排序；
 * - 顶部分段液态胶囊切换「全部视频 / 文件夹 / 片单」，文件夹默认平铺展示全部含视频目录，列表/双列网格统一作用于全部三个模块；
 * - 全部视频列表卡片严格采用 120Hz 零离屏 [LightweightGlassCard]，悬浮顶栏与分段条实时折射底部滚动画面。
 */
@Composable
fun VideoLibraryScreen(
    state: VideoLibraryUiState,
    callbacks: VideoLibraryCallbacks,
    modifier: Modifier = Modifier,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val modalHost = LocalLiquidModalHostState.current
    val bottomClearance = LocalMainBottomBarClearance.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }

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

    val inFolderDetail = state.sectionTab == VideoSectionTab.Folders && state.currentFolderPath != null
    val inPlaylistDetail = state.sectionTab == VideoSectionTab.Playlists && state.selectedPlaylist != null

    val displayedVideos = when {
        !state.hasStoragePermission -> emptyList()
        inFolderDetail -> state.currentFolderVideos
        inPlaylistDetail -> state.selectedPlaylistVideos
        state.sectionTab == VideoSectionTab.AllVideos || state.isSearchActive -> state.videos
        else -> emptyList()
    }

    val selectedKeySet = selectedKeys.toSet()
    val selectedVideos = if (selectionMode && selectedKeySet.isNotEmpty()) {
        displayedVideos.filter { it.mediaKey in selectedKeySet }
    } else {
        emptyList()
    }
    val selectedTotalSizeBytes = selectedVideos.sumOf { it.sizeBytes }
    val allSelected = displayedVideos.isNotEmpty() && selectedVideos.size == displayedVideos.size

    fun exitSelectionMode() {
        selectionMode = false
        selectedKeys.clear()
    }

    fun toggleSelect(mediaKey: String) {
        if (mediaKey in selectedKeys) {
            selectedKeys.remove(mediaKey)
            if (selectedKeys.isEmpty()) {
                selectionMode = false
            }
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

    // 切换分段、目录层级、片单或搜索状态时自动退出多选，避免跨列表残留选中项
    LaunchedEffect(state.sectionTab, state.currentFolderPath, state.selectedPlaylist?.id, state.isSearchActive) {
        if (selectionMode) {
            exitSelectionMode()
        }
    }

    // 当前列表变更时（删除、移入保险箱或被黑名单过滤），及时剔除失效的选中项
    LaunchedEffect(displayedVideos) {
        if (selectionMode) {
            val validKeys = displayedVideos.mapTo(HashSet()) { it.mediaKey }
            selectedKeys.removeAll { it !in validKeys }
            if (displayedVideos.isEmpty()) {
                selectionMode = false
            }
        }
    }

    // 通知主壳在多选模式下收起底部导航胶囊，为批量操作条让出底部位置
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

    val topTitle = when {
        selectionMode -> liquidText("已选择 ${selectedVideos.size} 项", "${selectedVideos.size} Selected")
        inFolderDetail -> state.currentFolderName ?: liquidText("文件夹", "Folder")
        inPlaylistDetail -> state.selectedPlaylist?.name ?: liquidText("片单", "Playlist")
        else -> "Liquid Player"
    }
    val topSubtitle = when {
        selectionMode -> if (selectedVideos.isNotEmpty()) {
            liquidText(
                "共 ${displayedVideos.size} 个 · ${formatFileSize(selectedTotalSizeBytes)}",
                "${displayedVideos.size} total · ${formatFileSize(selectedTotalSizeBytes)}",
            )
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
        inFolderDetail -> liquidText(
            "${state.currentFolderVideos.size} 个视频",
            "${state.currentFolderVideos.size} videos",
        )
        inPlaylistDetail -> liquidText(
            "${state.selectedPlaylistVideos.size} 个视频",
            "${state.selectedPlaylistVideos.size} videos",
        )
        // 开启隐藏保险箱入口后绝不在首页暴露“长按标题”提示，保障防窥隐蔽性
        else -> null
    }

    // 弹出视频操作底抽屉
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
                                        confirmLabel = "创建",
                                        dismissLabel = "取消",
                                        placeholder = "请输入片单名称",
                                        validator = { if (it.isBlank()) "名称不能为空" else null },
                                    )
                                    if (res is LiquidTextInputResult.Confirmed) {
                                        callbacks.onCreatePlaylist(res.value.trim())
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
                        )
                        if (confirm == LiquidAlertResult.Confirmed) {
                            callbacks.onDeletePlaylist(playlist)
                        }
                    }
                },
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. 底层可滚动内容区（录制进 listBackdrop 供顶栏与分段胶囊实时折射）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier),
        ) {
            val topContentPad = if (inFolderDetail || inPlaylistDetail || state.isSearchActive || selectionMode) 108.dp else 160.dp
            val bottomContentPad = if (selectionMode) navBarBottomDp + 104.dp else bottomClearance + 24.dp

            when {
                !state.hasStoragePermission -> {
                    PermissionGuideContent(
                        onRequestPermission = callbacks.onRequestStoragePermission,
                        topPadding = topContentPad,
                        bottomPadding = bottomContentPad,
                    )
                }

                state.isLoading && state.videos.isEmpty() && state.folders.isEmpty() -> {
                    LibraryLoadingContent(topPadding = topContentPad)
                }

                inFolderDetail -> {
                    FolderDetailContent(
                        videos = state.currentFolderVideos,
                        viewMode = state.viewMode,
                        selectionMode = selectionMode,
                        selectedKeys = selectedKeySet,
                        topPadding = topContentPad,
                        bottomPadding = bottomContentPad,
                        thumbnailContent = thumbnailContent,
                        onPlayVideo = { video -> callbacks.onPlayVideo(video, state.currentFolderVideos) },
                        onVideoMore = { video -> openVideoActionsSheet(video, state.currentFolderVideos) },
                        onToggleSelect = { video -> toggleSelect(video.mediaKey) },
                        onEnterSelectionMode = ::enterSelectionMode,
                        onSelectionChange = ::replaceSelection,
                    )
                }

                inPlaylistDetail -> {
                    val playlist = state.selectedPlaylist!!
                    PlaylistDetailContent(
                        videos = state.selectedPlaylistVideos,
                        viewMode = state.viewMode,
                        selectionMode = selectionMode,
                        selectedKeys = selectedKeySet,
                        topPadding = topContentPad,
                        bottomPadding = bottomContentPad,
                        thumbnailContent = thumbnailContent,
                        onPlayVideo = { video -> callbacks.onPlayVideo(video, state.selectedPlaylistVideos) },
                        onVideoMore = { video ->
                            openVideoActionsSheet(video, state.selectedPlaylistVideos, playlistIdContext = playlist.id)
                        },
                        onToggleSelect = { video -> toggleSelect(video.mediaKey) },
                        onEnterSelectionMode = ::enterSelectionMode,
                        onSelectionChange = ::replaceSelection,
                    )
                }

                state.sectionTab == VideoSectionTab.AllVideos || state.isSearchActive -> {
                    AllVideosSectionContent(
                        state = state,
                        selectionMode = selectionMode,
                        selectedKeys = selectedKeySet,
                        topPadding = topContentPad,
                        bottomPadding = bottomContentPad,
                        thumbnailContent = thumbnailContent,
                        onToggleRecentExpanded = callbacks.onToggleRecentExpanded,
                        onPlayVideo = { video -> callbacks.onPlayVideo(video, state.videos) },
                        onVideoMore = { video -> openVideoActionsSheet(video, state.videos) },
                        onToggleSelect = { video -> toggleSelect(video.mediaKey) },
                        onEnterSelectionMode = ::enterSelectionMode,
                        onSelectionChange = ::replaceSelection,
                        onRefresh = callbacks.onRefresh,
                    )
                }

                state.sectionTab == VideoSectionTab.Folders -> {
                    FoldersSectionContent(
                        folders = state.folders,
                        viewMode = state.viewMode,
                        topPadding = topContentPad,
                        bottomPadding = bottomContentPad,
                        thumbnailContent = thumbnailContent,
                        onOpenFolder = callbacks.onOpenFolder,
                        onFolderMore = { folder -> openFolderActionsSheet(folder) },
                        onRefresh = callbacks.onRefresh,
                    )
                }

                state.sectionTab == VideoSectionTab.Playlists -> {
                    PlaylistsSectionContent(
                        playlists = state.playlists,
                        viewMode = state.viewMode,
                        topPadding = topContentPad,
                        bottomPadding = bottomContentPad,
                        thumbnailContent = thumbnailContent,
                        onCreatePlaylist = {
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
                        },
                        onOpenPlaylist = callbacks.onOpenPlaylist,
                        onPlaylistMore = { pl -> openPlaylistActionsSheet(pl) },
                    )
                }
            }
        }

        // 2. 顶部悬浮液态玻璃 Chrome（顶栏 + 三段胶囊切换条）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        ) {
            if (selectionMode) {
                LiquidTopBar(
                    title = topTitle,
                    subtitle = topSubtitle,
                    onBackClick = ::exitSelectionMode,
                    actions = {
                        SelectAllTopBarAction(
                            allSelected = allSelected,
                            onClick = {
                                if (allSelected) {
                                    selectedKeys.clear()
                                } else {
                                    selectedKeys.clear()
                                    selectedKeys.addAll(displayedVideos.map { it.mediaKey })
                                }
                            },
                        )
                    },
                    backdrop = chromeBackdrop,
                )
            } else if (state.isSearchActive) {
                LiquidTopBar(
                    titleContent = {
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = callbacks.onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (state.searchQuery.isEmpty()) {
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
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    onBackClick = {
                        callbacks.onSearchQueryChange("")
                        callbacks.onSearchActiveChange(false)
                    },
                    actions = {
                        if (state.searchQuery.isNotEmpty()) {
                            LiquidIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = liquidText("清空搜索", "Clear"),
                                onClick = { callbacks.onSearchQueryChange("") },
                                size = 34.dp,
                                touchMinSize = 40.dp,
                                iconSize = 18.dp,
                                useGlassBackground = false,
                            )
                        }
                        if (displayedVideos.isNotEmpty()) {
                            LiquidIconButton(
                                icon = Icons.Rounded.Checklist,
                                contentDescription = liquidText("多选批量管理", "Multi-select"),
                                onClick = { selectionMode = true },
                                size = 34.dp,
                                touchMinSize = 40.dp,
                                iconSize = 18.dp,
                                useGlassBackground = false,
                            )
                        }
                    },
                    wrapTitleInCapsule = true,
                    backdrop = chromeBackdrop,
                )
            } else {
                LiquidTopBar(
                    title = topTitle,
                    subtitle = topSubtitle,
                    onTitleLongClick = if (!inFolderDetail && !inPlaylistDetail) {
                        callbacks.onOpenPrivateVault
                    } else {
                        null
                    },
                    onBackClick = when {
                        inFolderDetail -> callbacks.onNavigateFolderUp
                        inPlaylistDetail -> callbacks.onClosePlaylist
                        else -> null
                    },
                    actions = {
                        if (displayedVideos.isNotEmpty()) {
                            LiquidIconButton(
                                icon = Icons.Rounded.Checklist,
                                contentDescription = liquidText("多选批量管理", "Multi-select"),
                                onClick = { selectionMode = true },
                                size = 38.dp,
                                touchMinSize = 40.dp,
                                iconSize = 19.dp,
                                useGlassBackground = false,
                            )
                        }
                        LiquidIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = liquidText("搜索视频", "Search"),
                            onClick = { callbacks.onSearchActiveChange(true) },
                            size = 38.dp,
                            touchMinSize = 40.dp,
                            iconSize = 19.dp,
                            useGlassBackground = false,
                        )
                        LiquidIconButton(
                            icon = if (state.viewMode == VideoViewMode.Grid) {
                                Icons.AutoMirrored.Rounded.ViewList
                            } else {
                                Icons.Rounded.GridView
                            },
                            contentDescription = if (state.viewMode == VideoViewMode.Grid) {
                                liquidText("切换为列表视图", "Switch to List View")
                            } else {
                                liquidText("切换为双列网格", "Switch to Grid View")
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
                        LiquidIconButton(
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = liquidText("排序方式", "Sort"),
                            onClick = { sortMenuExpanded = true },
                            size = 38.dp,
                            touchMinSize = 40.dp,
                            iconSize = 19.dp,
                            useGlassBackground = false,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                if (coords.isAttached) sortMenuAnchor = coords.boundsInRoot()
                            },
                        )
                    },
                    backdrop = chromeBackdrop,
                )
            }

            // 顶部分段胶囊切换条：「全部视频 / 文件夹 / 片单」
            if (!inFolderDetail && !inPlaylistDetail && !state.isSearchActive && !selectionMode) {
                VideoSectionSegmentedBar(
                    selectedSection = state.sectionTab,
                    onSelectSection = callbacks.onSelectSection,
                    backdrop = chromeBackdrop,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        // 3. 底部悬浮多选批量操作胶囊（加入或移出片单 / 移入保险箱 / 分享 / 删除）
        AnimatedVisibility(
            visible = selectionMode && selectedVideos.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            val activePlaylistId = if (inPlaylistDetail) state.selectedPlaylist?.id else null
            val addToPlaylistSubtitle = liquidText(
                "已选择 ${selectedVideos.size} 个视频",
                "${selectedVideos.size} videos selected",
            )
            VideoSelectionActionBar(
                inPlaylistDetail = activePlaylistId != null,
                backdrop = chromeBackdrop,
                onPlaylistAction = {
                    val targets = selectedVideos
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
                    callbacks.onMoveVideosToPrivateVault(targets)
                    exitSelectionMode()
                },
                onShare = {
                    val targets = selectedVideos
                    callbacks.onShareVideos(targets)
                    exitSelectionMode()
                },
                onDelete = {
                    val targets = selectedVideos
                    coroutineScope.launch {
                        val confirm = modalHost.showAlert(
                            title = "确认删除视频",
                            message = "即将删除选中的 ${targets.size} 个视频，此操作不可撤销。",
                            confirmLabel = "删除",
                            dismissLabel = "取消",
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

    // 8 维排序锚点菜单
    LiquidAnchoredMenuOverlay(
        expanded = sortMenuExpanded,
        anchorBounds = sortMenuAnchor,
        onDismiss = { sortMenuExpanded = false },
    ) { dismiss ->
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
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onToggleRecentExpanded: () -> Unit,
    onPlayVideo: (VideoItemUi) -> Unit,
    onVideoMore: (VideoItemUi) -> Unit,
    onToggleSelect: (VideoItemUi) -> Unit,
    onEnterSelectionMode: () -> Unit,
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
                liquidText("试试更换其他关键词", "Try another search keyword")
            } else {
                liquidText("可点击下方按钮重新扫描设备存储", "Tap refresh to rescan device storage")
            },
            actionLabel = if (!state.isSearchActive) liquidText("重新扫描", "Rescan") else null,
            onAction = if (!state.isSearchActive) onRefresh else null,
            topPadding = topPadding,
        )
        return
    }

    val showRecentStrip = state.recentPlays.isNotEmpty() && !state.isSearchActive && !selectionMode
    val orderedKeys = remember(state.videos) { state.videos.map { it.mediaKey } }
    if (state.viewMode == VideoViewMode.Grid) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val columns = if (screenWidthDp >= 640) 3 else 2
        val gridState = rememberLazyGridState()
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyGridDragSelect(
                    gridState = gridState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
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
                        onToggleExpanded = onToggleRecentExpanded,
                        onPlay = onPlayVideo,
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
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topPadding,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyListDragSelect(
                    listState = listState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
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
                        onToggleExpanded = onToggleRecentExpanded,
                        onPlay = onPlayVideo,
                        thumbnailContent = thumbnailContent,
                    )
                }
            }
            items(items = state.videos, key = { it.mediaKey }) { video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoListCard(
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
    }
}

@Composable
private fun CollapsibleRecentPlaysSection(
    recentPlays: List<RecentPlayUi>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onPlay: (VideoItemUi) -> Unit,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
) {
    val colors = LiquidPlayerTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ContinuousRoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleExpanded,
                )
                .padding(horizontal = 4.dp, vertical = 6.dp),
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
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        AnimatedVisibility(visible = expanded) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) {
                items(items = recentPlays, key = { "recent_${it.video.mediaKey}" }) { recent ->
                    LightweightGlassCard(
                        shape = ContinuousRoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(8.dp),
                        onClick = { onPlay(recent.video) },
                        modifier = Modifier.width(156.dp),
                    ) {
                        Column {
                            VideoThumbnailBox(
                                uri = recent.video.thumbnailUri ?: recent.video.contentUri,
                                durationMs = recent.video.durationMs,
                                progressFraction = recent.progressFraction,
                                resolutionLabel = recent.video.resolutionLabel,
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
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoListCard(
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
    LightweightGlassCard(
        shape = ContinuousRoundedCornerShape(18.dp),
        selected = selected,
        contentPadding = PaddingValues(10.dp),
        onClick = onClick,
        onLongClick = if (selectionMode) null else onLongClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                thumbnailContent = thumbnailContent,
                modifier = Modifier
                    .width(if (selectionMode) 104.dp else 116.dp)
                    .aspectRatio(16f / 9f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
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
                        LiquidGlassPillBadge(
                            text = "NEW",
                            tintColor = colors.success,
                        )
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
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!selectionMode) {
                Spacer(modifier = Modifier.width(6.dp))
                LiquidGlassCircleActionButton(
                    onClick = onMoreClick,
                    size = 34.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = liquidText("更多操作", "More"),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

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
    LightweightGlassCard(
        shape = ContinuousRoundedCornerShape(18.dp),
        selected = selected,
        contentPadding = PaddingValues(8.dp),
        onClick = onClick,
        onLongClick = if (selectionMode) null else onLongClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                VideoThumbnailBox(
                    uri = video.thumbnailUri ?: video.contentUri,
                    durationMs = video.durationMs,
                    progressFraction = video.progressFraction,
                    resolutionLabel = video.resolutionLabel,
                    thumbnailContent = thumbnailContent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )
                if (selectionMode) {
                    val isNight = LocalIsNight.current
                    // 未选中时叠加柔和底衬，保障浅色/深色模式下复选框在暗/亮画面上均清晰可辨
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
                                        if (isNight) Color.Black.copy(alpha = 0.45f)
                                        else Color.White.copy(alpha = 0.72f),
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
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 17.sp,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatFileSize(video.sizeBytes),
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
                if (!selectionMode) {
                    LiquidGlassCircleActionButton(
                        onClick = onMoreClick,
                        size = 30.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = liquidText("更多操作", "More"),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FoldersSectionContent(
    folders: List<FolderItemUi>,
    viewMode: VideoViewMode,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onOpenFolder: (FolderItemUi) -> Unit,
    onFolderMore: (FolderItemUi) -> Unit,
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
        )
        return
    }

    if (viewMode == VideoViewMode.Grid) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val columns = if (screenWidthDp >= 640) 3 else 2
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(items = folders, key = { it.path }) { folder ->
                FolderGridCard(
                    folder = folder,
                    thumbnailContent = thumbnailContent,
                    onClick = { onOpenFolder(folder) },
                    onMoreClick = { onFolderMore(folder) },
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(items = folders, key = { it.path }) { folder ->
                FolderRowCard(
                    folder = folder,
                    thumbnailContent = thumbnailContent,
                    onClick = { onOpenFolder(folder) },
                    onMoreClick = { onFolderMore(folder) },
                )
            }
        }
    }
}

@Composable
private fun FolderRowCard(
    folder: FolderItemUi,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val showRelativePath = folder.relativePath.isNotBlank() &&
        !folder.relativePath.equals(folder.name, ignoreCase = true)

    LightweightGlassCard(
        shape = ContinuousRoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp),
        onClick = onClick,
        onLongClick = onMoreClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(ContinuousRoundedCornerShape(14.dp))
                    .background(colors.primaryContainer.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                if (!folder.coverVideoUri.isNullOrBlank()) {
                    if (thumbnailContent != null) {
                        thumbnailContent(folder.coverVideoUri, Modifier.fillMaxSize())
                    } else {
                        AsyncImage(
                            model = folder.coverVideoUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.25f)),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = if (!folder.coverVideoUri.isNullOrBlank()) {
                        Color.White
                    } else {
                        colors.onPrimaryContainer
                    },
                    modifier = Modifier.size(24.dp),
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
                        color = colors.textSecondary.copy(alpha = 0.8f),
                        fontSize = 11.sp,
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
            LiquidGlassCircleActionButton(
                onClick = onMoreClick,
                size = 34.dp,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = liquidText("文件夹选项", "Folder Options"),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun FolderGridCard(
    folder: FolderItemUi,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val hasCover = !folder.coverVideoUri.isNullOrBlank()
    val showRelativePath = folder.relativePath.isNotBlank() &&
        !folder.relativePath.equals(folder.name, ignoreCase = true)

    LightweightGlassCard(
        shape = ContinuousRoundedCornerShape(18.dp),
        contentPadding = PaddingValues(8.dp),
        onClick = onClick,
        onLongClick = onMoreClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(ContinuousRoundedCornerShape(12.dp))
                    .background(colors.primaryContainer.copy(alpha = 0.55f)),
            ) {
                if (hasCover) {
                    if (thumbnailContent != null) {
                        thumbnailContent(folder.coverVideoUri, Modifier.fillMaxSize())
                    } else {
                        AsyncImage(
                            model = folder.coverVideoUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.30f)),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = if (hasCover) Color.White else colors.onPrimaryContainer,
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(ContinuousRoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = liquidText("${folder.videoCount} 个视频", "${folder.videoCount} videos"),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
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
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LiquidGlassCircleActionButton(
                    onClick = onMoreClick,
                    size = 30.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = liquidText("文件夹选项", "Folder Options"),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderDetailContent(
    videos: List<VideoItemUi>,
    viewMode: VideoViewMode,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onPlayVideo: (VideoItemUi) -> Unit,
    onVideoMore: (VideoItemUi) -> Unit,
    onToggleSelect: (VideoItemUi) -> Unit,
    onEnterSelectionMode: () -> Unit,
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
        )
        return
    }

    val orderedKeys = remember(videos) { videos.map { it.mediaKey } }
    if (viewMode == VideoViewMode.Grid) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val columns = if (screenWidthDp >= 640) 3 else 2
        val gridState = rememberLazyGridState()
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyGridDragSelect(
                    gridState = gridState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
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
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyListDragSelect(
                    listState = listState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            items(items = videos, key = { it.mediaKey }) { video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoListCard(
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
    }
}

@Composable
private fun CreatePlaylistBannerCard(
    onCreatePlaylist: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    LightweightGlassCard(
        shape = ContinuousRoundedCornerShape(18.dp),
        contentPadding = PaddingValues(14.dp),
        onClick = onCreatePlaylist,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(ContinuousRoundedCornerShape(14.dp))
                    .background(colors.primaryContainer.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = liquidText("新建片单", "Create Playlist"),
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = liquidText("整理你的追剧合集、学习课程或收藏影片", "Organize favorite movies and courses"),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun PlaylistRowCard(
    playlist: PlaylistUi,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    LightweightGlassCard(
        shape = ContinuousRoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp),
        onClick = onClick,
        onLongClick = onMoreClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(ContinuousRoundedCornerShape(14.dp))
                    .background(colors.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                if (!playlist.coverVideoUri.isNullOrBlank()) {
                    if (thumbnailContent != null) {
                        thumbnailContent(playlist.coverVideoUri, Modifier.fillMaxSize())
                    } else {
                        AsyncImage(
                            model = playlist.coverVideoUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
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
                    tint = if (!playlist.coverVideoUri.isNullOrBlank()) Color.White else colors.onPrimaryContainer,
                    modifier = Modifier.size(26.dp),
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
            LiquidGlassCircleActionButton(
                onClick = onMoreClick,
                size = 34.dp,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = liquidText("片单操作", "Playlist Options"),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaylistGridCard(
    playlist: PlaylistUi,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val hasCover = !playlist.coverVideoUri.isNullOrBlank()
    LightweightGlassCard(
        shape = ContinuousRoundedCornerShape(18.dp),
        contentPadding = PaddingValues(8.dp),
        onClick = onClick,
        onLongClick = onMoreClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(ContinuousRoundedCornerShape(12.dp))
                    .background(colors.primaryContainer.copy(alpha = 0.6f)),
            ) {
                if (hasCover) {
                    if (thumbnailContent != null) {
                        thumbnailContent(playlist.coverVideoUri, Modifier.fillMaxSize())
                    } else {
                        AsyncImage(
                            model = playlist.coverVideoUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.28f)),
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = if (hasCover) Color.White else colors.onPrimaryContainer,
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(ContinuousRoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = liquidText("${playlist.videoCount} 个视频", "${playlist.videoCount} videos"),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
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
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
                LiquidGlassCircleActionButton(
                    onClick = onMoreClick,
                    size = 30.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = liquidText("片单操作", "Playlist Options"),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsSectionContent(
    playlists: List<PlaylistUi>,
    viewMode: VideoViewMode,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (PlaylistUi) -> Unit,
    onPlaylistMore: (PlaylistUi) -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    if (viewMode == VideoViewMode.Grid) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val columns = if (screenWidthDp >= 640) 3 else 2
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "create_playlist_btn_grid") {
                CreatePlaylistBannerCard(onCreatePlaylist = onCreatePlaylist)
            }
            if (playlists.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "playlist_empty_grid") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = liquidText("还没有自建片单，点上方新建一个吧", "No playlists yet. Create one above."),
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            } else {
                items(items = playlists, key = { it.id }) { playlist ->
                    PlaylistGridCard(
                        playlist = playlist,
                        thumbnailContent = thumbnailContent,
                        onClick = { onOpenPlaylist(playlist) },
                        onMoreClick = { onPlaylistMore(playlist) },
                    )
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "create_playlist_btn") {
                CreatePlaylistBannerCard(onCreatePlaylist = onCreatePlaylist)
            }

            if (playlists.isEmpty()) {
                item(key = "playlist_empty") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = liquidText("还没有自建片单，点上方新建一个吧", "No playlists yet. Create one above."),
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            } else {
                items(items = playlists, key = { it.id }) { playlist ->
                    PlaylistRowCard(
                        playlist = playlist,
                        thumbnailContent = thumbnailContent,
                        onClick = { onOpenPlaylist(playlist) },
                        onMoreClick = { onPlaylistMore(playlist) },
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
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onPlayVideo: (VideoItemUi) -> Unit,
    onVideoMore: (VideoItemUi) -> Unit,
    onToggleSelect: (VideoItemUi) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
) {
    if (videos.isEmpty()) {
        EmptyLibraryPlaceholder(
            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
            title = liquidText("片单内暂无视频", "Playlist Is Empty"),
            subtitle = liquidText("可在全部视频列表点击更多按钮将视频添加到此片单", "Add videos from the All Videos tab"),
            actionLabel = null,
            onAction = null,
            topPadding = topPadding,
        )
        return
    }
    val orderedKeys = remember(videos) { videos.map { it.mediaKey } }
    if (viewMode == VideoViewMode.Grid) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val columns = if (screenWidthDp >= 640) 3 else 2
        val gridState = rememberLazyGridState()
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyGridDragSelect(
                    gridState = gridState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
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
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .lazyListDragSelect(
                    listState = listState,
                    orderedKeys = orderedKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedKeys,
                    onEnterSelectionMode = onEnterSelectionMode,
                    onSelectionChange = onSelectionChange,
                    topAutoScrollThreshold = topPadding + 36.dp,
                    bottomAutoScrollThreshold = bottomPadding + 36.dp,
                ),
        ) {
            items(items = videos, key = { it.mediaKey }) { video ->
                val isSelected = video.mediaKey in selectedKeys
                VideoListCard(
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
    }
}

/**
 * 统一视频缩略图承载容器：支持 `:app` 传入 Coil 缩略图加载器，未传入时呈现精致暗晶胶片占位图，
 * 并在角落叠加清晰度、时长胶囊及底部播放进度条。
 */
@Composable
fun VideoThumbnailBox(
    uri: String?,
    durationMs: Long,
    progressFraction: Float,
    modifier: Modifier = Modifier,
    resolutionLabel: String = "",
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
) {
    val thumbShape = remember { ContinuousRoundedCornerShape(12.dp) }
    Box(
        modifier = modifier
            .clip(thumbShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A)),
                )
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.Movie,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.36f),
            modifier = Modifier
                .size(28.dp)
                .align(Alignment.Center),
        )
        if (!uri.isNullOrBlank()) {
            if (thumbnailContent != null) {
                thumbnailContent(uri, Modifier.fillMaxSize())
            } else {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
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
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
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
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = formatDurationMs(durationMs),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (progressFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter)
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(Color.White),
                )
            }
        }
    }
}

@Composable
private fun PermissionGuideContent(
    onRequestPermission: () -> Unit,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
) {
    val colors = LiquidPlayerTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = topPadding, bottom = bottomPadding),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassCard(
            spec = LiquidGlassSpecs.Card,
            contentPadding = PaddingValues(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = colors.primary,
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
                )
                Spacer(modifier = Modifier.height(18.dp))
                LiquidCapsuleButton(
                    text = liquidText("授予视频读取权限", "Grant Video Access"),
                    onClick = onRequestPermission,
                    emphasized = true,
                )
            }
        }
    }
}

@Composable
private fun LibraryLoadingContent(topPadding: androidx.compose.ui.unit.Dp) {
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
    topPadding: androidx.compose.ui.unit.Dp,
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
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            LiquidCapsuleButton(
                text = actionLabel,
                icon = Icons.Rounded.Refresh,
                onClick = onAction,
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
    val tint = if (danger) colors.error else colors.textPrimary
    val rowShape = ContinuousRoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .liquidPressHighlight(interactionSource, rowShape)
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
    val tint = if (allSelected) colors.primary else colors.textPrimary
    Row(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(ContinuousRoundedCornerShape(50))
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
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
internal fun LiquidSelectionActionBar(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = ContinuousRoundedCornerShape(24.dp),
                backdrop = backdrop,
                spec = LiquidGlassSpecs.ClearLiquidBar,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun VideoSelectionActionBar(
    inPlaylistDetail: Boolean,
    backdrop: Backdrop,
    onPlaylistAction: () -> Unit,
    onMoveToVault: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LiquidPlayerTheme.colors
    LiquidSelectionActionBar(
        backdrop = backdrop,
        modifier = modifier,
    ) {
        SelectionActionBarItem(
            icon = if (inPlaylistDetail) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.PlaylistAdd,
            label = if (inPlaylistDetail) {
                liquidText("移出片单", "Remove")
            } else {
                liquidText("加入片单", "Playlist")
            },
            onClick = onPlaylistAction,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarItem(
            icon = Icons.Rounded.EnhancedEncryption,
            label = liquidText("保险箱", "Vault"),
            onClick = onMoveToVault,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarItem(
            icon = Icons.Rounded.Share,
            label = liquidText("分享", "Share"),
            onClick = onShare,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarItem(
            icon = Icons.Rounded.DeleteOutline,
            label = liquidText("删除", "Delete"),
            tint = colors.error,
            onClick = onDelete,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun SelectionActionBarItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LiquidPlayerTheme.colors.textPrimary,
) {
    Column(
        modifier = modifier
            .clip(ContinuousRoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun openAddToPlaylistSheet(
    modalHost: com.github.wangbo96.liquidplayer.design.components.LiquidModalHostState,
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
    modalHost: com.github.wangbo96.liquidplayer.design.components.LiquidModalHostState,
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
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            LiquidCapsuleButton(
                text = "关闭",
                onClick = dismiss,
                emphasized = true,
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
