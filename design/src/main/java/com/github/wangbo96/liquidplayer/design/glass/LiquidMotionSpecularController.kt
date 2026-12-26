package com.github.wangbo96.liquidplayer.design.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.wangbo96.liquidplayer.design.theme.LocalGlassRenderTier
import com.github.wangbo96.liquidplayer.design.theme.LocalLiquidAccessibility
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2

/**
 * 体感边缘高光（Motion Specular）30Hz 一阶低通滤波与静止智能休眠状态机（纯算法类，零 Android 依赖便于 JVM 单元测试）：
 * - 采样节流：最小间隔 33ms（30Hz），避免高频重绘争抢 120Hz 列表帧预算；
 * - 姿态平滑：相对于首次采样的握持基准角计算俯仰/横滚角偏移，经一阶低通滤波（`alpha = 0.14f`）映射至 `45° ± 55°`；
 * - 静止智能休眠：连续 2.5s 角变化小于 `0.8°`（如平放桌面或支架观看）自动进入休眠态，不再推送任何状态更新，角位移突破 `1.2°` 时瞬间无感唤醒。
 */
class MotionSpecularFilterStateMachine(
    val baseAngleDeg: Float = LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG,
    val maxDeflectionDeg: Float = 135f,
    val minFrameIntervalNanos: Long = 33_000_000L,
    val lowPassAlpha: Float = 0.28f,
    val deadzoneDeg: Float = 0.45f,
    val wakeThresholdDeg: Float = 0.9f,
    val idleSleepTimeoutNanos: Long = 2_500_000_000L,
) {
    var currentAngleDeg: Float = baseAngleDeg
        private set

    var isSleeping: Boolean = false
        private set

    private var hasBaseline = false
    private var baselinePitchDeg = 0f
    private var baselineRollDeg = 0f
    private var lastRawPitchDeg = 0f
    private var lastRawRollDeg = 0f
    private var lastProcessedNanos = -1L
    private var lastSignificantMotionNanos = -1L
    private var lastEmittedAngleDeg = baseAngleDeg

    fun reset() {
        currentAngleDeg = baseAngleDeg
        lastEmittedAngleDeg = baseAngleDeg
        isSleeping = false
        hasBaseline = false
        lastRawPitchDeg = 0f
        lastRawRollDeg = 0f
        lastProcessedNanos = -1L
        lastSignificantMotionNanos = -1L
    }

    /**
     * 输入以度为单位的设备俯仰角 [pitchDeg]、横滚角 [rollDeg] 与单调时间戳 [timestampNanos]。
     * 若触发有效角度刷新则返回新角度，若因 30Hz 节流、死区抑制或静止休眠无需更新则返回 `null`。
     */
    fun onOrientationSample(
        pitchDeg: Float,
        rollDeg: Float,
        timestampNanos: Long,
    ): Float? {
        if (!hasBaseline) {
            hasBaseline = true
            baselinePitchDeg = pitchDeg
            baselineRollDeg = rollDeg
            lastRawPitchDeg = pitchDeg
            lastRawRollDeg = rollDeg
            lastProcessedNanos = timestampNanos
            lastSignificantMotionNanos = timestampNanos
            currentAngleDeg = baseAngleDeg
            lastEmittedAngleDeg = baseAngleDeg
            isSleeping = false
            return baseAngleDeg
        }

        if (timestampNanos - lastProcessedNanos < minFrameIntervalNanos) {
            return null
        }
        lastProcessedNanos = timestampNanos

        val rawMotionDeg = abs(pitchDeg - lastRawPitchDeg) + abs(rollDeg - lastRawRollDeg)
        lastRawPitchDeg = pitchDeg
        lastRawRollDeg = rollDeg

        // 仅在非休眠且检测到真实手部姿态变化（>= 0.4°）时做极缓慢基线校准，避免握持倾斜时高光很快被拉回基准角
        if (!isSleeping && rawMotionDeg >= 0.4f) {
            baselinePitchDeg += (pitchDeg - baselinePitchDeg) * 0.002f
            baselineRollDeg += (rollDeg - baselineRollDeg) * 0.002f
        }

        val deltaPitch = pitchDeg - baselinePitchDeg
        val deltaRoll = rollDeg - baselineRollDeg
        val rawDeflection = (deltaRoll * 3.0f - deltaPitch * 1.8f)
            .coerceIn(-maxDeflectionDeg, maxDeflectionDeg)
        val targetAngle = baseAngleDeg + rawDeflection

        if (isSleeping) {
            if (abs(targetAngle - currentAngleDeg) < wakeThresholdDeg) {
                return null
            }
            isSleeping = false
            lastSignificantMotionNanos = timestampNanos
        }

        val nextAngle = currentAngleDeg + (targetAngle - currentAngleDeg) * lowPassAlpha
        currentAngleDeg = nextAngle

        val deltaFromEmitted = abs(nextAngle - lastEmittedAngleDeg)
        if (deltaFromEmitted >= deadzoneDeg) {
            lastEmittedAngleDeg = nextAngle
            lastSignificantMotionNanos = timestampNanos
            return nextAngle
        }

        if (timestampNanos - lastSignificantMotionNanos >= idleSleepTimeoutNanos) {
            isSleeping = true
        }
        return null
    }
}

