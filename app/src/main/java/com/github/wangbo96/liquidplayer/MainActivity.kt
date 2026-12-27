package com.github.wangbo96.liquidplayer

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.github.wangbo96.liquidplayer.data.db.VaultVideoEntity
import com.github.wangbo96.liquidplayer.data.media.MediaFileOperationResult
import com.github.wangbo96.liquidplayer.data.media.VideoItem
import com.github.wangbo96.liquidplayer.data.media.VideoLibraryRepository
import com.github.wangbo96.liquidplayer.data.media.VideoMediaInspector
import com.github.wangbo96.liquidplayer.data.prefs.PlayerPreferences
import com.github.wangbo96.liquidplayer.design.components.LiquidAlertResult
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LiquidProgressState
import com.github.wangbo96.liquidplayer.design.components.LiquidToastDuration
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidToastHostState
import com.github.wangbo96.liquidplayer.design.model.BackgroundPlayBehavior
import com.github.wangbo96.liquidplayer.design.model.formatFileSize
import com.github.wangbo96.liquidplayer.design.model.MainTab
import com.github.wangbo96.liquidplayer.design.model.VaultVideoUi
import com.github.wangbo96.liquidplayer.design.model.VideoItemUi
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.screen.CoverPickerOverlay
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
import com.github.wangbo96.liquidplayer.ui.toDataBackgroundLeaveBehavior
import com.github.wangbo96.liquidplayer.ui.toDataDarkMode
import com.github.wangbo96.liquidplayer.ui.toDataDecoderPreference
import com.github.wangbo96.liquidplayer.ui.toDataDefaultVideoSection
import com.github.wangbo96.liquidplayer.ui.toDataGlassTier
import com.github.wangbo96.liquidplayer.ui.toDataResumePolicy
import com.github.wangbo96.liquidplayer.ui.toDataSortBy
import com.github.wangbo96.liquidplayer.ui.toDataSortOrder
import com.github.wangbo96.liquidplayer.ui.toDataVerticalSwipeAction
import com.github.wangbo96.liquidplayer.ui.toDataViewMode
import com.github.wangbo96.liquidplayer.ui.toPlaybackQueueItem
import com.github.wangbo96.liquidplayer.ui.toUiDarkMode
import com.github.wangbo96.liquidplayer.ui.toUiDecoderMode
import com.github.wangbo96.liquidplayer.ui.toUiDlnaCastState
import com.github.wangbo96.liquidplayer.ui.toUiFolderItem
import com.github.wangbo96.liquidplayer.ui.toUiGlassTier
import com.github.wangbo96.liquidplayer.ui.toUiPlaylist
import com.github.wangbo96.liquidplayer.ui.toUiRecentPlay
import com.github.wangbo96.liquidplayer.ui.toUiSortDirection
import com.github.wangbo96.liquidplayer.ui.toUiSortField
import com.github.wangbo96.liquidplayer.ui.toUiVaultFolder
import com.github.wangbo96.liquidplayer.ui.toUiVaultVideo
import com.github.wangbo96.liquidplayer.ui.toUiVideoItem
import com.github.wangbo96.liquidplayer.ui.toUiVideoSection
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
 * - 负责串联 iOS 26 分离式悬浮底栏主壳（【全部 / 文件夹 / 片单 / 设置】四槽液滴胶囊 + 独立搜索玻璃球）、
 *   后台伴音同心迷你浮条、私密保险箱与媒体库 DLNA 投屏；
 * - 完整处理 Android 7-15 存储权限与分区存储删改授权；
 * - 强制执行隐私红线：进入私密保险箱全流程挂载 `FLAG_SECURE`，退出后及时恢复。
 */
class MainActivity : FragmentActivity() {

    private lateinit var container: AppContainer

    private val hasStoragePermissionState = mutableStateOf(false)
    private val isPartialPermissionState = mutableStateOf(false)
    private val hasAllFilesAccessState = mutableStateOf(false)
    private val isScanningState = mutableStateOf(false)
    private val isCheckingUpdateState = mutableStateOf(false)
    private var hasAutoCheckedUpdateThisSession = false
    private var pendingInstallApkFile: File? = null

    // 主库与私密保险箱导航状态提升至 Activity 级保存，避免播放页返回时因重建丢失当前页面与目录
    private val currentTabState = mutableStateOf(MainTab.Video)
    private val isSearchActiveState = mutableStateOf(false)
    private val searchQueryFlow = MutableStateFlow("")
    private val currentFolderPathState = mutableStateOf<String?>(null)
    private val selectedPlaylistIdState = mutableStateOf<Long?>(null)
    private val isVaultVisibleState = mutableStateOf(false)
    private val vaultModeState = mutableStateOf(VaultScreenMode.VerifyPin)
    private val currentVaultFolderIdState = mutableStateOf<String?>(null)
    private val pendingVaultImportFolderIdState = mutableStateOf<String?>(null)
    private val pendingVaultImportUrisState = mutableStateOf<List<Uri>>(emptyList())
    private val vaultInstantCloseVersionState = mutableIntStateOf(0)

    // 保险箱内合法子跳转标记（播放私密视频 / SAF 导入 / 分区存储删除确认 / 全文件权限设置），
    // 防止因正常页内跳转触发 onUserLeaveHint/onStop 时误退出保险箱
    private var isLaunchingVaultChildFlow: Boolean = false
    private var hasPausedOrStoppedForVaultChildFlow: Boolean = false
    // 离开至后台退出保险箱时延后至下次前台首帧再摘除 FLAG_SECURE，避免多任务快照截到残留私密帧
    private var keepWindowSecureUntilResume: Boolean = false
    private var activeBiometricCanceller: (() -> Unit)? = null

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

