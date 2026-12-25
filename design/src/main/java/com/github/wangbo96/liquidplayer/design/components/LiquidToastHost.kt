package com.github.wangbo96.liquidplayer.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wangbo96.liquidplayer.design.glass.ContinuousCapsuleShape
import com.github.wangbo96.liquidplayer.design.glass.LiquidGlassSpecs
import com.github.wangbo96.liquidplayer.design.glass.evaluateCubicBezierY
import com.github.wangbo96.liquidplayer.design.glass.liquidGlass
import com.github.wangbo96.liquidplayer.design.glass.readAnimatorDurationScale
import com.github.wangbo96.liquidplayer.design.theme.LiquidPlayerTheme
import com.github.wangbo96.liquidplayer.design.theme.LocalContentBackdrop
import com.github.wangbo96.liquidplayer.design.theme.LocalIsNight
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidPalette
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 悬浮液态玻璃 Toast 展示时长。
 */
enum class LiquidToastDuration {
    Short,
    Long,
    Indefinite,
}

/**
 * 液态玻璃悬浮 Toast 消息模型。
 */
@Immutable
data class LiquidToastMessage(
    val id: Long,
    val message: String,
    val duration: LiquidToastDuration = LiquidToastDuration.Short,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

/**
 * 全局液态玻璃 Toast 队列与生命周期状态管理。
 */
@Stable
class LiquidToastHostState {
    private val idGenerator = AtomicLong(1L)
    private val mutex = Mutex()
    private var activeContinuation: CancellableContinuation<Unit>? = null

    var currentToast: LiquidToastMessage? by mutableStateOf(null)
        private set

    /**
     * 非阻塞展示一条液态玻璃悬浮 Toast（立即覆盖旧提示）。
     */
    fun enqueue(
        message: String,
        duration: LiquidToastDuration = LiquidToastDuration.Short,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ): Long {
        val previousCont = activeContinuation
        activeContinuation = null
        val id = idGenerator.getAndIncrement()
        currentToast = LiquidToastMessage(
            id = id,
            message = message,
            duration = duration,
            actionLabel = actionLabel,
            onAction = onAction,
        )
        if (previousCont != null && previousCont.isActive) {
            previousCont.resume(Unit)
        }
        return id
    }

    /**
     * 排队挂起式展示一条液态玻璃悬浮 Toast，超时或关闭后恢复协程。
     */
    suspend fun showToast(
        message: String,
        duration: LiquidToastDuration = LiquidToastDuration.Short,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        mutex.withLock {
            val toast = LiquidToastMessage(
                id = idGenerator.getAndIncrement(),
                message = message,
                duration = duration,
                actionLabel = actionLabel,
                onAction = onAction,
            )
            var capturedContinuation: CancellableContinuation<Unit>? = null
            try {
                suspendCancellableCoroutine<Unit> { continuation ->
                    capturedContinuation = continuation
                    activeContinuation = continuation
                    currentToast = toast
                    continuation.invokeOnCancellation {
                        if (currentToast?.id == toast.id) currentToast = null
                        if (activeContinuation === continuation) activeContinuation = null
                    }
                }
            } finally {
                if (currentToast?.id == toast.id) currentToast = null
                if (activeContinuation === capturedContinuation) activeContinuation = null
            }
        }
    }

    /**
     * 关闭当前 Toast（传入 [toastId] 时仅在匹配时关闭，防止旧定时器误关新消息）。
     */
    fun dismiss(toastId: Long? = null) {
        if (toastId != null && currentToast?.id != toastId) return
        val cont = activeContinuation
        activeContinuation = null
        currentToast = null
        if (cont != null && cont.isActive) {
            cont.resume(Unit)
        }
    }
}

val LocalLiquidToastHostState: ProvidableCompositionLocal<LiquidToastHostState> =
    compositionLocalOf { LiquidToastHostState() }

@Composable
fun rememberLiquidToastHostState(): LiquidToastHostState = remember { LiquidToastHostState() }

/**
 * Toast 左侧发光玻璃珠状态指示点。
 */
@Composable
fun LiquidLuminousDot(
    color: Color = LiquidPlayerTheme.colors.toastDot,
    size: Dp = 10.5.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val outerR = min(this.size.width, this.size.height) * 0.5f
        val coreR = outerR * 0.66f
        if (outerR <= 0.5f) return@Canvas

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 108f / 255f), Color.Transparent),
                center = Offset(cx, cy),
                radius = outerR,
            ),
            radius = outerR,
            center = Offset(cx, cy),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(lerp(color, Color.White, 0.34f), color),
                center = Offset(cx - coreR * 0.25f, cy - coreR * 0.25f),
                radius = (coreR * 1.3f).coerceAtLeast(1f),
            ),
            radius = coreR,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = Color.White.copy(alpha = 190f / 255f),
            radius = coreR * 0.26f,
            center = Offset(cx - coreR * 0.28f, cy - coreR * 0.28f),
        )
    }
}

/**
 * 全局液态玻璃悬浮 Toast 宿主（Layer 3），带小液珠横向舒展入场动效与高可读零模糊底衬。
 */
