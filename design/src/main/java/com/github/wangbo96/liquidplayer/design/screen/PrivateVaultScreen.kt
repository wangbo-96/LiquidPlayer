package com.github.wangbo96.liquidplayer.design.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.github.wangbo96.liquidplayer.design.components.InsetGroupedSectionCard
import com.github.wangbo96.liquidplayer.design.components.LiquidAlertResult
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassCheckbox
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassPillBadge
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.components.LiquidLargeTitleTopBar
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHost
import com.github.wangbo96.liquidplayer.design.components.LiquidSelectionActionBar
import com.github.wangbo96.liquidplayer.design.components.LiquidTextInputResult
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.SelectionActionBarDivider
import com.github.wangbo96.liquidplayer.design.components.SelectionActionBarItem
import com.github.wangbo96.liquidplayer.design.components.lazyListDragSelect
import com.github.wangbo96.liquidplayer.design.components.liquidPressHighlight
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidBackdropContainer
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.LiquidScrollEdgeEffect
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidProximityRimGlow
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.thinOverlayFill
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.Backspace
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.DriveFileMove
import com.github.wangbo96.liquidplayer.design.icons.rounded.CameraAlt
import com.github.wangbo96.liquidplayer.design.icons.rounded.Checklist
import com.github.wangbo96.liquidplayer.design.icons.rounded.ChevronRight
import com.github.wangbo96.liquidplayer.design.icons.rounded.CreateNewFolder
import com.github.wangbo96.liquidplayer.design.icons.rounded.DeleteOutline
import com.github.wangbo96.liquidplayer.design.icons.rounded.Download
import com.github.wangbo96.liquidplayer.design.icons.rounded.DriveFileRenameOutline
import com.github.wangbo96.liquidplayer.design.icons.rounded.Fingerprint
import com.github.wangbo96.liquidplayer.design.icons.rounded.Folder
import com.github.wangbo96.liquidplayer.design.icons.rounded.FolderOpen
import com.github.wangbo96.liquidplayer.design.icons.rounded.Key
import com.github.wangbo96.liquidplayer.design.icons.rounded.SelectAll
import com.github.wangbo96.liquidplayer.design.icons.rounded.SubdirectoryArrowRight
import com.github.wangbo96.liquidplayer.design.icons.rounded.WarningAmber
import com.github.wangbo96.liquidplayer.design.model.VaultFolderUi
import com.github.wangbo96.liquidplayer.design.model.VaultVideoUi
import com.github.wangbo96.liquidplayer.design.model.formatFileSize
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val VAULT_PIN_LENGTH = 4
private const val AUTO_SUBMIT_DELAY_MS = 100L

/**
 * 私密保险箱页面所处状态模式。
 */
enum class VaultScreenMode {
    SetupPin,
    VerifyPin,
    ChangePin,
    RemovePin,
    Unlocked,
}

/**
 * 私密视频保险箱 UI 状态。
 */
@Immutable
data class PrivateVaultUiState(
    val mode: VaultScreenMode = VaultScreenMode.VerifyPin,
    val hasVaultPin: Boolean = false,
    val biometricAvailable: Boolean = false,
    val biometricEnabled: Boolean = true,
    /** 是否展示根目录顶部“存储说明/提醒”卡片，用户点击关闭后不再提醒 */
    val showStorageNotice: Boolean = true,
    /** 当前新建隐藏视频是否存放在公共外部存储 `.LiquidPlayer/.privateFolder/`（卸载不丢失） */
    val isUsingExternalPrivateFolder: Boolean = true,
    val errorMessage: String? = null,
    val isBusy: Boolean = false,
    val busyMessage: String? = null,
    /** 当前所在文件夹下的加密视频列表 */
    val videos: List<VaultVideoUi> = emptyList(),
    /** 当前所在文件夹 ID；为空表示位于保险箱根目录 */
    val currentFolderId: String? = null,
    /** 当前所在文件夹名称；位于根目录时为空 */
    val currentFolderName: String? = null,
    /** 从根目录下一级到当前文件夹的面包屑链路（folderId -> folderName） */
    val folderBreadcrumbs: List<Pair<String, String>> = emptyList(),
    /** 当前目录下的直接子文件夹列表 */
    val folders: List<VaultFolderUi> = emptyList(),
    /** 按层级缩进排列的全部保险箱文件夹（供「移动到文件夹」选择器展示） */
    val allFolders: List<VaultFolderUi> = emptyList(),
    /** 整个保险箱内的私密视频总数 */
    val totalVaultVideoCount: Int = videos.size,
)

/**
 * 私密视频保险箱页面回调集合。
 */
data class PrivateVaultCallbacks(
    val onBackClick: () -> Unit = {},
    val onSubmitSetupPin: (pin: String) -> Unit = {},
    val onSubmitVerifyPin: (pin: String) -> Unit = {},
    val onSubmitChangePin: (oldPin: String, newPin: String) -> Unit = { _, _ -> },
    val onSubmitRemovePin: (pin: String) -> Unit = {},
    val onRequestBiometricUnlock: () -> Unit = {},
    val onRequestChangePinMode: () -> Unit = {},
    val onDismissStorageNotice: () -> Unit = {},
    val onRequestAllFilesAccess: () -> Unit = {},
    val onAddVideosToVault: () -> Unit = {},
    val onPlayVaultVideo: (video: VaultVideoUi, queue: List<VaultVideoUi>) -> Unit = { _, _ -> },
    val onEditVideoCover: (VaultVideoUi) -> Unit = {},
    val onExportSelectedToGallery: (List<VaultVideoUi>) -> Unit = {},
    val onDeleteSelectedVideos: (List<VaultVideoUi>) -> Unit = {},
    val onOpenFolder: (VaultFolderUi) -> Unit = {},
    val onNavigateFolderUp: () -> Unit = {},
    val onNavigateFolderBreadcrumb: (folderId: String?) -> Unit = {},
    val onCreateFolder: (name: String, parentFolderId: String?) -> Unit = { _, _ -> },
    val onCreateFolderAndMoveVideos: (name: String, parentFolderId: String?, videos: List<VaultVideoUi>) -> Unit = { _, _, _ -> },
    val onRenameFolder: (folder: VaultFolderUi, newName: String) -> Unit = { _, _ -> },
    val onMoveFolder: (folder: VaultFolderUi, targetParentId: String?) -> Unit = { _, _ -> },
    val onExportFolderToGallery: (VaultFolderUi) -> Unit = {},
    val onDeleteFolderKeepVideos: (VaultFolderUi) -> Unit = {},
    val onDeleteFolderWithContents: (VaultFolderUi) -> Unit = {},
    val onMoveVideosToFolder: (videos: List<VaultVideoUi>, targetFolderId: String?) -> Unit = { _, _ -> },
    val onClearError: () -> Unit = {},
)