    private val vaultVideoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        clearVaultChildFlowState()
        if (uris.isNotEmpty()) {
            pendingVaultImportUrisState.value = uris
        }
    }

    private val scopedStorageSenderLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        clearVaultChildFlowState()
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
        restoreNavigationState(savedInstanceState)
        if (isVaultVisibleState.value) {
            // 隐私红线：重建恢复保险箱时在首帧渲染前同步挂载 FLAG_SECURE，消除过渡空窗
            applyWindowSecureFlag(true)
        }
        updatePermissionFlags()

        setContent {
            LiquidMainRoot()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_CURRENT_TAB, currentTabState.value.name)
        outState.putBoolean(STATE_IS_SEARCH_ACTIVE, isSearchActiveState.value)
        outState.putString(STATE_SEARCH_QUERY, searchQueryFlow.value)
        outState.putString(STATE_CURRENT_FOLDER_PATH, currentFolderPathState.value)
        selectedPlaylistIdState.value?.let { outState.putLong(STATE_SELECTED_PLAYLIST_ID, it) }
        outState.putBoolean(STATE_IS_VAULT_VISIBLE, isVaultVisibleState.value)
        outState.putString(STATE_VAULT_MODE, vaultModeState.value.name)
        outState.putString(STATE_CURRENT_VAULT_FOLDER_ID, currentVaultFolderIdState.value)
        outState.putString(STATE_PENDING_VAULT_IMPORT_FOLDER_ID, pendingVaultImportFolderIdState.value)
    }

    private fun restoreNavigationState(savedInstanceState: Bundle?) {
        val forceExitVault = container.consumePendingExitVaultToMain()
        if (savedInstanceState == null) {
            currentTabState.value = MainTab.Video
            container.setVaultSessionUnlocked(false)
            return
        }
        isSearchActiveState.value = savedInstanceState.getBoolean(STATE_IS_SEARCH_ACTIVE, false)
        searchQueryFlow.value = savedInstanceState.getString(STATE_SEARCH_QUERY).orEmpty()
        currentFolderPathState.value = savedInstanceState.getString(STATE_CURRENT_FOLDER_PATH)
        selectedPlaylistIdState.value = if (savedInstanceState.containsKey(STATE_SELECTED_PLAYLIST_ID)) {
            savedInstanceState.getLong(STATE_SELECTED_PLAYLIST_ID)
        } else {
            null
        }
        val restoredTab = savedInstanceState.getString(STATE_CURRENT_TAB)?.let { raw ->
            runCatching { MainTab.valueOf(raw) }.getOrNull()
        } ?: MainTab.Video

        if (forceExitVault) {
            currentTabState.value = MainTab.Video
            isVaultVisibleState.value = false
            vaultModeState.value = VaultScreenMode.VerifyPin
            currentVaultFolderIdState.value = null
            pendingVaultImportFolderIdState.value = null
            container.setVaultSessionUnlocked(false)
            return
        }
        currentTabState.value = restoredTab

        val restoredVaultVisible = savedInstanceState.getBoolean(STATE_IS_VAULT_VISIBLE, false)
        if (!restoredVaultVisible) {
            isVaultVisibleState.value = false
            currentVaultFolderIdState.value = null
            pendingVaultImportFolderIdState.value = null
            container.setVaultSessionUnlocked(false)
            return
        }

        val savedMode = savedInstanceState.getString(STATE_VAULT_MODE)?.let { raw ->
            runCatching { VaultScreenMode.valueOf(raw) }.getOrNull()
        }
        val resolvedMode = resolveRestoredVaultMode(
            savedMode = savedMode,
            isPinSet = container.vaultAuthManager.isPinSet(),
            isSessionUnlockedInProcess = container.isVaultSessionUnlocked,
        )
        isVaultVisibleState.value = true
        vaultModeState.value = resolvedMode
        currentVaultFolderIdState.value = savedInstanceState.getString(STATE_CURRENT_VAULT_FOLDER_ID)
        pendingVaultImportFolderIdState.value = savedInstanceState.getString(STATE_PENDING_VAULT_IMPORT_FOLDER_ID)
        container.setVaultSessionUnlocked(resolvedMode == VaultScreenMode.Unlocked)
    }

    override fun onStart() {
        super.onStart()
        if (container.consumePendingExitVaultToMain()) {
            forceClosePrivateVaultToMain(keepSecureUntilResume = true)
        }
        // 从后台切回前台时：若播放页正处于自动画中画或自动后台伴音，尽早直达原播放页（并自动关闭画中画）
        if (container.playerSessionStore.consumeAutoResumePlayerOnMainForeground()) {
            startActivity(PlayerLaunchContract.createResumeBackgroundIntent(this))
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasPausedOrStoppedForVaultChildFlow) {
            clearVaultChildFlowState()
        }
        if (container.consumePendingExitVaultToMain()) {
            forceClosePrivateVaultToMain(keepSecureUntilResume = true)
        }
        if (keepWindowSecureUntilResume && !isVaultVisibleState.value) {
            window.decorView.post {
                if (!isDestroyed && !isFinishing && keepWindowSecureUntilResume && !isVaultVisibleState.value) {
                    keepWindowSecureUntilResume = false
                    applyWindowSecureFlag(false)
                }
            }
        }
        if (container.playerSessionStore.consumeAutoResumePlayerOnMainForeground()) {
            startActivity(PlayerLaunchContract.createResumeBackgroundIntent(this))
            return
        }
        val previouslyGranted = hasStoragePermissionState.value
        updatePermissionFlags()
        if (hasStoragePermissionState.value) {
            // 首次进入、从设置授权返回或从播放页返回时刷新本地媒体库
            triggerLibraryRefresh(silent = previouslyGranted)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (shouldExitVaultOnMainUserLeave(
                isVaultVisible = isVaultVisibleState.value,
                isChangingConfigurations = isChangingConfigurations,
                isFinishing = isFinishing,
                isLaunchingVaultChildFlow = isLaunchingVaultChildFlow,
            )
        ) {
            // 处于私密保险箱时触发返回桌面/切换多任务：立即退出保险箱，并暂留 FLAG_SECURE 保护离场快照
            forceClosePrivateVaultToMain(keepSecureUntilResume = true)
        }
    }

    override fun onPause() {
        super.onPause()
        if (isLaunchingVaultChildFlow) {
            hasPausedOrStoppedForVaultChildFlow = true
        }
        if (shouldExitVaultOnMainPause(
                isVaultVisible = isVaultVisibleState.value,
                isChangingConfigurations = isChangingConfigurations,
                isFinishing = isFinishing,
                isLaunchingVaultChildFlow = isLaunchingVaultChildFlow,
                isScreenInteractive = isScreenInteractive(),
            )
        ) {
            // 息屏锁屏不触发 onUserLeaveHint，在 onPause（早于 API 24-27 onSaveInstanceState）立即退出保险箱
            forceClosePrivateVaultToMain(keepSecureUntilResume = true)
        }
    }

    override fun onStop() {
        super.onStop()
        if (isLaunchingVaultChildFlow) {
            hasPausedOrStoppedForVaultChildFlow = true
        }
        if (shouldExitVaultOnMainStop(
                isVaultVisible = isVaultVisibleState.value,
                isChangingConfigurations = isChangingConfigurations,
                isFinishing = isFinishing,
                isLaunchingVaultChildFlow = isLaunchingVaultChildFlow,
            )
        ) {
            // 兜底部分手势导航跳过 onUserLeaveHint、来电切走或锁屏瞬态场景，确保进入后台前彻底退出保险箱
            forceClosePrivateVaultToMain(keepSecureUntilResume = true)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                // API 24-27 上 onSaveInstanceState 早于 onStop，补写持久化退出标记防止后台被杀后误恢复
                container.requestExitVaultToMain()
            }
        }
        if (!isChangingConfigurations) {
            container.playerSessionStore.onMainBackgroundedWhileInPip()
        }
    }

    override fun onDestroy() {
        cancelActiveBiometricPrompt()
        super.onDestroy()
    }

    @Composable
    private fun LiquidMainRoot() {
        val coroutineScope = rememberCoroutineScope()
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

        // 等待 DataStore 首帧偏好加载完成后再初始化主界面，避免默认模块与深浅色短暂错位闪烁
        val loadedPrefs by container.preferencesRepository.preferencesFlow.collectAsState(
            initial = null as PlayerPreferences?
        )
        val prefs = loadedPrefs ?: return

        // 启动或变更时保持 DataStore 与 VaultAuthManager 生物识别开关一致
        LaunchedEffect(prefs.vaultBiometricEnabled) {
            container.syncBiometricFlagToVaultAuth(prefs.vaultBiometricEnabled)
        }

        val searchQuery by searchQueryFlow.collectAsState()
        var isSearchActive by isSearchActiveState

        var currentTab by currentTabState
        var sectionTab by rememberSaveable {
            mutableStateOf(prefs.defaultVideoSection.toUiVideoSection())
        }
        var currentFolderPath by currentFolderPathState
        var selectedPlaylistId by selectedPlaylistIdState

        // 订阅视频库、播放历史、片单、保险箱、后台伴音与 DLNA 状态
        val allVideoItems by remember {
            container.videoLibraryRepository.observeAllVideos(
                preferencesFlow = container.preferencesRepository.preferencesFlow,
                searchQueryFlow = searchQueryFlow,
            )
        }.collectAsState(initial = emptyList())

        val recentHistory by remember {
            container.videoLibraryRepository.observeRecentPlays(limit = 100)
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

        val loadedVaultFolders by remember {
            container.database.vaultFolderDao().observeAll()
        }.collectAsState(initial = null)
        val vaultFoldersLoaded = loadedVaultFolders != null
        val vaultFolderEntities = loadedVaultFolders.orEmpty()

        val backgroundPlayback by container.playerSessionStore.backgroundState.collectAsState()
        val dlnaSession by container.dlnaCastManager.sessionState.collectAsState()

        // 私密视频保险箱页面状态（可见性、鉴权模式与所在目录由 Activity 持久化保存）
        var isVaultVisible by isVaultVisibleState
        var vaultMode by vaultModeState
        var vaultErrorMessage by remember { mutableStateOf<String?>(null) }
        var isVaultBusy by remember { mutableStateOf(false) }
        var isVaultPinChecking by remember { mutableStateOf(false) }
        var vaultBusyMessage by remember { mutableStateOf<String?>(null) }
        var hasVaultPin by remember { mutableStateOf(container.vaultAuthManager.isPinSet()) }
        var pendingMoveToVaultAfterPin by remember { mutableStateOf<VideoItem?>(null) }
        var currentVaultFolderId by currentVaultFolderIdState
        var pendingVaultImportFolderId by pendingVaultImportFolderIdState

        // 首页 DLNA 投屏抽屉、手动调整封面弹窗与多选模式状态
        var dlnaTargetVideo by remember { mutableStateOf<VideoItem?>(null) }
        var isVideoSelectionMode by remember { mutableStateOf(false) }

        var coverPickerTarget by remember { mutableStateOf<CoverPickerTarget?>(null) }
        var coverPickerDurationMs by remember { mutableLongStateOf(0L) }
        var coverPickerInitialPosMs by remember { mutableLongStateOf(0L) }
        var coverPickerPreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var coverPickerIsLoading by remember { mutableStateOf(false) }
        var coverPickerIsSaving by remember { mutableStateOf(false) }
        var coverPickerError by remember { mutableStateOf<String?>(null) }
        var coverPickerPreviewJob by remember { mutableStateOf<Job?>(null) }
        var coverPickerRequestSeq by remember { mutableLongStateOf(0L) }

        fun openCoverPicker(target: CoverPickerTarget) {
            coverPickerPreviewJob?.cancel()
            coverPickerPreviewJob = null
            coverPickerRequestSeq += 1L
            coverPickerTarget = target
            val knownDur = when (target) {
                is CoverPickerTarget.Library -> target.video.durationMs
                is CoverPickerTarget.Vault -> target.entity.durationMs
            }
            coverPickerDurationMs = knownDur
            coverPickerInitialPosMs = if (knownDur > 0L) {
                VideoMediaInspector.computePreviewFramePositionsMs(knownDur).firstOrNull() ?: 0L
            } else {
                0L
            }
            coverPickerPreviewBitmap = null
            coverPickerIsLoading = false
            coverPickerIsSaving = false
            coverPickerError = null
        }

        fun closeCoverPicker() {
            coverPickerPreviewJob?.cancel()
            coverPickerPreviewJob = null
            coverPickerRequestSeq += 1L
            coverPickerTarget = null
            coverPickerInitialPosMs = 0L
            coverPickerPreviewBitmap = null
            coverPickerIsLoading = false
            coverPickerIsSaving = false
            coverPickerError = null
        }

        fun requestCoverPreviewFrame(target: CoverPickerTarget, positionMs: Long) {
            coverPickerPreviewJob?.cancel()
            val seq = coverPickerRequestSeq + 1L
            coverPickerRequestSeq = seq
            coverPickerIsLoading = true
            coverPickerError = null
            coverPickerPreviewJob = coroutineScope.launch {
                val frame = try {
                    when (target) {
                        is CoverPickerTarget.Library -> container.videoLibraryRepository.previewCoverFrame(
                            video = target.video,
                            positionMs = positionMs,
                        )
                        is CoverPickerTarget.Vault -> container.vaultCryptoStorage.previewVaultCoverFrame(
                            entry = target.entity,
                            positionMs = positionMs,
                        )
                    }
                } catch (_: CancellationException) {
                    return@launch
                } catch (_: Throwable) {
                    null
                }
                if (seq != coverPickerRequestSeq || coverPickerTarget != target) {
                    return@launch
                }
                coverPickerIsLoading = false
                if (frame != null && frame.durationMs > 0L && coverPickerDurationMs <= 0L) {
                    coverPickerDurationMs = frame.durationMs
                    if (positionMs < 0L) {
                        coverPickerInitialPosMs = VideoMediaInspector
                            .computePreviewFramePositionsMs(frame.durationMs)
                            .firstOrNull() ?: 0L
                    }
                }
                val bmp = frame?.bitmap
                if (bmp != null) {
                    coverPickerPreviewBitmap = bmp.asImageBitmap()
                    coverPickerError = null
                } else {
                    coverPickerError = "无法解码该时间点画面，请尝试拖动到其他位置"
                }
            }
        }

        // 隐私红线：私密保险箱处于任何阶段（设 PIN / 解锁 / 列表 / 改 PIN）均强制开启 FLAG_SECURE
        DisposableEffect(isVaultVisible) {
            applyWindowSecureFlag(isVaultVisible)
            onDispose {
                if (!isVaultVisible) {
                    applyWindowSecureFlag(false)
                }
            }
        }

        // 从播放保险箱视频返回桌面后再打开应用时，同步清理残留的保险箱临时态与封面选帧弹窗
        val vaultInstantCloseVersion by vaultInstantCloseVersionState
        LaunchedEffect(vaultInstantCloseVersion) {
            if (vaultInstantCloseVersion > 0) {
                vaultErrorMessage = null
                pendingMoveToVaultAfterPin = null
                if (coverPickerTarget is CoverPickerTarget.Vault) {
                    closeCoverPicker()
                }
            }
        }

        // 参照 Arc Player LHf0：每次进入/解锁私密文件夹时扫描 .LiquidPlayer/.privateFolder/ 补录未登记视频，
        // 并在后台异步补抽移入阶段延后的缩略图与缺失元数据
        LaunchedEffect(isVaultVisible, vaultMode) {
            if (isVaultVisible && vaultMode == VaultScreenMode.Unlocked) {
                val recovered = runCatching {
                    container.vaultCryptoStorage.reconcileOrphanPrivateFiles()
                }.getOrDefault(0)
                if (recovered > 0) {
                    toastHostState.enqueue("已自动找回 $recovered 个未登记的隐藏视频")
                }
                lifecycleScope.launch(Dispatchers.IO) {
                    runCatching { container.vaultCryptoStorage.backfillMissingThumbnails() }
                }
            }
        }

        // 将单个或多个本地视频移入私密保险箱隐藏保存的统一执行逻辑（参照 Arc Player 直接 renameTo 瞬移，不阻塞在抽帧上）
        fun executeMoveVideosToVault(
            items: List<VideoItem>,
            targetFolderName: String? = null,
        ) {
            if (items.isEmpty()) return
            coroutineScope.launch {
                val userCancelled = AtomicBoolean(false)
                var moveJob: Job? = null
                val importedEntities = mutableListOf<VaultVideoEntity>()
                val movedOriginalPaths = mutableListOf<String>()
                val movedKeysToPurge = mutableListOf<String>()
                var completedCount = 0
                val pendingDeleteUris = mutableListOf<Uri>()
                val pendingDeleteKeys = mutableListOf<String>()
                val recoverableSenders = mutableListOf<android.content.IntentSender>()
                val recoverableKeys = mutableListOf<String>()
                var failedCount = 0
                var lastErrorMessage: String? = null

                // 整文件夹移入时自动复用或创建同名虚拟文件夹，保持隐藏视频分组清晰
                val cleanFolderName = targetFolderName?.trim()?.takeIf { it.isNotEmpty() }
                val resolvedTargetFolderId = if (cleanFolderName != null) {
                    runCatching {
                        val existing = vaultFolderEntities.firstOrNull {
                            it.parentFolderId == null && it.name.equals(cleanFolderName, ignoreCase = true)
                        }
                        existing?.folderId ?: container.vaultCryptoStorage.createFolder(
                            name = cleanFolderName,
                            parentFolderId = null,
                        ).folderId
                    }.getOrNull()
                } else {
                    null
                }

                suspend fun flushMoveSideEffects() {
                    if (importedEntities.isNotEmpty()) {
                        container.vaultCryptoStorage.persistImportedEntities(importedEntities)
                        val importedIds = importedEntities.map { it.vaultId }
                        lifecycleScope.launch(Dispatchers.IO) {
                            runCatching { container.vaultCryptoStorage.backfillMissingThumbnails(importedIds) }
                        }
                    }
                    if (movedOriginalPaths.isNotEmpty()) {
                        container.vaultCryptoStorage.notifyMediaScannerPaths(movedOriginalPaths)
                    }
                    if (movedKeysToPurge.isNotEmpty()) {
                        container.videoLibraryRepository.purgeDeletedMediaCache(movedKeysToPurge)
                        triggerLibraryRefresh(silent = true)
                    }
                }

                suspend fun runBatchMove(updateProgress: (LiquidProgressState) -> Unit) {
                    items.forEachIndexed { index, item ->
                        if (userCancelled.get()) return@forEachIndexed
                        if (items.size > 1) {
                            updateProgress(
                                LiquidProgressState(
                                    title = "正在移入私密保险箱",
                                    message = "正在处理 ${index + 1} / ${items.size}：${item.displayName}",
                                    progress = index.toFloat() / items.size.toFloat(),
                                    cancellable = true,
                                    cancelLabel = "停止",
                                )
                            )
                        }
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
                                targetFolderId = resolvedTargetFolderId,
                                existingCoverPath = item.customCoverPath,
                                deferThumbnail = true,
                                persistToDb = false,
                                notifyScanner = false,
                            )
                            importedEntities.add(result.entity)
                            if (result.sourceDeleted && item.filePath.isNotBlank()) {
                                movedOriginalPaths.add(item.filePath)
                            }
                            when {
                                result.sourceDeleted -> {
                                    movedKeysToPurge.add(item.mediaKey)
                                    completedCount++
                                }
                                result.pendingDeleteUri != null -> {
                                    pendingDeleteUris.add(result.pendingDeleteUri)
                                    pendingDeleteKeys.add(item.mediaKey)
                                }
                                result.recoverableIntentSender != null -> {
                                    recoverableSenders.add(result.recoverableIntentSender)
                                    recoverableKeys.add(item.mediaKey)
                                }
                                else -> completedCount++
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            failedCount++
                            lastErrorMessage = error.message
                        }
                    }
                }

                isVaultBusy = true
                vaultBusyMessage = if (items.size == 1) {
                    "正在移入私密保险箱…"
                } else {
                    "正在移入 ${items.size} 个视频…"
                }
                try {
                    if (items.size > 1) {
                        modalHostState.withProgress(
                            initialState = LiquidProgressState(
                                title = "正在移入私密保险箱",
                                message = "正在准备 ${items.size} 个视频…",
                                progress = 0f,
                                cancellable = true,
                                cancelLabel = "停止",
                            ),
                            onCancel = {
                                userCancelled.set(true)
                                moveJob?.cancel()
                            },
                        ) { updateProgress ->
                            moveJob = coroutineScope.launch {
                                runBatchMove(updateProgress)
                            }
                            moveJob?.join()
                        }
                    } else {
                        runBatchMove {}
                    }

                    flushMoveSideEffects()

                    when {
                        pendingDeleteUris.isNotEmpty() -> {
                            val sender = container.vaultCryptoStorage.createDeleteRequestIntentSender(
                                pendingDeleteUris
                            )
                            if (sender != null) {
                                pendingDeleteMediaKeys = pendingDeleteKeys
                                val totalCount = completedCount + pendingDeleteKeys.size
                                pendingResultToastMessage = if (totalCount == 1) {
                                    "已移入保险箱并移除公开原文件"
                                } else {
                                    "已移入 $totalCount 个视频并移除原文件"
                                }
                                launchScopedStorageSender(sender)
                            } else {
                                toastHostState.enqueue("已移入保险箱，请手动清理原公开文件")
                            }
                        }
                        recoverableSenders.isNotEmpty() -> {
                            pendingDeleteMediaKeys = recoverableKeys
                            pendingResultToastMessage = "已移入保险箱并移除公开原文件"
                            launchScopedStorageSender(recoverableSenders.first())
                        }
                        failedCount > 0 && completedCount == 0 -> {
                            toastHostState.enqueue("移入保险箱失败：${lastErrorMessage ?: "未知错误"}")
                        }
                        failedCount > 0 -> {
                            toastHostState.enqueue("已移入 $completedCount 个视频，失败 $failedCount 个")
                        }
                        userCancelled.get() -> {
                            toastHostState.enqueue("已停止移入，已完成 $completedCount 个视频")
                        }
                        completedCount == 1 && items.size == 1 -> {
                            toastHostState.enqueue("已移入私密保险箱")
                        }
                        completedCount > 0 -> {
                            toastHostState.enqueue("已移入 $completedCount 个视频至私密保险箱")
                        }
                    }
                } catch (_: CancellationException) {
                    flushMoveSideEffects()
                    if (completedCount > 0) {
                        toastHostState.enqueue("已停止移入，已完成 $completedCount 个视频")
                    }
                } finally {
                    isVaultBusy = false
                    vaultBusyMessage = null
                }
            }
        }

        fun executeMoveVideoToVault(item: VideoItem) {
            executeMoveVideosToVault(listOf(item))
        }

        // 批量移入前统一检查 Android 11+ 所有文件访问权限，避免逐个重复弹窗
        fun requestMoveVideosToVaultWithPermissionCheck(
            items: List<VideoItem>,
            targetFolderName: String? = null,
        ) {
            if (items.isEmpty()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasAllFilesAccessState.value) {
                coroutineScope.launch {
                    val choice = modalHostState.showAlert(
                        title = "需要所有文件访问权限",
                        message = "授予后，视频将直接移至 .LiquidPlayer/.privateFolder/ 隐藏目录（毫秒级瞬移，卸载应用不丢失）。暂不授权则会拷贝到应用目录（卸载会丢失）。",
                        confirmLabel = "去授权",
                        neutralLabel = "暂不授权，继续移入",
                        dismissLabel = "取消",
                    )
                    when (choice) {
                        LiquidAlertResult.Confirmed -> promptAllFilesAccessForPrivateFolder()
                        LiquidAlertResult.Neutral -> executeMoveVideosToVault(items, targetFolderName)
                        else -> Unit
                    }
                }
            } else {
                executeMoveVideosToVault(items, targetFolderName)
            }
        }

        // 消费从系统文件选择器返回的批量导入请求（状态缓存可抵御“不保留活动”下的 Activity 重建）
        val pendingVaultImportUris = pendingVaultImportUrisState.value
        LaunchedEffect(pendingVaultImportUris) {
            if (pendingVaultImportUris.isEmpty()) return@LaunchedEffect
            val uris = pendingVaultImportUris
            pendingVaultImportUrisState.value = emptyList()
            val targetFolderId = pendingVaultImportFolderId
            pendingVaultImportFolderId = null
            coroutineScope.launch {
                isVaultBusy = true
                vaultBusyMessage = "正在移入 ${uris.size} 个视频…"
                try {
                    val requests = uris.map { uri ->
                        val displayName = queryUriDisplayName(uri)
                        val (origRelPath, origFilePath) = resolveImportOriginalLocation(uri)
                        VaultCryptoStorage.ImportVideoRequest(
                            contentUri = uri,
                            displayName = displayName,
                            originalRelativePath = origRelPath,
                            originalFilePath = origFilePath,
                            durationMs = 0L,
                            targetFolderId = targetFolderId,
                        )
                    }
                    val batch = container.vaultCryptoStorage.importVideosToVault(requests)
                    val importedCount = batch.importedEntities.size
                    val importedIds = batch.importedEntities.map { it.vaultId }
                    if (importedIds.isNotEmpty()) {
                        lifecycleScope.launch(Dispatchers.IO) {
                            runCatching { container.vaultCryptoStorage.backfillMissingThumbnails(importedIds) }
                        }
                    }
                    if (batch.pendingDeleteUris.isNotEmpty()) {
                        val sender = container.vaultCryptoStorage.createDeleteRequestIntentSender(
                            batch.pendingDeleteUris
                        )
                        if (sender != null) {
                            pendingDeleteMediaKeys = batch.pendingDeleteUris.map { it.toString() }
                            pendingResultToastMessage = "已移入 $importedCount 个视频并移除原文件"
                            launchScopedStorageSender(sender)
                        }
                    } else if (batch.recoverableIntentSenders.isNotEmpty()) {
                        pendingDeleteMediaKeys = uris.map { it.toString() }
                        pendingResultToastMessage = "已移入 $importedCount 个视频并移除原文件"
                        launchScopedStorageSender(batch.recoverableIntentSenders.first())
                    }
                    triggerLibraryRefresh(silent = true)
                    toastHostState.enqueue("成功移入 $importedCount 个视频")
                } catch (error: Exception) {
                    toastHostState.enqueue("批量导入失败：${error.message ?: "未知错误"}")
                } finally {
                    isVaultBusy = false
                    vaultBusyMessage = null
                }
            }
        }

        fun promptBiometricUnlock() {
            if (!prefs.vaultBiometricEnabled || !container.vaultAuthManager.canPromptBiometric()) {
                return
            }
            cancelActiveBiometricPrompt()
            activeBiometricCanceller = container.vaultAuthManager.authenticateWithBiometric(
                activity = this@MainActivity,
                title = getString(R.string.vault_biometric_title),
                subtitle = getString(R.string.vault_biometric_subtitle),
                negativeButtonText = getString(R.string.vault_biometric_fallback),
            ) { result ->
                activeBiometricCanceller = null
                if (!isVaultVisibleState.value) {
                    return@authenticateWithBiometric
                }
                when (result) {
                    is BiometricAuthResult.Success -> {
                        vaultErrorMessage = null
                        container.setVaultSessionUnlocked(true)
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

        fun openPrivateVault(
            openForPinSettings: Boolean = false,
            openForRemovePin: Boolean = false,
        ) {
            // 先同步挂载防截屏标记，确保保险箱首帧渲染前即已受 FLAG_SECURE 保护
            applyWindowSecureFlag(true)
            clearVaultChildFlowState()
            vaultErrorMessage = null
            currentVaultFolderId = null
            pendingVaultImportFolderId = null
            val pinExists = container.vaultAuthManager.isPinSet()
            hasVaultPin = pinExists
            vaultMode = when {
                openForRemovePin && pinExists -> VaultScreenMode.RemovePin
                openForPinSettings && !pinExists -> VaultScreenMode.SetupPin
                openForPinSettings && pinExists -> VaultScreenMode.ChangePin
                !pinExists -> VaultScreenMode.Unlocked
                else -> VaultScreenMode.VerifyPin
            }
            container.setVaultSessionUnlocked(vaultMode == VaultScreenMode.Unlocked)
            isVaultVisible = true
            if (vaultMode == VaultScreenMode.VerifyPin && prefs.vaultBiometricEnabled) {
                promptBiometricUnlock()
            }
        }

        fun closePrivateVault() {
            cancelActiveBiometricPrompt()
            clearVaultChildFlowState()
            keepWindowSecureUntilResume = false
            isVaultVisible = false
            container.setVaultSessionUnlocked(false)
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

        val uiFolders = remember(allVideoItems) {
            VideoLibraryRepository.buildFlatFolders(allVideoItems).map { it.toUiFolderItem() }
        }

        val currentFolderVideos = remember(allVideoItems, currentFolderPath) {
            val activePath = currentFolderPath ?: return@remember emptyList()
            val normalized = VideoLibraryRepository.normalizeFolderPath(activePath)
            allVideoItems
                .filter { VideoLibraryRepository.normalizeFolderPath(it.folderPath) == normalized }
                .map { it.toUiVideoItem() }
        }

        val currentFolderName = remember(currentFolderPath) {
            val path = currentFolderPath ?: return@remember null
            path.substringAfterLast('/').ifBlank { path }
        }

        val uiPlaylists = remember(playlistSummaries, allVideoItems) {
            val coverByContentUri = allVideoItems
                .filter { it.hasCustomCover }
                .associate { it.contentUri to it.effectiveThumbnailUri }
            playlistSummaries.map { row ->
                val base = row.toUiPlaylist()
                val overriddenCover = base.coverVideoUri?.let { coverByContentUri[it] }
                if (overriddenCover != null) base.copy(coverVideoUri = overriddenCover) else base
            }
        }
        val selectedPlaylist = remember(uiPlaylists, selectedPlaylistId) {
            uiPlaylists.firstOrNull { it.id == selectedPlaylistId }
        }
        val selectedPlaylistVideos = remember(selectedPlaylistVideosRaw) {
            selectedPlaylistVideosRaw.map { it.toUiVideoItem() }
        }

        val uiRecentPlays = remember(recentHistory, uiVideoByKey, prefs.blacklistFolders) {
            val persistedReadUris = container.videoLibraryRepository.getPersistedReadUris()
            VideoLibraryRepository.filterRecentPlaysForDisplay(
                histories = recentHistory,
                visibleMediaKeys = uiVideoByKey.keys,
                blacklistFolders = prefs.blacklistFolders,
                persistedReadUris = persistedReadUris,
                limit = 20,
            ).map { history ->
                history.toUiRecentPlay(uiVideoByKey[history.mediaKey])
            }
        }

        val effectiveVaultFolderId = remember(vaultFoldersLoaded, vaultFolderEntities, currentVaultFolderId) {
            if (!vaultFoldersLoaded) {
                // 等待 Room 首帧真实数据到达前先保留恢复出的目录 ID，避免重建首帧误清回根目录
                currentVaultFolderId
            } else {
                VaultFolderTreeHelper.resolveEffectiveFolderId(vaultFolderEntities, currentVaultFolderId)
            }
        }
        LaunchedEffect(vaultFoldersLoaded, effectiveVaultFolderId, currentVaultFolderId) {
            if (vaultFoldersLoaded && currentVaultFolderId != null && effectiveVaultFolderId == null) {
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

        val uiCurrentVaultVideos = remember(vaultFoldersLoaded, vaultFolderEntities, vaultEntities, effectiveVaultFolderId) {
            val directVideos = if (!vaultFoldersLoaded) {
                // 文件夹列表未就绪前仅精确匹配当前目录，防止子目录视频短暂闪入根目录
                vaultEntities.filter { it.folderId == effectiveVaultFolderId }
            } else {
                VaultFolderTreeHelper.listDirectVideos(
                    folders = vaultFolderEntities,
                    videos = vaultEntities,
                    currentFolderId = effectiveVaultFolderId,
                )
            }
            directVideos.map { it.toUiVaultVideo(container.vaultCryptoStorage) }
        }

        val biometricAvailable = remember {
            container.vaultAuthManager.checkBiometricAvailability() == BiometricAvailability.AVAILABLE
        }

        // 启动时清理旧更新缓存及历史遗留的失效外部临时播放记录（不影响任何本地有效视频进度）
        LaunchedEffect(Unit) {
            withContext(Dispatchers.IO) {
                AppUpdater.cleanupOldApks(this@MainActivity)
                runCatching {
                    container.videoLibraryRepository.pruneInvalidPlayHistory(
                        canPruneMissingLocalFiles = false,
                    )
                }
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
            sortField = prefs.sortBy.toUiSortField(),
            sortDirection = prefs.sortOrder.toUiSortDirection(),
            searchQuery = searchQuery,
            isSearchActive = isSearchActive,
            isLoading = isScanningState.value,
            hasStoragePermission = hasStoragePermissionState.value,
            recentPlays = uiRecentPlays,
            recentSectionExpanded = prefs.showRecentSection,
            videos = uiVideos,
            folders = uiFolders,
            currentFolderPath = currentFolderPath,
            currentFolderName = currentFolderName,
            currentFolderVideos = currentFolderVideos,
            playlists = uiPlaylists,
            selectedPlaylist = selectedPlaylist,
            selectedPlaylistVideos = selectedPlaylistVideos,
        )

        // 记录主页上次按下返回键的时间戳（单调时钟），用于二次返回确认退出
        var lastBackPressElapsedMs by remember { mutableStateOf(0L) }

        // 统一处理返回键层级：封面调整弹窗 -> 私密保险箱 -> DLNA 投屏 -> 底部展开搜索栏 -> 设置页切回视频列表 -> 片单详情 -> 文件夹上级 -> 主页二次返回退出
        BackHandler(enabled = true) {
            when {
                coverPickerTarget != null -> {
                    lastBackPressElapsedMs = 0L
                    if (!coverPickerIsSaving) {
                        closeCoverPicker()
                    }
                }
                isVaultVisible -> {
                    lastBackPressElapsedMs = 0L
                    closePrivateVault()
                }
                dlnaTargetVideo != null -> {
                    lastBackPressElapsedMs = 0L
                    container.dlnaCastManager.stopScan()
                    dlnaTargetVideo = null
                }
                isSearchActive -> {
                    lastBackPressElapsedMs = 0L
                    isSearchActive = false
                    searchQueryFlow.value = ""
                }
                currentTab != MainTab.Video -> {
                    lastBackPressElapsedMs = 0L
                    currentTab = MainTab.Video
                }
                selectedPlaylistId != null -> {
                    lastBackPressElapsedMs = 0L
                    selectedPlaylistId = null
                }
                currentFolderPath != null -> {
                    lastBackPressElapsedMs = 0L
                    currentFolderPath = null
                }
                else -> {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastBackPressElapsedMs <= EXIT_CONFIRM_WINDOW_MS) {
                        finish()
                    } else {
                        lastBackPressElapsedMs = now
                        toastHostState.enqueue("再按一次返回桌面", LiquidToastDuration.Short)
                    }
                }
            }
        }

        LiquidPlayerTheme(
            darkMode = prefs.darkMode.toUiDarkMode(),
            glassRenderTier = prefs.glassTier.toUiGlassTier(),
            isPlayerScreen = false,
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
                    showBottomBar = !(currentTab == MainTab.Video && isVideoSelectionMode),
                    onTabSelect = { tab ->
                        currentTab = tab
                        if (tab == MainTab.Settings && isSearchActive) {
                            isSearchActive = false
                            searchQueryFlow.value = ""
                        }
                    },
                    onTabReselect = { tab ->
                        if (tab == MainTab.Video) {
                            currentFolderPath = null
                            selectedPlaylistId = null
                        }
                    },
                    currentSection = sectionTab,
                    onSelectSection = { targetSection ->
                        currentTab = MainTab.Video
                        sectionTab = targetSection
                        if (targetSection != VideoSectionTab.Folders) {
                            currentFolderPath = null
                        }
                        if (targetSection != VideoSectionTab.Playlists) {
                            selectedPlaylistId = null
                        }
                    },
                    isSearchActive = isSearchActive,
                    searchQuery = searchQuery,
                    onSearchActiveChange = { active ->
                        isSearchActive = active
                        if (active && currentTab != MainTab.Video) {
                            currentTab = MainTab.Video
                        }
                        if (!active) {
                            searchQueryFlow.value = ""
                        }
                    },
                    onSearchQueryChange = { searchQueryFlow.value = it },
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
                                onPlayRecentVideo = { video, queue ->
                                    coroutineScope.launch {
                                        val playable = container.videoLibraryRepository.isVideoPlayable(
                                            contentUri = video.contentUri,
                                            filePath = video.filePath,
                                        )
                                        if (!playable) {
                                            container.videoLibraryRepository.removePlayHistory(video.mediaKey)
                                            triggerLibraryRefresh(silent = true)
                                            toastHostState.enqueue("该视频已移除或外部授权已失效，已从最近播放清理")
                                            return@launch
                                        }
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
                                    }
                                },
                                onRemoveRecentPlay = { mediaKey ->
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.removePlayHistory(mediaKey)
                                        toastHostState.enqueue("已从最近播放移除")
                                    }
                                },
                                onClearRecentPlays = {
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.clearAllPlayHistory()
                                        toastHostState.enqueue("已清空最近播放")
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
                                    openPrivateVault()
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
                                onEditCover = { video ->
                                    val dataItem = videoByKey[video.mediaKey]
                                    if (dataItem != null) {
                                        openCoverPicker(CoverPickerTarget.Library(dataItem))
                                    } else {
                                        toastHostState.enqueue("未找到对应的本地视频记录")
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
                                onDeleteVideos = { videos ->
                                    val dataItems = videos.mapNotNull { videoByKey[it.mediaKey] }
                                    if (dataItems.isEmpty()) return@VideoLibraryCallbacks
                                    coroutineScope.launch {
                                        val successMsg = if (dataItems.size == 1) "已删除视频" else "已删除 ${dataItems.size} 个视频"
                                        when (val result = container.videoLibraryRepository.deleteVideos(dataItems)) {
                                            is MediaFileOperationResult.Success -> {
                                                toastHostState.enqueue(successMsg)
                                                triggerLibraryRefresh(silent = true)
                                            }
                                            is MediaFileOperationResult.RequiresUserConfirmation -> {
                                                pendingDeleteMediaKeys = result.pendingMediaKeys
                                                pendingResultToastMessage = successMsg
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
                                onShareVideos = { videos ->
                                    val dataItems = videos.mapNotNull { videoByKey[it.mediaKey] }
                                    if (dataItems.isEmpty()) return@VideoLibraryCallbacks
                                    runCatching {
                                        val shareIntent = container.videoLibraryRepository.createShareVideosIntent(
                                            videos = dataItems,
                                            chooserTitle = getString(R.string.action_share),
                                        )
                                        startActivity(shareIntent)
                                    }.onFailure {
                                        toastHostState.enqueue("无法调起系统分享")
                                    }
                                },
                                onMoveToPrivateVault = { video ->
                                    val dataItem = videoByKey[video.mediaKey] ?: return@VideoLibraryCallbacks
                                    requestMoveVideosToVaultWithPermissionCheck(listOf(dataItem))
                                },
                                onMoveVideosToPrivateVault = { videos ->
                                    val dataItems = videos.mapNotNull { videoByKey[it.mediaKey] }
                                    requestMoveVideosToVaultWithPermissionCheck(dataItems)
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
                                onAddVideosToPlaylist = { videos, playlistId ->
                                    val dataItems = videos.mapNotNull { videoByKey[it.mediaKey] }
                                    if (dataItems.isEmpty()) return@VideoLibraryCallbacks
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.addVideosToPlaylist(
                                            playlistId = playlistId,
                                            videos = dataItems,
                                        )
                                        val msg = if (dataItems.size == 1) {
                                            "已加入片单"
                                        } else {
                                            "已将 ${dataItems.size} 个视频加入片单"
                                        }
                                        toastHostState.enqueue(msg)
                                    }
                                },
                                onCreatePlaylistAndAddVideos = { name, videos ->
                                    val dataItems = videos.mapNotNull { videoByKey[it.mediaKey] }
                                    coroutineScope.launch {
                                        runCatching {
                                            val playlistId = container.videoLibraryRepository.createPlaylist(name)
                                            if (dataItems.isNotEmpty()) {
                                                container.videoLibraryRepository.addVideosToPlaylist(
                                                    playlistId = playlistId,
                                                    videos = dataItems,
                                                )
                                            }
                                            dataItems.size
                                        }.onSuccess { count ->
                                            val msg = if (count > 0) {
                                                "已创建片单「$name」并加入 $count 个视频"
                                            } else {
                                                "已创建片单「$name」"
                                            }
                                            toastHostState.enqueue(msg)
                                        }.onFailure {
                                            toastHostState.enqueue(it.message ?: "创建片单失败")
                                        }
                                    }
                                },
                                onRemoveVideoFromPlaylist = { playlistId, mediaKey ->
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.removeVideoFromPlaylist(playlistId, mediaKey)
                                        toastHostState.enqueue("已从片单移出")
                                    }
                                },
                                onRemoveVideosFromPlaylist = { playlistId, mediaKeys ->
                                    if (mediaKeys.isEmpty()) return@VideoLibraryCallbacks
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.removeVideosFromPlaylist(playlistId, mediaKeys)
                                        val msg = if (mediaKeys.size == 1) {
                                            "已从片单移出"
                                        } else {
                                            "已从片单移出 ${mediaKeys.size} 个视频"
                                        }
                                        toastHostState.enqueue(msg)
                                    }
                                },
                                onSelectionModeChange = { active ->
                                    isVideoSelectionMode = active
                                },
                                onOpenFolder = { folder ->
                                    currentFolderPath = folder.path
                                },
                                onNavigateFolderUp = {
                                    currentFolderPath = null
                                },
                                onMoveFolderToPrivateVault = { folder ->
                                    val normalizedTarget = VideoLibraryRepository.normalizeFolderPath(folder.path)
                                    val folderVideos = allVideoItems.filter { item ->
                                        VideoLibraryRepository.normalizeFolderPath(item.folderPath)
                                            .equals(normalizedTarget, ignoreCase = true)
                                    }
                                    if (folderVideos.isEmpty()) {
                                        toastHostState.enqueue("该文件夹内暂无可移入的视频")
                                    } else {
                                        requestMoveVideosToVaultWithPermissionCheck(
                                            items = folderVideos,
                                            targetFolderName = folder.name,
                                        )
                                    }
                                },
                                onMoveFoldersToPrivateVault = { folders ->
                                    val normalizedTargets = folders.map {
                                        VideoLibraryRepository.normalizeFolderPath(it.path).lowercase()
                                    }.toSet()
                                    val folderVideos = allVideoItems.filter { item ->
                                        VideoLibraryRepository.normalizeFolderPath(item.folderPath).lowercase() in normalizedTargets
                                    }
                                    if (folderVideos.isEmpty()) {
                                        toastHostState.enqueue("所选文件夹内暂无可移入的视频")
                                    } else {
                                        val targetFolderName = if (folders.size == 1) folders.first().name else null
                                        requestMoveVideosToVaultWithPermissionCheck(
                                            items = folderVideos,
                                            targetFolderName = targetFolderName,
                                        )
                                    }
                                },
                                onBlacklistFolder = { folder ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.addBlacklistFolder(folder.path)
                                        val activeFolder = currentFolderPath
                                        if (activeFolder != null && (
                                                activeFolder.equals(folder.path, ignoreCase = true) ||
                                                    activeFolder.startsWith("${folder.path}/", ignoreCase = true)
                                                )
                                        ) {
                                            currentFolderPath = null
                                        }
                                        toastHostState.enqueue("已将「${folder.name}」加入黑名单")
                                    }
                                },
                                onBlacklistFolders = { folders ->
                                    coroutineScope.launch {
                                        folders.forEach { folder ->
                                            container.preferencesRepository.addBlacklistFolder(folder.path)
                                            val activeFolder = currentFolderPath
                                            if (activeFolder != null && (
                                                    activeFolder.equals(folder.path, ignoreCase = true) ||
                                                        activeFolder.startsWith("${folder.path}/", ignoreCase = true)
                                                    )
                                            ) {
                                                currentFolderPath = null
                                            }
                                        }
                                        val msg = if (folders.size == 1) {
                                            "已将「${folders.first().name}」加入黑名单"
                                        } else {
                                            "已将 ${folders.size} 个文件夹加入黑名单"
                                        }
                                        toastHostState.enqueue(msg)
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
                                onDeletePlaylists = { playlists ->
                                    coroutineScope.launch {
                                        val ids = playlists.map { it.id }.toSet()
                                        if (selectedPlaylistId in ids) {
                                            selectedPlaylistId = null
                                        }
                                        playlists.forEach { playlist ->
                                            container.videoLibraryRepository.deletePlaylist(playlist.id)
                                        }
                                        val msg = if (playlists.size == 1) {
                                            "已删除片单"
                                        } else {
                                            "已删除 ${playlists.size} 个片单"
                                        }
                                        toastHostState.enqueue(msg)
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
                                onChangeBackgroundPlayBehavior = { behavior ->
                                    if (behavior == BackgroundPlayBehavior.BackgroundAudio) {
                                        requestNotificationPermissionIfNeeded()
                                    }
                                    coroutineScope.launch {
                                        container.preferencesRepository.setBackgroundLeaveBehavior(
                                            behavior.toDataBackgroundLeaveBehavior()
                                        )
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
                                onChangeLeftVerticalSwipeAction = { action ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures {
                                            it.copy(leftVerticalSwipeAction = action.toDataVerticalSwipeAction())
                                        }
                                    }
                                },
                                onChangeRightVerticalSwipeAction = { action ->
                                    coroutineScope.launch {
                                        container.preferencesRepository.updateGestures {
                                            it.copy(rightVerticalSwipeAction = action.toDataVerticalSwipeAction())
                                        }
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
                                onChangeDefaultVideoSection = { section ->
                                    sectionTab = section
                                    currentFolderPath = null
                                    selectedPlaylistId = null
                                    coroutineScope.launch {
                                        container.preferencesRepository.setDefaultVideoSection(
                                            section.toDataDefaultVideoSection()
                                        )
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
                                onClearPlayHistory = {
                                    coroutineScope.launch {
                                        container.videoLibraryRepository.clearAllPlayHistory()
                                        toastHostState.enqueue("已清空播放历史")
                                    }
                                },
                                onOpenVaultPinSettings = {
                                    openPrivateVault(openForPinSettings = true)
                                },
                                onRequestRemoveVaultPin = {
                                    openPrivateVault(openForRemovePin = true)
                                },
                                onToggleBiometricVault = { enabled ->
                                    coroutineScope.launch {
                                        container.setVaultBiometricEnabled(enabled)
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

                // 私密视频保险箱全屏液态玻璃页面（强制受 FLAG_SECURE 防截屏防偷窥保护）；
                // 通过 key(vaultInstantCloseVersion) 在从后台强制退出保险箱时跳过淡出动画，避免首帧短暂闪现私密内容
                androidx.compose.runtime.key(vaultInstantCloseVersion) {
                    AnimatedVisibility(
                        visible = isVaultVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        PrivateVaultScreen(
                        state = PrivateVaultUiState(
                            mode = vaultMode,
                            hasVaultPin = hasVaultPin,
                            biometricAvailable = biometricAvailable,
                            biometricEnabled = prefs.vaultBiometricEnabled,
                            showStorageNotice = !prefs.vaultStorageNoticeDismissed,
                            isUsingExternalPrivateFolder = hasAllFilesAccessState.value,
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
                                            container.setVaultSessionUnlocked(true)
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
                                            container.setVaultSessionUnlocked(true)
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
                                            container.setVaultSessionUnlocked(true)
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
                            onSubmitRemovePin = { pin ->
                                if (isVaultPinChecking) return@PrivateVaultCallbacks
                                coroutineScope.launch {
                                    isVaultPinChecking = true
                                    try {
                                        val verified = withContext(Dispatchers.Default) {
                                            container.vaultAuthManager.verifyPin(pin)
                                        }
                                        if (!isVaultVisible) return@launch
                                        if (verified) {
                                            container.vaultAuthManager.clearPin()
                                            hasVaultPin = false
                                            vaultErrorMessage = null
                                            closePrivateVault()
                                            toastHostState.enqueue("已清除保险箱 PIN 密码")
                                        } else {
                                            vaultErrorMessage = getString(R.string.vault_pin_incorrect)
                                        }
                                    } finally {
                                        isVaultPinChecking = false
                                    }
                                }
                            },
                            onRequestBiometricUnlock = { promptBiometricUnlock() },
                            onRequestChangePinMode = {
                                vaultErrorMessage = null
                                vaultMode = if (container.vaultAuthManager.isPinSet()) {
                                    VaultScreenMode.ChangePin
                                } else {
                                    VaultScreenMode.SetupPin
                                }
                            },
                            onDismissStorageNotice = {
                                coroutineScope.launch {
                                    container.preferencesRepository.setVaultStorageNoticeDismissed(true)
                                }
                            },
                            onRequestAllFilesAccess = {
                                promptAllFilesAccessForPrivateFolder()
                            },
                            onAddVideosToVault = {
                                pendingVaultImportFolderId = effectiveVaultFolderId
                                launchVaultChildFlow {
                                    vaultVideoPickerLauncher.launch(arrayOf("video/*"))
                                }
                            },
                            onPlayVaultVideo = { video: VaultVideoUi, queue: List<VaultVideoUi> ->
                                launchVaultChildFlow {
                                    startActivity(
                                        PlayerLaunchContract.createPlayVaultVideoIntent(
                                            context = this@MainActivity,
                                            targetVideo = video,
                                            queue = queue,
                                        )
                                    )
                                }
                            },
                            onEditVideoCover = { video: VaultVideoUi ->
                                val entity = vaultEntities.firstOrNull { it.vaultId == video.id }
                                if (entity != null) {
                                    openCoverPicker(CoverPickerTarget.Vault(entity))
                                } else {
                                    toastHostState.enqueue("未找到对应的私密视频记录")
                                }
                            },
                            onExportSelectedToGallery = { selectedList ->
                                coroutineScope.launch {
                                    val idSet = selectedList.map { it.id }.toSet()
                                    val targets = vaultEntities.filter { it.vaultId in idSet }
                                    if (targets.isEmpty()) return@launch
                                    isVaultBusy = true
                                    vaultBusyMessage = "正在移出至 Movies/LiquidPlayer（${targets.size} 个）…"
                                    try {
                                        val exportResult = container.vaultCryptoStorage.exportVideosFromVault(targets)
                                        triggerLibraryRefresh(silent = true)
                                        val msg = if (exportResult.failedIds.isEmpty()) {
                                            "已移出 ${exportResult.exportedIds.size} 个视频至 Movies/LiquidPlayer"
                                        } else {
                                            "已移出 ${exportResult.exportedIds.size} 个，失败 ${exportResult.failedIds.size} 个"
                                        }
                                        toastHostState.enqueue(msg)
                                    } catch (error: Exception) {
                                        toastHostState.enqueue("移出失败：${error.message ?: "未知错误"}")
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
                                    vaultBusyMessage = "正在彻底删除私密视频…"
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
                                        vaultBusyMessage = "正在移出至 Movies/LiquidPlayer（${targets.size} 个）…"
                                        val exportResult = container.vaultCryptoStorage.exportVideosFromVault(targets)
                                        triggerLibraryRefresh(silent = true)
                                        val msg = if (exportResult.failedIds.isEmpty()) {
                                            "已将「${folder.name}」中 ${exportResult.exportedIds.size} 个视频移出至 Movies/LiquidPlayer"
                                        } else {
                                            "已移出 ${exportResult.exportedIds.size} 个，失败 ${exportResult.failedIds.size} 个"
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
                                    vaultBusyMessage = "正在彻底删除文件夹「${folder.name}」及私密视频…"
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
                }

                // 手动调整封面叠加层（树内渲染，在私密保险箱内可完整继承 FLAG_SECURE 防截屏保护；
                // 保险箱退出时同步屏蔽私密视频封面选帧层，避免恢复主界面首帧短暂露帧）
                val activeCoverTarget = coverPickerTarget?.takeUnless {
                    it is CoverPickerTarget.Vault && !isVaultVisible
                }
                if (activeCoverTarget != null) {
                    androidx.compose.runtime.key(activeCoverTarget) {
                        val targetTitle = when (activeCoverTarget) {
                            is CoverPickerTarget.Library -> activeCoverTarget.video.displayName
                            is CoverPickerTarget.Vault -> activeCoverTarget.entity.displayName
                        }
                        val fallbackCoverUri = when (activeCoverTarget) {
                            is CoverPickerTarget.Library -> activeCoverTarget.video.effectiveThumbnailUri
                            is CoverPickerTarget.Vault -> container.vaultCryptoStorage
                                .resolveThumbnailFile(activeCoverTarget.entity)
                                ?.let { file ->
                                    Uri.fromFile(file).buildUpon()
                                        .appendQueryParameter("v", file.lastModified().toString())
                                        .build()
                                        .toString()
                                }
                        }
                        val showReset = when (activeCoverTarget) {
                            is CoverPickerTarget.Library -> activeCoverTarget.video.hasCustomCover
                            is CoverPickerTarget.Vault -> true
                        }
                        val resetLabel = when (activeCoverTarget) {
                            is CoverPickerTarget.Library -> "恢复默认"
                            is CoverPickerTarget.Vault -> "重新自动抽帧"
                        }

                        CoverPickerOverlay(
                            videoTitle = targetTitle,
                            durationMs = coverPickerDurationMs,
                            initialPositionMs = coverPickerInitialPosMs,
                            currentCoverUri = fallbackCoverUri,
                            previewBitmap = coverPickerPreviewBitmap,
                            isLoadingPreview = coverPickerIsLoading,
                            isSaving = coverPickerIsSaving,
                            previewError = coverPickerError,
                            showResetButton = showReset,
                            resetLabel = resetLabel,
                            onRequestPreview = { posMs ->
                                requestCoverPreviewFrame(activeCoverTarget, posMs)
                            },
                            onConfirmSave = { posMs ->
                                if (coverPickerIsSaving) return@CoverPickerOverlay
                                val savePosMs = if (coverPickerDurationMs <= 0L && posMs == 0L) -1L else posMs
                                coroutineScope.launch {
                                    coverPickerIsSaving = true
                                    try {
                                        val result = when (activeCoverTarget) {
                                            is CoverPickerTarget.Library -> container.videoLibraryRepository
                                                .saveCustomCover(activeCoverTarget.video, savePosMs)
                                                .map { Unit }
                                            is CoverPickerTarget.Vault -> container.vaultCryptoStorage
                                                .saveVaultCustomCover(activeCoverTarget.entity, savePosMs)
                                                .map { Unit }
                                        }
                                        result.onSuccess {
                                            toastHostState.enqueue("封面已更新")
                                            closeCoverPicker()
                                        }.onFailure { err ->
                                            toastHostState.enqueue(err.message ?: "保存封面失败")
                                        }
                                    } finally {
                                        coverPickerIsSaving = false
                                    }
                                }
                            },
                            onResetCover = {
                                if (coverPickerIsSaving) return@CoverPickerOverlay
                                coroutineScope.launch {
                                    coverPickerIsSaving = true
                                    try {
                                        when (activeCoverTarget) {
                                            is CoverPickerTarget.Library -> {
                                                container.videoLibraryRepository.resetCustomCover(activeCoverTarget.video)
                                                toastHostState.enqueue("已恢复默认封面")
                                                closeCoverPicker()
                                            }
                                            is CoverPickerTarget.Vault -> {
                                                container.vaultCryptoStorage
                                                    .resetVaultCover(activeCoverTarget.entity)
                                                    .onSuccess {
                                                        toastHostState.enqueue("已重新自动抽取封面")
                                                        closeCoverPicker()
                                                    }
                                                    .onFailure { err ->
                                                        toastHostState.enqueue(err.message ?: "自动抽帧失败")
                                                    }
                                            }
                                        }
                                    } finally {
                                        coverPickerIsSaving = false
                                    }
                                }
                            },
                            onDismiss = { closeCoverPicker() },
                        )
                    }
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
            keepWindowSecureUntilResume = false
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else if (!keepWindowSecureUntilResume) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun isScreenInteractive(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java) ?: return true
        return powerManager.isInteractive
    }

    private fun clearVaultChildFlowState() {
        isLaunchingVaultChildFlow = false
        hasPausedOrStoppedForVaultChildFlow = false
    }

    private fun cancelActiveBiometricPrompt() {
        val cancel = activeBiometricCanceller
        activeBiometricCanceller = null
        cancel?.invoke()
    }

    private inline fun launchVaultChildFlow(block: () -> Unit) {
        isLaunchingVaultChildFlow = true
        hasPausedOrStoppedForVaultChildFlow = false
        try {
            block()
        } catch (error: Throwable) {
            clearVaultChildFlowState()
            throw error
        }
    }

    private fun launchScopedStorageSender(intentSender: android.content.IntentSender) {
        if (isVaultVisibleState.value) {
            launchVaultChildFlow {
                scopedStorageSenderLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
        } else {
            scopedStorageSenderLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
        }
    }

    /**
     * 处于私密保险箱界面或播放保险箱视频期间返回桌面/切后台/锁屏时立即卸载保险箱并切回主界面，
     * 同时递增 [vaultInstantCloseVersionState] 跳过退出淡出动画防止短暂露帧。
     *
     * @param keepSecureUntilResume 为 true 时暂留 `FLAG_SECURE` 至下次回到前台首帧绘制后再清除，
     * 防止退至后台与系统生成多任务快照期间暴露私密内容。
     */
    private fun forceClosePrivateVaultToMain(keepSecureUntilResume: Boolean = false) {
        val wasVaultVisible = isVaultVisibleState.value
        cancelActiveBiometricPrompt()
        clearVaultChildFlowState()
        isVaultVisibleState.value = false
        vaultModeState.value = VaultScreenMode.VerifyPin
        currentTabState.value = MainTab.Video
        currentVaultFolderIdState.value = null
        pendingVaultImportFolderIdState.value = null
        pendingVaultImportUrisState.value = emptyList()
        if (wasVaultVisible) {
            vaultInstantCloseVersionState.intValue += 1
        }
        container.setVaultSessionUnlocked(false)
        if (keepSecureUntilResume) {
            if (wasVaultVisible) {
                keepWindowSecureUntilResume = true
            }
        } else {
            keepWindowSecureUntilResume = false
            applyWindowSecureFlag(false)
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
        hasAllFilesAccessState.value = container.vaultCryptoStorage.hasAllFilesOrLegacyAccess()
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
        openAllFilesAccessSettings()
    }

    private fun promptAllFilesAccessForPrivateFolder() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        if (Environment.isExternalStorageManager()) return
        onToastRequested?.invoke("请在设置中开启“所有文件访问权限”后重试")
        openAllFilesAccessSettings()
    }

    private fun openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val fromVault = isVaultVisibleState.value
        val appSpecific = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        if (fromVault) {
            isLaunchingVaultChildFlow = true
            hasPausedOrStoppedForVaultChildFlow = false
        }
        val launched = runCatching {
            startActivity(appSpecific)
        }.isSuccess || runCatching {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }.isSuccess
        if (fromVault && !launched) {
            clearVaultChildFlowState()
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
                    canPruneMissingLocalFiles = hasStoragePermissionState.value && !isPartialPermissionState.value,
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

    /**
     * 尽量解析从系统文件选择器或 MediaStore 传入 URI 的原始目录（relativePath, filePath），
     * 以便移除保险箱时恢复到原位置；无法解析时回落到 Movies/LiquidPlayer。
     */
    private fun resolveImportOriginalLocation(uri: Uri): Pair<String, String> {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val filePath = uri.path.orEmpty()
            val relPath = extractRelativePathFromAbsolute(filePath)
            return relPath to filePath
        }

        // 1. 尝试直接从 MediaStore 查询 RELATIVE_PATH / DATA
        queryMediaStoreLocation(uri)?.let { return it }

        // 2. 尝试解析 MediaDocumentsProvider URI（例如 video:12345），还原真实路径以支持 renameTo 瞬移
        if (DocumentsContract.isDocumentUri(this, uri) &&
            uri.authority == "com.android.providers.media.documents"
        ) {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
            val split = docId.split(":", limit = 2)
            if (split.size == 2 && split[0].equals("video", ignoreCase = true)) {
                val mediaId = split[1].toLongOrNull()
                if (mediaId != null) {
                    val mediaUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        mediaId,
                    )
                    queryMediaStoreLocation(mediaUri)?.let { return it }
                }
            }
        }

        // 3. 尝试解析 ExternalStorage DocumentsContract URI（例如 primary:Download/foo/bar.mp4）
        if (DocumentsContract.isDocumentUri(this, uri) &&
            uri.authority == "com.android.externalstorage.documents"
        ) {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
            val split = docId.split(":", limit = 2)
            if (split.size == 2 && split[0].equals("primary", ignoreCase = true)) {
                val relativeWithFile = split[1].trimStart('/')
                val parentRel = relativeWithFile.substringBeforeLast('/', "")
                @Suppress("DEPRECATION")
                val absPath = "${Environment.getExternalStorageDirectory().absolutePath}/$relativeWithFile"
                val rel = if (parentRel.isNotBlank()) "$parentRel/" else "Movies/LiquidPlayer/"
                return rel to absPath
            }
        }

        return "Movies/LiquidPlayer/" to ""
    }

    private fun queryMediaStoreLocation(queryUri: Uri): Pair<String, String>? {
        val queried = runCatching {
            val projection = buildList {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Video.Media.RELATIVE_PATH)
                }
            }.toTypedArray()
            contentResolver.query(queryUri, projection, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    @Suppress("DEPRECATION")
                    val dataIdx = c.getColumnIndex(MediaStore.Video.Media.DATA)
                    val dataPath = if (dataIdx >= 0) c.getString(dataIdx).orEmpty() else ""
                    val relPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val relIdx = c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                        if (relIdx >= 0) c.getString(relIdx).orEmpty() else ""
                    } else {
                        ""
                    }
                    relPath to dataPath
                } else {
                    null
                }
            }
        }.getOrNull()
        if (queried != null && (queried.first.isNotBlank() || queried.second.isNotBlank())) {
            val rel = queried.first.ifBlank { extractRelativePathFromAbsolute(queried.second) }
            return rel to queried.second
        }
        return null
    }

    private fun extractRelativePathFromAbsolute(filePath: String): String {
        if (filePath.isBlank()) return "Movies/LiquidPlayer/"
        @Suppress("DEPRECATION")
        val root = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/') + "/"
        if (filePath.startsWith(root)) {
            val relativeWithFile = filePath.removePrefix(root)
            val parentDir = relativeWithFile.substringBeforeLast('/', "")
            if (parentDir.isNotBlank()) {
                return "$parentDir/"
            }
        }
        return "Movies/LiquidPlayer/"
    }

    private sealed interface CoverPickerTarget {
        data class Library(val video: VideoItem) : CoverPickerTarget
        data class Vault(val entity: VaultVideoEntity) : CoverPickerTarget
    }

    private companion object {
        // 主页二次返回确认退出的有效时间窗口（毫秒）
        const val EXIT_CONFIRM_WINDOW_MS = 2000L

        const val STATE_CURRENT_TAB = "state_current_tab"
        const val STATE_IS_SEARCH_ACTIVE = "state_is_search_active"
        const val STATE_SEARCH_QUERY = "state_search_query"
        const val STATE_CURRENT_FOLDER_PATH = "state_current_folder_path"
        const val STATE_SELECTED_PLAYLIST_ID = "state_selected_playlist_id"
        const val STATE_IS_VAULT_VISIBLE = "state_is_vault_visible"
        const val STATE_VAULT_MODE = "state_vault_mode"
        const val STATE_CURRENT_VAULT_FOLDER_ID = "state_current_vault_folder_id"
        const val STATE_PENDING_VAULT_IMPORT_FOLDER_ID = "state_pending_vault_import_folder_id"
    }
}

/**
 * 判断 `MainActivity.onUserLeaveHint()` 时是否应立即退出私密保险箱并切回主界面：
 * - 用户按 Home、上滑返回桌面或切至多任务时立即退出，避免再次打开应用仍停留在保险箱界面；
 * - 配置变更（旋转/切换深浅色）、页面主动结束或保险箱内合法子跳转（播放私密视频、SAF 导入、
 *   分区存储确认弹窗、全文件权限设置页）均不误退。
 */
internal fun shouldExitVaultOnMainUserLeave(
    isVaultVisible: Boolean,
    isChangingConfigurations: Boolean,
    isFinishing: Boolean,
    isLaunchingVaultChildFlow: Boolean,
): Boolean {
    return isVaultVisible &&
        !isChangingConfigurations &&
        !isFinishing &&
        !isLaunchingVaultChildFlow
}

/**
 * 判断 `MainActivity.onPause()` 时是否应立即退出私密保险箱：
 * - 仅在息屏锁屏（`!isScreenInteractive`）时提前退出（早于 API 24-27 的 `onSaveInstanceState`）；
 * - 亮屏状态下的短暂失焦（如分屏点击另一应用窗口）不误退，交由 `onUserLeaveHint` 与 `onStop` 兜底。
 */
internal fun shouldExitVaultOnMainPause(
    isVaultVisible: Boolean,
    isChangingConfigurations: Boolean,
    isFinishing: Boolean,
    isLaunchingVaultChildFlow: Boolean,
    isScreenInteractive: Boolean,
): Boolean {
    return isVaultVisible &&
        !isChangingConfigurations &&
        !isFinishing &&
        !isLaunchingVaultChildFlow &&
        !isScreenInteractive
}

/**
 * 判断 `MainActivity.onStop()` 时是否应立即退出私密保险箱：
 * - 兜底部分手势导航跳过 `onUserLeaveHint`、息屏锁屏或来电/外部应用覆盖导致完全退至后台的场景；
 * - 配置变更、页面主动结束或保险箱内合法子跳转均不误退。
 */
internal fun shouldExitVaultOnMainStop(
    isVaultVisible: Boolean,
    isChangingConfigurations: Boolean,
    isFinishing: Boolean,
    isLaunchingVaultChildFlow: Boolean,
): Boolean {
    return isVaultVisible &&
        !isChangingConfigurations &&
        !isFinishing &&
        !isLaunchingVaultChildFlow
}

/**
 * 计算 `MainActivity` 重建恢复时私密保险箱应呈现的鉴权模式：
 * - 未设置 PIN 时保持 `SetupPin` 或直接 `Unlocked`；
 * - 已设置 PIN 且先前已解锁时，仅在同进程会话仍有效时保持 `Unlocked`（覆盖“不保留活动”与内存回收），
 *   整进程被杀冷启恢复时强制降级为 `VerifyPin` 重新鉴权。
 */
internal fun resolveRestoredVaultMode(
    savedMode: VaultScreenMode?,
    isPinSet: Boolean,
    isSessionUnlockedInProcess: Boolean,
): VaultScreenMode {
    if (!isPinSet) {
        return if (savedMode == VaultScreenMode.SetupPin) {
            VaultScreenMode.SetupPin
        } else {
            VaultScreenMode.Unlocked
        }
    }
    return when (savedMode) {
        VaultScreenMode.Unlocked -> {
            if (isSessionUnlockedInProcess) {
                VaultScreenMode.Unlocked
            } else {
                VaultScreenMode.VerifyPin
            }
        }
        VaultScreenMode.VerifyPin,
        VaultScreenMode.ChangePin,
        VaultScreenMode.RemovePin,
        -> savedMode
        VaultScreenMode.SetupPin,
        null,
        -> VaultScreenMode.VerifyPin
    }
}
