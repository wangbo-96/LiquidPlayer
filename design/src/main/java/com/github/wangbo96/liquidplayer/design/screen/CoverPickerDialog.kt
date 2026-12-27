package com.github.wangbo96.liquidplayer.design.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassProgressBar
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSlider
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.glass.thinOverlayFill
import com.github.wangbo96.liquidplayer.design.glass.toClipPath
import com.github.wangbo96.liquidplayer.design.icons.rounded.Movie
import com.github.wangbo96.liquidplayer.design.model.formatDurationMs
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalWallBackdrop
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.backdrops.emptyBackdrop
import kotlinx.coroutines.delay

/**
 * iOS 26 `RegularThick` 液态玻璃「手动调整封面」树内叠加面板：
 * - 采用树内渲染而非独立 `Dialog` Window，既可实时折射底层内容，又能在私密保险箱内严格继承 `FLAG_SECURE`；
 * - 面板采用 `RegularThick` 柔散射低底衬材质且彻底根除内部 Glass-on-Glass（微调与取消按钮采用 `thinOverlayFill`，主保存按钮采用 `#0A84FF` `Tinted` 冰晶蓝）；
 * - 时间轴滑块接入 Lift-to-Glass 透明折射透镜，拖动时按 160ms 防抖回调 [onRequestPreview]，预览框按 16:9 居中裁剪填充。
 */
