package com.github.wangbo96.liquidplayer.design.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.components.LiquidBottomSheetSurface
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSlider
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.thinOverlayFill
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.VolumeDown
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.VolumeUp
import com.github.wangbo96.liquidplayer.design.icons.rounded.CastConnected
import com.github.wangbo96.liquidplayer.design.icons.rounded.Forward10
import com.github.wangbo96.liquidplayer.design.icons.rounded.LinkOff
import com.github.wangbo96.liquidplayer.design.icons.rounded.Pause
import com.github.wangbo96.liquidplayer.design.icons.rounded.Replay10
import com.github.wangbo96.liquidplayer.design.icons.rounded.Tv
import com.github.wangbo96.liquidplayer.design.model.DlnaCastUiState
import com.github.wangbo96.liquidplayer.design.model.DlnaDeviceUi
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import kotlin.math.roundToInt

/**
 * DLNA 无线投屏设备搜索与遥控交互回调集合。
 */
data class DlnaCastCallbacks(
    val onRescan: () -> Unit = {},
    val onConnectDevice: (DlnaDeviceUi) -> Unit = {},
    val onDisconnect: () -> Unit = {},
    val onTogglePlayPause: () -> Unit = {},
    val onSeekTo: (Long) -> Unit = {},
    val onSeekRelative: (Long) -> Unit = {},
    val onVolumeChange: (Int) -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/**
 * 局域网 DLNA 无线投屏 iOS 26 `RegularThick` 液态玻璃底部弹层（免谷歌框架）：
 * - 面板内严守零 Glass-on-Glass 铁律：设备条目、重扫按钮与播控按钮统一采用 `thinOverlayFill` + 流体触控追光；
 * - 已连接态「断开」按钮采用 `#FF453A` `Tinted(DangerRed)` 警示着色玻璃，进度与音量滑块接入 Lift-to-Glass 透明折射透镜。
 */
@Composable
fun DlnaCastSheet(
    state: DlnaCastUiState,
    callbacks: DlnaCastCallbacks,
    modifier: Modifier = Modifier,
    forceDarkGlass: Boolean = false,
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = callbacks.onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        LiquidBottomSheetSurface(
            title = if (state.connectedDevice != null) {
                liquidText("投屏遥控器", "DLNA Cast Remote")
            } else {
                liquidText("局域网无线投屏 (DLNA)", "Wireless Cast (DLNA)")
            },
            subtitle = if (state.connectedDevice != null) {
                state.connectedDevice.friendlyName
            } else {
                liquidText("请确保手机与智能电视、投影仪或盒子连接同一 Wi-Fi", "Connect phone and TV to the same Wi-Fi network")
            },
            backdrop = backdrop,
            forceDarkGlass = forceDarkGlass,
            onDismiss = callbacks.onDismiss,
        ) {
            DlnaCastSheetContent(
                state = state,
                callbacks = callbacks,
                forceDarkGlass = forceDarkGlass,
                backdrop = backdrop,
            )
        }
    }
}

/**
 * 可直接嵌入 `LiquidModalHostState.showBottomSheet` 的 DLNA 投屏核心内容组件。
 */
