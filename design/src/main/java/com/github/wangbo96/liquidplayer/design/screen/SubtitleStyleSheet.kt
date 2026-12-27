package com.github.wangbo96.liquidplayer.design.screen

import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.components.LiquidCapsuleButton
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassDivider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSlider
import com.github.wangbo96.liquidplayer.design.components.LiquidGlassSwitch
import com.github.wangbo96.liquidplayer.design.components.LiquidIconButton
import com.github.wangbo96.liquidplayer.design.components.LiquidSegmentedBar
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassVariant
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.liquidTouchFeedback
import com.github.wangbo96.liquidplayer.design.icons.rounded.FontDownload
import com.github.wangbo96.liquidplayer.design.model.SubtitleAlignment
import com.github.wangbo96.liquidplayer.design.model.SubtitleStyleUi
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.liquidText
import com.kyant.backdrop.Backdrop
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 播放页可上下直接拖拽定位的自定义字幕渲染层（复刻原包 `SubtitleTextView` 手势交互）：
 * - 支持字号、颜色、加粗、外部导入字体、左中右对齐、描边、阴影、圆角底衬与透明度；
 * - 拖拽时在字幕外围浮现半透明定位高亮框（`0x80CDCDCC`）与当前高度百分比提示，松手后通过
 *   [onPositionChangeFinished] 持久化新的底部占比（`0.02f..0.75f`）。
 */
