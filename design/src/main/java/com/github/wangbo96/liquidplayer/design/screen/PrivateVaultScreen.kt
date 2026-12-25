package com.github.wangbo96.liquidplayer.design.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.components.LightweightGlassCard
import com.github.wangbo96.liquidplayer.design.components.LiquidAlertResult
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassCard
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassCheckbox
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHost
import com.github.wangbo96.liquidplayer.design.components.LiquidTopBar
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.rememberLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidBackdropContainer
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.model.VaultVideoUi
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.model.formatFileSize
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

/**
 * 私密保险箱页面所处状态模式。
 */
enum class VaultScreenMode {
    SetupPin,
    VerifyPin,
    ChangePin,
    Unlocked,
}

/**
 * 私密视频保险箱 UI 状态。
 */
@Immutable
data class PrivateVaultUiState(
    val mode: VaultScreenMode = VaultScreenMode.VerifyPin,
    val biometricAvailable: Boolean = false,
    val biometricEnabled: Boolean = true,
    val errorMessage: String? = null,
    val isBusy: Boolean = false,
    val busyMessage: String? = null,
    val videos: List<VaultVideoUi> = emptyList(),
)

/**
 * 私密视频保险箱页面回调集合。
 */
data class PrivateVaultCallbacks(
    val onBackClick: () -> Unit = {},
    val onSubmitSetupPin: (pin: String) -> Unit = {},
    val onSubmitVerifyPin: (pin: String) -> Unit = {},
    val onSubmitChangePin: (oldPin: String, newPin: String) -> Unit = { _, _ -> },
    val onRequestBiometricUnlock: () -> Unit = {},
    val onRequestChangePinMode: () -> Unit = {},
    val onAddVideosToVault: () -> Unit = {},
    val onPlayVaultVideo: (video: VaultVideoUi, queue: List<VaultVideoUi>) -> Unit = { _, _ -> },
    val onExportSelectedToGallery: (List<VaultVideoUi>) -> Unit = {},
    val onDeleteSelectedVideos: (List<VaultVideoUi>) -> Unit = {},
    val onClearError: () -> Unit = {},
)

/**
 * 私密视频保险箱完整液态玻璃页面（所在 Activity 须挂载 `FLAG_SECURE`）：
 * - 支持首次设置 4-6 位 PIN、校验解锁、修改 PIN 与指纹/面容快捷解锁按钮；
 * - 解锁后顶部醒目固定展示防卸载丢失提示条，并支持加密视频列表多选一键批量解密导回相册与彻底删除。
 */
