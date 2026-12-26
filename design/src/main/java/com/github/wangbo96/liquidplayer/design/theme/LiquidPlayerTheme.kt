package com.github.wangbo96.liquidplayer.design.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.wangbo96.liquidplayer.design.glass.ContinuousRoundedCornerShape
import com.github.wangbo96.liquidplayer.design.glass.GlassRenderTier
import com.github.wangbo96.liquidplayer.design.glass.LiquidAccessibilitySpec
import com.github.wangbo96.liquidplayer.design.glass.LiquidMotionSpecularController
import com.github.wangbo96.liquidplayer.design.glass.readAnimatorDurationScale
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop

/**
 * 深浅色外观模式：跟随系统、强制浅色（冰晶）、强制深色（暗晶）。
 */
enum class DarkMode {
    Auto,
    ForceLight,
    ForceDark,
}

/**
 * 不可变高通透液态玻璃色板（清透水晶内体 + 弧面镜面高光 + 双面菲涅尔反光边）。
 */
@Immutable
data class LiquidGlassPalette(
    val fillTop: Color,
    val fillMid: Color,
    val fillBottom: Color,
    val domeGlossTop: Color,
    val ambientSpot: Color,
    val causticMid: Color,
    val causticBottom: Color,
    val rimTop: Color,
    val rimMid: Color,
    val rimBottom: Color,
) {
    companion object {
        private fun argb(alpha: Int, red: Int, green: Int, blue: Int): Color =
            Color(red = red, green = green, blue = blue, alpha = alpha)

        /**
         * 默认纯净无色高通透液态玻璃色板（浅色冰晶 / 暗夜暗晶自适应）。
         */
        fun default(isNight: Boolean): LiquidGlassPalette {
            return if (isNight) {
                LiquidGlassPalette(
                    fillTop = argb(56, 46, 54, 68),
                    fillMid = argb(28, 20, 25, 34),
                    fillBottom = argb(48, 34, 41, 54),
                    domeGlossTop = argb(36, 255, 255, 255),
                    ambientSpot = argb(22, 241, 245, 249),
                    causticMid = argb(20, 203, 213, 225),
                    causticBottom = argb(36, 255, 255, 255),
                    rimTop = argb(96, 255, 255, 255),
                    rimMid = argb(38, 203, 213, 225),
                    rimBottom = argb(70, 241, 245, 249),
                )
            } else {
                LiquidGlassPalette(
                    fillTop = argb(68, 255, 255, 255),
                    fillMid = argb(28, 248, 250, 253),
                    fillBottom = argb(56, 252, 254, 255),
                    domeGlossTop = argb(56, 255, 255, 255),
                    ambientSpot = argb(30, 255, 255, 255),
                    causticMid = argb(18, 148, 163, 184),
                    causticBottom = argb(42, 255, 255, 255),
                    rimTop = argb(132, 255, 255, 255),
                    rimMid = argb(52, 148, 163, 184),
                    rimBottom = argb(96, 255, 255, 255),
                )
            }
        }

        /**
         * 用于核心高亮卡与激活态的提亮无色冰晶玻璃色板。
         */
        fun clearHighlight(isNight: Boolean): LiquidGlassPalette {
            return if (isNight) {
                LiquidGlassPalette(
                    fillTop = argb(82, 241, 245, 249),
                    fillMid = argb(46, 148, 163, 184),
                    fillBottom = argb(70, 226, 232, 240),
                    domeGlossTop = argb(64, 255, 255, 255),
                    ambientSpot = argb(46, 255, 255, 255),
                    causticMid = argb(36, 226, 232, 240),
                    causticBottom = argb(62, 255, 255, 255),
                    rimTop = argb(128, 255, 255, 255),
                    rimMid = argb(58, 203, 213, 225),
                    rimBottom = argb(96, 255, 255, 255),
                )
            } else {
                LiquidGlassPalette(
                    fillTop = argb(168, 255, 255, 255),
                    fillMid = argb(104, 232, 239, 249),
                    fillBottom = argb(148, 250, 252, 255),
                    domeGlossTop = argb(96, 255, 255, 255),
                    ambientSpot = argb(64, 255, 255, 255),
                    causticMid = argb(34, 100, 116, 139),
                    causticBottom = argb(78, 255, 255, 255),
                    rimTop = argb(156, 255, 255, 255),
                    rimMid = argb(76, 100, 116, 139),
                    rimBottom = argb(126, 255, 255, 255),
                )
            }
        }

        /**
         * 全屏视频播放页 HUD 专用 Clear 暗晶色板（零散射极低雾感，确保动态视频光影清透穿透）。
         */
        fun playerHud(): LiquidGlassPalette {
            return LiquidGlassPalette(
                fillTop = argb(54, 22, 28, 40),
                fillMid = argb(32, 10, 14, 22),
                fillBottom = argb(50, 16, 22, 32),
                domeGlossTop = argb(38, 255, 255, 255),
                ambientSpot = argb(22, 241, 245, 249),
                causticMid = argb(26, 203, 213, 225),
                causticBottom = argb(44, 255, 255, 255),
                rimTop = argb(124, 255, 255, 255),
                rimMid = argb(56, 203, 213, 225),
                rimBottom = argb(88, 241, 245, 249),
            )
        }
    }
}

