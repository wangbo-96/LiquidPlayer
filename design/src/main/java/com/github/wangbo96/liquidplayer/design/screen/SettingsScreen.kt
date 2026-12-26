package com.github.wangbo96.liquidplayer.design.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import com.github.wangbo96.liquidplayer.design.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import com.github.wangbo96.liquidplayer.design.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import com.github.wangbo96.liquidplayer.design.icons.rounded.Palette
import com.github.wangbo96.liquidplayer.design.icons.rounded.PlayCircleOutline
import com.github.wangbo96.liquidplayer.design.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.components.LightweightGlassCard
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassRadioIndicator
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSwitch
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.components.LiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LiquidTopBar
import com.github.wangbo96.liquidplayer.design.components.LocalLiquidModalHostState
import com.github.wangbo96.liquidplayer.design.components.LocalMainBottomBarClearance
import com.github.wangbo96.liquidplayer.design.components.liquidPressHighlight
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.model.AppSettingsUi
import com.github.wangbo96.liquidplayer.design.model.DecoderMode
import com.github.wangbo96.liquidplayer.design.model.ResumeStrategy
import com.github.wangbo96.liquidplayer.design.model.VerticalSwipeGestureAction
import com.github.wangbo96.liquidplayer.design.model.VideoSectionTab
import com.github.wangbo96.liquidplayer.design.theme.DarkMode
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * 【设置】页完整事件回调集合。
 */
data class SettingsCallbacks(
    // 外观与液态玻璃
    val onChangeDarkMode: (DarkMode) -> Unit = {},
    val onChangeGlassRenderTier: (GlassRenderTier) -> Unit = {},
    val onToggleTextureViewGlassHud: (Boolean) -> Unit = {},

    // 播放偏好
    val onChangeDefaultDecoder: (DecoderMode) -> Unit = {},
    val onChangeResumeStrategy: (ResumeStrategy) -> Unit = {},
    val onToggleAutoPip: (Boolean) -> Unit = {},
    val onToggleAutoPlayNext: (Boolean) -> Unit = {},
    val onToggleRememberSpeed: (Boolean) -> Unit = {},
    val onToggleRememberBrightness: (Boolean) -> Unit = {},
    val onToggleRememberAspectRatio: (Boolean) -> Unit = {},
    val onToggleRememberBackgroundPlay: (Boolean) -> Unit = {},
    val onToggleShowTopBarClock: (Boolean) -> Unit = {},
    val onToggleShowTopBarBattery: (Boolean) -> Unit = {},
    val onToggleShowRemainingTime: (Boolean) -> Unit = {},

    // 手势分项开关与步长
    val onChangeLeftVerticalSwipeAction: (VerticalSwipeGestureAction) -> Unit = {},
    val onChangeRightVerticalSwipeAction: (VerticalSwipeGestureAction) -> Unit = {},
    val onToggleGestureSeek: (Boolean) -> Unit = {},
    val onToggleGestureDoubleTap: (Boolean) -> Unit = {},
    val onToggleDoubleTapSideSeek: (Boolean) -> Unit = {},
    val onToggleGestureLongPress2x: (Boolean) -> Unit = {},
    val onToggleGesturePinchZoom: (Boolean) -> Unit = {},
    val onChangeSeekStepSeconds: (Int) -> Unit = {},

    // 媒体库与隐私
    val onChangeDefaultVideoSection: (VideoSectionTab) -> Unit = {},
    val onRemoveBlacklistedFolder: (String) -> Unit = {},
    val onRescanLibrary: () -> Unit = {},
    val onToggleScanHiddenFiles: (Boolean) -> Unit = {},
    val onToggleScanNoMedia: (Boolean) -> Unit = {},

    // 私密保险箱
    val onOpenVaultPinSettings: () -> Unit = {},
    val onRequestRemoveVaultPin: () -> Unit = {},
    val onToggleBiometricVault: (Boolean) -> Unit = {},

    // 关于与检查更新
    val onCheckForUpdate: () -> Unit = {},
    val onToggleAutoCheckUpdate: (Boolean) -> Unit = {},
)

/**
 * 【设置】完整页面：
 * - 分组采用 120Hz 零离屏 [LightweightGlassCard] + [LiquidGlassDivider]；
 * - 涵盖外观与液态玻璃四档、播放偏好、手势分项开关、黑名单与隐藏目录扫描、私密保险箱与关于页。
 */