/**
 * 私密视频保险箱 iOS 26 空间液态玻璃页面（所在 Activity 强制挂载 `FLAG_SECURE`）：
 * - PIN 鉴权页采用 `RegularThin` 真实折射数字玻璃球配 `1.06x` 流体按压膨胀与指尖追光；
 * - 解锁后采用 [LiquidLargeTitleTopBar] + [LiquidScrollEdgeEffect]、纯净无框海报画布与 [InsetGroupedSectionCard] 防卸载说明卡；
 * - 不可逆彻底删除确认全面接入 `#FF453A` `destructiveConfirm = true` 警示着色玻璃。
 */
@Composable
fun PrivateVaultScreen(
    state: PrivateVaultUiState,
    callbacks: PrivateVaultCallbacks,
    modifier: Modifier = Modifier,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
) {
    val modalHostState = rememberLiquidModalHostState()
    CompositionLocalProvider(
        LocalLiquidModalHostState provides modalHostState,
    ) {
        LiquidBackdropContainer(
            modifier = modifier.fillMaxSize(),
            overlay = {
                LiquidModalHost(
                    hostState = modalHostState,
                    backdrop = LocalContentBackdrop.current,
                )
            },
        ) {
            if (state.mode == VaultScreenMode.Unlocked) {
                UnlockedVaultLibraryContent(
                    state = state,
                    callbacks = callbacks,
                    thumbnailContent = thumbnailContent,
                )
            } else {
                VaultPinAuthContent(
                    state = state,
                    callbacks = callbacks,
                )
            }
        }
    }
}