@Composable
fun DraggableSubtitleOverlay(
    text: String,
    style: SubtitleStyleUi,
    modifier: Modifier = Modifier,
    dragEnabled: Boolean = true,
    onPositionChangeFinished: (Float) -> Unit = {},
) {
    if (text.isBlank()) return

    var isDragging by remember { mutableStateOf(false) }
    var currentBottomFraction by remember(style.bottomPositionFraction) {
        mutableFloatStateOf(style.bottomPositionFraction.coerceIn(0.02f, 0.75f))
    }

    LaunchedEffect(style.bottomPositionFraction) {
        if (!isDragging) {
            currentBottomFraction = style.bottomPositionFraction.coerceIn(0.02f, 0.75f)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val bottomPaddingDp = maxHeight * currentBottomFraction

        val alignment = when (style.alignment) {
            SubtitleAlignment.Start -> Alignment.BottomStart
            SubtitleAlignment.Center -> Alignment.BottomCenter
            SubtitleAlignment.End -> Alignment.BottomEnd
        }

        Column(
            modifier = Modifier
                .align(alignment)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 24.dp)
                .padding(bottom = bottomPaddingDp)
                .then(
                    if (dragEnabled) {
                        Modifier.pointerInput(containerHeightPx) {
                            detectVerticalDragGestures(
                                onDragStart = { isDragging = true },
                                onDragEnd = {
                                    isDragging = false
                                    onPositionChangeFinished(currentBottomFraction)
                                },
                                onDragCancel = {
                                    isDragging = false
                                    onPositionChangeFinished(currentBottomFraction)
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val deltaFraction = -dragAmount / containerHeightPx
                                    currentBottomFraction = (currentBottomFraction + deltaFraction)
                                        .coerceIn(0.02f, 0.75f)
                                },
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            horizontalAlignment = when (style.alignment) {
                SubtitleAlignment.Start -> Alignment.Start
                SubtitleAlignment.Center -> Alignment.CenterHorizontally
                SubtitleAlignment.End -> Alignment.End
            },
        ) {
            if (isDragging) {
                Text(
                    text = liquidText(
                        "拖拽调整位置 · ${(currentBottomFraction * 100).roundToInt()}%",
                        "Position · ${(currentBottomFraction * 100).roundToInt()}%",
                    ),
                    color = Color.White,
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .clip(ContinuousRoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }

            // 拖拽时叠加原包同款 0x80CDCDCC 半透明定位高亮框
            val dragFrameModifier = if (isDragging) {
                Modifier
                    .clip(ContinuousRoundedCornerShape(10.dp))
                    .background(Color(0x80CDCDCC))
                    .border(
                        width = 1.5.dp,
                        color = Color.White.copy(alpha = 0.90f),
                        shape = ContinuousRoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            } else {
                Modifier
            }

            Box(modifier = dragFrameModifier) {
                StyledSubtitleTextBlock(text = text, style = style)
            }
        }
    }
}

/**
 * 字幕核心渲染块（复用于播放页与样式自定义实时预览区，确保所见即所得）。
 */
@Composable
fun StyledSubtitleTextBlock(
    text: String,
    style: SubtitleStyleUi,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val customFontFamily = remember(style.customFontPath) {
        val path = style.customFontPath?.takeIf { it.isNotBlank() }
        if (path != null) {
            runCatching {
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    FontFamily(Typeface.createFromFile(file))
                } else {
                    FontFamily.Default
                }
            }.getOrDefault(FontFamily.Default)
        } else {
            FontFamily.Default
        }
    }

    val textAlign = when (style.alignment) {
        SubtitleAlignment.Start -> TextAlign.Start
        SubtitleAlignment.Center -> TextAlign.Center
        SubtitleAlignment.End -> TextAlign.End
    }
    val fontWeight = if (style.isBold) FontWeight.Bold else FontWeight.Normal
    val bgColor = Color(style.backgroundColorArgb).copy(alpha = style.backgroundOpacity.coerceIn(0f, 1f))
    val bgShape = ContinuousRoundedCornerShape(style.backgroundCornerRadiusDp.coerceIn(0f, 24f).dp)

    val baseTextStyle = TextStyle(
        fontSize = style.fontSizeSp.coerceIn(10f, 48f).sp,
        fontWeight = fontWeight,
        fontFamily = customFontFamily,
        textAlign = textAlign,
        lineHeight = (style.fontSizeSp * 1.32f).sp,
    )

    Box(
        modifier = modifier
            .clip(bgShape)
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        // 先画描边轮廓层，再叠前景正文，避免描边侵蚀字芯笔画
        if (style.strokeEnabled && style.strokeWidthDp > 0.05f) {
            val strokePx = with(density) { (style.strokeWidthDp * 2f).dp.toPx() }
            Text(
                text = text,
                style = baseTextStyle.copy(
                    color = Color(style.strokeColorArgb),
                    drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round),
                ),
            )
        }
        Text(
            text = text,
            style = baseTextStyle.copy(
                color = Color(style.textColorArgb),
                shadow = if (style.shadowEnabled) {
                    Shadow(
                        color = Color(style.shadowColorArgb),
                        offset = Offset(2f, 2f),
                        blurRadius = 4f,
                    )
                } else {
                    null
                },
            ),
        )
    }
}

/**
 * 字幕样式深度自定义 iOS 26 `RegularThick` 液态玻璃面板：
 * - 彻底废除旧版 `modalSurfaceBackdrop` 二次折射，严守零 Glass-on-Glass 铁律；
 * - 内部次级胶囊统一采用 `useThinOverlayOnly = true`，主「保存」按钮采用 `#0A84FF` `Tinted(IceBlue)` 冰晶蓝着色玻璃；
 * - 全部字号/描边/底衬滑块与开关接入 Lift-to-Glass 透明折射透镜交互，并保留未保存修改拦截保护。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubtitleStyleSheet(
    initialStyle: SubtitleStyleUi,
    onSave: (SubtitleStyleUi) -> Unit,
    onDismiss: () -> Unit,
    onImportFontClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalContentBackdrop.current,
    sampleText: String = "Liquid Player · 液态玻璃字幕预览\nSpatial Liquid Glass Subtitle",
) {
    var draft by remember { mutableStateOf(initialStyle) }
    var showUnsavedGuard by remember { mutableStateOf(false) }
    val hasUnsavedChanges = draft != initialStyle

    // 宿主异步完成外部字体导入并回传新字体路径时，仅增量同步字体字段，保留用户已调整的其他草稿
    LaunchedEffect(initialStyle.customFontPath, initialStyle.customFontName) {
        if (initialStyle.customFontPath != draft.customFontPath ||
            initialStyle.customFontName != draft.customFontName
        ) {
            draft = draft.copy(
                customFontPath = initialStyle.customFontPath,
                customFontName = initialStyle.customFontName,
            )
        }
    }

    fun handleRequestClose() {
        if (hasUnsavedChanges) {
            showUnsavedGuard = true
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = true) {
        if (showUnsavedGuard) {
            showUnsavedGuard = false
        } else {
            handleRequestClose()
        }
    }

    val textColorPresets = remember {
        listOf(
            0xFFFFFFFF.toInt(),
            0xFFFDE047.toInt(),
            0xFF38BDF8.toInt(),
            0xFF4ADE80.toInt(),
            0xFFF9A8D4.toInt(),
            0xFFFB923C.toInt(),
            0xFFCBD5E1.toInt(),
            0xFF111827.toInt(),
        )
    }
    val strokeAndBgPresets = remember {
        listOf(
            0xFF000000.toInt(),
            0xFF1E293B.toInt(),
            0xFF0F172A.toInt(),
            0xFF3F3F46.toInt(),
            0xFFFFFFFF.toInt(),
            0xFF1D4ED8.toInt(),
        )
    }

    val sheetShape = remember { ContinuousRoundedCornerShape(28.dp) }
    val guardShape = remember { ContinuousRoundedCornerShape(26.dp) }

    CompositionLocalProvider(LocalContentBackdrop provides backdrop) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = ::handleRequestClose,
            )
            .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.systemBars))
            .padding(14.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(),
        ) {
            // 独立背景玻璃层：避免 DrawBackdropNode 内部 clip 裁掉面板内按钮焦散溢光
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .liquidGlass(
                        shape = sheetShape,
                        backdrop = backdrop,
                        spec = LiquidGlassSpecs.Modal,
                        forceDarkGlass = true,
                        variant = LiquidGlassVariant.RegularThick,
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
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
            // 顶部标题栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = liquidText("字幕样式与同步设置", "Subtitle Style & Sync"),
                    color = Color.White,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                LiquidIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = liquidText("关闭", "Close"),
                    onClick = ::handleRequestClose,
                    size = 34.dp,
                    touchMinSize = 38.dp,
                    iconSize = 18.dp,
                    tint = Color.White,
                    useGlassBackground = false,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 实时预览画布（模拟电影画面明暗光影纹理）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .clip(ContinuousRoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0F172A), Color(0xFF334155), Color(0xFF1E293B)),
                        )
                    )
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.10f),
                        shape = ContinuousRoundedCornerShape(16.dp),
                    )
                    .padding(10.dp),
                contentAlignment = when (draft.alignment) {
                    SubtitleAlignment.Start -> Alignment.CenterStart
                    SubtitleAlignment.Center -> Alignment.Center
                    SubtitleAlignment.End -> Alignment.CenterEnd
                },
            ) {
                StyledSubtitleTextBlock(text = sampleText, style = draft)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 可滚动深度自定义选项区（零 Glass-on-Glass 嵌套）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. 字号（Lift-to-Glass 滑块）
                StyleSliderRow(
                    label = liquidText("字号", "Size"),
                    valueText = "${draft.fontSizeSp.roundToInt()} sp",
                    value = draft.fontSizeSp,
                    valueRange = 12f..42f,
                    onValueChange = { draft = draft.copy(fontSizeSp = it) },
                )

                // 2. 字体颜色
                ColorSwatchRow(
                    label = liquidText("文字颜色", "Text Color"),
                    colors = textColorPresets,
                    selectedArgb = draft.textColorArgb,
                    onSelect = { draft = draft.copy(textColorArgb = it) },
                )

                // 3. 加粗与导入字体
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = liquidText("粗体显示", "Bold Text"),
                        color = Color.White,
                        fontSize = 13.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassSwitch(
                        checked = draft.isBold,
                        onCheckedChange = { draft = draft.copy(isBold = it) },
                        forceDarkGlass = true,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = liquidText("字幕字体", "Font Family"),
                            color = Color.White,
                            fontSize = 13.5.sp,
                        )
                        Text(
                            text = draft.customFontName?.takeIf { it.isNotBlank() }
                                ?: liquidText("系统默认字体", "System Default"),
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 12.sp,
                        )
                    }
                    LiquidCapsuleButton(
                        text = liquidText("导入字体", "Import Font"),
                        icon = Icons.Rounded.FontDownload,
                        onClick = onImportFontClick,
                        forceDarkGlass = true,
                        useThinOverlayOnly = true,
                    )
                    if (!draft.customFontPath.isNullOrBlank()) {
                        LiquidCapsuleButton(
                            text = liquidText("清除", "Clear"),
                            onClick = { draft = draft.copy(customFontPath = null, customFontName = null) },
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                    }
                }

                // 4. 对齐方式（内嵌 ThinOverlay 轨道分段控件）
                Text(
                    text = liquidText("对齐方式", "Alignment"),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                )
                LiquidSegmentedBar(
                    items = listOf(
                        liquidText("左对齐", "Left"),
                        liquidText("居中", "Center"),
                        liquidText("右对齐", "Right"),
                    ),
                    selectedIndex = draft.alignment.ordinal,
                    onSelect = { idx -> draft = draft.copy(alignment = SubtitleAlignment.entries[idx]) },
                    height = 38.dp,
                    forceDarkGlass = true,
                )

                LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = true)

                // 5. 描边与阴影
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = liquidText("文字描边", "Text Stroke"),
                        color = Color.White,
                        fontSize = 13.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassSwitch(
                        checked = draft.strokeEnabled,
                        onCheckedChange = { draft = draft.copy(strokeEnabled = it) },
                        forceDarkGlass = true,
                    )
                }
                if (draft.strokeEnabled) {
                    ColorSwatchRow(
                        label = liquidText("描边颜色", "Stroke Color"),
                        colors = strokeAndBgPresets,
                        selectedArgb = draft.strokeColorArgb,
                        onSelect = { draft = draft.copy(strokeColorArgb = it) },
                    )
                    StyleSliderRow(
                        label = liquidText("描边粗细", "Stroke Width"),
                        valueText = String.format(Locale.US, "%.1f dp", draft.strokeWidthDp),
                        value = draft.strokeWidthDp,
                        valueRange = 0.5f..4.0f,
                        onValueChange = { draft = draft.copy(strokeWidthDp = it) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = liquidText("文字阴影", "Drop Shadow"),
                        color = Color.White,
                        fontSize = 13.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassSwitch(
                        checked = draft.shadowEnabled,
                        onCheckedChange = { draft = draft.copy(shadowEnabled = it) },
                        forceDarkGlass = true,
                    )
                }

                LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = true)

                // 6. 背景底衬（颜色 / 不透明度 / 圆角）
                ColorSwatchRow(
                    label = liquidText("背景底衬颜色", "Background Color"),
                    colors = strokeAndBgPresets,
                    selectedArgb = draft.backgroundColorArgb,
                    onSelect = { draft = draft.copy(backgroundColorArgb = it) },
                )
                StyleSliderRow(
                    label = liquidText("背景不透明度", "Background Opacity"),
                    valueText = "${(draft.backgroundOpacity * 100).roundToInt()}%",
                    value = draft.backgroundOpacity,
                    valueRange = 0f..1f,
                    onValueChange = { draft = draft.copy(backgroundOpacity = it) },
                )
                StyleSliderRow(
                    label = liquidText("背景圆角", "Corner Radius"),
                    valueText = "${draft.backgroundCornerRadiusDp.roundToInt()} dp",
                    value = draft.backgroundCornerRadiusDp,
                    valueRange = 0f..20f,
                    onValueChange = { draft = draft.copy(backgroundCornerRadiusDp = it) },
                )

                LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = true)

                // 7. 字幕时间轴同步偏移（毫秒级微调）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = liquidText("字幕时间轴同步偏移", "Subtitle Sync Offset"),
                        color = Color.White,
                        fontSize = 13.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (draft.syncOffsetMs >= 0L) "+${draft.syncOffsetMs} ms" else "${draft.syncOffsetMs} ms",
                        color = Color(0xFF64D2FF),
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(-500L to "-500ms", -100L to "-100ms", 0L to "归零", 100L to "+100ms", 500L to "+500ms").forEach { (delta, label) ->
                        LiquidCapsuleButton(
                            text = label,
                            onClick = {
                                draft = if (delta == 0L) {
                                    draft.copy(syncOffsetMs = 0L)
                                } else {
                                    draft.copy(syncOffsetMs = (draft.syncOffsetMs + delta).coerceIn(-60_000L, 60_000L))
                                }
                            },
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassDivider(horizontalPadding = 0.dp, forceDarkGlass = true)
            Spacer(modifier = Modifier.height(12.dp))

            // 底部保存 / 恢复默认 / 取消栏（单一主行动点采用 #0A84FF 冰晶蓝 Tinted）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                LiquidCapsuleButton(
                    text = liquidText("恢复默认", "Reset"),
                    onClick = { draft = SubtitleStyleUi() },
                    forceDarkGlass = true,
                    useThinOverlayOnly = true,
                )
                LiquidCapsuleButton(
                    text = liquidText("取消", "Cancel"),
                    onClick = ::handleRequestClose,
                    forceDarkGlass = true,
                    useThinOverlayOnly = true,
                )
                LiquidCapsuleButton(
                    text = liquidText("保存", "Save"),
                    onClick = { onSave(draft) },
                    emphasized = true,
                    tintVariant = LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.IceBlue),
                    forceDarkGlass = true,
                    backdrop = backdrop,
                )
            }
        }
        }

        // 未保存修改拦截提示弹层（独立 RegularThick 浮层，无二次嵌套折射）
        if (showUnsavedGuard) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showUnsavedGuard = false },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth(),
                ) {
                    // 独立背景玻璃层：避免 DrawBackdropNode 内部 clip 裁掉确认弹窗内按钮焦散溢光
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .liquidGlass(
                                shape = guardShape,
                                backdrop = backdrop,
                                spec = LiquidGlassSpecs.Modal,
                                forceDarkGlass = true,
                                variant = LiquidGlassVariant.RegularThick,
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
                            .padding(22.dp),
                    ) {
                    Text(
                        text = liquidText("放弃未保存的字幕修改？", "Discard Unsaved Changes?"),
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = liquidText(
                            "你已调整了字幕样式或时间同步偏移，关闭前是否先保存？",
                            "You have unsaved subtitle style changes. Save before closing?",
                        ),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidCapsuleButton(
                            text = liquidText("继续编辑", "Keep Editing"),
                            onClick = { showUnsavedGuard = false },
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                        LiquidCapsuleButton(
                            text = liquidText("放弃", "Discard"),
                            onClick = {
                                showUnsavedGuard = false
                                onDismiss()
                            },
                            forceDarkGlass = true,
                            useThinOverlayOnly = true,
                        )
                        LiquidCapsuleButton(
                            text = liquidText("保存", "Save"),
                            onClick = {
                                showUnsavedGuard = false
                                onSave(draft)
                            },
                            emphasized = true,
                            tintVariant = LiquidGlassVariant.Tinted(LiquidGlassVariant.Tinted.IceBlue),
                            forceDarkGlass = true,
                            backdrop = backdrop,
                        )
                    }
                }
                }
            }
        }
    }
    }
}

@Composable
private fun StyleSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                color = Color.White.copy(alpha = 0.78f),
                style = TextStyle(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        LiquidGlassSlider(
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange,
            forceDarkGlass = true,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchRow(
    label: String,
    colors: List<Int>,
    selectedArgb: Int,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            colors.forEach { argb ->
                val isSelected = argb == selectedArgb
                val swatchColor = Color(argb)
                val swatchInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .liquidTouchFeedback(
                            expandScale = 1.08f,
                            interactionSource = swatchInteraction,
                        )
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) {
                                LiquidGlassVariant.Tinted.IceBlue
                            } else {
                                Color.White.copy(alpha = 0.42f)
                            },
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = swatchInteraction,
                            indication = null,
                            onClick = { onSelect(argb) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        val checkTint = if (argb == 0xFFFFFFFF.toInt() || argb == 0xFFFDE047.toInt()) {
                            Color.Black
                        } else {
                            Color.White
                        }
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = checkTint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