/**
 * Liquid Player 统一扩展中性语义配色表（对齐 iOS 26 浅色冰晶 #F2F5F9 与深色暗晶 #090C12）。
 */
@Immutable
data class LiquidExtendedColors(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val windowBackground: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val controlDisabled: Color,
    val floatingNavBackground: Color,
    val toastBackground: Color,
    val toastStroke: Color,
    val toastDot: Color,
    val toastText: Color,
    val toastAction: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val isClearLiquidDefault: Boolean,
)

/**
 * 构建纯净无色中性语义配色（支持「增强对比度」无障碍开关独立提亮次级文本与轮廓边）。
 */
private fun buildDefaultColors(
    isNight: Boolean,
    increaseContrast: Boolean = false,
): LiquidExtendedColors {
    return if (isNight) {
        LiquidExtendedColors(
            primary = Color(0xFFE2E8F0),
            onPrimary = Color(0xFF0F172A),
            primaryContainer = Color(0xFF242D3D),
            onPrimaryContainer = Color(0xFFF8FAFC),
            heroStart = Color(0xFF2A3446),
            heroEnd = Color(0xFF3B475A),
            onHero = Color.White,
            windowBackground = Color(0xFF090C12),
            surface = Color(0xFF131720),
            surfaceVariant = Color(0xFF1B212E),
            cardBorder = if (increaseContrast) Color(0xFF475569) else Color(0xFF222938),
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = if (increaseContrast) Color(0xFFCBD5E1) else Color(0xFF8B98AB),
            controlDisabled = Color(0xFF4B5563),
            floatingNavBackground = Color(0xF0131720),
            toastBackground = Color(0xF0131720),
            toastStroke = if (increaseContrast) Color(0xFF94A3B8) else Color(0xFF475569),
            toastDot = Color(0xFF0A84FF),
            toastText = Color(0xFFF1F5F9),
            toastAction = Color(0xFF60A5FA),
            success = Color(0xFF30D158),
            warning = Color(0xFFFF9F0A),
            error = Color(0xFFFF453A),
            isClearLiquidDefault = true,
        )
    } else {
        LiquidExtendedColors(
            primary = Color(0xFF0F172A),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE2E8F0),
            onPrimaryContainer = Color(0xFF0F172A),
            heroStart = Color(0xFF334155),
            heroEnd = Color(0xFF475569),
            onHero = Color.White,
            windowBackground = Color(0xFFF2F5F9),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE6ECF4),
            cardBorder = if (increaseContrast) Color(0xFF94A3B8) else Color(0xFFE2E8F0),
            textPrimary = Color(0xFF0F172A),
            textSecondary = if (increaseContrast) Color(0xFF334155) else Color(0xFF5A6577),
            controlDisabled = Color(0xFFCBD2DC),
            floatingNavBackground = Color(0xF5FFFFFF),
            toastBackground = Color(0xF5FFFFFF),
            toastStroke = if (increaseContrast) Color(0xFF64748B) else Color(0xFFCBD5E1),
            toastDot = Color(0xFF0A84FF),
            toastText = Color(0xFF0F172A),
            toastAction = Color(0xFF0A84FF),
            success = Color(0xFF248A3D),
            warning = Color(0xFFB45309),
            error = Color(0xFFFF3B30),
            isClearLiquidDefault = true,
        )
    }
}