@Composable
private fun VaultPinAuthContent(
    state: PrivateVaultUiState,
    callbacks: PrivateVaultCallbacks,
) {
    val colors = LiquidPlayerTheme.colors
    val haptic = LocalHapticFeedback.current
    val backdrop = LocalWallBackdrop.current
    val density = LocalDensity.current
    val statusBarTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val latestCallbacks by rememberUpdatedState(callbacks)

    // 0: 首次输入 / 校验输入；1: 确认新 PIN（设置模式）或输入新 PIN（修改模式）；2: 确认新 PIN（修改模式）
    var step by remember(state.mode) { mutableStateOf(0) }
    var firstPin by remember(state.mode) { mutableStateOf("") }
    var verifiedOldPin by remember(state.mode) { mutableStateOf("") }
    var pinInput by remember(state.mode, step) { mutableStateOf("") }
    var localError by remember(state.mode) { mutableStateOf<String?>(null) }
    var autoSubmitting by remember(state.mode, step) { mutableStateOf(false) }

    val isInputLocked = state.isBusy || autoSubmitting

    val headerTitle = when (state.mode) {
        VaultScreenMode.SetupPin -> if (step == 0) {
            liquidText("设置保险箱 PIN 码", "Set Vault PIN")
        } else {
            liquidText("再次确认 PIN 码", "Confirm Vault PIN")
        }

        VaultScreenMode.VerifyPin -> liquidText("解锁私密视频保险箱", "Unlock Private Vault")

        VaultScreenMode.ChangePin -> when (step) {
            0 -> liquidText("验证当前 PIN 码", "Enter Current PIN")
            1 -> liquidText("输入新的 PIN 码", "Enter New PIN")
            else -> liquidText("再次确认新 PIN 码", "Confirm New PIN")
        }

        VaultScreenMode.RemovePin -> liquidText("验证当前 PIN 码", "Enter Current PIN")

        VaultScreenMode.Unlocked -> ""
    }

    val helperTip = when (state.mode) {
        VaultScreenMode.SetupPin -> liquidText(
            "请输入 4 位数字密码（采用 PBKDF2 加盐安全哈希）",
            "Enter a 4-digit PIN",
        )
        VaultScreenMode.VerifyPin -> liquidText(
            "请输入 4 位 PIN 码（输满自动解锁），或使用生物识别",
            "Enter 4-digit PIN or use Biometrics",
        )
        VaultScreenMode.ChangePin -> liquidText(
            "密码为 4 位数字，输满自动校验",
            "PIN must be 4 digits",
        )
        VaultScreenMode.RemovePin -> liquidText(
            "验证通过后将清除密码，后续可直接进入保险箱",
            "After verification, vault can be opened without a PIN",
        )
        VaultScreenMode.Unlocked -> ""
    }

    val setupMismatchError = liquidText(
        "两次输入的密码不一致，请重新设置",
        "PINs do not match. Please try again.",
    )
    val changeMismatchError = liquidText(
        "两次输入的新密码不一致，请重试",
        "New PINs do not match. Please try again.",
    )

    fun submitCurrentInput(candidatePin: String) {
        if (candidatePin.length != VAULT_PIN_LENGTH) {
            return
        }
        localError = null
        latestCallbacks.onClearError()

        when (state.mode) {
            VaultScreenMode.VerifyPin -> {
                autoSubmitting = true
                latestCallbacks.onSubmitVerifyPin(candidatePin)
            }

            VaultScreenMode.SetupPin -> {
                if (step == 0) {
                    firstPin = candidatePin
                    pinInput = ""
                    step = 1
                } else if (candidatePin != firstPin) {
                    localError = setupMismatchError
                    firstPin = ""
                    pinInput = ""
                    step = 0
                } else {
                    autoSubmitting = true
                    latestCallbacks.onSubmitSetupPin(candidatePin)
                }
            }

            VaultScreenMode.ChangePin -> {
                when (step) {
                    0 -> {
                        verifiedOldPin = candidatePin
                        pinInput = ""
                        step = 1
                    }
                    1 -> {
                        firstPin = candidatePin
                        pinInput = ""
                        step = 2
                    }
                    else -> {
                        if (candidatePin != firstPin) {
                            localError = changeMismatchError
                            firstPin = ""
                            pinInput = ""
                            step = 1
                        } else {
                            autoSubmitting = true
                            latestCallbacks.onSubmitChangePin(verifiedOldPin, candidatePin)
                        }
                    }
                }
            }

            VaultScreenMode.RemovePin -> {
                autoSubmitting = true
                latestCallbacks.onSubmitRemovePin(candidatePin)
            }

            VaultScreenMode.Unlocked -> Unit
        }
    }

    fun appendDigit(digit: String) {
        if (isInputLocked || pinInput.length >= VAULT_PIN_LENGTH) {
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        localError = null
        latestCallbacks.onClearError()
        pinInput += digit
    }

    // 输满 4 位后短暂停顿，让第 4 个圆点清晰点亮再自动触发验证或进入下一步
    LaunchedEffect(pinInput, state.mode, step) {
        if (pinInput.length != VAULT_PIN_LENGTH || state.isBusy || autoSubmitting) {
            return@LaunchedEffect
        }
        delay(AUTO_SUBMIT_DELAY_MS)
        submitCurrentInput(pinInput)
    }

    // 外部校验失败时清空输入并解除锁定；设置或修改模式失败时回退至第 0 步重新输入
    LaunchedEffect(state.errorMessage, state.isBusy, state.mode) {
        if (!state.isBusy && !state.errorMessage.isNullOrBlank()) {
            pinInput = ""
            localError = null
            autoSubmitting = false
            if (state.mode == VaultScreenMode.ChangePin || state.mode == VaultScreenMode.SetupPin) {
                step = 0
                verifiedOldPin = ""
                firstPin = ""
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LiquidLargeTitleTopBar(
            title = liquidText("私密保险箱", "Private Vault"),
            collapseFraction = 1f,
            onBackClick = callbacks.onBackClick,
            backdrop = backdrop,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = statusBarTopDp + 76.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            backdrop = backdrop,
                            spec = LiquidGlassSpecs.FloatingButton,
                            variant = LiquidGlassVariant.RegularThin,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = LiquidGlassVariant.Tinted.IceBlue,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = headerTitle,
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = helperTip,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(22.dp))

                // 固定 4 位 PIN 圆点指示条
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (i in 0 until VAULT_PIN_LENGTH) {
                        val filled = i < pinInput.length
                        val dotColor = if (filled) LiquidGlassVariant.Tinted.IceBlue else Color.Transparent
                        val borderColor = if (filled) {
                            LiquidGlassVariant.Tinted.IceBlue
                        } else {
                            colors.textSecondary.copy(alpha = 0.45f)
                        }
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(
                                    width = 1.5.dp,
                                    color = borderColor,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }

                val displayError = localError ?: state.errorMessage
                if (!displayError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = displayError,
                        color = LiquidGlassVariant.Tinted.DangerRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // RegularThin 流体触控追光数字圆键 + 跨按键边缘临近高光漫射（02:03）
            var keypadRootOrigin by remember { mutableStateOf(Offset.Zero) }
            var activePinTouchRoot by remember { mutableStateOf<Offset?>(null) }
            val showBiometricOrb = state.mode == VaultScreenMode.VerifyPin &&
                state.biometricAvailable &&
                state.biometricEnabled

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 316.dp)
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            keypadRootOrigin = coords.positionInRoot()
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial,
                            )
                            activePinTouchRoot = keypadRootOrigin + down.position
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val activePointer = event.changes.firstOrNull {
                                        it.id == down.id && it.pressed
                                    } ?: event.changes.firstOrNull { it.pressed }
                                    if (activePointer == null) {
                                        break
                                    }
                                    activePinTouchRoot = keypadRootOrigin + activePointer.position
                                }
                            } finally {
                                activePinTouchRoot = null
                            }
                        }
                    },
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                )
                rows.forEach { rowDigits ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        rowDigits.forEach { digit ->
                            PinKeyButton(
                                text = digit,
                                enabled = !isInputLocked,
                                backdrop = backdrop,
                                activeTouchRootOffset = activePinTouchRoot,
                                onClick = { appendDigit(digit) },
                            )
                        }
                    }
                }

                // 末行：生物识别圆球（或占位） / 0 / 退格圆球（全圆球共享跨按键临近边缘照亮）
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showBiometricOrb) {
                        PinActionOrbButton(
                            icon = Icons.Rounded.Fingerprint,
                            contentDescription = liquidText("使用指纹 / 面容解锁", "Unlock with Biometrics"),
                            enabled = !isInputLocked,
                            backdrop = backdrop,
                            activeTouchRootOffset = activePinTouchRoot,
                            tint = LiquidGlassVariant.Tinted.IceBlue,
                            onClick = callbacks.onRequestBiometricUnlock,
                        )
                    } else {
                        Spacer(modifier = Modifier.size(70.dp))
                    }
                    PinKeyButton(
                        text = "0",
                        enabled = !isInputLocked,
                        backdrop = backdrop,
                        activeTouchRootOffset = activePinTouchRoot,
                        onClick = { appendDigit("0") },
                    )
                    PinActionOrbButton(
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = liquidText("删除一位", "Backspace"),
                        enabled = !isInputLocked && pinInput.isNotEmpty(),
                        backdrop = backdrop,
                        activeTouchRootOffset = activePinTouchRoot,
                        onClick = {
                            if (!isInputLocked && pinInput.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pinInput = pinInput.dropLast(1)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    text: String,
    enabled: Boolean,
    backdrop: Backdrop,
    activeTouchRootOffset: Offset?,
    onClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(70.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
            .liquidTouchFeedback(
                enabled = enabled,
                expandScale = 1.06f,
                interactionSource = interactionSource,
            )
            .liquidGlass(
                shape = CircleShape,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.FloatingButton,
                variant = LiquidGlassVariant.RegularThin,
            )
            .liquidProximityRimGlow(
                globalTouchRootOffset = activeTouchRootOffset,
                shape = CircleShape,
                radius = 122.dp,
                maxAlpha = 0.84f,
            )
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.textPrimary,
            style = TextStyle(
                fontSize = 25.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
private fun PinActionOrbButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    backdrop: Backdrop,
    activeTouchRootOffset: Offset?,
    onClick: () -> Unit,
    tint: Color = LiquidPlayerTheme.colors.textPrimary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(70.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .liquidTouchFeedback(
                enabled = enabled,
                expandScale = 1.06f,
                interactionSource = interactionSource,
            )
            .liquidGlass(
                shape = CircleShape,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.FloatingButton,
                variant = LiquidGlassVariant.RegularThin,
            )
            .liquidProximityRimGlow(
                globalTouchRootOffset = activeTouchRootOffset,
                shape = CircleShape,
                radius = 122.dp,
                maxAlpha = 0.84f,
            )
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun UnlockedVaultLibraryContent(
    state: PrivateVaultUiState,
    callbacks: PrivateVaultCallbacks,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val reduceMotion = LocalLiquidAccessibility.current.reduceMotion
    val modalHost = LocalLiquidModalHostState.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val statusBarTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val collapseRangePx = with(density) { 56.dp.toPx() }.coerceAtLeast(1f)
    val isChinese = liquidText("zh", "en") == "zh"

    val selectedIds = remember { mutableStateListOf<String>() }
    var selectionMode by remember { mutableStateOf(false) }

    val inSubFolder = state.currentFolderId != null
    val selectedIdSet = selectedIds.toSet()
    val selectedVideos = if (selectionMode && selectedIdSet.isNotEmpty()) {
        state.videos.filter { it.id in selectedIdSet }
    } else {
        emptyList()
    }

    fun exitSelectionMode() {
        selectionMode = false
        selectedIds.clear()
    }

    // 切换目录时自动退出多选，避免跨目录残留选中项
    LaunchedEffect(state.currentFolderId) {
        exitSelectionMode()
    }

    // 当前目录视频列表变更时（如被移走或删除），剔除已不存在的选中 ID
    LaunchedEffect(state.videos) {
        if (selectedIds.isNotEmpty()) {
            val validIds = state.videos.map { it.id }.toSet()
            selectedIds.removeAll { it !in validIds }
            if (selectedIds.isEmpty()) {
                selectionMode = false
            }
        }
    }

    // 系统物理返回键分层处理：优先退出多选，其次返回上级文件夹
    BackHandler(enabled = selectionMode) {
        exitSelectionMode()
    }
    BackHandler(enabled = !selectionMode && inSubFolder) {
        callbacks.onNavigateFolderUp()
    }

    val usesRealtimeBackdrop = LocalGlassRenderTier.current.usesRealtimeBackdrop
    val wallBackdrop = LocalWallBackdrop.current
    val listBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null
    val chromeBackdrop: Backdrop = if (listBackdrop != null) {
        rememberCombinedBackdrop(wallBackdrop, listBackdrop)
    } else {
        emptyBackdrop()
    }

    fun toggleSelect(videoId: String) {
        if (videoId in selectedIds) {
            selectedIds.remove(videoId)
        } else {
            selectedIds.add(videoId)
        }
    }

    fun replaceSelection(newIds: Set<String>) {
        selectedIds.clear()
        selectedIds.addAll(newIds)
    }

    fun promptCreateFolder() {
        coroutineScope.launch {
            val res = modalHost.requestTextInput(
                title = if (inSubFolder) "新建子文件夹" else "新建文件夹",
                confirmLabel = "创建",
                dismissLabel = "取消",
                placeholder = "请输入文件夹名称",
                validator = ::validateVaultFolderNameInput,
            )
            if (res is LiquidTextInputResult.Confirmed) {
                callbacks.onCreateFolder(res.value.trim(), state.currentFolderId)
            }
        }
    }

    fun openMoveVideosSheet(targetVideos: List<VaultVideoUi>) {
        if (targetVideos.isEmpty()) return
        val currentCommonFolderId = targetVideos.map { it.folderId }.distinct().singleOrNull()
        val hasSingleSource = targetVideos.map { it.folderId }.distinct().size == 1

        modalHost.showBottomSheet(
            title = "移动到文件夹",
            subtitle = "已选择 ${targetVideos.size} 个私密视频",
        ) { dismiss ->
            VaultSheetActionRow(
                icon = Icons.Rounded.CreateNewFolder,
                label = liquidText("新建文件夹并移入", "New Folder & Move Here"),
                onClick = {
                    dismiss()
                    coroutineScope.launch {
                        val res = modalHost.requestTextInput(
                            title = "新建文件夹并移入",
                            confirmLabel = "创建并移入",
                            dismissLabel = "取消",
                            placeholder = "请输入文件夹名称",
                            validator = ::validateVaultFolderNameInput,
                        )
                        if (res is LiquidTextInputResult.Confirmed) {
                            callbacks.onCreateFolderAndMoveVideos(
                                res.value.trim(),
                                state.currentFolderId,
                                targetVideos,
                            )
                            selectionMode = false
                            selectedIds.clear()
                        }
                    }
                },
            )
            LiquidGlassDivider(horizontalPadding = 4.dp, modifier = Modifier.padding(vertical = 4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                val alreadyInRoot = hasSingleSource && currentCommonFolderId == null
                VaultFolderDestinationRow(
                    name = liquidText("保险箱根目录", "Vault Root"),
                    depth = 0,
                    videoCount = null,
                    isCurrentLocation = alreadyInRoot,
                    onClick = {
                        dismiss()
                        if (!alreadyInRoot) {
                            callbacks.onMoveVideosToFolder(targetVideos, null)
                            selectionMode = false
                            selectedIds.clear()
                        }
                    },
                )
                state.allFolders.forEach { folder ->
                    val isCurrent = hasSingleSource && currentCommonFolderId == folder.id
                    VaultFolderDestinationRow(
                        name = folder.name,
                        depth = folder.depth + 1,
                        videoCount = folder.totalVideoCount,
                        isCurrentLocation = isCurrent,
                        onClick = {
                            dismiss()
                            if (!isCurrent) {
                                callbacks.onMoveVideosToFolder(targetVideos, folder.id)
                                selectionMode = false
                                selectedIds.clear()
                            }
                        },
                    )
                }
            }
        }
    }

    fun openMoveFolderSheet(movingFolder: VaultFolderUi) {
        val excludedIds = collectSubtreeFolderUiIds(state.allFolders, movingFolder.id)
        val selectableFolders = state.allFolders.filter { it.id !in excludedIds }

        modalHost.showBottomSheet(
            title = "移动文件夹",
            subtitle = "将「${movingFolder.name}」移至目标目录",
        ) { dismiss ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                val alreadyInRoot = movingFolder.parentFolderId == null
                VaultFolderDestinationRow(
                    name = liquidText("保险箱根目录", "Vault Root"),
                    depth = 0,
                    videoCount = null,
                    isCurrentLocation = alreadyInRoot,
                    onClick = {
                        dismiss()
                        if (!alreadyInRoot) {
                            callbacks.onMoveFolder(movingFolder, null)
                        }
                    },
                )
                selectableFolders.forEach { target ->
                    val isCurrentParent = movingFolder.parentFolderId == target.id
                    VaultFolderDestinationRow(
                        name = target.name,
                        depth = target.depth + 1,
                        videoCount = target.totalVideoCount,
                        isCurrentLocation = isCurrentParent,
                        onClick = {
                            dismiss()
                            if (!isCurrentParent) {
                                callbacks.onMoveFolder(movingFolder, target.id)
                            }
                        },
                    )
                }
            }
        }
    }

    fun promptDeleteFolder(folder: VaultFolderUi) {
        val isEmptyFolder = folder.totalVideoCount == 0 && folder.directSubFolderCount == 0
        if (isEmptyFolder) {
            coroutineScope.launch {
                val res = modalHost.showAlert(
                    title = "删除文件夹",
                    message = "确认删除空文件夹「${folder.name}」？",
                    confirmLabel = "删除",
                    dismissLabel = "取消",
                    destructiveConfirm = true,
                )
                if (res == LiquidAlertResult.Confirmed) {
                    callbacks.onDeleteFolderKeepVideos(folder)
                }
            }
            return
        }

        val contentSummary = buildString {
            if (folder.totalVideoCount > 0) {
                append("${folder.totalVideoCount} 个私密视频")
            }
            if (folder.directSubFolderCount > 0) {
                if (isNotEmpty()) append("、")
                append("${folder.directSubFolderCount} 个子文件夹")
            }
        }

        modalHost.showBottomSheet(
            title = "删除文件夹「${folder.name}」",
            subtitle = "当前包含 $contentSummary，请选择处理方式",
        ) { dismiss ->
            VaultSheetActionRow(
                icon = Icons.Rounded.FolderOpen,
                label = liquidText("仅删除文件夹（保留视频）", "Remove Folder Only (Keep Videos)"),
                subtitle = liquidText(
                    "文件夹内的视频和子文件夹将安全移回上一级目录",
                    "Videos and subfolders will be moved up one level",
                ),
                onClick = {
                    dismiss()
                    callbacks.onDeleteFolderKeepVideos(folder)
                },
            )
            LiquidGlassDivider(horizontalPadding = 4.dp, modifier = Modifier.padding(vertical = 4.dp))
            VaultSheetActionRow(
                icon = Icons.Rounded.DeleteOutline,
                label = liquidText("连同内部视频彻底删除", "Delete Folder & All Videos"),
                subtitle = liquidText(
                    "将永久删除该目录及子目录内的全部私密视频，无法恢复",
                    "Permanently erase all private videos inside",
                ),
                danger = true,
                onClick = {
                    dismiss()
                    coroutineScope.launch {
                        val confirm = modalHost.showAlert(
                            title = "确认彻底删除全部内容",
                            message = "即将永久删除文件夹「${folder.name}」及其中的 ${folder.totalVideoCount} 个私密视频，删除后无法恢复。",
                            confirmLabel = "彻底删除",
                            dismissLabel = "取消",
                            destructiveConfirm = true,
                        )
                        if (confirm == LiquidAlertResult.Confirmed) {
                            callbacks.onDeleteFolderWithContents(folder)
                        }
                    }
                },
            )
        }
    }

    fun triggerAddVideos() {
        if (!state.isUsingExternalPrivateFolder) {
            val title = if (isChinese) "需要所有文件访问权限" else "All Files Access Recommended"
            val message = if (isChinese) {
                "授予后，视频将直接移至 .LiquidPlayer/.privateFolder/ 隐藏目录，卸载应用不会丢失。暂不授权则会拷贝到应用目录（卸载会丢失）。"
            } else {
                "Grant All Files Access to move videos into .LiquidPlayer/.privateFolder/ so they survive uninstall. Otherwise they are copied into app storage."
            }
            val confirmLabel = if (isChinese) "去授权" else "Grant"
            val neutralLabel = if (isChinese) "暂不授权，继续导入" else "Continue"
            val dismissLabel = if (isChinese) "取消" else "Cancel"
            coroutineScope.launch {
                val choice = modalHost.showAlert(
                    title = title,
                    message = message,
                    confirmLabel = confirmLabel,
                    neutralLabel = neutralLabel,
                    dismissLabel = dismissLabel,
                )
                when (choice) {
                    LiquidAlertResult.Confirmed -> callbacks.onRequestAllFilesAccess()
                    LiquidAlertResult.Neutral -> callbacks.onAddVideosToVault()
                    else -> Unit
                }
            }
        } else {
            callbacks.onAddVideosToVault()
        }
    }

    fun openFolderActionsSheet(folder: VaultFolderUi) {
        val subtitleText = formatVaultFolderInfoText(folder, isChinese)
        modalHost.showBottomSheet(
            title = folder.name,
            subtitle = subtitleText,
        ) { dismiss ->
            VaultSheetActionRow(
                icon = Icons.Rounded.FolderOpen,
                label = liquidText("打开文件夹", "Open Folder"),
                onClick = {
                    dismiss()
                    callbacks.onOpenFolder(folder)
                },
            )
            VaultSheetActionRow(
                icon = Icons.Rounded.DriveFileRenameOutline,
                label = liquidText("重命名文件夹", "Rename Folder"),
                onClick = {
                    dismiss()
                    coroutineScope.launch {
                        val res = modalHost.requestTextInput(
                            title = "重命名文件夹",
                            initialValue = folder.name,
                            confirmLabel = "保存",
                            dismissLabel = "取消",
                            validator = ::validateVaultFolderNameInput,
                        )
                        if (res is LiquidTextInputResult.Confirmed) {
                            callbacks.onRenameFolder(folder, res.value.trim())
                        }
                    }
                },
            )
            VaultSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                label = liquidText("移动到其他文件夹", "Move Folder"),
                onClick = {
                    dismiss()
                    openMoveFolderSheet(folder)
                },
            )
            if (folder.totalVideoCount > 0) {
                VaultSheetActionRow(
                    icon = Icons.Rounded.Download,
                    label = liquidText(
                        "移出私密文件夹 (${folder.totalVideoCount})",
                        "Move Out (${folder.totalVideoCount})",
                    ),
                    onClick = {
                        dismiss()
                        callbacks.onExportFolderToGallery(folder)
                    },
                )
            }
            LiquidGlassDivider(horizontalPadding = 4.dp, modifier = Modifier.padding(vertical = 4.dp))
            VaultSheetActionRow(
                icon = Icons.Rounded.DeleteOutline,
                label = liquidText("删除文件夹", "Delete Folder"),
                danger = true,
                onClick = {
                    dismiss()
                    promptDeleteFolder(folder)
                },
            )
        }
    }

    fun openVideoActionsSheet(video: VaultVideoUi) {
        modalHost.showBottomSheet(
            title = video.displayName,
            subtitle = formatFileSize(video.sizeBytes),
        ) { dismiss ->
            VaultSheetActionRow(
                icon = Icons.Rounded.PlayArrow,
                label = liquidText("立即播放", "Play Now"),
                onClick = {
                    dismiss()
                    callbacks.onPlayVaultVideo(video, state.videos)
                },
            )
            VaultSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                label = liquidText("移动到文件夹", "Move to Folder"),
                onClick = {
                    dismiss()
                    openMoveVideosSheet(listOf(video))
                },
            )
            VaultSheetActionRow(
                icon = Icons.Rounded.CameraAlt,
                label = liquidText("调整封面", "Adjust Cover"),
                onClick = {
                    dismiss()
                    callbacks.onEditVideoCover(video)
                },
            )
            VaultSheetActionRow(
                icon = Icons.Rounded.Download,
                label = liquidText("移出私密文件夹", "Move Out"),
                onClick = {
                    dismiss()
                    callbacks.onExportSelectedToGallery(listOf(video))
                },
            )
            LiquidGlassDivider(horizontalPadding = 4.dp, modifier = Modifier.padding(vertical = 4.dp))
            VaultSheetActionRow(
                icon = Icons.Rounded.DeleteOutline,
                label = liquidText("彻底删除", "Delete Permanently"),
                danger = true,
                onClick = {
                    dismiss()
                    coroutineScope.launch {
                        val confirm = modalHost.showAlert(
                            title = "确认彻底删除",
                            message = "将永久物理擦除「${video.displayName}」，无法恢复。",
                            confirmLabel = "彻底删除",
                            dismissLabel = "取消",
                            destructiveConfirm = true,
                        )
                        if (confirm == LiquidAlertResult.Confirmed) {
                            callbacks.onDeleteSelectedVideos(listOf(video))
                        }
                    }
                },
            )
        }
    }

    val topSubtitle = when {
        selectionMode -> if (selectedIds.isEmpty()) {
            liquidText("沿左侧复选框滑动或长按拖动可连选", "Slide checkboxes or hold & drag to multi-select")
        } else {
            val totalBytes = selectedVideos.sumOf { it.sizeBytes }
            liquidText(
                "共 ${state.videos.size} 项 · ${formatFileSize(totalBytes)}",
                "${state.videos.size} total · ${formatFileSize(totalBytes)}",
            )
        }
        inSubFolder -> {
            val folderCount = state.folders.size
            val videoCount = state.videos.size
            when {
                folderCount > 0 && videoCount > 0 -> liquidText(
                    "$folderCount 个文件夹 · $videoCount 个视频",
                    "$folderCount folders · $videoCount videos",
                )
                folderCount > 0 -> liquidText("$folderCount 个子文件夹", "$folderCount folders")
                videoCount > 0 -> liquidText("$videoCount 个私密视频", "$videoCount videos")
                else -> liquidText("空文件夹 · 防截屏已开启", "Empty folder · FLAG_SECURE")
            }
        }
        state.allFolders.isNotEmpty() || state.totalVaultVideoCount > 0 -> {
            if (state.allFolders.isNotEmpty()) {
                liquidText(
                    "${state.allFolders.size} 个文件夹 · ${state.totalVaultVideoCount} 个视频 · 防截屏",
                    "${state.allFolders.size} folders · ${state.totalVaultVideoCount} videos · Secure",
                )
            } else {
                liquidText(
                    "${state.totalVaultVideoCount} 个私密视频 · 防截屏已开启",
                    "${state.totalVaultVideoCount} encrypted · FLAG_SECURE",
                )
            }
        }
        else -> null
    }

    val vaultListState = rememberLazyListState()
    val scrollCollapseFraction by remember(vaultListState, collapseRangePx) {
        derivedStateOf {
            vaultListState.scrollCollapseFraction(collapseRangePx)
        }
    }
    val effectiveCollapseFraction = if (selectionMode) 1f else scrollCollapseFraction

    val vaultVideoKeys = remember(state.videos) { state.videos.map { it.id } }
    val topContentPad = statusBarTopDp + 72.dp
    val bottomListPad = if (selectionMode) navBarBottomDp + 100.dp else navBarBottomDp + 36.dp

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = vaultListState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topContentPad,
                bottom = bottomListPad,
            ),
            modifier = Modifier
                .fillMaxSize()
                .then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier)
                .lazyListDragSelect(
                    listState = vaultListState,
                    orderedKeys = vaultVideoKeys,
                    selectionMode = selectionMode,
                    selectedKeys = selectedIdSet,
                    onEnterSelectionMode = {
                        if (!selectionMode) selectionMode = true
                    },
                    onExitSelectionMode = ::exitSelectionMode,
                    onSelectionChange = ::replaceSelection,
                    topAutoScrollThreshold = topContentPad + 36.dp,
                    bottomAutoScrollThreshold = bottomListPad + 36.dp,
                ),
        ) {
            // 根目录纯净分组防卸载丢失提示条（InsetGroupedSectionCard，点击右上角关闭后不再提醒）
            if (!inSubFolder && state.showStorageNotice) {
                item(key = "vault_uninstall_warning") {
                    InsetGroupedSectionCard(
                        shape = ContinuousRoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.warning.copy(alpha = if (isNight) 0.08f else 0.06f)),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = colors.warning,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .padding(top = 1.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (state.isUsingExternalPrivateFolder) {
                                            liquidText("私密文件夹存储说明", "Private Folder Storage")
                                        } else {
                                            liquidText("安全存储提醒（当前为应用目录回退）", "Important: App Storage Fallback")
                                        },
                                        color = colors.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(end = 28.dp),
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (state.isUsingExternalPrivateFolder) {
                                            liquidText(
                                                "隐藏视频直接移动至 .LiquidPlayer/.privateFolder/（无后缀时间戳命名，不加密；旧版密文仍兼容播放），卸载应用不会丢失。移出时将统一移至 Movies/LiquidPlayer/。",
                                                "Videos are moved to .LiquidPlayer/.privateFolder/ as extensionless timestamps (unencrypted; legacy encrypted files remain readable) and survive uninstall. Moving out restores them to Movies/LiquidPlayer/.",
                                            )
                                        } else {
                                            liquidText(
                                                "未授予“所有文件访问权限”，当前视频暂存于应用目录（不加密），卸载应用会同步删除。授权后将直接瞬移至 .LiquidPlayer/.privateFolder/ 且卸载不丢失。",
                                                "Without All Files Access, videos are copied into app storage (unencrypted) and will be deleted on uninstall. Grant access to store them in .LiquidPlayer/.privateFolder/.",
                                            )
                                        },
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                    )
                                }
                            }

                            LiquidIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = liquidText("关闭提示，不再提醒", "Dismiss reminder"),
                                onClick = callbacks.onDismissStorageNotice,
                                size = 30.dp,
                                touchMinSize = 40.dp,
                                iconSize = 18.dp,
                                tint = colors.textSecondary,
                                useGlassBackground = false,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 2.dp),
                            )
                        }
                    }
                }
            }

            // 子文件夹面包屑导航条
            if (inSubFolder && state.folderBreadcrumbs.isNotEmpty()) {
                item(key = "vault_breadcrumbs") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        item {
                            LiquidGlassPillBadge(
                                text = liquidText("保险箱根目录", "Vault Root"),
                                modifier = Modifier.clickable {
                                    callbacks.onNavigateFolderBreadcrumb(null)
                                },
                            )
                        }
                        items(state.folderBreadcrumbs) { (folderId, folderName) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                LiquidGlassPillBadge(
                                    text = folderName,
                                    tintColor = if (folderId == state.currentFolderId) {
                                        LiquidGlassVariant.Tinted.IceBlue
                                    } else {
                                        Color.Unspecified
                                    },
                                    modifier = Modifier.clickable {
                                        if (folderId != state.currentFolderId) {
                                            callbacks.onNavigateFolderBreadcrumb(folderId)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (state.isBusy) {
                item(key = "vault_busy") {
                    InsetGroupedSectionCard(
                        shape = ContinuousRoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = state.busyMessage ?: liquidText("正在处理中…", "Processing…"),
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LiquidGlassProgressBar(progress = null)
                        }
                    }
                }
            }

            if (state.folders.isEmpty() && state.videos.isEmpty() && !state.isBusy) {
                item(key = "vault_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = if (inSubFolder) Icons.Rounded.FolderOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (inSubFolder) {
                                liquidText("此文件夹内暂无内容", "This Folder Is Empty")
                            } else {
                                liquidText("保险箱内暂无私密视频", "No Private Videos Yet")
                            },
                            color = colors.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (inSubFolder) {
                                liquidText("可直接导入私密视频，或继续创建子文件夹分类整理", "Import videos here or create a subfolder")
                            } else {
                                liquidText("点击右上角新建文件夹、导入视频，或在视频库选择「移入私密保险箱」", "Create folders, tap +, or move videos from library")
                            },
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiquidCapsuleButton(
                                text = if (inSubFolder) {
                                    liquidText("导入到此文件夹", "Add Videos")
                                } else {
                                    liquidText("导入私密视频", "Add Videos")
                                },
                                icon = Icons.Rounded.Add,
                                onClick = ::triggerAddVideos,
                                emphasized = true,
                                tintVariant = LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.IceBlue),
                                backdrop = wallBackdrop,
                            )
                            LiquidCapsuleButton(
                                text = if (inSubFolder) {
                                    liquidText("新建子文件夹", "New Folder")
                                } else {
                                    liquidText("新建文件夹", "New Folder")
                                },
                                icon = Icons.Rounded.CreateNewFolder,
                                onClick = ::promptCreateFolder,
                                emphasized = false,
                                backdrop = wallBackdrop,
                            )
                        }
                    }
                }
            } else {
                if (state.folders.isNotEmpty()) {
                    itemsIndexed(
                        items = state.folders,
                        key = { _, folder -> "vault_folder_${folder.id}" },
                    ) { index, folder ->
                        VaultFolderRowCard(
                            folder = folder,
                            selectionMode = selectionMode,
                            showBottomDivider = index < state.folders.lastIndex || state.videos.isNotEmpty(),
                            thumbnailContent = thumbnailContent,
                            onClick = {
                                if (!selectionMode) {
                                    callbacks.onOpenFolder(folder)
                                }
                            },
                            onMoreClick = {
                                if (!selectionMode) {
                                    openFolderActionsSheet(folder)
                                }
                            },
                        )
                    }
                }

                itemsIndexed(
                    items = state.videos,
                    key = { _, video -> video.id },
                ) { index, video ->
                    val isSelected = video.id in selectedIdSet
                    VaultVideoRowCard(
                        video = video,
                        selectionMode = selectionMode,
                        selected = isSelected,
                        showBottomDivider = index < state.videos.lastIndex,
                        thumbnailContent = thumbnailContent,
                        onClick = {
                            if (selectionMode) {
                                toggleSelect(video.id)
                            } else {
                                callbacks.onPlayVaultVideo(video, state.videos)
                            }
                        },
                        onToggleSelect = { toggleSelect(video.id) },
                        onMoreClick = { openVideoActionsSheet(video) },
                    )
                }
            }
        }

        // 顶部渐进边缘羽化层 + 呼吸感大标题顶栏
        LiquidScrollEdgeEffect(
            scrollFraction = scrollCollapseFraction,
            backdrop = chromeBackdrop,
            height = statusBarTopDp + 64.dp,
            isTop = true,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        LiquidLargeTitleTopBar(
            title = when {
                selectionMode -> liquidText("已选择 ${selectedVideos.size} 项", "${selectedVideos.size} Selected")
                inSubFolder -> state.currentFolderName ?: liquidText("文件夹", "Folder")
                else -> liquidText("私密保险箱", "Private Vault")
            },
            subtitle = topSubtitle,
            collapseFraction = effectiveCollapseFraction,
            onBackClick = {
                when {
                    selectionMode -> exitSelectionMode()
                    inSubFolder -> callbacks.onNavigateFolderUp()
                    else -> callbacks.onBackClick()
                }
            },
            actions = {
                if (selectionMode) {
                    LiquidIconButton(
                        icon = Icons.Rounded.SelectAll,
                        contentDescription = liquidText("全选 / 取消全选", "Select All"),
                        onClick = {
                            if (selectedIds.size == state.videos.size) {
                                selectedIds.clear()
                            } else {
                                selectedIds.clear()
                                selectedIds.addAll(state.videos.map { it.id })
                            }
                        },
                        size = 38.dp,
                        touchMinSize = 40.dp,
                        iconSize = 19.dp,
                        useGlassBackground = false,
                    )
                } else {
                    LiquidIconButton(
                        icon = Icons.Rounded.CreateNewFolder,
                        contentDescription = liquidText("新建文件夹", "New Folder"),
                        onClick = ::promptCreateFolder,
                        size = 38.dp,
                        touchMinSize = 40.dp,
                        iconSize = 19.dp,
                        useGlassBackground = false,
                    )
                    LiquidIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = liquidText("导入私密视频", "Add Videos"),
                        onClick = ::triggerAddVideos,
                        size = 38.dp,
                        touchMinSize = 40.dp,
                        iconSize = 20.dp,
                        useGlassBackground = false,
                    )
                    if (state.videos.isNotEmpty()) {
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
                    if (!inSubFolder) {
                        LiquidIconButton(
                            icon = Icons.Rounded.Key,
                            contentDescription = if (state.hasVaultPin) {
                                liquidText("修改 PIN 密码", "Change PIN")
                            } else {
                                liquidText("设置 PIN 密码", "Set PIN")
                            },
                            onClick = callbacks.onRequestChangePinMode,
                            size = 38.dp,
                            touchMinSize = 40.dp,
                            iconSize = 18.dp,
                            useGlassBackground = false,
                        )
                    }
                }
            },
            backdrop = chromeBackdrop,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // 底部悬浮多选批量操作胶囊（移动 / 移出 / #FF453A 彻底删除）
        val batchEnter = remember(reduceMotion) {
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
        val batchExit = remember(reduceMotion) {
            if (reduceMotion) {
                fadeOut(animationSpec = tween(120))
            } else {
                fadeOut(animationSpec = tween(140)) +
                    scaleOut(targetScale = 0.94f, animationSpec = tween(140))
            }
        }

        AnimatedVisibility(
            visible = selectionMode,
            enter = batchEnter,
            exit = batchExit,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            VaultSelectionActionBar(
                actionsEnabled = selectedVideos.isNotEmpty(),
                backdrop = chromeBackdrop,
                onMoveToFolder = {
                    val targets = selectedVideos
                    if (targets.isNotEmpty()) {
                        openMoveVideosSheet(targets)
                    }
                },
                onExportToGallery = {
                    val targets = selectedVideos
                    if (targets.isNotEmpty()) {
                        callbacks.onExportSelectedToGallery(targets)
                        exitSelectionMode()
                    }
                },
                onDelete = {
                    val targets = selectedVideos
                    if (targets.isEmpty()) return@VaultSelectionActionBar
                    coroutineScope.launch {
                        val res = modalHost.showAlert(
                            title = "确认彻底删除",
                            message = "将永久删除选中的 ${targets.size} 个私密视频，无法恢复。",
                            confirmLabel = "彻底删除",
                            dismissLabel = "取消",
                            destructiveConfirm = true,
                        )
                        if (res == LiquidAlertResult.Confirmed) {
                            callbacks.onDeleteSelectedVideos(targets)
                            exitSelectionMode()
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun VaultSelectionActionBar(
    actionsEnabled: Boolean,
    backdrop: Backdrop,
    onMoveToFolder: () -> Unit,
    onExportToGallery: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidSelectionActionBar(
        backdrop = backdrop,
        modifier = modifier,
    ) {
        SelectionActionBarItem(
            icon = Icons.AutoMirrored.Rounded.DriveFileMove,
            label = liquidText("移动", "Move"),
            enabled = actionsEnabled,
            onClick = onMoveToFolder,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarItem(
            icon = Icons.Rounded.Download,
            label = liquidText("移出", "Move Out"),
            enabled = actionsEnabled,
            onClick = onExportToGallery,
            modifier = Modifier.weight(1f),
        )
        SelectionActionBarDivider()
        SelectionActionBarItem(
            icon = Icons.Rounded.DeleteOutline,
            label = liquidText("彻底删除", "Delete"),
            enabled = actionsEnabled,
            danger = true,
            onClick = onDelete,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun VaultVideoRowCard(
    video: VaultVideoUi,
    selectionMode: Boolean,
    selected: Boolean,
    showBottomDivider: Boolean,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onMoreClick: () -> Unit,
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
                    onCheckedChange = { onToggleSelect() },
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            VideoThumbnailBox(
                uri = video.thumbnailUri ?: video.thumbnailPath,
                durationMs = video.durationMs,
                progressFraction = 0f,
                cornerRadius = 12.dp,
                thumbnailContent = thumbnailContent,
                modifier = Modifier
                    .width(thumbWidth)
                    .aspectRatio(16f / 9f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.displayName,
                    color = colors.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(formatFileSize(video.sizeBytes))
                        if (video.originalRelativePath.isNotBlank()) {
                            append(" · ")
                            append(video.originalRelativePath)
                        }
                    },
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!selectionMode) {
                Spacer(modifier = Modifier.width(4.dp))
                BorderlessMoreActionButton(
                    contentDescription = liquidText("视频选项", "Video Options"),
                    onClick = onMoreClick,
                )
            }
        }
        if (showBottomDivider && !selected) {
            InsetRowHairlineDivider(startIndent = dividerStartIndent + 4.dp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultFolderRowCard(
    folder: VaultFolderUi,
    selectionMode: Boolean,
    showBottomDivider: Boolean,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val rowShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val thumbShape = remember { ContinuousRoundedCornerShape(12.dp) }
    val interactionSource = remember { MutableInteractionSource() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rowShape)
                .liquidPressHighlight(interactionSource, rowShape)
                .combinedClickable(
                    enabled = !selectionMode,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onMoreClick,
                )
                .padding(horizontal = 4.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(16f / 9f)
                    .clip(thumbShape)
                    .background(colors.surfaceVariant)
                    .posterInnerHairline(shape = thumbShape, isNight = isNight),
                contentAlignment = Alignment.Center,
            ) {
                if (!folder.coverThumbnailPath.isNullOrBlank()) {
                    if (thumbnailContent != null) {
                        thumbnailContent(folder.coverThumbnailPath, Modifier.fillMaxSize())
                    } else {
                        AsyncImage(
                            model = folder.coverThumbnailPath,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.26f)),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = if (!folder.coverThumbnailPath.isNullOrBlank()) {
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
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = buildVaultFolderInfoText(folder),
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
        if (showBottomDivider) {
            InsetRowHairlineDivider(startIndent = 112.dp)
        }
    }
}

@Composable
private fun buildVaultFolderInfoText(folder: VaultFolderUi): String {
    val isChinese = liquidText("zh", "en") == "zh"
    return formatVaultFolderInfoText(folder, isChinese)
}

private fun formatVaultFolderInfoText(folder: VaultFolderUi, isChinese: Boolean): String {
    if (folder.totalVideoCount == 0 && folder.directSubFolderCount == 0) {
        return if (isChinese) "空文件夹" else "Empty folder"
    }
    return buildString {
        if (folder.totalVideoCount > 0) {
            append(if (isChinese) "${folder.totalVideoCount} 个视频" else "${folder.totalVideoCount} videos")
        }
        if (folder.directSubFolderCount > 0) {
            if (isNotEmpty()) append(" · ")
            append(if (isChinese) "${folder.directSubFolderCount} 个子文件夹" else "${folder.directSubFolderCount} folders")
        }
        if (folder.totalSizeBytes > 0L) {
            if (isNotEmpty()) append(" · ")
            append(formatFileSize(folder.totalSizeBytes))
        }
    }
}

@Composable
private fun VaultSheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    subtitle: String? = null,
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = tint,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun VaultFolderDestinationRow(
    name: String,
    depth: Int,
    videoCount: Int?,
    isCurrentLocation: Boolean,
    onClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val indentDp = (10 + depth.coerceIn(0, 5) * 16).dp
    val rowShape = ContinuousRoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .thinOverlayFill(
                shape = rowShape,
                selected = isCurrentLocation,
                pressed = pressed && !isCurrentLocation,
            )
            .clip(rowShape)
            .clickable(
                enabled = !isCurrentLocation,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(start = indentDp, end = 10.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (depth == 0) Icons.Rounded.Lock else if (depth > 1) {
                Icons.Rounded.SubdirectoryArrowRight
            } else {
                Icons.Rounded.Folder
            },
            contentDescription = null,
            tint = if (isCurrentLocation) {
                colors.textSecondary.copy(alpha = 0.6f)
            } else {
                LiquidGlassVariant.Tinted.IceBlue
            },
            modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = name,
            color = if (isCurrentLocation) colors.textSecondary else colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isCurrentLocation) {
            Spacer(modifier = Modifier.width(8.dp))
            LiquidGlassPillBadge(
                text = liquidText("当前位置", "Current"),
            )
        } else if (videoCount != null && videoCount > 0) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$videoCount",
                color = colors.textSecondary,
                style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
            )
        }
    }
}

private fun validateVaultFolderNameInput(rawName: String): String? {
    val name = rawName.trim()
    if (name.isEmpty()) {
        return "文件夹名称不能为空"
    }
    if (name.length > 60) {
        return "文件夹名称不能超过 60 个字符"
    }
    if (name == "." || name == "..") {
        return "文件夹名称不能为 . 或 .."
    }
    if (name.any { ch -> ch == '/' || ch == '\\' || ch == '\n' || ch == '\r' || ch == '\u0000' }) {
        return "文件夹名称不能包含斜杠或换行符"
    }
    return null
}

private fun collectSubtreeFolderUiIds(
    allFolders: List<VaultFolderUi>,
    rootFolderId: String,
): Set<String> {
    val childrenByParent = allFolders.groupBy { it.parentFolderId }
    val visited = LinkedHashSet<String>()
    val queue = ArrayDeque<String>()
    visited.add(rootFolderId)
    queue.addLast(rootFolderId)
    while (queue.isNotEmpty()) {
        val currentId = queue.removeFirst()
        for (child in childrenByParent[currentId].orEmpty()) {
            if (visited.add(child.id)) {
                queue.addLast(child.id)
            }
        }
    }
    return visited
}