@Composable
fun SettingsScreen(
    state: AppSettingsUi,
    callbacks: SettingsCallbacks,
    modifier: Modifier = Modifier,
) {
    val modalHost = LocalLiquidModalHostState.current
    val bottomClearance = LocalMainBottomBarClearance.current

    val usesRealtimeBackdrop = LocalGlassRenderTier.current.usesRealtimeBackdrop
    val wallBackdrop = LocalWallBackdrop.current
    val listBackdrop = if (usesRealtimeBackdrop) rememberLayerBackdrop() else null
    val topBarBackdrop: Backdrop = if (listBackdrop != null) {
        rememberCombinedBackdrop(wallBackdrop, listBackdrop)
    } else {
        emptyBackdrop()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 104.dp,
                bottom = bottomClearance + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier),
        ) {
            // 1. 外观与液态玻璃
            item(key = "section_appearance") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Palette,
                    title = liquidText("外观与液态玻璃", "Appearance & Liquid Glass"),
                ) {
                    SettingsOptionRow(
                        title = liquidText("深浅色外观", "Theme Mode"),
                        value = darkModeLabel(state.darkMode),
                        onClick = {
                            showSingleChoiceSheet(
                                modalHost = modalHost,
                                title = "深浅色外观",
                                options = listOf(
                                    DarkMode.Auto to "跟随系统",
                                    DarkMode.ForceLight to "浅色冰晶",
                                    DarkMode.ForceDark to "深色暗晶",
                                ),
                                selected = state.darkMode,
                                onSelect = callbacks.onChangeDarkMode,
                            )
                        },
                    )
                    LiquidGlassDivider()
                    val autoActual = state.autoEffectiveTier?.let { "（当前生效：${tierLabel(it)}）" }.orEmpty()
                    SettingsOptionRow(
                        title = liquidText("液态玻璃渲染档位", "Liquid Glass Tier"),
                        subtitle = if (state.glassRenderTier == GlassRenderTier.Auto) autoActual else null,
                        value = tierLabel(state.glassRenderTier),
                        onClick = {
                            showSingleChoiceSheet(
                                modalHost = modalHost,
                                title = "液态玻璃渲染档位",
                                subtitle = "全档位均零模糊；自动模式在省电或低内存设备上平滑降级",
                                options = listOf(
                                    GlassRenderTier.Auto to "自动适应（推荐）",
                                    GlassRenderTier.FullRefraction to "完整实时折射（Android 13+ AGSL）",
                                    GlassRenderTier.Lightweight to "轻量高通透（零离屏开销）",
                                    GlassRenderTier.Off to "关闭（高对比纯色）",
                                ),
                                selected = state.glassRenderTier,
                                onSelect = callbacks.onChangeGlassRenderTier,
                            )
                        },
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("播放页控制条实时折射视频画面", "Live Video Refraction in Player HUD"),
                        subtitle = liquidText(
                            "开启时采用 TextureView 渲染并折射动态画面；关闭时切换为省电 SurfaceView",
                            "Use TextureView for live glass refraction; turn off for battery-saving SurfaceView",
                        ),
                        checked = state.useTextureViewForGlassHud,
                        onCheckedChange = callbacks.onToggleTextureViewGlassHud,
                    )
                }
            }

            // 2. 播放偏好
            item(key = "section_playback") {
                SettingsGroupCard(
                    icon = Icons.Rounded.PlayCircleOutline,
                    title = liquidText("播放偏好", "Playback Preferences"),
                ) {
                    SettingsOptionRow(
                        title = liquidText("默认解码器", "Default Decoder"),
                        value = if (state.defaultDecoder == DecoderMode.Hardware) {
                            liquidText("硬件解码优先", "Hardware (HW)")
                        } else {
                            liquidText("软件解码优先 (FFmpeg)", "Software (FFmpeg)")
                        },
                        onClick = {
                            showSingleChoiceSheet(
                                modalHost = modalHost,
                                title = "默认解码器",
                                subtitle = "硬解遇到不支持音视频编码时仍会自动回落 FFmpeg 软解",
                                options = listOf(
                                    DecoderMode.Hardware to "硬件解码优先（省电流畅）",
                                    DecoderMode.Software to "软件解码优先（FFmpeg 全格式）",
                                ),
                                selected = state.defaultDecoder,
                                onSelect = callbacks.onChangeDefaultDecoder,
                            )
                        },
                    )
                    LiquidGlassDivider()
                    SettingsOptionRow(
                        title = liquidText("断点续播策略", "Resume Playback"),
                        value = resumeStrategyLabel(state.resumeStrategy),
                        onClick = {
                            showSingleChoiceSheet(
                                modalHost = modalHost,
                                title = "断点续播策略",
                                options = listOf(
                                    ResumeStrategy.AlwaysResume to "自动从上次位置续播",
                                    ResumeStrategy.AskEveryTime to "每次打开时询问",
                                    ResumeStrategy.StartFromBeginning to "始终从头播放",
                                ),
                                selected = state.resumeStrategy,
                                onSelect = callbacks.onChangeResumeStrategy,
                            )
                        },
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("返回桌面自动进入画中画 (PiP)", "Auto Picture-in-Picture"),
                        checked = state.autoPipEnabled,
                        onCheckedChange = callbacks.onToggleAutoPip,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("自动连播下一集", "Auto Play Next"),
                        checked = state.autoPlayNext,
                        onCheckedChange = callbacks.onToggleAutoPlayNext,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("记住播放倍速", "Remember Playback Speed"),
                        checked = state.rememberSpeed,
                        onCheckedChange = callbacks.onToggleRememberSpeed,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("记住播放页亮度", "Remember Screen Brightness"),
                        checked = state.rememberBrightness,
                        onCheckedChange = callbacks.onToggleRememberBrightness,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("记住画面比例", "Remember Aspect Ratio"),
                        checked = state.rememberAspectRatio,
                        onCheckedChange = callbacks.onToggleRememberAspectRatio,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("切出界面自动后台伴音", "Auto Background Audio"),
                        subtitle = liquidText("可在播放页手动切换，并在首页底部浮条控制", "Can also toggle per video"),
                        checked = state.rememberBackgroundPlay,
                        onCheckedChange = callbacks.onToggleRememberBackgroundPlay,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("播放页顶栏显示系统时钟", "Show Clock in Player Top Bar"),
                        checked = state.showTopBarClock,
                        onCheckedChange = callbacks.onToggleShowTopBarClock,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("播放页顶栏显示电量", "Show Battery in Player Top Bar"),
                        checked = state.showTopBarBattery,
                        onCheckedChange = callbacks.onToggleShowTopBarBattery,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("显示剩余时间（替代总时长）", "Show Remaining Time"),
                        checked = state.showRemainingTime,
                        onCheckedChange = callbacks.onToggleShowRemainingTime,
                    )
                }
            }

            // 3. 手势控制
            item(key = "section_gestures") {
                SettingsGroupCard(
                    icon = Icons.Rounded.TouchApp,
                    title = liquidText("手势与操控", "Gestures & Controls"),
                ) {
                    SettingsOptionRow(
                        title = liquidText("左侧上下滑动", "Left Vertical Swipe"),
                        value = verticalSwipeActionLabel(state.leftVerticalSwipeAction),
                        onClick = {
                            showSingleChoiceSheet(
                                modalHost = modalHost,
                                title = "左侧上下滑动",
                                subtitle = "指定在播放画面左半区上下滑动时的功能",
                                options = listOf(
                                    VerticalSwipeGestureAction.Brightness to "调节亮度",
                                    VerticalSwipeGestureAction.Volume to "调节音量",
                                    VerticalSwipeGestureAction.None to "关闭",
                                ),
                                selected = state.leftVerticalSwipeAction,
                                onSelect = callbacks.onChangeLeftVerticalSwipeAction,
                            )
                        },
                    )
                    LiquidGlassDivider()
                    SettingsOptionRow(
                        title = liquidText("右侧上下滑动", "Right Vertical Swipe"),
                        value = verticalSwipeActionLabel(state.rightVerticalSwipeAction),
                        onClick = {
                            showSingleChoiceSheet(
                                modalHost = modalHost,
                                title = "右侧上下滑动",
                                subtitle = "指定在播放画面右半区上下滑动时的功能",
                                options = listOf(
                                    VerticalSwipeGestureAction.Brightness to "调节亮度",
                                    VerticalSwipeGestureAction.Volume to "调节音量",
                                    VerticalSwipeGestureAction.None to "关闭",
                                ),
                                selected = state.rightVerticalSwipeAction,
                                onSelect = callbacks.onChangeRightVerticalSwipeAction,
                            )
                        },
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("横向滑动调节进度", "Horizontal Swipe to Seek"),
                        checked = state.gestureSeekEnabled,
                        onCheckedChange = callbacks.onToggleGestureSeek,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("双击暂停 / 继续播放", "Double Tap Play / Pause"),
                        checked = state.gestureDoubleTapEnabled,
                        onCheckedChange = callbacks.onToggleGestureDoubleTap,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("左右两侧双击快进 / 快退", "Double Tap Sides to Seek"),
                        checked = state.doubleTapSideSeekEnabled,
                        onCheckedChange = callbacks.onToggleDoubleTapSideSeek,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("长按屏幕 2.0x 倍速快进", "Long Press for 2x Speed"),
                        subtitle = liquidText(
                            "长按期间向下滑动锁定 2.0x，再次长按解除锁定",
                            "Swipe down while holding to lock 2x; long press again to unlock",
                        ),
                        checked = state.gestureLongPress2xEnabled,
                        onCheckedChange = callbacks.onToggleGestureLongPress2x,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("双指缩放与平移画面", "Pinch to Zoom & Pan"),
                        checked = state.gesturePinchZoomEnabled,
                        onCheckedChange = callbacks.onToggleGesturePinchZoom,
                    )
                    LiquidGlassDivider()
                    SettingsOptionRow(
                        title = liquidText("快进 / 快退步长", "Seek Step"),
                        value = liquidText("${state.seekStepSeconds} 秒", "${state.seekStepSeconds}s"),
                        onClick = {
                            showSingleChoiceSheet(
                                modalHost = modalHost,
                                title = "快进 / 快退步长",
                                options = listOf(5, 10, 15, 30, 60).map { it to "${it} 秒" },
                                selected = state.seekStepSeconds,
                                onSelect = callbacks.onChangeSeekStepSeconds,
                            )
                        },
                    )
                }
            }

            // 4. 媒体库与黑名单
            item(key = "section_library") {
                SettingsGroupCard(
                    icon = Icons.Rounded.FolderOff,
                    title = liquidText("媒体库与隐藏目录", "Library & Hidden Folders"),
                ) {
                    val defaultSectionTitle = liquidText("主界面默认模块", "Default Home Module")
                    val defaultSectionSubtitle = liquidText(
                        "启动应用时默认打开的视频浏览模块",
                        "Default video section opened on launch",
                    )
                    val allVideosLabel = liquidText("全部视频", "All Videos")
                    val foldersLabel = liquidText("文件夹", "Folders")
                    val playlistsLabel = liquidText("片单", "Playlists")
                    SettingsOptionRow(
                        title = defaultSectionTitle,
                        subtitle = defaultSectionSubtitle,
                        value = videoSectionLabel(state.defaultVideoSection),
                        onClick = {
                            showSingleChoiceSheet(
                                modalHost = modalHost,
                                title = defaultSectionTitle,
                                subtitle = defaultSectionSubtitle,
                                options = listOf(
                                    VideoSectionTab.AllVideos to allVideosLabel,
                                    VideoSectionTab.Folders to foldersLabel,
                                    VideoSectionTab.Playlists to playlistsLabel,
                                ),
                                selected = state.defaultVideoSection,
                                onSelect = callbacks.onChangeDefaultVideoSection,
                            )
                        },
                    )
                    LiquidGlassDivider()
                    SettingsOptionRow(
                        title = liquidText("黑名单文件夹管理", "Blacklisted Folders"),
                        subtitle = if (state.blacklistedFolders.isEmpty()) {
                            liquidText("尚未隐藏任何文件夹", "No hidden folders")
                        } else {
                            liquidText("已隐藏 ${state.blacklistedFolders.size} 个目录", "${state.blacklistedFolders.size} hidden folders")
                        },
                        value = liquidText("管理", "Manage"),
                        onClick = {
                            modalHost.showBottomSheet(
                                title = "黑名单文件夹",
                                subtitle = "列表中的目录不会出现在视频库中，点击右侧按钮即可恢复显示",
                            ) { dismiss ->
                                if (state.blacklistedFolders.isEmpty()) {
                                    Text(
                                        text = "暂无隐藏文件夹。你可以在【视频 > 文件夹】长按任意目录将其加入黑名单。",
                                        color = LiquidPlayerTheme.colors.textSecondary,
                                        fontSize = 13.5.sp,
                                        modifier = Modifier.padding(vertical = 12.dp),
                                    )
                                } else {
                                    state.blacklistedFolders.forEachIndexed { idx, folderPath ->
                                        if (idx > 0) LiquidGlassDivider(horizontalPadding = 0.dp)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = folderPath,
                                                color = LiquidPlayerTheme.colors.textPrimary,
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            LiquidIconButton(
                                                icon = Icons.Rounded.Close,
                                                contentDescription = "移出黑名单",
                                                onClick = { callbacks.onRemoveBlacklistedFolder(folderPath) },
                                                size = 34.dp,
                                                touchMinSize = 40.dp,
                                                iconSize = 18.dp,
                                                useGlassBackground = false,
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    LiquidCapsuleButton(
                                        text = "完成并重新扫描",
                                        onClick = {
                                            dismiss()
                                            callbacks.onRescanLibrary()
                                        },
                                        emphasized = true,
                                    )
                                }
                            }
                        },
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("扫描隐藏文件（以 . 开头）", "Scan Hidden Files"),
                        checked = state.scanHiddenFiles,
                        onCheckedChange = callbacks.onToggleScanHiddenFiles,
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("扫描含 .nomedia 标记的文件夹", "Scan .nomedia Folders"),
                        checked = state.scanNoMediaFolders,
                        onCheckedChange = callbacks.onToggleScanNoMedia,
                    )
                }
            }

            // 5. 私密视频保险箱
            item(key = "section_vault") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Lock,
                    title = liquidText("私密视频保险箱", "Private Video Vault"),
                ) {
                    SettingsOptionRow(
                        title = if (state.hasVaultPin) {
                            liquidText("修改保险箱 PIN 密码", "Change Vault PIN")
                        } else {
                            liquidText("设置保险箱 PIN 密码", "Set Up Vault PIN")
                        },
                        subtitle = if (state.hasVaultPin) {
                            liquidText(
                                "采用 AES-CTR 沙盒流式加密与 PBKDF2 密码哈希保护",
                                "Protected by AES-CTR streaming encryption & salted PBKDF2 hash",
                            )
                        } else {
                            liquidText(
                                "当前未设置密码，可直接进入；视频仍受 AES-CTR 加密保护",
                                "No PIN set; open directly with AES-CTR encrypted storage",
                            )
                        },
                        value = if (state.hasVaultPin) liquidText("修改", "Change") else liquidText("设置", "Set Up"),
                        onClick = callbacks.onOpenVaultPinSettings,
                    )
                    if (state.hasVaultPin) {
                        LiquidGlassDivider()
                        SettingsOptionRow(
                            title = liquidText("移除保险箱 PIN 密码", "Remove Vault PIN"),
                            subtitle = liquidText(
                                "验证当前密码后清除，后续无需密码即可进入保险箱",
                                "Verify current PIN to disable password lock for the vault",
                            ),
                            value = liquidText("移除", "Remove"),
                            onClick = callbacks.onRequestRemoveVaultPin,
                        )
                    }
                    if (state.biometricVaultAvailable && state.hasVaultPin) {
                        LiquidGlassDivider()
                        SettingsSwitchRow(
                            title = liquidText("启用指纹 / 面容快捷解锁", "Biometric Unlock"),
                            checked = state.biometricVaultEnabled,
                            onCheckedChange = callbacks.onToggleBiometricVault,
                        )
                    }
                }
            }

            // 6. 关于 Liquid Player
            item(key = "section_about") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Info,
                    title = liquidText("关于 Liquid Player", "About Liquid Player"),
                ) {
                    SettingsOptionRow(
                        title = liquidText("检查更新", "Check for Updates"),
                        subtitle = if (state.isCheckingUpdate) {
                            liquidText("正在连接 GitHub 获取最新版本…", "Checking GitHub Releases…")
                        } else {
                            liquidText("从 GitHub Releases 获取签名安装包并自动校验", "Fetch & verify signed APK from GitHub Releases")
                        },
                        value = if (state.isCheckingUpdate) {
                            liquidText("检查中…", "Checking…")
                        } else {
                            "v${state.appVersionName}"
                        },
                        onClick = {
                            if (!state.isCheckingUpdate) {
                                callbacks.onCheckForUpdate()
                            }
                        },
                    )
                    LiquidGlassDivider()
                    SettingsSwitchRow(
                        title = liquidText("自动检查更新", "Auto Check for Updates"),
                        subtitle = liquidText(
                            "开启后每 24 小时启动时静默检查新版本",
                            "Silently check for updates every 24 hours on launch",
                        ),
                        checked = state.autoCheckUpdate,
                        onCheckedChange = callbacks.onToggleAutoCheckUpdate,
                    )
                    LiquidGlassDivider()
                    SettingsOptionRow(
                        title = liquidText("应用版本", "Version"),
                        value = "${state.appVersionName} (${state.appVersionCode})",
                        onClick = {
                            modalHost.showBottomSheet(
                                title = "Liquid Player",
                                subtitle = "v${state.appVersionName} · 本地全格式液态玻璃视频播放器",
                            ) { dismiss ->
                                val colors = LiquidPlayerTheme.colors
                                Text(
                                    text = "Liquid Player 专注于纯净高效的本地视频播放与媒体库管理：\n" +
                                        "• 全链路零模糊高通透液态玻璃（AGSL 实时边缘光学折射）\n" +
                                        "• AndroidX Media3 + FFmpeg 硬解/软解无缝切换\n" +
                                        "• AES-CTR 随机寻址加密私密保险箱与局域网 DLNA 无线投屏\n" +
                                        "• 零广告、零追踪、零会员付费墙",
                                    color = colors.textSecondary,
                                    fontSize = 13.5.sp,
                                    lineHeight = 21.sp,
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    LiquidCapsuleButton(
                                        text = "知道了",
                                        onClick = dismiss,
                                        emphasized = true,
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }

        LiquidTopBar(
            title = liquidText("设置", "Settings"),
            backdrop = topBarBackdrop,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun darkModeLabel(mode: DarkMode): String = when (mode) {
    DarkMode.Auto -> liquidText("跟随系统", "System")
    DarkMode.ForceLight -> liquidText("浅色冰晶", "Light")
    DarkMode.ForceDark -> liquidText("深色暗晶", "Dark")
}

@Composable
private fun tierLabel(tier: GlassRenderTier): String = when (tier) {
    GlassRenderTier.Auto -> liquidText("自动适应", "Auto")
    GlassRenderTier.FullRefraction -> liquidText("完整折射", "Full Refraction")
    GlassRenderTier.Lightweight -> liquidText("轻量高通透", "Lightweight")
    GlassRenderTier.Off -> liquidText("关闭", "Off")
}

@Composable
private fun resumeStrategyLabel(strategy: ResumeStrategy): String = when (strategy) {
    ResumeStrategy.AlwaysResume -> liquidText("自动续播", "Always Resume")
    ResumeStrategy.AskEveryTime -> liquidText("每次询问", "Ask Every Time")
    ResumeStrategy.StartFromBeginning -> liquidText("从头播放", "Start Over")
}

@Composable
private fun verticalSwipeActionLabel(action: VerticalSwipeGestureAction): String = when (action) {
    VerticalSwipeGestureAction.Brightness -> liquidText("调节亮度", "Brightness")
    VerticalSwipeGestureAction.Volume -> liquidText("调节音量", "Volume")
    VerticalSwipeGestureAction.None -> liquidText("关闭", "Off")
}

@Composable
private fun videoSectionLabel(section: VideoSectionTab): String = when (section) {
    VideoSectionTab.AllVideos -> liquidText("全部视频", "All Videos")
    VideoSectionTab.Folders -> liquidText("文件夹", "Folders")
    VideoSectionTab.Playlists -> liquidText("片单", "Playlists")
}

@Composable
private fun SettingsGroupCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        LightweightGlassCard(
            shape = ContinuousRoundedCornerShape(20.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsOptionRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidPressHighlight(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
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
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = value,
            color = colors.textSecondary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    val colors = LiquidPlayerTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidPressHighlight(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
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
        Spacer(modifier = Modifier.width(12.dp))
        LiquidGlassSwitch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

private fun <T> showSingleChoiceSheet(
    modalHost: LiquidModalHostState,
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    subtitle: String? = null,
) {
    modalHost.showBottomSheet(
        title = title,
        subtitle = subtitle,
    ) { dismiss ->
        val rowShape = ContinuousRoundedCornerShape(12.dp)
        options.forEachIndexed { index, (optionValue, label) ->
            if (index > 0) LiquidGlassDivider(horizontalPadding = 6.dp)
            val interactionSource = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .liquidPressHighlight(interactionSource, rowShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) {
                        onSelect(optionValue)
                        dismiss()
                    }
                    .padding(horizontal = 8.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = LiquidPlayerTheme.colors.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = if (optionValue == selected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassRadioIndicator(selected = optionValue == selected)
            }
        }
    }
}
