package com.github.wangbo96.liquidplayer.design.screen

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.VolumeDown
import com.github.wangbo96.liquidplayer.design.icons.automirrored.rounded.VolumeUp
import com.github.wangbo96.liquidplayer.design.icons.rounded.CastConnected
import com.github.wangbo96.liquidplayer.design.icons.rounded.Forward10
import com.github.wangbo96.liquidplayer.design.icons.rounded.LinkOff
import com.github.wangbo96.liquidplayer.design.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import com.github.wangbo96.liquidplayer.design.icons.rounded.Replay10
import com.github.wangbo96.liquidplayer.design.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.components.LightweightGlassCard
import com.github.wangbo96.liquidplayer.design.components.LiquidBottomSheetSurface
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassPillBadge
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSlider
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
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
 * 局域网 DLNA 无线投屏液态玻璃底部弹层（免谷歌框架）：
 * - 未连接设备时展示局域网 SSDP 搜索列表与重扫按钮；
 * - 已连接设备时自动切换为液态玻璃投屏遥控面板（播放/暂停、进度拖动、音量加减、断开投屏）。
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
            .background(Color.Black.copy(alpha = 0.48f))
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

@Composable
private fun DlnaDiscoveryPanel(
    state: DlnaCastUiState,
    callbacks: DlnaCastCallbacks,
    forceDarkGlass: Boolean,
    backdrop: Backdrop,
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
                backdrop = backdrop,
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.devices.forEach { device ->
                    LightweightGlassCard(
                        shape = ContinuousRoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(12.dp),
                        onClick = { callbacks.onConnectDevice(device) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.primaryContainer.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tv,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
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
                            LiquidGlassPillBadge(
                                text = liquidText("投屏", "Cast"),
                                forceDarkGlass = forceDarkGlass,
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
        // 已连接设备信息卡与断开按钮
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
            LiquidCapsuleButton(
                text = liquidText("断开", "Disconnect"),
                icon = Icons.Rounded.LinkOff,
                onClick = callbacks.onDisconnect,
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

        // 投屏进度拖动条
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(text = formatDurationMs(displayPosMs), color = primaryText, fontSize = 12.sp)
                Spacer(modifier = Modifier.weight(1f))
                Text(text = formatDurationMs(durationMs), color = secondaryText, fontSize = 12.sp)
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

        // 播放 / 暂停 / 快进退中央控制行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidIconButton(
                icon = Icons.Rounded.Replay10,
                contentDescription = liquidText("快退 15 秒", "Rewind 15s"),
                onClick = { callbacks.onSeekRelative(-15_000L) },
                size = 46.dp,
                iconSize = 24.dp,
                tint = primaryText,
                forceDarkGlass = forceDarkGlass,
                backdrop = backdrop,
            )
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        backdrop = backdrop,
                        spec = LiquidGlassSpecs.FloatingButton,
                        forceDarkGlass = forceDarkGlass,
                    )
                    .clip(CircleShape)
                    .clickable(onClick = callbacks.onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) liquidText("暂停", "Pause") else liquidText("播放", "Play"),
                    tint = primaryText,
                    modifier = Modifier.size(30.dp),
                )
            }
            LiquidIconButton(
                icon = Icons.Rounded.Forward10,
                contentDescription = liquidText("快进 15 秒", "Forward 15s"),
                onClick = { callbacks.onSeekRelative(15_000L) },
                size = 46.dp,
                iconSize = 24.dp,
                tint = primaryText,
                forceDarkGlass = forceDarkGlass,
                backdrop = backdrop,
            )
        }

        LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = forceDarkGlass)

        // 电视端音量加减调节行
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
                fontSize = 12.sp,
                modifier = Modifier.width(38.dp),
            )
        }
    }
}