@Composable
fun DlnaCastSheetContent(
    state: DlnaCastUiState,
    callbacks: DlnaCastCallbacks,
    modifier: Modifier = Modifier,
    forceDarkGlass: Boolean = false,
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    CompositionLocalProvider(LocalContentBackdrop provides backdrop) {
        val connected = state.connectedDevice
        if (connected != null) {
            DlnaRemoteControlPanel(
                device = connected,
                state = state,
                callbacks = callbacks,
                forceDarkGlass = forceDarkGlass,
                backdrop = backdrop,
                modifier = modifier,
            )
        } else {
            DlnaDiscoveryPanel(
                state = state,
                callbacks = callbacks,
                forceDarkGlass = forceDarkGlass,
                backdrop = backdrop,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun DlnaDiscoveryPanel(
    state: DlnaCastUiState,
    callbacks: DlnaCastCallbacks,
    forceDarkGlass: Boolean,
    @Suppress("UNUSED_PARAMETER") backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val colors = LiquidPlayerTheme.colors
    val primaryText = if (forceDarkGlass) Color.White else colors.textPrimary
    val secondaryText = if (forceDarkGlass) Color.White.copy(alpha = 0.72f) else colors.textSecondary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (state.isScanning) {
                    liquidText("正在搜索局域网 DLNA 设备…", "Scanning LAN for DLNA devices…")
                } else {
                    liquidText("发现 ${state.devices.size} 台可用设备", "${state.devices.size} devices found")
                },
                color = secondaryText,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            LiquidCapsuleButton(
                text = liquidText("重新扫描", "Rescan"),
                icon = Icons.Rounded.Refresh,
                onClick = callbacks.onRescan,
                enabled = !state.isScanning,
                forceDarkGlass = forceDarkGlass,
                useThinOverlayOnly = true,
            )
        }

        if (state.isScanning) {
            Spacer(modifier = Modifier.height(10.dp))
            LiquidGlassProgressBar(progress = null, modifier = Modifier.fillMaxWidth())
        }

        if (!state.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = state.errorMessage,
                color = colors.error,
                fontSize = 12.5.sp,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (state.devices.isEmpty() && !state.isScanning) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = secondaryText.copy(alpha = 0.65f),
                    modifier = Modifier.size(40.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = liquidText("未检测到支持 DLNA 的电视或盒子", "No DLNA Devices Found"),
                    color = primaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = liquidText("请检查路由器是否开启了 AP 隔离，或点击右上角重新扫描", "Check Wi-Fi isolation and tap Rescan"),
                    color = secondaryText,
                    fontSize = 12.sp,
                )
            }
        } else {
            val rowShape = remember { ContinuousRoundedCornerShape(16.dp) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.devices.forEach { device ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .thinOverlayFill(
                                shape = rowShape,
                                selected = true,
                                pressed = pressed,
                                forceDarkGlass = forceDarkGlass,
                            )
                            .clip(rowShape)
                            .clickable(
                                role = Role.Button,
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { callbacks.onConnectDevice(device) },
                            )
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .thinOverlayFill(
                                    shape = CircleShape,
                                    selected = true,
                                    forceDarkGlass = forceDarkGlass,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = LiquidGlassVariant.Tinted.IceBlue,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = device.friendlyName,
                                color = primaryText,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = listOf(device.manufacturer, device.ipAddress)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    color = secondaryText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .thinOverlayFill(
                                    shape = ContinuousCapsuleShape,
                                    selected = true,
                                    forceDarkGlass = forceDarkGlass,
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = liquidText("投屏", "Cast"),
                                color = LiquidGlassVariant.Tinted.IceBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DlnaRemoteControlPanel(
    device: DlnaDeviceUi,
    state: DlnaCastUiState,
    callbacks: DlnaCastCallbacks,
    forceDarkGlass: Boolean,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val colors = LiquidPlayerTheme.colors
    val primaryText = if (forceDarkGlass) Color.White else colors.textPrimary
    val secondaryText = if (forceDarkGlass) Color.White.copy(alpha = 0.74f) else colors.textSecondary

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val durationMs = state.durationMs.coerceAtLeast(0L)
    val sliderFraction = if (durationMs > 0L) {
        if (isScrubbing) scrubFraction else (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayPosMs = if (isScrubbing && durationMs > 0L) (durationMs * scrubFraction).toLong() else state.positionMs

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 已连接设备状态行 + #FF453A 警示红 Tinted 断开按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.CastConnected,
                contentDescription = null,
                tint = colors.success,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.mediaTitle.ifBlank { liquidText("正在投屏播放", "Casting Media") },
                    color = primaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.statusMessage ?: liquidText("已连接至 ${device.friendlyName}", "Connected to ${device.friendlyName}"),
                    color = secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            LiquidCapsuleButton(
                text = liquidText("断开", "Disconnect"),
                icon = Icons.Rounded.LinkOff,
                onClick = callbacks.onDisconnect,
                emphasized = true,
                tintVariant = LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.DangerRed),
                forceDarkGlass = forceDarkGlass,
                backdrop = backdrop,
            )
        }

        if (!state.errorMessage.isNullOrBlank()) {
            Text(
                text = state.errorMessage,
                color = colors.error,
                fontSize = 12.5.sp,
            )
        }

        // Lift-to-Glass 投屏进度拖动条
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = formatDurationMs(displayPosMs),
                    color = primaryText,
                    style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = formatDurationMs(durationMs),
                    color = secondaryText,
                    style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                )
            }
            LiquidGlassSlider(
                value = sliderFraction,
                onValueChange = { frac ->
                    isScrubbing = true
                    scrubFraction = frac
                },
                onValueChangeFinished = {
                    isScrubbing = false
                    if (durationMs > 0L) {
                        callbacks.onSeekTo((durationMs * scrubFraction).toLong())
                    }
                },
                enabled = durationMs > 0L,
                forceDarkGlass = forceDarkGlass,
            )
        }

        // 播放 / 暂停 / 快进退中央控制行（零二层玻璃嵌套，采用 ThinOverlayFill + 流体触控膨胀）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DlnaOverlayTransportButton(
                icon = Icons.Rounded.Replay10,
                contentDescription = liquidText("快退 15 秒", "Rewind 15s"),
                size = 46.dp,
                iconSize = 24.dp,
                tint = primaryText,
                emphasized = false,
                forceDarkGlass = forceDarkGlass,
                onClick = { callbacks.onSeekRelative(-15_000L) },
            )
            DlnaOverlayTransportButton(
                icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (state.isPlaying) liquidText("暂停", "Pause") else liquidText("播放", "Play"),
                size = 58.dp,
                iconSize = 30.dp,
                tint = primaryText,
                emphasized = true,
                expandScale = 1.08f,
                forceDarkGlass = forceDarkGlass,
                onClick = callbacks.onTogglePlayPause,
            )
            DlnaOverlayTransportButton(
                icon = Icons.Rounded.Forward10,
                contentDescription = liquidText("快进 15 秒", "Forward 15s"),
                size = 46.dp,
                iconSize = 24.dp,
                tint = primaryText,
                emphasized = false,
                forceDarkGlass = forceDarkGlass,
                onClick = { callbacks.onSeekRelative(15_000L) },
            )
        }

        LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = forceDarkGlass)

        // 电视端音量加减调节行（Lift-to-Glass 滑块）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidIconButton(
                icon = Icons.AutoMirrored.Rounded.VolumeDown,
                contentDescription = liquidText("音量减", "Volume Down"),
                onClick = { callbacks.onVolumeChange((state.volume - 5).coerceIn(0, 100)) },
                size = 36.dp,
                touchMinSize = 40.dp,
                iconSize = 20.dp,
                tint = primaryText,
                useGlassBackground = false,
            )
            LiquidGlassSlider(
                value = state.volume.toFloat(),
                valueRange = 0f..100f,
                onValueChange = { callbacks.onVolumeChange(it.roundToInt().coerceIn(0, 100)) },
                forceDarkGlass = forceDarkGlass,
                modifier = Modifier.weight(1f),
            )
            LiquidIconButton(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = liquidText("音量加", "Volume Up"),
                onClick = { callbacks.onVolumeChange((state.volume + 5).coerceIn(0, 100)) },
                size = 36.dp,
                touchMinSize = 40.dp,
                iconSize = 20.dp,
                tint = primaryText,
                useGlassBackground = false,
            )
            Text(
                text = "${state.volume}%",
                color = secondaryText,
                style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                modifier = Modifier.width(38.dp),
            )
        }
    }
}

@Composable
private fun DlnaOverlayTransportButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    tint: Color,
    emphasized: Boolean,
    forceDarkGlass: Boolean,
    onClick: () -> Unit,
    expandScale: Float = 1.06f,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(size)
            .liquidTouchFeedback(
                expandScale = expandScale,
                interactionSource = interactionSource,
            )
            .thinOverlayFill(
                shape = CircleShape,
                selected = emphasized,
                pressed = pressed,
                forceDarkGlass = forceDarkGlass,
            )
            .clip(CircleShape)
            .clickable(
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
            modifier = Modifier.size(iconSize),
        )
    }
}