private fun buildMaterialColorScheme(
    colors: LiquidExtendedColors,
    isNight: Boolean,
): ColorScheme {
    return if (isNight) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primaryContainer,
            onPrimaryContainer = colors.onPrimaryContainer,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            secondaryContainer = colors.primaryContainer,
            onSecondaryContainer = colors.onPrimaryContainer,
            background = colors.windowBackground,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceVariant,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.cardBorder,
            outlineVariant = colors.cardBorder.copy(alpha = 0.65f),
            error = colors.error,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primaryContainer,
            onPrimaryContainer = colors.onPrimaryContainer,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            secondaryContainer = colors.primaryContainer,
            onSecondaryContainer = colors.onPrimaryContainer,
            background = colors.windowBackground,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceVariant,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.cardBorder,
            outlineVariant = colors.cardBorder.copy(alpha = 0.7f),
            error = colors.error,
            onError = Color.White,
        )
    }
}

private val LiquidPlayerShapes = Shapes(
    extraSmall = ContinuousRoundedCornerShape(10.dp),
    small = ContinuousRoundedCornerShape(14.dp),
    medium = ContinuousRoundedCornerShape(18.dp),
    large = ContinuousRoundedCornerShape(22.dp),
    extraLarge = ContinuousRoundedCornerShape(28.dp),
)

/**
 * 全局壁纸层（Layer 0）Backdrop 采样源。
 */
val LocalWallBackdrop: ProvidableCompositionLocal<Backdrop> =
    compositionLocalOf { emptyBackdrop() }

/**
 * 全局导航内容层（Layer 0 + Layer 1）Backdrop 采样源，供底栏/顶栏/Toast/弹窗实时折射采样。
 */
val LocalContentBackdrop: ProvidableCompositionLocal<Backdrop> =
    compositionLocalOf { emptyBackdrop() }

/**
 * 当前设备运行期实际生效的液态玻璃渲染档位（已完成 [GlassRenderTier.resolve] 降级校准）。
 */
val LocalGlassRenderTier: ProvidableCompositionLocal<GlassRenderTier> =
    staticCompositionLocalOf { GlassRenderTier.Auto.resolve() }

/**
 * 当前日夜模式下的默认高通透液态玻璃色板。
 */
val LocalLiquidPalette: ProvidableCompositionLocal<LiquidGlassPalette> =
    staticCompositionLocalOf { LiquidGlassPalette.default(false) }

/**
 * 当前页面实际生效的是否暗黑模式。
 */
val LocalIsNight: ProvidableCompositionLocal<Boolean> =
    staticCompositionLocalOf { false }

/**
 * Liquid Player 扩展语义配色表。
 */
val LocalLiquidColors: ProvidableCompositionLocal<LiquidExtendedColors> =
    staticCompositionLocalOf { buildDefaultColors(isNight = false) }

/**
 * 三项正交解耦的无障碍视觉辅助状态。
 */
val LocalLiquidAccessibility: ProvidableCompositionLocal<LiquidAccessibilitySpec> =
    staticCompositionLocalOf { LiquidAccessibilitySpec() }

/**
 * 当前主界面悬浮液态玻璃的镜面高光入射角（采用动态 `compositionLocalOf`，30Hz 更新时仅通知高光着色器，避免全局树重组）。
 */
val LocalMotionSpecularAngle: ProvidableCompositionLocal<Float> =
    compositionLocalOf { LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG }

/**
 * 便捷访问当前主题上下文中的扩展语义色、液态玻璃色板、渲染档位、无障碍与 Backdrop 采样源。
 */
object LiquidPlayerTheme {
    val colors: LiquidExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalLiquidColors.current

    val palette: LiquidGlassPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalLiquidPalette.current

    val glassTier: GlassRenderTier
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassRenderTier.current

    val isNight: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalIsNight.current

    val accessibility: LiquidAccessibilitySpec
        @Composable
        @ReadOnlyComposable
        get() = LocalLiquidAccessibility.current

    val motionSpecularAngle: Float
        @Composable
        @ReadOnlyComposable
        get() = LocalMotionSpecularAngle.current

    val wallBackdrop: Backdrop
        @Composable
        @ReadOnlyComposable
        get() = LocalWallBackdrop.current

