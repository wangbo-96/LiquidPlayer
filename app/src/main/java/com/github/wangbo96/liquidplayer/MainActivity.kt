package com.github.wangbo96.liquidplayer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.github.wangbo96.liquidplayer.data.media.MediaFileOperationResult
import com.github.wangbo96.liquidplayer.data.media.VideoItem
import com.github.wangbo96.liquidplayer.data.media.VideoLibraryRepository
import com.github.wangbo96.liquidplayer.data.prefs.PlayerPreferences
import com.github.wangbo96.liquidplayer.design.components.LiquidAlertResult
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LiquidProgressState
import com.github.wangbo96.liquidplayer.design.components.LiquidToastDuration
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidToastHostState
import com.github.wangbo96.liquidplayer.design.model.formatFileSize
import com.github.wangbo96.liquidplayer.design.model.FolderViewMode
import com.github.wangbo96.liquidplayer.design.model.MainTab
import com.github.wangbo96.liquidplayer.design.model.VaultVideoUi
import com.github.wangbo96.liquidplayer.design.model.VideoItemUi
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.screen.DlnaCastCallbacks
import com.github.wangbo96.liquidplayer.design.screen.DlnaCastSheet
import com.github.wangbo96.liquidplayer.design.screen.MainShellScreen
import com.github.wangbo96.liquidplayer.design.screen.PrivateVaultCallbacks
import com.github.wangbo96.liquidplayer.design.screen.PrivateVaultScreen
import com.github.wangbo96.liquidplayer.design.screen.PrivateVaultUiState
import com.github.wangbo96.liquidplayer.design.screen.SettingsCallbacks
import com.github.wangbo96.liquidplayer.design.screen.SettingsScreen
import com.github.wangbo96.liquidplayer.design.screen.VaultScreenMode
import com.github.wangbo96.liquidplayer.design.screen.VideoLibraryCallbacks
import com.github.wangbo96.liquidplayer.design.screen.VideoLibraryScreen
import com.github.wangbo96.liquidplayer.design.screen.VideoLibraryUiState
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.ui.PlayerLaunchContract
import com.github.wangbo96.liquidplayer.ui.toAppSettingsUi
import com.github.wangbo96.liquidplayer.ui.toDataDarkMode
import com.github.wangbo96.liquidplayer.ui.toDataDecoderPreference
import com.github.wangbo96.liquidplayer.ui.toDataFolderMode
import com.github.wangbo96.liquidplayer.ui.toDataGlassTier
import com.github.wangbo96.liquidplayer.ui.toDataResumePolicy
import com.github.wangbo96.liquidplayer.ui.toDataScreenshotFormat
import com.github.wangbo96.liquidplayer.ui.toDataScreenshotNaming
import com.github.wangbo96.liquidplayer.ui.toDataSortBy
import com.github.wangbo96.liquidplayer.ui.toDataSortOrder
import com.github.wangbo96.liquidplayer.ui.toDataViewMode
import com.github.wangbo96.liquidplayer.ui.toPlaybackQueueItem
import com.github.wangbo96.liquidplayer.ui.toUiDarkMode
import com.github.wangbo96.liquidplayer.ui.toUiDecoderMode
import com.github.wangbo96.liquidplayer.ui.toUiDlnaCastState
import com.github.wangbo96.liquidplayer.ui.toUiFolderItem
import com.github.wangbo96.liquidplayer.ui.toUiFolderMode
import com.github.wangbo96.liquidplayer.ui.toUiGlassTier
import com.github.wangbo96.liquidplayer.ui.toUiPlaylist
import com.github.wangbo96.liquidplayer.ui.toUiRecentPlay
import com.github.wangbo96.liquidplayer.ui.toUiSortDirection
import com.github.wangbo96.liquidplayer.ui.toUiSortField
import com.github.wangbo96.liquidplayer.ui.toUiVaultFolder
import com.github.wangbo96.liquidplayer.ui.toUiVaultVideo
import com.github.wangbo96.liquidplayer.ui.toUiVideoItem
import com.github.wangbo96.liquidplayer.ui.toUiViewMode
import com.github.wangbo96.liquidplayer.update.AppUpdateInfo
import com.github.wangbo96.liquidplayer.update.AppUpdater
import com.github.wangbo96.liquidplayer.update.UpdateCheckResult
import com.github.wangbo96.liquidplayer.update.UpdateVerificationException
import com.github.wangbo96.liquidplayer.vault.BiometricAuthResult
import com.github.wangbo96.liquidplayer.vault.BiometricAvailability
import com.github.wangbo96.liquidplayer.vault.VaultCryptoStorage
import com.github.wangbo96.liquidplayer.vault.VaultFolderTreeHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Liquid Player 主界面 Activity（继承 FragmentActivity 以支持 BiometricPrompt 指纹/面容解锁）：
 * - 负责串联双页签主壳（【视频】+【设置】）、后台伴音迷你浮条、私密保险箱与媒体库 DLNA 投屏；
 * - 完整处理 Android 7-15 存储权限与分区存储删改授权；
 * - 强制执行隐私红线：进入私密保险箱全流程挂载 `FLAG_SECURE`，退出后及时恢复。
 */
class MainActivity : FragmentActivity() {

    private lateinit var container: AppContainer

    private val hasStoragePermissionState = mutableStateOf(false)
    private val isPartialPermissionState = mutableStateOf(false)
    private val isScanningState = mutableStateOf(false)
    private val isCheckingUpdateState = mutableStateOf(false)
    private var hasAutoCheckedUpdateThisSession = false
    private var pendingInstallApkFile: File? = null