@Composable
fun CoverPickerOverlay(
    videoTitle: String,
    durationMs: Long,
    initialPositionMs: Long,
    currentCoverUri: String?,
    previewBitmap: ImageBitmap?,
    isLoadingPreview: Boolean,
    isSaving: Boolean,
    previewError: String?,
    showResetButton: Boolean,
    resetLabel: String,
    onRequestPreview: (positionMs: Long) -> Unit,
    onConfirmSave: (positionMs: Long) -> Unit,
    onResetCover: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val contentBackdrop = LocalContentBackdrop.current
    val wallBackdrop = LocalWallBackdrop.current
    val panelBackdrop = if (contentBackdrop !== emptyBackdrop()) contentBackdrop else wallBackdrop
    val hasLiveBackdrop = LocalGlassRenderTier.current.resolve(context).usesRealtimeBackdrop &&
        panelBackdrop !== emptyBackdrop()

    val safeDurationMs = durationMs.coerceAtLeast(0L)
    val maxSeekMs = if (safeDurationMs > 240L) safeDurationMs - 120L else safeDurationMs
    var selectedPositionMs by remember(videoTitle, initialPositionMs) {
        mutableLongStateOf(
            if (maxSeekMs > 0L) initialPositionMs.coerceIn(0L, maxSeekMs) else initialPositionMs.coerceAtLeast(0L)
        )
    }
    var isDragging by remember { mutableStateOf(false) }
    var userAdjustedPosition by remember { mutableStateOf(false) }
    var lastRequestedPosMs by remember { mutableStateOf<Long?>(null) }

    // 若视频打开时时长未知，异步解析出真实时长与默认代表帧位置后同步滑块游标
    LaunchedEffect(initialPositionMs, maxSeekMs) {
        if (!userAdjustedPosition && initialPositionMs > 0L) {
            selectedPositionMs = if (maxSeekMs > 0L) initialPositionMs.coerceIn(0L, maxSeekMs) else initialPositionMs
        } else if (maxSeekMs > 0L && selectedPositionMs > maxSeekMs) {
            selectedPositionMs = maxSeekMs
        }
    }

    // 首次打开弹窗立刻加载初始帧；时长未知时传入 -1 由底层智能选取默认代表帧并回填时长
    LaunchedEffect(Unit) {
        val initialRequest = if (safeDurationMs <= 0L) -1L else selectedPositionMs
        lastRequestedPosMs = initialRequest
        onRequestPreview(initialRequest)
    }

    // 拖动过程中做轻量防抖取帧，避免高速滑动频繁阻塞解码器
    LaunchedEffect(selectedPositionMs, isDragging) {
        if (!isDragging || safeDurationMs <= 0L) return@LaunchedEffect
        val target = selectedPositionMs
        if (target == lastRequestedPosMs) return@LaunchedEffect
        delay(PREVIEW_DEBOUNCE_MS)
        lastRequestedPosMs = target
        onRequestPreview(target)
    }

    fun jumpBy(deltaMs: Long) {
        if (safeDurationMs <= 0L || isSaving) return
        userAdjustedPosition = true
        val next = (selectedPositionMs + deltaMs).coerceIn(0L, maxSeekMs)
        selectedPositionMs = next
        if (next != lastRequestedPosMs) {
            lastRequestedPosMs = next
            onRequestPreview(next)
        }
    }

    BackHandler(enabled = !isSaving) {
        onDismiss()
    }

    val panelShape = remember { ContinuousRoundedCornerShape(28.dp) }
    val previewShape = remember { ContinuousRoundedCornerShape(16.dp) }

    CompositionLocalProvider(LocalContentBackdrop provides panelBackdrop) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (!isSaving) onDismiss() },
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
        ) {
            // 独立背景玻璃层：避免 DrawBackdropNode 内部 clip 裁掉弹窗内按钮焦散溢光；兜底底衬自带 shape
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .liquidGlass(
                        shape = panelShape,
                        backdrop = panelBackdrop,
                        spec = LiquidGlassSpecs.Modal,
                        variant = LiquidGlassVariant.RegularThick,
                    )
                    .then(
                        // 仅在宿主未提供实时 Backdrop（如独立叠层或 Lightweight 档位）时补充柔和可读底衬
                        if (!hasLiveBackdrop) {
                            Modifier.background(
                                color = colors.surface.copy(alpha = if (isNight) 0.86f else 0.90f),
                                shape = panelShape,
                            )
                        } else {
                            Modifier
                        }
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            // 顶栏标题与关闭按钮（无嵌套玻璃）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = liquidText("调整封面", "Adjust Cover"),
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = videoTitle,
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LiquidIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = liquidText("关闭", "Close"),
                    onClick = { if (!isSaving) onDismiss() },
                    enabled = !isSaving,
                    size = 34.dp,
                    touchMinSize = 40.dp,
                    iconSize = 19.dp,
                    useGlassBackground = false,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 16:9 实时预览画布（居中裁剪填充 + 0.5dp 防融边内轮廓）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(previewShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A)),
                        )
                    )
                    .drawWithCache {
                        val outline = previewShape.createOutline(size, layoutDirection, this)
                        val clipBoundary = outline.toClipPath()
                        val borderColor = if (isNight) {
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
                                    color = borderColor,
                                    style = hairlineStroke,
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.28f),
                    modifier = Modifier.size(36.dp),
                )

                when {
                    previewBitmap != null -> {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = liquidText("封面预览", "Cover Preview"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    !currentCoverUri.isNullOrBlank() -> {
                        AsyncImage(
                            model = currentCoverUri,
                            contentDescription = liquidText("当前封面", "Current Cover"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // 左下角当前时间点等宽数字胶囊
                if (safeDurationMs > 0L || selectedPositionMs > 0L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(ContinuousRoundedCornerShape(7.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = formatDurationMs(selectedPositionMs),
                            color = Color.White,
                            style = TextStyle(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }

                // 右上角轻量取帧中指示
                if (isLoadingPreview) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(ContinuousRoundedCornerShape(7.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = liquidText("取帧中…", "Loading…"),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                // 无法解码当前位置画面时的轻量提示
                if (!previewError.isNullOrBlank() && !isLoadingPreview) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 20.dp)
                            .clip(ContinuousRoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = previewError,
                            color = Color.White,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (safeDurationMs > 0L) {
                // Lift-to-Glass 透明折射透镜时间轴滑块
                LiquidGlassSlider(
                    value = selectedPositionMs.toFloat().coerceIn(0f, maxSeekMs.coerceAtLeast(1L).toFloat()),
                    onValueChange = { raw ->
                        userAdjustedPosition = true
                        isDragging = true
                        selectedPositionMs = raw.toLong().coerceIn(0L, maxSeekMs)
                    },
                    valueRange = 0f..maxSeekMs.coerceAtLeast(1L).toFloat(),
                    enabled = !isSaving,
                    isExternallyDragging = isDragging,
                    onValueChangeFinished = {
                        isDragging = false
                        val target = selectedPositionMs
                        if (target != lastRequestedPosMs) {
                            lastRequestedPosMs = target
                            onRequestPreview(target)
                        }
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDurationMs(selectedPositionMs),
                        color = colors.textSecondary,
                        style = TextStyle(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = formatDurationMs(safeDurationMs),
                        color = colors.textSecondary,
                        style = TextStyle(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 微调快捷按钮（零嵌套玻璃，采用 ThinOverlayFill + 流体按压反馈）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    CoverStepChip(label = "-5s", enabled = !isSaving) { jumpBy(-5_000L) }
                    CoverStepChip(label = "-1s", enabled = !isSaving) { jumpBy(-1_000L) }
                    CoverStepChip(label = "+1s", enabled = !isSaving) { jumpBy(1_000L) }
                    CoverStepChip(label = "+5s", enabled = !isSaving) { jumpBy(5_000L) }
                }
            } else {
                Text(
                    text = if (isLoadingPreview) {
                        liquidText("正在读取视频时长并抽取预览帧…", "Reading video duration and frame…")
                    } else {
                        liquidText("暂未获取到视频总时长，可直接保存当前画面或重试。", "Duration unavailable. You can save the current frame or retry.")
                    },
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
                if (isLoadingPreview) {
                    LiquidGlassProgressBar(progress = null, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 底部操作按钮行（次级按钮 ThinOverlayFill，主确认按钮 #0A84FF 冰晶蓝 Tinted）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (showResetButton) {
                    val resetInteraction = remember { MutableInteractionSource() }
                    val resetPressed by resetInteraction.collectIsPressedAsState()
                    Row(
                        modifier = Modifier
                            .thinOverlayFill(
                                shape = ContinuousCapsuleShape,
                                pressed = resetPressed && !isSaving,
                            )
                            .clip(ContinuousCapsuleShape)
                            .clickable(
                                enabled = !isSaving,
                                role = Role.Button,
                                interactionSource = resetInteraction,
                                indication = null,
                                onClick = onResetCover,
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = resetLabel,
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidCapsuleButton(
                        text = liquidText("取消", "Cancel"),
                        onClick = onDismiss,
                        enabled = !isSaving,
                        emphasized = false,
                        useThinOverlayOnly = true,
                    )
                    LiquidCapsuleButton(
                        text = if (isSaving) {
                            liquidText("保存中…", "Saving…")
                        } else {
                            liquidText("设为封面", "Save Cover")
                        },
                        onClick = { onConfirmSave(selectedPositionMs) },
                        enabled = !isSaving,
                        emphasized = true,
                        tintVariant = LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.IceBlue),
                        backdrop = panelBackdrop,
                    )
                }
            }
        }
        }
    }
    }
}

@Composable
private fun CoverStepChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LiquidPlayerTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .liquidTouchFeedback(
                enabled = enabled,
                expandScale = 1.05f,
                interactionSource = interactionSource,
            )
            .thinOverlayFill(
                shape = ContinuousCapsuleShape,
                selected = true,
                pressed = pressed && enabled,
            )
            .clip(ContinuousCapsuleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) colors.textPrimary else colors.textSecondary.copy(alpha = 0.5f),
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

private const val PREVIEW_DEBOUNCE_MS = 160L