/**
 * 主界面悬浮液态玻璃体感边缘高光控制器：
 * - 严格选用低功耗 [Sensor.TYPE_GAME_ROTATION_VECTOR]（不唤醒磁力计）；
 * - 执行五重门控：用户开关开启、非全屏播放页、当前处于 [GlassRenderTier.FullRefraction]、
 *   未开启「减弱动态效果 / 降低透明度」、以及 Activity 处于 RESUMED 且窗口聚焦且非系统省电模式。
 */
object LiquidMotionSpecularController {
    const val DEFAULT_STATIC_ANGLE_DEG: Float = 45f

    /**
     * 检测当前设备是否具备无磁力计低功耗游戏旋转矢量传感器。
     */
    fun isSensorAvailable(context: Context): Boolean {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return false
        return runCatching {
            sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null
        }.getOrDefault(false)
    }

    /**
     * 从四元数旋转矢量 `(x, y, z, w)` 快速解算俯仰角与横滚角（度）。
     */
    internal fun extractPitchAndRollDeg(values: FloatArray): Pair<Float, Float> {
        if (values.size < 3) return 0f to 0f
        val x = values[0]
        val y = values[1]
        val z = values[2]
        val w = if (values.size >= 4 && values[3] != 0f) {
            values[3]
        } else {
            val sq = (1f - x * x - y * y - z * z).coerceAtLeast(0f)
            kotlin.math.sqrt(sq)
        }

        val sinPitch = (2f * (w * x - y * z)).coerceIn(-1f, 1f)
        val pitchRad = asin(sinPitch.toDouble())
        val rollRad = atan2(
            2.0 * (w * y + z * x),
            1.0 - 2.0 * (x * x + y * y),
        )
        val radToDeg = (180.0 / PI).toFloat()
        return (pitchRad.toFloat() * radToDeg) to (rollRad.toFloat() * radToDeg)
    }
}

/**
 * 记住并返回当前有效的液态玻璃镜面高光入射角度（默认静态 `45f`，满足五重门控时由 30Hz 体感平滑驱动）。
 */
@Composable
fun rememberMotionSpecularAngle(
    enabled: Boolean,
    isPlayerScreen: Boolean = false,
): Float {
    val context = LocalContext.current
    val glassTier = LocalGlassRenderTier.current
    val accessibility = LocalLiquidAccessibility.current
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    val lifecycleOwner = LocalLifecycleOwner.current

    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isPowerSave = remember(context, isResumed) {
        GlassRenderTier.isPowerSaveMode(context)
    }

    val shouldActivateSensor = enabled &&
        !isPlayerScreen &&
        glassTier == GlassRenderTier.FullRefraction &&
        !accessibility.reduceMotion &&
        !accessibility.reduceTransparency &&
        isResumed &&
        isWindowFocused &&
        !isPowerSave

    var angleDeg by remember {
        mutableFloatStateOf(LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG)
    }

    DisposableEffect(context, shouldActivateSensor) {
        if (!shouldActivateSensor) {
            angleDeg = LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gameRotationSensor = runCatching {
            sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        }.getOrNull()

        if (sensorManager == null || gameRotationSensor == null) {
            angleDeg = LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG
            return@DisposableEffect onDispose {}
        }

        val filter = MotionSpecularFilterStateMachine()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val vals = event?.values ?: return
                val (pitchDeg, rollDeg) = LiquidMotionSpecularController.extractPitchAndRollDeg(vals)
                val updated = filter.onOrientationSample(
                    pitchDeg = pitchDeg,
                    rollDeg = rollDeg,
                    timestampNanos = event.timestamp,
                )
                if (updated != null) {
                    angleDeg = updated
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = runCatching {
            sensorManager.registerListener(
                listener,
                gameRotationSensor,
                SensorManager.SENSOR_DELAY_UI,
            )
        }.getOrDefault(false)

        if (!registered) {
            angleDeg = LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG
        }

        onDispose {
            if (registered) {
                runCatching { sensorManager.unregisterListener(listener) }
            }
        }
    }

    return if (shouldActivateSensor) angleDeg else LiquidMotionSpecularController.DEFAULT_STATIC_ANGLE_DEG
}