    private val unknownSourcesSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val apkFile = pendingInstallApkFile
        pendingInstallApkFile = null
        if (apkFile == null || !apkFile.isFile) {
            return@registerForActivityResult
        }
        if (AppUpdater.canInstallPackages(this)) {
            launchSystemApkInstaller(apkFile)
        } else {
            onToastRequested?.invoke("未授予“安装未知应用”权限，已取消安装")
        }
    }

    // 分区存储系统确认弹窗（删除/重命名/移入保险箱后删除公开原文件）的回调上下文
    private var pendingDeleteMediaKeys: List<String> = emptyList()
    private var pendingRenameRequest: Pair<VideoItem, String>? = null
    private var pendingResultToastMessage: String? = null
    private var onToastRequested: ((String) -> Unit)? = null
    private var onVaultImportRequested: ((List<Uri>) -> Unit)? = null

    private val videoPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        updatePermissionFlags()
        if (hasStoragePermissionState.value) {
            triggerLibraryRefresh()
            if (isPartialPermissionState.value) {
                onToastRequested?.invoke(getString(R.string.permission_partial_banner))
            }
        } else {
            onToastRequested?.invoke("未授予视频读取权限，可在系统设置中开启")
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 通知权限由系统媒体通知按需使用，拒绝时仍可后台播音 */ }

    private val wallpaperPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val savedPath = copyWallpaperToSandbox(uri)
            if (savedPath != null) {
                container.preferencesRepository.setCustomWallpaperUri(savedPath)
                onToastRequested?.invoke("已更新自定义液态玻璃壁纸")
            } else {
                onToastRequested?.invoke("读取所选壁纸失败")
            }
        }
    }

    private val vaultVideoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onVaultImportRequested?.invoke(uris)
        }
    }

    private val scopedStorageSenderLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val deleteKeys = pendingDeleteMediaKeys
        val renameTask = pendingRenameRequest
        val successMsg = pendingResultToastMessage
        pendingDeleteMediaKeys = emptyList()
        pendingRenameRequest = null
        pendingResultToastMessage = null

        if (result.resultCode != Activity.RESULT_OK) {
            onToastRequested?.invoke("已取消系统文件操作")
            return@registerForActivityResult
        }

        lifecycleScope.launch {
            if (deleteKeys.isNotEmpty()) {
                container.videoLibraryRepository.purgeDeletedMediaCache(deleteKeys)
                triggerLibraryRefresh()
                onToastRequested?.invoke(successMsg ?: "已清理选中视频")
            } else if (renameTask != null) {
                val (video, newName) = renameTask
                when (val retry = container.videoLibraryRepository.renameVideo(video, newName)) {
                    is MediaFileOperationResult.Success -> {
                        onToastRequested?.invoke("重命名成功")
                        triggerLibraryRefresh()
                    }
                    is MediaFileOperationResult.Failure -> onToastRequested?.invoke(retry.reason)
                    is MediaFileOperationResult.RequiresUserConfirmation -> {
                        onToastRequested?.invoke("系统仍未授予该文件修改权限")
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = LiquidApplication.containerOf(this)
        updatePermissionFlags()

        setContent {
            LiquidMainRoot()
        }
    }

    override fun onResume() {
        super.onResume()
        val previouslyGranted = hasStoragePermissionState.value
        updatePermissionFlags()
        if (hasStoragePermissionState.value) {
            // 首次进入、从设置授权返回或从播放页返回时刷新本地媒体库
            triggerLibraryRefresh(silent = previouslyGranted)
        }
    }

    @Composable
    private fun LiquidMainRoot() {
        val coroutineScope = rememberCoroutineScope()
        val prefs by container.preferencesRepository.preferencesFlow.collectAsState(
            initial = PlayerPreferences()
        )

        // 启动或变更时保持 DataStore 与 VaultAuthManager 生物识别开关一致
        LaunchedEffect(prefs.vaultBiometricEnabled) {
            container.syncBiometricFlagToVaultAuth(prefs.vaultBiometricEnabled)
        }

        val modalHostState = rememberLiquidModalHostState()
        val toastHostState = rememberLiquidToastHostState()

        DisposableEffect(toastHostState) {
            onToastRequested = { msg ->
                toastHostState.enqueue(msg, LiquidToastDuration.Short)
            }
            onDispose {
                onToastRequested = null
            }
        }

        val searchQueryFlow = remember { MutableStateFlow("") }
        val searchQuery by searchQueryFlow.collectAsState()
        var isSearchActive by remember { mutableStateOf(false) }

        var currentTab by remember { mutableStateOf(MainTab.Video) }
        var sectionTab by remember { mutableStateOf(VideoSectionTab.AllVideos) }
        var currentFolderPath by remember { mutableStateOf<String?>(null) }
        var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }

        // 订阅视频库、播放历史、片单、保险箱、后台伴音与 DLNA 状态
        val allVideoItems by remember {
            container.videoLibraryRepository.observeAllVideos(
                preferencesFlow = container.preferencesRepository.preferencesFlow,
                searchQueryFlow = searchQueryFlow,
            )
        }.collectAsState(initial = emptyList())

        val recentHistory by remember {
            container.videoLibraryRepository.observeRecentPlays(limit = 20)
        }.collectAsState(initial = emptyList())

        val playlistSummaries by remember {
            container.videoLibraryRepository.observePlaylists()
        }.collectAsState(initial = emptyList())

        val selectedPlaylistVideosRaw by remember(selectedPlaylistId) {
            val id = selectedPlaylistId
            if (id != null) {
                container.videoLibraryRepository.observePlaylistVideos(id)
            } else {
                flowOf(emptyList())
            }
        }.collectAsState(initial = emptyList())

        val vaultEntities by remember {
            container.database.vaultVideoDao().observeAll()
        }.collectAsState(initial = emptyList())

        val vaultFolderEntities by remember {
            container.database.vaultFolderDao().observeAll()
        }.collectAsState(initial = emptyList())

        val backgroundPlayback by container.playerSessionStore.backgroundState.collectAsState()
        val dlnaSession by container.dlnaCastManager.sessionState.collectAsState()

        // 私密视频保险箱页面状态
        var isVaultVisible by remember { mutableStateOf(false) }
        var vaultMode by remember { mutableStateOf(VaultScreenMode.VerifyPin) }
        var vaultErrorMessage by remember { mutableStateOf<String?>(null) }
        var isVaultBusy by remember { mutableStateOf(false) }
        var isVaultPinChecking by remember { mutableStateOf(false) }
        var vaultBusyMessage by remember { mutableStateOf<String?>(null) }
        var hasVaultPin by remember { mutableStateOf(container.vaultAuthManager.isPinSet()) }
        var pendingMoveToVaultAfterPin by remember { mutableStateOf<VideoItem?>(null) }
        var currentVaultFolderId by remember { mutableStateOf<String?>(null) }
        var pendingVaultImportFolderId by remember { mutableStateOf<String?>(null) }

        // 首页 DLNA 投屏抽屉状态
        var dlnaTargetVideo by remember { mutableStateOf<VideoItem?>(null) }

        // 隐私红线：私密保险箱处于任何阶段（设 PIN / 解锁 / 列表 / 改 PIN）均强制开启 FLAG_SECURE
        DisposableEffect(isVaultVisible) {
            applyWindowSecureFlag(isVaultVisible)
            onDispose {
                if (!isVaultVisible) {
                    applyWindowSecureFlag(false)
                }
            }
        }

        // 将本地视频加密移入保险箱的统一执行逻辑
        fun executeMoveVideoToVault(item: VideoItem) {
            coroutineScope.launch {
                isVaultBusy = true
                vaultBusyMessage = "正在流式加密移入保险箱…"
                try {
                    val result = container.vaultCryptoStorage.importVideoToVault(
                        contentUri = Uri.parse(item.contentUri),
                        displayName = item.displayName,
                        originalRelativePath = item.relativePath,
                        durationMs = item.durationMs,
                        originalFilePath = item.filePath,
                        mimeType = item.mimeType,
                        width = item.width,
                        height = item.height,
                    )
                    when {
                        result.sourceDeleted -> {
                            container.videoLibraryRepository.purgeDeletedMediaCache(listOf(item.mediaKey))
                            triggerLibraryRefresh(silent = true)
                            toastHostState.enqueue("已加密移入私密保险箱")
                        }
                        result.pendingDeleteUri != null -> {
                            val sender = container.vaultCryptoStorage.createDeleteRequestIntentSender(
                                listOf(result.pendingDeleteUri)
                            )
                            if (sender != null) {
                                pendingDeleteMediaKeys = listOf(item.mediaKey)
                                pendingResultToastMessage = "已加密移入保险箱并移除公开原文件"
                                scopedStorageSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            } else {
                                toastHostState.enqueue("已加密存入保险箱，请手动清理原公开文件")
                            }
                        }
                        result.recoverableIntentSender != null -> {
                            pendingDeleteMediaKeys = listOf(item.mediaKey)
                            pendingResultToastMessage = "已加密移入保险箱并移除公开原文件"
                            scopedStorageSenderLauncher.launch(
                                IntentSenderRequest.Builder(result.recoverableIntentSender).build()
                            )
                        }
                        else -> {
                            toastHostState.enqueue("已加密存入私密保险箱")
                        }
                    }
                } catch (error: Exception) {
                    toastHostState.enqueue("移入保险箱失败：${error.message ?: "未知错误"}")
                } finally {
                    isVaultBusy = false
                    vaultBusyMessage = null
                }
            }
        }

        // 绑定从系统文件选择器批量导入视频至保险箱的回调（自动导入用户点击 + 所在的当前保险箱文件夹）
        DisposableEffect(Unit) {
            onVaultImportRequested = { uris ->
                val targetFolderId = pendingVaultImportFolderId
                pendingVaultImportFolderId = null
                coroutineScope.launch {
                    isVaultBusy = true
                    vaultBusyMessage = "正在流式加密 ${uris.size} 个视频…"
                    try {
                        val requests = uris.map { uri ->
                            val displayName = queryUriDisplayName(uri)
                            VaultCryptoStorage.ImportVideoRequest(
                                contentUri = uri,
                                displayName = displayName,
                                originalRelativePath = "Movies/LiquidPlayer",
                                durationMs = 0L,
                                targetFolderId = targetFolderId,
                            )
                        }
                        val batch = container.vaultCryptoStorage.importVideosToVault(requests)
                        val importedCount = batch.importedEntities.size
                        if (batch.pendingDeleteUris.isNotEmpty()) {
                            val sender = container.vaultCryptoStorage.createDeleteRequestIntentSender(
                                batch.pendingDeleteUris
                            )
                            if (sender != null) {
                                pendingDeleteMediaKeys = batch.pendingDeleteUris.map { it.toString() }
                                pendingResultToastMessage = "已加密导入 $importedCount 个视频并移除原文件"
                                scopedStorageSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            }
                        } else if (batch.recoverableIntentSenders.isNotEmpty()) {
                            pendingDeleteMediaKeys = uris.map { it.toString() }
                            pendingResultToastMessage = "已加密导入 $importedCount 个视频并移除原文件"
                            scopedStorageSenderLauncher.launch(
                                IntentSenderRequest.Builder(batch.recoverableIntentSenders.first()).build()
                            )
                        }
                        triggerLibraryRefresh(silent = true)
                        toastHostState.enqueue("成功加密导入 $importedCount 个视频")
                    } catch (error: Exception) {
                        toastHostState.enqueue("批量导入失败：${error.message ?: "未知错误"}")
                    } finally {
                        isVaultBusy = false
                        vaultBusyMessage = null
                    }
                }
            }
            onDispose {
                onVaultImportRequested = null
            }
        }

        fun promptBiometricUnlock() {
            if (!prefs.vaultBiometricEnabled || !container.vaultAuthManager.canPromptBiometric()) {
                return
            }
            container.vaultAuthManager.authenticateWithBiometric(
                activity = this@MainActivity,
                title = getString(R.string.vault_biometric_title),
                subtitle = getString(R.string.vault_biometric_subtitle),
                negativeButtonText = getString(R.string.vault_biometric_fallback),
            ) { result ->
                when (result) {
                    is BiometricAuthResult.Success -> {
                        vaultErrorMessage = null
                        vaultMode = VaultScreenMode.Unlocked
                        pendingMoveToVaultAfterPin?.let { pending ->
                            pendingMoveToVaultAfterPin = null
                            executeMoveVideoToVault(pending)
                        }
                    }
                    is BiometricAuthResult.FallbackToPin -> {
                        if (!result.reason.isNullOrBlank()) {
                            vaultErrorMessage = result.reason
                        }
                    }
                    is BiometricAuthResult.Cancelled -> Unit
                    is BiometricAuthResult.Error -> {
                        vaultErrorMessage = result.message
                    }
                }
            }
        }

        fun openPrivateVault(openForChangePin: Boolean = false) {
            // 先同步挂载防截屏标记，确保保险箱首帧渲染前即已受 FLAG_SECURE 保护
            applyWindowSecureFlag(true)
            vaultErrorMessage = null
            currentVaultFolderId = null
            pendingVaultImportFolderId = null
            val pinExists = container.vaultAuthManager.isPinSet()
            hasVaultPin = pinExists
            vaultMode = when {
                !pinExists -> VaultScreenMode.SetupPin
                openForChangePin -> VaultScreenMode.ChangePin
                else -> VaultScreenMode.VerifyPin
            }
            isVaultVisible = true
            if (vaultMode == VaultScreenMode.VerifyPin && prefs.vaultBiometricEnabled) {
                promptBiometricUnlock()
            }
        }

        fun closePrivateVault() {
            isVaultVisible = false
            vaultErrorMessage = null
            pendingMoveToVaultAfterPin = null
            currentVaultFolderId = null
            pendingVaultImportFolderId = null
            applyWindowSecureFlag(false)
        }

        // 数据层 -> UI 模型映射
        val videoByKey = remember(allVideoItems) { allVideoItems.associateBy { it.mediaKey } }
        val uiVideos = remember(allVideoItems) { allVideoItems.map { it.toUiVideoItem() } }
        val uiVideoByKey = remember(uiVideos) { uiVideos.associateBy { it.mediaKey } }

        val uiFolderViewMode = prefs.folderDisplayMode.toUiFolderMode()
        val activeTreeLevel = remember(allVideoItems, uiFolderViewMode, currentFolderPath) {
            if (uiFolderViewMode == FolderViewMode.Tree) {
                VideoLibraryRepository.buildDirectoryTree(
                    videos = allVideoItems,
                    currentTreePath = currentFolderPath.orEmpty(),
                )
            } else {
                null
            }
        }

        val uiFolders = remember(allVideoItems, uiFolderViewMode, activeTreeLevel) {
            if (uiFolderViewMode == FolderViewMode.Tree) {
                activeTreeLevel?.childFolders?.map { it.toUiFolderItem(isTreeChild = true) }.orEmpty()
            } else {
                VideoLibraryRepository.buildFlatFolders(allVideoItems).map { it.toUiFolderItem() }
            }
        }

        val currentFolderVideos = remember(allVideoItems, uiFolderViewMode, currentFolderPath, activeTreeLevel) {
            val activePath = currentFolderPath ?: return@remember emptyList()
            if (uiFolderViewMode == FolderViewMode.Tree) {
                activeTreeLevel?.directVideos?.map { it.toUiVideoItem() }.orEmpty()
            } else {
                val normalized = VideoLibraryRepository.normalizeFolderPath(activePath)
                allVideoItems
                    .filter { VideoLibraryRepository.normalizeFolderPath(it.folderPath) == normalized }
                    .map { it.toUiVideoItem() }
            }
        }

        val folderBreadcrumbs = remember(activeTreeLevel, uiFolderViewMode, currentFolderPath) {
            if (uiFolderViewMode == FolderViewMode.Tree && currentFolderPath != null) {
                // VideoLibraryScreen 已内置“根目录”胶囊，此处去掉首位 Root 节点避免重复
                activeTreeLevel?.breadcrumbs?.drop(1)?.map { it.treePath to it.label }.orEmpty()
            } else {
                emptyList()
            }
        }

        val currentFolderName = remember(currentFolderPath, uiFolderViewMode) {
            val path = currentFolderPath ?: return@remember null
            path.substringAfterLast('/').ifBlank { path }
        }

        val uiPlaylists = remember(playlistSummaries) { playlistSummaries.map { it.toUiPlaylist() } }
        val selectedPlaylist = remember(uiPlaylists, selectedPlaylistId) {
            uiPlaylists.firstOrNull { it.id == selectedPlaylistId }
        }
        val selectedPlaylistVideos = remember(selectedPlaylistVideosRaw) {
            selectedPlaylistVideosRaw.map { it.toUiVideoItem() }
        }

        val uiRecentPlays = remember(recentHistory, uiVideoByKey) {
            recentHistory.map { history ->
                history.toUiRecentPlay(uiVideoByKey[history.mediaKey])
            }
        }

        val effectiveVaultFolderId = remember(vaultFolderEntities, currentVaultFolderId) {
            VaultFolderTreeHelper.resolveEffectiveFolderId(vaultFolderEntities, currentVaultFolderId)
        }
        LaunchedEffect(effectiveVaultFolderId, currentVaultFolderId) {
            if (currentVaultFolderId != null && effectiveVaultFolderId == null) {
                currentVaultFolderId = null
            }
        }

        val vaultFolderMetrics = remember(vaultFolderEntities, vaultEntities) {
            VaultFolderTreeHelper.buildFolderMetrics(vaultFolderEntities, vaultEntities)
        }

        val vaultBreadcrumbEntities = remember(vaultFolderEntities, effectiveVaultFolderId) {
            VaultFolderTreeHelper.buildBreadcrumbs(vaultFolderEntities, effectiveVaultFolderId)
        }
        val currentVaultFolderEntity = vaultBreadcrumbEntities.lastOrNull()
        val vaultBreadcrumbsUi = remember(vaultBreadcrumbEntities) {
            vaultBreadcrumbEntities.map { it.folderId to it.name }
        }

        val uiCurrentVaultFolders = remember(vaultFolderEntities, effectiveVaultFolderId, vaultFolderMetrics) {
            VaultFolderTreeHelper.listDirectChildFolders(vaultFolderEntities, effectiveVaultFolderId)
                .map { folder ->
                    folder.toUiVaultFolder(
                        metrics = vaultFolderMetrics[folder.folderId],
                        storage = container.vaultCryptoStorage,
                    )
                }
        }

        val uiAllVaultFolders = remember(vaultFolderEntities, vaultFolderMetrics) {
            VaultFolderTreeHelper.buildIndentedFolderOptions(vaultFolderEntities)
                .map { option ->
                    option.folder.toUiVaultFolder(
                        metrics = vaultFolderMetrics[option.folder.folderId],
                        storage = container.vaultCryptoStorage,
                        depth = option.depth,
                    )
                }
        }

        val uiCurrentVaultVideos = remember(vaultFolderEntities, vaultEntities, effectiveVaultFolderId) {
            VaultFolderTreeHelper.listDirectVideos(
                folders = vaultFolderEntities,
                videos = vaultEntities,
                currentFolderId = effectiveVaultFolderId,
            ).map { it.toUiVaultVideo(container.vaultCryptoStorage) }
        }

        val biometricAvailable = remember {
            container.vaultAuthManager.checkBiometricAvailability() == BiometricAvailability.AVAILABLE
        }

        // 启动时清理旧更新缓存，并按 24 小时节流执行一次静默自动检查更新
        LaunchedEffect(Unit) {
            withContext(Dispatchers.IO) {
                AppUpdater.cleanupOldApks(this@MainActivity)
            }
        }

        val isCheckingUpdate = isCheckingUpdateState.value

        suspend fun installDownloadedApk(apkFile: File) {
            if (!AppUpdater.canInstallPackages(this@MainActivity)) {
                val result = modalHostState.showAlert(
                    title = "需要安装权限",
                    message = "为了完成应用内自动更新，请前往系统设置开启“允许安装来自此来源的应用”。",
                    confirmLabel = "去设置",
                    dismissLabel = "取消",
                )
                if (result != LiquidAlertResult.Confirmed) {
                    return
                }
                pendingInstallApkFile = apkFile
                runCatching {
                    unknownSourcesSettingsLauncher.launch(
                        AppUpdater.createUnknownSourcesSettingsIntent(this@MainActivity)
                    )
                }.onFailure {
                    pendingInstallApkFile = null
                    toastHostState.enqueue("无法打开系统安装权限设置页")
                }
                return
            }
            launchSystemApkInstaller(apkFile)
        }

        suspend fun promptAndInstallUpdate(info: AppUpdateInfo) {
            val detailBuilder = StringBuilder()
            if (info.apkSize > 0L) {
                detailBuilder.append("安装包大小：${formatFileSize(info.apkSize)}\n\n")
            }
            detailBuilder.append(info.releaseNotes.ifBlank { "发现新版本，建议立即更新以获取最新功能与体验优化。" })

            val action = modalHostState.showAlert(
                title = "发现新版本 v${info.versionName}",
                message = detailBuilder.toString(),
                confirmLabel = "立即更新",
                dismissLabel = "稍后再说",
                neutralLabel = "忽略此版本",
            )
            when (action) {
                LiquidAlertResult.Neutral -> {
                    container.preferencesRepository.setIgnoredUpdateVersionCode(info.versionCode)
                    toastHostState.enqueue("已忽略版本 v${info.versionName}")
                    return
                }
                LiquidAlertResult.Confirmed -> {
                    container.preferencesRepository.setIgnoredUpdateVersionCode(0)
                }
                else -> return
            }

            val userCancelled = AtomicBoolean(false)
            var downloadJob: Job? = null
            var downloadedFile: File? = null
            var downloadError: Exception? = null

            try {
                modalHostState.withProgress(
                    initialState = LiquidProgressState(
                        title = "正在下载更新 v${info.versionName}",
                        message = "正在连接下载服务器…",
                        progress = null,
                        cancellable = true,
                        cancelLabel = "取消",
                    ),
                    onCancel = {
                        userCancelled.set(true)
                        downloadJob?.cancel()
                    },
                ) { updateProgress ->
                    downloadJob = coroutineScope.launch {
                        try {
                            downloadedFile = AppUpdater.downloadAndVerifyApk(
                                context = this@MainActivity,
                                info = info,
                            ) { progress ->
                                if (userCancelled.get()) return@downloadAndVerifyApk
                                val text = if (progress.totalBytes > 0L) {
                                    val percent = ((progress.downloadedBytes * 100L) / progress.totalBytes)
                                        .toInt()
                                        .coerceIn(0, 100)
                                    if (percent >= 100) {
                                        "正在校验安装包 SHA-256 指纹…"
                                    } else {
                                        "${formatFileSize(progress.downloadedBytes)} / ${formatFileSize(progress.totalBytes)} ($percent%)"
                                    }
                                } else {
                                    "已下载 ${formatFileSize(progress.downloadedBytes)}"
                                }
                                val fraction = if (progress.totalBytes > 0L) {
                                    (progress.downloadedBytes.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    null
                                }
                                updateProgress(
                                    LiquidProgressState(
                                        title = "正在下载更新 v${info.versionName}",
                                        message = text,
                                        progress = fraction,
                                        cancellable = true,
                                        cancelLabel = "取消",
                                    )
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            downloadError = e
                        }
                    }
                    downloadJob?.join()
                }
            } catch (_: CancellationException) {
                return
            }

            if (userCancelled.get()) {
                toastHostState.enqueue("已取消下载更新")
                return
            }

            val err = downloadError
            if (err != null) {
                val msg = if (err is UpdateVerificationException) {
                    "安装包校验失败，可能已损坏或被篡改"
                } else {
                    "下载更新失败：${err.message ?: "请检查网络连接"}"
                }
                toastHostState.enqueue(msg)
                return
            }

            val readyApk = downloadedFile ?: return
            installDownloadedApk(readyApk)
        }

        fun runUpdateCheck(manual: Boolean) {
            if (isCheckingUpdateState.value) {
                if (manual) {
                    toastHostState.enqueue("正在检查更新，请稍候…")
                }
                return
            }
            coroutineScope.launch {
                isCheckingUpdateState.value = true
                try {
                    val result = AppUpdater.checkForUpdate()
                    container.preferencesRepository.setLastUpdateCheckTimeMs(System.currentTimeMillis())
                    when (result) {
                        is UpdateCheckResult.UpToDate -> {
                            if (manual) {
                                toastHostState.enqueue("当前已是最新版本 (v${BuildConfig.VERSION_NAME})")
                            }
                        }
                        is UpdateCheckResult.NewVersion -> {
                            val currentPrefs = container.preferencesRepository.getCurrentPreferences()
                            val isIgnored = !manual &&
                                currentPrefs.ignoredUpdateVersionCode == result.info.versionCode
                            if (!isIgnored) {
                                promptAndInstallUpdate(result.info)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (manual) {
                        toastHostState.enqueue("检查更新失败：${e.message ?: "请检查网络连接"}")
                    }
                } finally {
                    isCheckingUpdateState.value = false
                }
            }
        }

        // 启动时静默自动检查一次（读取真实 DataStore 偏好，避免初始默认值误触发）
        LaunchedEffect(Unit) {
            if (hasAutoCheckedUpdateThisSession) return@LaunchedEffect
            hasAutoCheckedUpdateThisSession = true
            val currentPrefs = container.preferencesRepository.getCurrentPreferences()
            if (AppUpdater.shouldAutoCheck(currentPrefs.autoCheckUpdate, currentPrefs.lastUpdateCheckTimeMs)) {
                runUpdateCheck(manual = false)
            }
        }

        val settingsUi = remember(prefs, hasVaultPin, biometricAvailable, isCheckingUpdate) {
            prefs.toAppSettingsUi(
                context = this@MainActivity,
                hasVaultPin = hasVaultPin,
                biometricAvailable = biometricAvailable,
                isCheckingUpdate = isCheckingUpdate,
            )
        }

        val libraryUiState = VideoLibraryUiState(
            sectionTab = sectionTab,
            viewMode = prefs.videoViewMode.toUiViewMode(),
            folderViewMode = uiFolderViewMode,
            sortField = prefs.sortBy.toUiSortField(),
            sortDirection = prefs.sortOrder.toUiSortDirection(),
            searchQuery = searchQuery,
            isSearchActive = isSearchActive,
            isLoading = isScanningState.value,
            hasStoragePermission = hasStoragePermissionState.value,
            hideVaultEntrance = prefs.hideVaultEntry,
            recentPlays = uiRecentPlays,
            recentSectionExpanded = prefs.showRecentSection,
            videos = uiVideos,
            folders = uiFolders,
            currentFolderPath = currentFolderPath,
            currentFolderName = currentFolderName,
            folderBreadcrumbs = folderBreadcrumbs,
            currentFolderVideos = currentFolderVideos,
            playlists = uiPlaylists,
            selectedPlaylist = selectedPlaylist,
            selectedPlaylistVideos = selectedPlaylistVideos,
        )

        // 统一处理返回键层级：私密保险箱 -> DLNA 投屏 -> 设置页切回视频列表 -> 片单详情 -> 文件夹上级 -> 搜索栏
        BackHandler(
            enabled = isVaultVisible ||
                dlnaTargetVideo != null ||
                currentTab != MainTab.Video ||
                selectedPlaylistId != null ||
                currentFolderPath != null ||
                isSearchActive
        ) {
            when {
                isVaultVisible -> closePrivateVault()
                dlnaTargetVideo != null -> {
                    container.dlnaCastManager.stopScan()
                    dlnaTargetVideo = null
                }
                currentTab != MainTab.Video -> {
                    currentTab = MainTab.Video
                }
                selectedPlaylistId != null -> selectedPlaylistId = null
                currentFolderPath != null -> {
                    currentFolderPath = if (uiFolderViewMode == FolderViewMode.Tree) {
                        activeTreeLevel?.parentTreePath?.takeIf { it.isNotEmpty() }
                    } else {
                        null
                    }
                }
                isSearchActive -> {
                    isSearchActive = false
                    searchQueryFlow.value = ""
                }
            }
        }

        LiquidPlayerTheme(
            darkMode = prefs.darkMode.toUiDarkMode(),
            glassRenderTier = prefs.glassTier.toUiGlassTier(),
        ) {
            val isNight = LocalIsNight.current
            LaunchedEffect(isNight) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isNight
                controller.isAppearanceLightNavigationBars = !isNight
            }

            Box(modifier = Modifier.fillMaxSize()) {
                MainShellScreen(
                    currentTab = currentTab,
                    onTabSelect = { currentTab = it },
                    onTabReselect = { tab ->
                        if (tab == MainTab.Video) {
                            currentFolderPath = null
                            selectedPlaylistId = null
                        }
                    },
                    backgroundAudio = backgroundPlayback.toBackgroundAudioUi(),
                    onOpenBackgroundPlayer = {
                        startActivity(PlayerLaunchContract.createResumeBackgroundIntent(this@MainActivity))
                    },
                    onToggleBackgroundPlayPause = {
                        container.playerSessionStore.togglePlayPause()
                    },
                    onCloseBackgroundAudio = {
                        container.playerSessionStore.stopBackgroundPlaybackAndDismiss(this@MainActivity)
                    },
                    customWallpaperPath = prefs.customWallpaperUri.takeIf { it.isNotBlank() },
                    modalHostState = modalHostState,
                    toastHostState = toastHostState,
                    videoTab = {
                        VideoLibraryScreen(
                            state = libraryUiState,
                            callbacks = VideoLibraryCallbacks(
                                onSelectSection = { targetSection ->
                                    sectionTab = targetSection
                                    if (targetSection != VideoSectionTab.Folders) {
                                        currentFolderPath = null
                                    }
                                    if (targetSection != VideoSectionTab.Playlists) {
                                        selectedPlaylistId = null
                                    }
                                },
                                onChangeViewMode = { mode ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setVideoViewMode(mode.toDataViewMode())
                                    }
                                },
                                onChangeFolderViewMode = { mode ->
                                    currentFolderPath = null
                                    coroutineScope.launch {
                                        container.preferencesRepository.setFolderDisplayMode(mode.toDataFolderMode())
                                    }
                                },
                                onChangeSort = { field, direction ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setSort(
                                            sortBy = field.toDataSortBy(),
                                            sortOrder = direction.toDataSortOrder(),
                                        )
                                    }
                                },
                                onSearchActiveChange = { active ->
                                    isSearchActive = active
                                    if (!active) searchQueryFlow.value = ""
                                },
                                onSearchQueryChange = { query ->
                                    searchQueryFlow.value = query
                                },
                                onToggleRecentExpanded = {
                                    coroutineScope.launch {
                                        container.preferencesRepository.setShowRecentSection(!prefs.showRecentSection)
                                    }
                                },
                                onRefresh = {
                                    if (!hasStoragePermissionState.value) {
                                        requestVideoPermissions()
                                    } else {
                                        triggerLibraryRefresh(silent = false)
                                    }
                                },
                                onRequestStoragePermission = {
                                    requestVideoPermissions()
                                },
                                onOpenPrivateVault = {
                                    openPrivateVault(openForChangePin = false)
                                },
                                onPlayVideo = { video, queue ->
                                    val dataItem = videoByKey[video.mediaKey]
                                    if (dataItem != null && dataItem.videoCodec.isEmpty()) {
                                        lifecycleScope.launch {
                                            runCatching {
                                                container.videoLibraryRepository.extractMediaProperties(dataItem)
                                            }
                                        }
                                    }
                                    startActivity(
                                        PlayerLaunchContract.createPlayVideoIntent(
                                            context = this@MainActivity,
                                            targetVideo = video,
                                            queue = queue,
                                        )
                                    )
                                },
                                onPlayInBackgroundAudio = { video ->
                                    requestNotificationPermissionIfNeeded()
                                    val controller = container.playerSessionStore.getOrCreateController(
                                        context = this@MainActivity,
                                        initialDecoderMode = prefs.defaultDecoder.toUiDecoderMode(),
                                    )
                                    controller.playSingle(
                                        item = video.toPlaybackQueueItem(),
                                        startPositionMs = video.lastPositionMs,
                                        autoPlay = true,
                                    )
                                    container.playerSessionStore.enterBackgroundAudioMode(this@MainActivity)
                                    toastHostState.enqueue("已切换为后台伴音播放")
                                },
                                onCastVideo = { video ->
                                    val dataItem = videoByKey[video.mediaKey]
                                    if (dataItem != null) {
                                        dlnaTargetVideo = dataItem
                                        container.dlnaCastManager.startScan()
                                    } else {
                                        toastHostState.enqueue("未找到可投屏的本地视频记录")
                                    }
                                },
                                onRenameVideo = { video, newName ->
                                    val dataItem = videoByKey[video.mediaKey] ?: return@VideoLibraryCallbacks
                                    coroutineScope.launch {
                                        when (val result = container.videoLibraryRepository.renameVideo(dataItem, newName)) {
                                            is MediaFileOperationResult.Success -> {
                                                toastHostState.enqueue("重命名成功")
                                                triggerLibraryRefresh(silent = true)
                                            }
                                            is MediaFileOperationResult.RequiresUserConfirmation -> {
                                                pendingRenameRequest = dataItem to newName
                                                scopedStorageSenderLauncher.launch(
                                                    IntentSenderRequest.Builder(result.intentSender).build()
                                                )
                                            }
                                            is MediaFileOperationResult.Failure -> {
                                                toastHostState.enqueue(result.reason)
                                            }
                                        }
                                    }
                                },
                                onDeleteVideo = { video ->
                                    val dataItem = videoByKey[video.mediaKey] ?: return@VideoLibraryCallbacks
                                    coroutineScope.launch {
                                        when (val result = container.videoLibraryRepository.deleteVideos(listOf(dataItem))) {
                                            is MediaFileOperationResult.Success -> {
                                                toastHostState.enqueue("已删除视频")
                                                triggerLibraryRefresh(silent = true)
                                            }
                                            is MediaFileOperationResult.RequiresUserConfirmation -> {
                                                pendingDeleteMediaKeys = result.pendingMediaKeys
                                                pendingResultToastMessage = "已删除视频"
                                                scopedStorageSenderLauncher.launch(
                                                    IntentSenderRequest.Builder(result.intentSender).build()
                                                )
                                            }
                                            is MediaFileOperationResult.Failure -> {
                                                toastHostState.enqueue(result.reason)
                                            }
                                        }
                                    }
                                },
                                onShareVideo = { video ->
                                    val dataItem = videoByKey[video.mediaKey] ?: return@VideoLibraryCallbacks
                                    runCatching {
                                        val shareIntent = container.videoLibraryRepository.createShareIntent(
                                            video = dataItem,
                                            chooserTitle = getString(R.string.action_share),
                                        )
                                        startActivity(shareIntent)
                                    }.onFailure {
                                        toastHostState.enqueue("无法调起系统分享")
                                    }
                                },
                                onMoveToPrivateVault = { video ->
                                    val dataItem = videoByKey[video.mediaKey] ?: return@VideoLibraryCallbacks
                                    if (!container.vaultAuthManager.isPinSet()) {
                                        pendingMoveToVaultAfterPin = dataItem
                                        toastHostState.enqueue("请先设置 4 位私密保险箱 PIN 码")
                                        openPrivateVault(openForChangePin = false)
                                    } else {
                                        executeMoveVideoToVault(dataItem)
                                    }
                                },
                                onAddVideoToPlaylist = { video, playlistId ->
                                    val dataItem = videoByKey[video.mediaKey] ?: return@VideoLibraryCallbacks
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.addVideosToPlaylist(
                                            playlistId = playlistId,
                                            videos = listOf(dataItem),
                                        )
                                        toastHostState.enqueue("已加入片单")
                                    }
                                },
                                onRemoveVideoFromPlaylist = { playlistId, mediaKey ->
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.removeVideoFromPlaylist(playlistId, mediaKey)
                                        toastHostState.enqueue("已从片单移出")
                                    }
                                },
                                onOpenFolder = { folder ->
                                    currentFolderPath = folder.path
                                },
                                onNavigateFolderUp = {
                                    currentFolderPath = if (uiFolderViewMode == FolderViewMode.Tree) {
                                        activeTreeLevel?.parentTreePath?.takeIf { it.isNotEmpty() }
                                    } else {
                                        null
                                    }
                                },
                                onNavigateFolderBreadcrumb = { path ->
                                    currentFolderPath = path
                                },
                                onBlacklistFolder = { folder ->
                                    // 树状模式下 folder.path 为相对路径，映射回真实目录路径写入黑名单
                                    val resolvedPath = if (uiFolderViewMode == FolderViewMode.Tree) {
                                        allVideoItems.firstOrNull { item ->
                                            val treePath = VideoLibraryRepository.normalizeRelativeTreePath(
                                                item.relativePath,
                                                item.folderPath,
                                            )
                                            treePath.equals(folder.path, ignoreCase = true) ||
                                                treePath.startsWith("${folder.path}/", ignoreCase = true)
                                        }?.let { matched ->
                                            // 提取匹配视频到目标树目录层级的真实绝对前缀
                                            val normalizedFolder = VideoLibraryRepository.normalizeFolderPath(matched.folderPath)
                                            val idx = normalizedFolder.indexOf("/${folder.path}", ignoreCase = true)
                                            if (idx >= 0) {
                                                normalizedFolder.substring(0, idx + 1 + folder.path.length)
                                            } else {
                                                matched.folderPath
                                            }
                                        } ?: folder.path
                                    } else {
                                        folder.path
                                    }
                                    coroutineScope.launch {
                                        container.preferencesRepository.addBlacklistFolder(resolvedPath)
                                        if (currentFolderPath == folder.path) {
                                            currentFolderPath = null
                                        }
                                        toastHostState.enqueue("已将「${folder.name}」加入黑名单")
                                    }
                                },
                                onCreatePlaylist = { name ->
                                    coroutineScope.launch {
                                        runCatching {
                                            container.videoLibraryRepository.createPlaylist(name)
                                        }.onSuccess {
                                            toastHostState.enqueue("已创建片单「$name」")
                                        }.onFailure {
                                            toastHostState.enqueue(it.message ?: "创建片单失败")
                                        }
                                    }
                                },
                                onRenamePlaylist = { playlist, newName ->
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.renamePlaylist(playlist.id, newName)
                                        toastHostState.enqueue("片单已重命名")
                                    }
                                },
                                onDeletePlaylist = { playlist ->
                                    coroutineScope.launch {
                                        if (selectedPlaylistId == playlist.id) {
                                            selectedPlaylistId = null
                                        }
                                        container.videoLibraryRepository.deletePlaylist(playlist.id)
                                        toastHostState.enqueue("已删除片单")
                                    }
                                },
                                onOpenPlaylist = { playlist ->
                                    selectedPlaylistId = playlist.id
                                },
                                onClosePlaylist = {
                                    selectedPlaylistId = null
                                },
                            ),
                        )
                    },
                    settingsTab = {
                        SettingsScreen(
                            state = settingsUi,
                            callbacks = SettingsCallbacks(
                                onChangeDarkMode = { mode ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setDarkMode(mode.toDataDarkMode())
                                    }
                                },
                                onChangeGlassRenderTier = { tier ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setGlassTier(tier.toDataGlassTier())
                                    }
                                },
                                onToggleTextureViewGlassHud = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setPowerSaveSurfaceView(!enabled)
                                    }
                                },
                                onPickCustomWallpaper = {
                                    wallpaperPickerLauncher.launch(arrayOf("image/*"))
                                },
                                onClearCustomWallpaper = {
                                    coroutineScope.launch {
                                        container.preferencesRepository.setCustomWallpaperUri("")
                                        toastHostState.enqueue("已恢复默认日夜流光背景")
                                    }
                                },
                                onChangeDefaultDecoder = { mode ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setDefaultDecoder(mode.toDataDecoderPreference())
                                    }
                                },
                                onChangeResumeStrategy = { strategy ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setResumePolicy(strategy.toDataResumePolicy())
                                    }
                                },
                                onToggleAutoPip = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setAutoPipEnabled(enabled)
                                    }
                                },
                                onToggleAutoPlayNext = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setAutoPlayNext(enabled)
                                    }
                                },
                                onToggleRememberSpeed = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setRememberSpeed(enabled)
                                    }
                                },
                                onToggleRememberBrightness = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setRememberBrightness(enabled)
                                    }
                                },
                                onToggleRememberAspectRatio = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setRememberAspectRatio(enabled)
                                    }
                                },
                                onToggleRememberBackgroundPlay = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setRememberBackgroundPlay(enabled)
                                        container.preferencesRepository.setBackgroundPlayEnabled(enabled)
                                    }
                                },
                                onToggleShowTopBarClock = { show ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setShowTopBarClock(show)
                                    }
                                },
                                onToggleShowTopBarBattery = { show ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setShowTopBarBattery(show)
                                    }
                                },
                                onToggleShowRemainingTime = { show ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setShowRemainingTime(show)
                                    }
                                },
                                onChangeScreenshotNaming = { naming ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setScreenshotNamingMode(naming.toDataScreenshotNaming())
                                    }
                                },
                                onChangeScreenshotFormat = { format ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setScreenshotFormat(format.toDataScreenshotFormat())
                                    }
                                },
                                onToggleGestureBrightness = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures { it.copy(brightnessEnabled = enabled) }
                                    }
                                },
                                onToggleGestureVolume = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures { it.copy(volumeEnabled = enabled) }
                                    }
                                },
                                onToggleGestureSeek = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures { it.copy(horizontalSeekEnabled = enabled) }
                                    }
                                },
                                onToggleGestureDoubleTap = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures { it.copy(doubleTapPlayPauseEnabled = enabled) }
                                    }
                                },
                                onToggleDoubleTapSideSeek = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures { it.copy(doubleTapEdgeSeekEnabled = enabled) }
                                    }
                                },
                                onToggleGestureLongPress2x = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures { it.copy(longPress2xSpeedEnabled = enabled) }
                                    }
                                },
                                onToggleGesturePinchZoom = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures { it.copy(pinchZoomEnabled = enabled) }
                                    }
                                },
                                onChangeSeekStepSeconds = { seconds ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures { it.copy(seekStepSeconds = seconds) }
                                    }
                                },
                                onRemoveBlacklistedFolder = { path ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.removeBlacklistFolder(path)
                                    }
                                },
                                onRescanLibrary = {
                                    triggerLibraryRefresh(silent = false)
                                },
                                onToggleScanHiddenFiles = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setScanHiddenFiles(enabled)
                                        if (enabled) {
                                            promptAllFilesAccessIfNeeded()
                                        }
                                        triggerLibraryRefresh(silent = true)
                                    }
                                },
                                onToggleScanNoMedia = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setScanNoMediaFolders(enabled)
                                        if (enabled) {
                                            promptAllFilesAccessIfNeeded()
                                        }
                                        triggerLibraryRefresh(silent = true)
                                    }
                                },
                                onOpenVaultPinSettings = {
                                    openPrivateVault(openForChangePin = container.vaultAuthManager.isPinSet())
                                },
                                onToggleBiometricVault = { enabled ->
                                    coroutineScope.launch {
                                        container.setVaultBiometricEnabled(enabled)
                                    }
                                },
                                onToggleHideVaultEntrance = { hidden ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setHideVaultEntry(hidden)
                                        if (hidden) {
                                            toastHostState.enqueue(getString(R.string.vault_hidden_entry_hint))
                                        }
                                    }
                                },
                                onCheckForUpdate = {
                                    runUpdateCheck(manual = true)
                                },
                                onToggleAutoCheckUpdate = { enabled ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.setAutoCheckUpdate(enabled)
                                    }
                                },
                            ),
                        )
                    },
                )

                // 私密视频保险箱全屏液态玻璃页面（强制受 FLAG_SECURE 防截屏防偷窥保护）
                AnimatedVisibility(
                    visible = isVaultVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    PrivateVaultScreen(
                        state = PrivateVaultUiState(
                            mode = vaultMode,
                            biometricAvailable = biometricAvailable,
                            biometricEnabled = prefs.vaultBiometricEnabled,
                            showStorageNotice = !prefs.vaultStorageNoticeDismissed,
                            errorMessage = vaultErrorMessage,
                            isBusy = isVaultBusy || isVaultPinChecking,
                            busyMessage = vaultBusyMessage,
                            videos = uiCurrentVaultVideos,
                            currentFolderId = effectiveVaultFolderId,
                            currentFolderName = currentVaultFolderEntity?.name,
                            folderBreadcrumbs = vaultBreadcrumbsUi,
                            folders = uiCurrentVaultFolders,
                            allFolders = uiAllVaultFolders,
                            totalVaultVideoCount = vaultEntities.size,
                        ),
                        customWallpaperPath = prefs.customWallpaperUri.takeIf { it.isNotBlank() },
                        callbacks = PrivateVaultCallbacks(
                            onBackClick = { closePrivateVault() },
                            onSubmitSetupPin = { pin ->
                                if (isVaultPinChecking) return@PrivateVaultCallbacks
                                coroutineScope.launch {
                                    isVaultPinChecking = true
                                    try {
                                        val ok = withContext(Dispatchers.Default) {
                                            container.vaultAuthManager.setupPin(pin)
                                        }
                                        if (!isVaultVisible) return@launch
                                        if (ok) {
                                            hasVaultPin = true
                                            vaultErrorMessage = null
                                            vaultMode = VaultScreenMode.Unlocked
                                            toastHostState.enqueue("保险箱 PIN 码已设置")
                                            pendingMoveToVaultAfterPin?.let { pending ->
                                                pendingMoveToVaultAfterPin = null
                                                executeMoveVideoToVault(pending)
                                            }
                                        } else {
                                            vaultErrorMessage = "请输入 4 位纯数字 PIN 码"
                                        }
                                    } finally {
                                        isVaultPinChecking = false
                                    }
                                }
                            },
                            onSubmitVerifyPin = { pin ->
                                if (isVaultPinChecking) return@PrivateVaultCallbacks
                                coroutineScope.launch {
                                    isVaultPinChecking = true
                                    try {
                                        val matched = withContext(Dispatchers.Default) {
                                            container.vaultAuthManager.verifyPin(pin)
                                        }
                                        if (!isVaultVisible) return@launch
                                        if (matched) {
                                            vaultErrorMessage = null
                                            vaultMode = VaultScreenMode.Unlocked
                                            pendingMoveToVaultAfterPin?.let { pending ->
                                                pendingMoveToVaultAfterPin = null
                                                executeMoveVideoToVault(pending)
                                            }
                                        } else {
                                            vaultErrorMessage = getString(R.string.vault_pin_incorrect)
                                        }
                                    } finally {
                                        isVaultPinChecking = false
                                    }
                                }
                            },
                            onSubmitChangePin = { oldPin, newPin ->
                                if (isVaultPinChecking) return@PrivateVaultCallbacks
                                coroutineScope.launch {
                                    isVaultPinChecking = true
                                    try {
                                        val changed = withContext(Dispatchers.Default) {
                                            container.vaultAuthManager.changePin(oldPin, newPin)
                                        }
                                        if (!isVaultVisible) return@launch
                                        if (changed) {
                                            vaultErrorMessage = null
                                            vaultMode = VaultScreenMode.Unlocked
                                            toastHostState.enqueue("保险箱密码修改成功")
                                        } else {
                                            vaultErrorMessage = "原密码验证失败，请重新输入"
                                        }
                                    } finally {
                                        isVaultPinChecking = false
                                    }
                                }
                            },
                            onRequestBiometricUnlock = { promptBiometricUnlock() },
                            onRequestChangePinMode = {
                                vaultErrorMessage = null
                                vaultMode = VaultScreenMode.ChangePin
                            },
                            onDismissStorageNotice = {
                                coroutineScope.launch {
                                    container.preferencesRepository.setVaultStorageNoticeDismissed(true)
                                }
                            },
                            onAddVideosToVault = {
                                pendingVaultImportFolderId = effectiveVaultFolderId
                                vaultVideoPickerLauncher.launch(arrayOf("video/*"))
                            },
                            onPlayVaultVideo = { video: VaultVideoUi, queue: List<VaultVideoUi> ->
                                startActivity(
                                    PlayerLaunchContract.createPlayVaultVideoIntent(
                                        context = this@MainActivity,
                                        targetVideo = video,
                                        queue = queue,
                                    )
                                )
                            },
                            onExportSelectedToGallery = { selectedList ->
                                coroutineScope.launch {
                                    val idSet = selectedList.map { it.id }.toSet()
                                    val targets = vaultEntities.filter { it.vaultId in idSet }
                                    if (targets.isEmpty()) return@launch
                                    isVaultBusy = true
                                    vaultBusyMessage = "正在解密导回相册（${targets.size} 个）…"
                                    try {
                                        val exportResult = container.vaultCryptoStorage.exportVideosFromVault(targets)
                                        triggerLibraryRefresh(silent = true)
                                        val msg = if (exportResult.failedIds.isEmpty()) {
                                            "已解密导回 ${exportResult.exportedIds.size} 个视频至相册"
                                        } else {
                                            "已导出 ${exportResult.exportedIds.size} 个，失败 ${exportResult.failedIds.size} 个"
                                        }
                                        toastHostState.enqueue(msg)
                                    } catch (error: Exception) {
                                        toastHostState.enqueue("导出失败：${error.message ?: "未知错误"}")
                                    } finally {
                                        isVaultBusy = false
                                        vaultBusyMessage = null
                                    }
                                }
                            },
                            onDeleteSelectedVideos = { selectedList ->
                                coroutineScope.launch {
                                    val idSet = selectedList.map { it.id }.toSet()
                                    val targets = vaultEntities.filter { it.vaultId in idSet }
                                    if (targets.isEmpty()) return@launch
                                    isVaultBusy = true
                                    vaultBusyMessage = "正在彻底擦除密文…"
                                    try {
                                        val deletedCount = container.vaultCryptoStorage.deleteVaultVideos(targets)
                                        toastHostState.enqueue("已彻底删除 $deletedCount 个私密视频")
                                    } finally {
                                        isVaultBusy = false
                                        vaultBusyMessage = null
                                    }
                                }
                            },
                            onOpenFolder = { folder ->
                                currentVaultFolderId = folder.id
                            },
                            onNavigateFolderUp = {
                                currentVaultFolderId = currentVaultFolderEntity?.parentFolderId
                            },
                            onNavigateFolderBreadcrumb = { folderId ->
                                currentVaultFolderId = folderId
                            },
                            onCreateFolder = { name, parentId ->
                                coroutineScope.launch {
                                    runCatching {
                                        container.vaultCryptoStorage.createFolder(
                                            name = name,
                                            parentFolderId = parentId,
                                        )
                                    }.onSuccess { created ->
                                        toastHostState.enqueue("已创建文件夹「${created.name}」")
                                    }.onFailure { error ->
                                        toastHostState.enqueue(error.message ?: "创建文件夹失败")
                                    }
                                }
                            },
                            onCreateFolderAndMoveVideos = { name, parentId, videos ->
                                coroutineScope.launch {
                                    runCatching {
                                        val created = container.vaultCryptoStorage.createFolder(
                                            name = name,
                                            parentFolderId = parentId,
                                        )
                                        val movedCount = container.vaultCryptoStorage.moveVideosToFolder(
                                            vaultIds = videos.map { it.id },
                                            targetFolderId = created.folderId,
                                        )
                                        created.name to movedCount
                                    }.onSuccess { (folderName, movedCount) ->
                                        toastHostState.enqueue("已新建「$folderName」并移入 $movedCount 个视频")
                                    }.onFailure { error ->
                                        toastHostState.enqueue(error.message ?: "新建并移动失败")
                                    }
                                }
                            },
                            onRenameFolder = { folder, newName ->
                                coroutineScope.launch {
                                    runCatching {
                                        container.vaultCryptoStorage.renameFolder(
                                            folderId = folder.id,
                                            newName = newName,
                                        )
                                    }.onSuccess { updated ->
                                        toastHostState.enqueue("已重命名为「${updated.name}」")
                                    }.onFailure { error ->
                                        toastHostState.enqueue(error.message ?: "重命名文件夹失败")
                                    }
                                }
                            },
                            onMoveFolder = { folder, targetParentId ->
                                coroutineScope.launch {
                                    runCatching {
                                        container.vaultCryptoStorage.moveFolder(
                                            folderId = folder.id,
                                            targetParentId = targetParentId,
                                        )
                                    }.onSuccess {
                                        val destLabel = targetParentId?.let { id ->
                                            vaultFolderEntities.firstOrNull { it.folderId == id }?.name
                                        } ?: "保险箱根目录"
                                        toastHostState.enqueue("已将「${folder.name}」移至「$destLabel」")
                                    }.onFailure { error ->
                                        toastHostState.enqueue(error.message ?: "移动文件夹失败")
                                    }
                                }
                            },
                            onExportFolderToGallery = { folder ->
                                coroutineScope.launch {
                                    isVaultBusy = true
                                    vaultBusyMessage = "正在整理文件夹「${folder.name}」…"
                                    try {
                                        val targets = container.vaultCryptoStorage.getVideosInFolderTree(folder.id)
                                        if (targets.isEmpty()) {
                                            toastHostState.enqueue("该文件夹内暂无可导出的视频")
                                            return@launch
                                        }
                                        vaultBusyMessage = "正在解密导回相册（${targets.size} 个）…"
                                        val exportResult = container.vaultCryptoStorage.exportVideosFromVault(targets)
                                        triggerLibraryRefresh(silent = true)
                                        val msg = if (exportResult.failedIds.isEmpty()) {
                                            "已将「${folder.name}」中 ${exportResult.exportedIds.size} 个视频导回相册"
                                        } else {
                                            "已导出 ${exportResult.exportedIds.size} 个，失败 ${exportResult.failedIds.size} 个"
                                        }
                                        toastHostState.enqueue(msg)
                                    } catch (error: Exception) {
                                        toastHostState.enqueue("导出失败：${error.message ?: "未知错误"}")
                                    } finally {
                                        isVaultBusy = false
                                        vaultBusyMessage = null
                                    }
                                }
                            },
                            onDeleteFolderKeepVideos = { folder ->
                                coroutineScope.launch {
                                    runCatching {
                                        container.vaultCryptoStorage.deleteFolderKeepVideos(folder.id)
                                    }.onSuccess {
                                        if (currentVaultFolderId == folder.id) {
                                            currentVaultFolderId = folder.parentFolderId
                                        }
                                        val tip = if (folder.totalVideoCount > 0 || folder.directSubFolderCount > 0) {
                                            "已删除文件夹「${folder.name}」，内部内容已移回上级"
                                        } else {
                                            "已删除文件夹「${folder.name}」"
                                        }
                                        toastHostState.enqueue(tip)
                                    }.onFailure { error ->
                                        toastHostState.enqueue(error.message ?: "删除文件夹失败")
                                    }
                                }
                            },
                            onDeleteFolderWithContents = { folder ->
                                coroutineScope.launch {
                                    isVaultBusy = true
                                    vaultBusyMessage = "正在彻底擦除文件夹「${folder.name}」及加密视频…"
                                    try {
                                        val deletedCount = container.vaultCryptoStorage.deleteFolderWithContents(folder.id)
                                        if (currentVaultFolderId == folder.id) {
                                            currentVaultFolderId = folder.parentFolderId
                                        }
                                        toastHostState.enqueue("已彻底删除文件夹及 $deletedCount 个私密视频")
                                    } catch (error: Exception) {
                                        toastHostState.enqueue("删除失败：${error.message ?: "未知错误"}")
                                    } finally {
                                        isVaultBusy = false
                                        vaultBusyMessage = null
                                    }
                                }
                            },
                            onMoveVideosToFolder = { videos, targetFolderId ->
                                coroutineScope.launch {
                                    runCatching {
                                        container.vaultCryptoStorage.moveVideosToFolder(
                                            vaultIds = videos.map { it.id },
                                            targetFolderId = targetFolderId,
                                        )
                                    }.onSuccess { movedCount ->
                                        val destLabel = targetFolderId?.let { id ->
                                            vaultFolderEntities.firstOrNull { it.folderId == id }?.name
                                        } ?: "保险箱根目录"
                                        toastHostState.enqueue("已移动 $movedCount 个视频至「$destLabel」")
                                    }.onFailure { error ->
                                        toastHostState.enqueue(error.message ?: "移动视频失败")
                                    }
                                }
                            },
                            onClearError = { vaultErrorMessage = null },
                        ),
                    )
                }

                // 视频库入口呼出的 DLNA 无线投屏抽屉
                val activeDlnaTarget = dlnaTargetVideo
                if (activeDlnaTarget != null && !isVaultVisible) {
                    DlnaCastSheet(
                        state = dlnaSession.toUiDlnaCastState(),
                        callbacks = DlnaCastCallbacks(
                            onRescan = { container.dlnaCastManager.startScan() },
                            onConnectDevice = { deviceUi ->
                                val targetDevice = dlnaSession.discoveredDevices.firstOrNull { it.udn == deviceUi.udn }
                                    ?: return@DlnaCastCallbacks
                                coroutineScope.launch {
                                    val uri = Uri.parse(activeDlnaTarget.contentUri)
                                    val result = if (uri.scheme.equals("file", ignoreCase = true) && activeDlnaTarget.filePath.isNotBlank()) {
                                        container.dlnaCastManager.castFile(
                                            device = targetDevice,
                                            file = File(activeDlnaTarget.filePath),
                                            title = activeDlnaTarget.displayName,
                                            mimeType = activeDlnaTarget.mimeType,
                                            durationMs = activeDlnaTarget.durationMs,
                                            startPositionMs = activeDlnaTarget.lastPositionMs,
                                        )
                                    } else {
                                        container.dlnaCastManager.castVideo(
                                            device = targetDevice,
                                            uri = uri,
                                            title = activeDlnaTarget.displayName,
                                            mimeType = activeDlnaTarget.mimeType,
                                            fileSizeBytes = activeDlnaTarget.sizeBytes,
                                            durationMs = activeDlnaTarget.durationMs,
                                            startPositionMs = activeDlnaTarget.lastPositionMs,
                                        )
                                    }
                                    result.onFailure { err ->
                                        toastHostState.enqueue("投屏失败：${err.message ?: "请检查同一 Wi-Fi 连接"}")
                                    }
                                }
                            },
                            onDisconnect = {
                                coroutineScope.launch { container.dlnaCastManager.disconnect() }
                            },
                            onTogglePlayPause = {
                                coroutineScope.launch { container.dlnaCastManager.togglePlayPause() }
                            },
                            onSeekTo = { posMs ->
                                coroutineScope.launch { container.dlnaCastManager.seekTo(posMs) }
                            },
                            onSeekRelative = { deltaMs ->
                                coroutineScope.launch {
                                    val target = (dlnaSession.positionMs + deltaMs).coerceAtLeast(0L)
                                    container.dlnaCastManager.seekTo(target)
                                }
                            },
                            onVolumeChange = { vol ->
                                coroutineScope.launch { container.dlnaCastManager.setVolume(vol) }
                            },
                            onDismiss = {
                                container.dlnaCastManager.stopScan()
                                dlnaTargetVideo = null
                            },
                        ),
                    )
                }
            }
        }
    }

    private fun launchSystemApkInstaller(apkFile: File) {
        runCatching {
            val installIntent = AppUpdater.createInstallApkIntent(this, apkFile)
            startActivity(installIntent)
        }.onFailure { err ->
            onToastRequested?.invoke("调起系统安装器失败：${err.message ?: "未知错误"}")
        }
    }

    private fun applyWindowSecureFlag(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun updatePermissionFlags() {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val full = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_VIDEO,
                ) == PackageManager.PERMISSION_GRANTED
                val partial = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                ) == PackageManager.PERMISSION_GRANTED
                hasStoragePermissionState.value = full || partial
                isPartialPermissionState.value = !full && partial
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val full = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_VIDEO,
                ) == PackageManager.PERMISSION_GRANTED
                hasStoragePermissionState.value = full
                isPartialPermissionState.value = false
            }
            else -> {
                val read = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                ) == PackageManager.PERMISSION_GRANTED
                hasStoragePermissionState.value = read
                isPartialPermissionState.value = false
            }
        }
    }

    private fun requestVideoPermissions() {
        val permissions = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
            )
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
            )
        }
        videoPermissionLauncher.launch(permissions)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /**
     * Android 11+ 用户在设置中主动开启扫描隐藏文件或 `.nomedia` 目录时，
     * 引导授予可选全文件访问权限（未授予时 MediaStore 普通视频仍完全不受影响）。
     */
    private fun promptAllFilesAccessIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        if (Environment.isExternalStorageManager()) return
        onToastRequested?.invoke("扫描隐藏目录与 .nomedia 需授予“所有文件访问权限”")
        val appSpecific = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        runCatching {
            startActivity(appSpecific)
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    private fun triggerLibraryRefresh(silent: Boolean = true) {
        if (isScanningState.value) return
        lifecycleScope.launch {
            isScanningState.value = true
            try {
                val prefs = container.preferencesRepository.getCurrentPreferences()
                val count = container.videoLibraryRepository.refreshLibrary(
                    scanHiddenFiles = prefs.scanHiddenFiles,
                    scanNoMediaFolders = prefs.scanNoMediaFolders,
                )
                if (!silent) {
                    onToastRequested?.invoke("媒体库已刷新，共 $count 个视频")
                }
            } catch (error: Exception) {
                if (!silent) {
                    onToastRequested?.invoke("扫描失败：${error.message ?: "请检查存储权限"}")
                }
            } finally {
                isScanningState.value = false
            }
        }
    }

    private suspend fun copyWallpaperToSandbox(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(filesDir, "wallpaper").apply { mkdirs() }
            val target = File(dir, "custom_wallpaper_${System.currentTimeMillis()}.img")
            // 清理旧自定义壁纸避免占空间
            dir.listFiles()?.forEach { old ->
                if (old.isFile && old.name != target.name) {
                    old.delete()
                }
            }
            contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            target.absolutePath
        }.getOrNull()
    }

    private fun queryUriDisplayName(uri: Uri): String {
        val queried = runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
        return queried?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "vault_video_${System.currentTimeMillis()}.mp4"
    }
}