@Composable
fun LiquidToastHost(
    hostState: LiquidToastHostState = LocalLiquidToastHostState.current,
    modifier: Modifier = Modifier,
    bottomOffset: Dp = 20.dp,
    backdrop: Backdrop = LocalContentBackdrop.current,
) {
    val toast = hostState.currentToast ?: return
    val context = LocalContext.current
    val colors = LiquidPlayerTheme.colors
    val isNight = LocalIsNight.current
    val toastPalette = LocalLiquidPalette.current
    val toastSpec = remember(isNight) {
        LiquidGlassSpecs.Toast.copy(
            surfaceAlphaScale = if (isNight) 0.62f else 0.58f,
            backingAlpha = if (isNight) 0.80f else 0.76f,
        )
    }

    val morphProgress = remember(toast.id) { Animatable(0f) }
    val exitAlpha = remember(toast.id) { Animatable(1f) }

    LaunchedEffect(toast.id) {
        val animScale = readAnimatorDurationScale(context)
        if (animScale <= 0f) {
            morphProgress.snapTo(1f)
        } else {
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = LinearEasing),
            )
        }

        val holdMs = when (toast.duration) {
            LiquidToastDuration.Short -> 2200L
            LiquidToastDuration.Long -> 3600L
            LiquidToastDuration.Indefinite -> Long.MAX_VALUE
        }
        if (holdMs != Long.MAX_VALUE) {
            delay(holdMs)
            if (animScale > 0f) {
                exitAlpha.animateTo(targetValue = 0f, animationSpec = tween(durationMillis = 180))
            }
            hostState.dismiss(toast.id)
        }
    }

    val rawT = morphProgress.value
    val spreadEase = evaluateCubicBezierY(rawT, 0.34f, 0.04f, 0.18f, 1.0f)
    val stretchWave = sin(rawT * PI).toFloat() * (1f - rawT * 0.35f)
    val inv = 1f - rawT
    val riseEase = 1f - inv * inv * inv
    val textReveal = ((rawT - 0.34f) / 0.48f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = bottomOffset),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val clipPillPath = remember { Path() }

        Layout(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .graphicsLayer {
                    translationY = 10.dp.toPx() * (1f - riseEase)
                    alpha = exitAlpha.value
                },
            content = {
                Row(
                    modifier = Modifier
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .drawWithContent {
                            val fullW = size.width.coerceAtLeast(1f)
                            val fullH = size.height.coerceAtLeast(1f)
                            val beadW = min(fullW, fullH * 1.08f)
                            val curW = (beadW + (fullW - beadW) * spreadEase).coerceIn(1f, fullW)
                            val squeeze = 1.8.dp.toPx() * stretchWave * 2f
                            val curH = (fullH - squeeze).coerceAtLeast(fullH * 0.84f)
                            val left = (fullW - curW) * 0.5f
                            val top = (fullH - curH) * 0.5f
                            val corner = min(curW, curH) * 0.5f

                            clipPillPath.reset()
                            clipPillPath.addRoundRect(
                                RoundRect(
                                    left = left,
                                    top = top,
                                    right = left + curW,
                                    bottom = top + curH,
                                    cornerRadius = CornerRadius(corner, corner),
                                )
                            )
                            clipPath(clipPillPath) {
                                this@drawWithContent.drawContent()
                            }
                        }
                        .padding(
                            start = 16.dp,
                            end = if (toast.actionLabel != null) 12.dp else 16.dp,
                            top = 11.dp,
                            bottom = 11.dp,
                        )
                        .graphicsLayer {
                            alpha = textReveal
                            scaleX = 0.90f + 0.10f * textReveal
                            scaleY = 0.94f + 0.06f * textReveal
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    LiquidLuminousDot(color = colors.toastDot, size = 10.5.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = toast.message,
                        color = colors.toastText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 18.sp,
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!toast.actionLabel.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val actionInteraction = remember(toast.id) { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                .focusable(interactionSource = actionInteraction)
                                .clickable(
                                    role = Role.Button,
                                    interactionSource = actionInteraction,
                                    indication = null,
                                ) {
                                    val action = toast.onAction
                                    hostState.dismiss(toast.id)
                                    action?.invoke()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = toast.actionLabel,
                                color = colors.toastAction,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.liquidGlass(
                        shape = ContinuousCapsuleShape,
                        backdrop = backdrop,
                        palette = toastPalette,
                        spec = toastSpec,
                    )
                )
            },
        ) { measurables, constraints ->
            val contentMeasurable = measurables[0]
            val glassMeasurable = measurables[1]

            val relaxed = constraints.copy(minWidth = 0, minHeight = 0)
            val naturalPlaceable = contentMeasurable.measure(relaxed)
            val fullW = naturalPlaceable.width.coerceAtLeast(1)
            val fullH = naturalPlaceable.height.coerceAtLeast(1)

            val beadW = min(fullW.toFloat(), fullH * 1.08f)
            val curW = (beadW + (fullW - beadW) * spreadEase).roundToInt().coerceIn(1, fullW)
            val squeezePx = (1.8.dp.toPx() * stretchWave * 2f).roundToInt()
            val curH = (fullH - squeezePx).coerceAtLeast((fullH * 0.84f).roundToInt())

            val glassPlaceable = glassMeasurable.measure(Constraints.fixed(curW, curH))

            layout(curW, curH) {
                glassPlaceable.place(0, 0)
                naturalPlaceable.place((curW - fullW) / 2, (curH - fullH) / 2)
            }
        }
    }
}