@Composable
fun PrivateVaultScreen(
    state: PrivateVaultUiState,
    callbacks: PrivateVaultCallbacks,
    modifier: Modifier = Modifier,
    customWallpaperPath: String? = null,
    thumbnailContent: (@Composable (uri: String?, modifier: Modifier) -> Unit)? = null,
) {
    val modalHostState = rememberLiquidModalHostState()
    androidx.compose.runtime.CompositionLocalProvider(
        LocalLiquidModalHostState provides modalHostState,
    ) {
        LiquidBackdropContainer(
            modifier = modifier.fillMaxSize(),
            customWallpaperPath = customWallpaperPath,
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

    // 0: 首次输入 / 校验输入；1: 确认新 PIN（设置与修改模式）
    var step by remember(state.mode) { mutableStateOf(0) }
    var firstPin by remember(state.mode) { mutableStateOf("") }
    var verifiedOldPin by remember(state.mode) { mutableStateOf("") }
    var pinInput by remember(state.mode, step) { mutableStateOf("") }
    var localError by remember(state.mode) { mutableStateOf<String?>(null) }

    LaunchedEffect(state.errorMessage, state.mode) {
        if (!state.errorMessage.isNullOrBlank()) {
            pinInput = ""
            localError = null
            // 修改或设置 PIN 提交校验失败时回退至第 0 步，避免停留在确认步无法重输旧密码
            if (state.mode == VaultScreenMode.ChangePin || state.mode == VaultScreenMode.SetupPin) {
                step = 0
                verifiedOldPin = ""
                firstPin = ""
            }
        }
    }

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

        VaultScreenMode.Unlocked -> ""
    }

    val helperTip = when (state.mode) {
        VaultScreenMode.SetupPin -> liquidText("请输入 4-6 位数字密码（采用 PBKDF2 加盐安全哈希）", "Enter a 4-6 digit PIN")
        VaultScreenMode.VerifyPin -> liquidText("请输入 4-6 位 PIN 码，或使用生物识别快速解锁", "Enter PIN or use Biometrics")
        VaultScreenMode.ChangePin -> liquidText("密码长度为 4-6 位数字", "PIN must be 4-6 digits")
        VaultScreenMode.Unlocked -> ""
    }

    fun submitCurrentInput() {
        if (pinInput.length < 4) {
            localError = "请输入至少 4 位数字密码"
            return
        }
        localError = null
        callbacks.onClearError()

        when (state.mode) {
            VaultScreenMode.VerifyPin -> {
                callbacks.onSubmitVerifyPin(pinInput)
            }

            VaultScreenMode.SetupPin -> {
                if (step == 0) {
                    firstPin = pinInput
                    pinInput = ""
                    step = 1
                } else {
                    if (pinInput != firstPin) {
                        localError = "两次输入的密码不一致，请重新设置"
                        firstPin = ""
                        pinInput = ""
                        step = 0
                    } else {
                        callbacks.onSubmitSetupPin(pinInput)
                    }
                }
            }

            VaultScreenMode.ChangePin -> {
                when (step) {
                    0 -> {
                        verifiedOldPin = pinInput
                        pinInput = ""
                        step = 1
                    }
                    1 -> {
                        firstPin = pinInput
                        pinInput = ""
                        step = 2
                    }
                    else -> {
                        if (pinInput != firstPin) {
                            localError = "两次输入的新密码不一致，请重试"
                            firstPin = ""
                            pinInput = ""
                            step = 1
                        } else {
                            callbacks.onSubmitChangePin(verifiedOldPin, pinInput)
                        }
                    }
                }
            }

            VaultScreenMode.Unlocked -> Unit
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LiquidTopBar(
            title = liquidText("私密保险箱", "Private Vault"),
            onBackClick = callbacks.onBackClick,
            backdrop = backdrop,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 112.dp, bottom = 24.dp),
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
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.primary,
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

                // PIN 圆点指示条（4-6 位自适应）
                val totalDots = maxOf(4, pinInput.length.coerceAtMost(6))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (i in 0 until totalDots) {
                        val filled = i < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (filled) colors.primary else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (filled) colors.primary else colors.textSecondary.copy(alpha = 0.5f),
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
                        color = colors.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // 数字液态玻璃键盘 + 生物识别按钮
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 310.dp),
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                )
                rows.forEach { rowDigits ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        rowDigits.forEach { digit ->
                            PinKeyButton(
                                text = digit,
                                backdrop = backdrop,
                                onClick = {
                                    if (pinInput.length < 6) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        localError = null
                                        callbacks.onClearError()
                                        pinInput += digit
                                    }
                                },
                            )
                        }
                    }
                }

                // 末行：退格 / 0 / 确认对勾
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidIconButton(
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = liquidText("删除一位", "Backspace"),
                        onClick = {
                            if (pinInput.isNotEmpty()) {
                                pinInput = pinInput.dropLast(1)
                            }
                        },
                        size = 66.dp,
                        iconSize = 24.dp,
                        backdrop = backdrop,
                        spec = LiquidGlassSpecs.FloatingButton,
                    )
                    PinKeyButton(
                        text = "0",
                        backdrop = backdrop,
                        onClick = {
                            if (pinInput.length < 6) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                localError = null
                                callbacks.onClearError()
                                pinInput += "0"
                            }
                        },
                    )
                    LiquidIconButton(
                        icon = Icons.Rounded.Check,
                        contentDescription = liquidText("确认密码", "Confirm PIN"),
                        onClick = ::submitCurrentInput,
                        enabled = pinInput.length >= 4,
                        size = 66.dp,
                        iconSize = 26.dp,
                        tint = if (pinInput.length >= 4) colors.primary else colors.textSecondary,
                        backdrop = backdrop,
                        spec = LiquidGlassSpecs.FloatingButton,
                    )
                }

                if (state.mode == VaultScreenMode.VerifyPin && state.biometricAvailable && state.biometricEnabled) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LiquidCapsuleButton(
                        text = liquidText("使用指纹 / 面容解锁", "Unlock with Biometrics"),
                        icon = Icons.Rounded.Fingerprint,
                        onClick = callbacks.onRequestBiometricUnlock,
                        emphasized = false,
                        backdrop = backdrop,
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    text: String,
    backdrop: Backdrop,
    onClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    Box(
        modifier = Modifier
            .size(66.dp)
            .liquidGlass(
                shape = CircleShape,
                backdrop = backdrop,
                spec = LiquidGlassSpecs.FloatingButton,
            )
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.textPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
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
    val modalHost = LocalLiquidModalHostState.current
    val coroutineScope = rememberCoroutineScope()

    val selectedIds = remember { mutableStateListOf<String>() }
    var selectionMode by remember { mutableStateOf(false) }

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
            if (selectedIds.isEmpty()) selectionMode = false
        } else {
            selectedIds.add(videoId)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 104.dp,
                bottom = if (selectionMode) 120.dp else 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier),
        ) {
            // 醒目防卸载丢失警告提示条
            item(key = "vault_uninstall_warning") {
                LiquidGlassCard(
                    shape = ContinuousRoundedCornerShape(18.dp),
                    spec = LiquidGlassSpecs.Card.copy(
                        tintOverlay = colors.warning.copy(alpha = 0.14f),
                    ),
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(22.dp).padding(top = 1.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = liquidText("安全存储提醒（防卸载丢失）", "Important: App Sandbox Storage"),
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = liquidText(
                                    "私密视频已采用 AES-CTR 流式加密保存在本应用私有沙盒中，卸载 Liquid Player 或清除应用数据会同步销毁文件。卸载前请先多选并点击「导回相册」批量解密备份。",
                                    "Encrypted videos live inside the app sandbox and will be deleted if you uninstall Liquid Player. Use Export to Gallery before uninstalling.",
                                ),
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                }
            }

            if (state.isBusy) {
                item(key = "vault_busy") {
                    LightweightGlassCard(
                        shape = ContinuousRoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = state.busyMessage ?: liquidText("正在加密/解密处理中…", "Processing…"),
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

            if (state.videos.isEmpty() && !state.isBusy) {
                item(key = "vault_empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = liquidText("保险箱内暂无私密视频", "No Private Videos Yet"),
                            color = colors.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = liquidText("点击右上角 + 或在视频库菜单选择「移入私密保险箱」", "Tap + above or move videos from library"),
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        LiquidCapsuleButton(
                            text = liquidText("加密导入视频", "Add Private Videos"),
                            icon = Icons.Rounded.Add,
                            onClick = callbacks.onAddVideosToVault,
                            emphasized = true,
                        )
                    }
                }
            } else {
                items(items = state.videos, key = { it.id }) { video ->
                    val isSelected = video.id in selectedIds
                    LightweightGlassCard(
                        shape = ContinuousRoundedCornerShape(18.dp),
                        selected = isSelected,
                        contentPadding = PaddingValues(10.dp),
                        onClick = {
                            if (selectionMode) {
                                toggleSelect(video.id)
                            } else {
                                callbacks.onPlayVaultVideo(video, state.videos)
                            }
                        },
                        onLongClick = {
                            if (!selectionMode) {
                                selectionMode = true
                            }
                            toggleSelect(video.id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (selectionMode) {
                                LiquidGlassCheckbox(
                                    checked = isSelected,
                                    onCheckedChange = { toggleSelect(video.id) },
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            VideoThumbnailBox(
                                uri = video.thumbnailPath,
                                durationMs = video.durationMs,
                                progressFraction = 0f,
                                thumbnailContent = thumbnailContent,
                                modifier = Modifier
                                    .width(104.dp)
                                    .aspectRatio(16f / 9f),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.displayName,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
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
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 顶部悬浮液态顶栏
        LiquidTopBar(
            title = if (selectionMode) {
                liquidText("已选择 ${selectedIds.size} 项", "${selectedIds.size} Selected")
            } else {
                liquidText("私密保险箱", "Private Vault")
            },
            subtitle = if (!selectionMode && state.videos.isNotEmpty()) {
                liquidText("${state.videos.size} 个加密视频 · 防截屏已开启", "${state.videos.size} encrypted · FLAG_SECURE")
            } else {
                null
            },
            onBackClick = {
                if (selectionMode) {
                    selectionMode = false
                    selectedIds.clear()
                } else {
                    callbacks.onBackClick()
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
                        icon = Icons.Rounded.Add,
                        contentDescription = liquidText("导入私密视频", "Add Videos"),
                        onClick = callbacks.onAddVideosToVault,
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
                    LiquidIconButton(
                        icon = Icons.Rounded.Key,
                        contentDescription = liquidText("修改 PIN 密码", "Change PIN"),
                        onClick = callbacks.onRequestChangePinMode,
                        size = 38.dp,
                        touchMinSize = 40.dp,
                        iconSize = 18.dp,
                        useGlassBackground = false,
                    )
                }
            },
            backdrop = chromeBackdrop,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // 底部悬浮多选批量操作胶囊（一键解密导回相册 / 彻底删除）
        AnimatedVisibility(
            visible = selectionMode && selectedIds.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            val selectedItems = state.videos.filter { it.id in selectedIds }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = ContinuousRoundedCornerShape(24.dp),
                        backdrop = chromeBackdrop,
                        spec = LiquidGlassSpecs.ClearLiquidBar,
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidCapsuleButton(
                    text = liquidText("批量解密导回相册 (${selectedItems.size})", "Export (${selectedItems.size})"),
                    icon = Icons.Rounded.Download,
                    onClick = {
                        callbacks.onExportSelectedToGallery(selectedItems)
                        selectionMode = false
                        selectedIds.clear()
                    },
                    emphasized = true,
                    backdrop = chromeBackdrop,
                    modifier = Modifier.weight(1f),
                )
                LiquidCapsuleButton(
                    text = liquidText("删除", "Delete"),
                    icon = Icons.Rounded.DeleteOutline,
                    onClick = {
                        coroutineScope.launch {
                            val res = modalHost.showAlert(
                                title = "确认彻底删除",
                                message = "将永久物理擦除选中的 ${selectedItems.size} 个加密视频，无法恢复。",
                                confirmLabel = "彻底删除",
                                dismissLabel = "取消",
                            )
                            if (res == LiquidAlertResult.Confirmed) {
                                callbacks.onDeleteSelectedVideos(selectedItems)
                                selectionMode = false
                                selectedIds.clear()
                            }
                        }
                    },
                    backdrop = chromeBackdrop,
                )
            }
        }
    }
}