    val contentBackdrop: Backdrop
        @Composable
        @ReadOnlyComposable
        get() = LocalContentBackdrop.current

    /**
     * 当前是否启用了高通透无色液态玻璃高亮态（未选 GlassRenderTier.Off 且未开启降低透明度）。
     */
    val isClearGlassHighlight: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassRenderTier.current != GlassRenderTier.Off &&
            !LocalLiquidAccessibility.current.reduceTransparency
}

/**
 * 判断 [DarkMode] 在当前系统深浅色配置下是否解析为暗黑模式。
 */
@Composable
fun resolveIsNight(darkMode: DarkMode): Boolean {
    return when (darkMode) {
        DarkMode.Auto -> isSystemInDarkTheme()
        DarkMode.ForceLight -> false
        DarkMode.ForceDark -> true
    }
}

/**
 * `:design` 模块内轻量双语文本辅助函数（跟随当前系统语言自动切换简体中文与英文）。
 */
@Composable
@ReadOnlyComposable
internal fun liquidText(zh: String, en: String): String {
    val locales = LocalConfiguration.current.locales
    val language = if (!locales.isEmpty) locales[0]?.language else null
    return if (language == null || language.equals("zh", ignoreCase = true)) zh else en
}

/**
 * Liquid Player 统一 Compose iOS 26 液态玻璃主题包装器：
 * - 自动监听系统省电模式与动画缩放变化；
 * - 提供五重门控体感边缘高光 [LocalMotionSpecularAngle] 与三项解耦无障碍 [LocalLiquidAccessibility]。
 */
@Composable
fun LiquidPlayerTheme(
    darkMode: DarkMode = DarkMode.Auto,
    glassRenderTier: GlassRenderTier = GlassRenderTier.Auto,
    isPlayerScreen: Boolean = false,
    reduceTransparency: Boolean = false,
    reduceMotion: Boolean? = null,
    wallBackdrop: Backdrop = LocalWallBackdrop.current,
    contentBackdrop: Backdrop = LocalContentBackdrop.current,
    typography: Typography = MaterialTheme.typography,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isNight = resolveIsNight(darkMode)

    var isPowerSaveMode by remember(context) {
        mutableStateOf(GlassRenderTier.isPowerSaveMode(context))
    }
    var systemReduceMotion by remember(context) {
        mutableStateOf(readAnimatorDurationScale(context) <= 0f)
    }
    val isLowRamDevice = remember(context) {
        GlassRenderTier.isLowRamDevice(context)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                    isPowerSaveMode = GlassRenderTier.isPowerSaveMode(context)
                }
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        val registered = runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.isSuccess
        onDispose {
            if (registered) {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemReduceMotion = readAnimatorDurationScale(context) <= 0f
                isPowerSaveMode = GlassRenderTier.isPowerSaveMode(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val resolvedTier = remember(glassRenderTier, isPowerSaveMode, isLowRamDevice) {
        glassRenderTier.resolve(
            isPowerSaveMode = isPowerSaveMode,
            isLowRamDevice = isLowRamDevice,
        )
    }

    val effectiveReduceMotion = reduceMotion ?: systemReduceMotion
    val accessibilitySpec = remember(reduceTransparency, effectiveReduceMotion) {
        LiquidAccessibilitySpec(
            reduceTransparency = reduceTransparency,
            increaseContrast = false,
            reduceMotion = effectiveReduceMotion,
        )
    }

    val liquidPalette = remember(isNight) { LiquidGlassPalette.default(isNight) }
    val extendedColors = remember(isNight) {
        buildDefaultColors(isNight = isNight, increaseContrast = false)
    }
    val materialColorScheme = remember(extendedColors, isNight) {
        buildMaterialColorScheme(colors = extendedColors, isNight = isNight)
    }

    CompositionLocalProvider(
        LocalWallBackdrop provides wallBackdrop,
        LocalContentBackdrop provides contentBackdrop,
        LocalGlassRenderTier provides resolvedTier,
        LocalLiquidPalette provides liquidPalette,
        LocalIsNight provides isNight,
        LocalLiquidColors provides extendedColors,
        LocalLiquidAccessibility provides accessibilitySpec,
        LocalMotionSpecularAngle provides LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG,
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            shapes = LiquidPlayerShapes,
            typography = typography,
            content = content,
        )
    }
}
