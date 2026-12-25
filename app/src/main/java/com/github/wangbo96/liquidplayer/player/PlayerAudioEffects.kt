@file:Suppress("DEPRECATION")

package com.github.wangbo96.liquidplayer.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.github.wangbo96.liquidplayer.design.model.AudioEffectUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * 均衡器内置预设方案。
 * 使用固定预设表按频段映射，避免不同手机厂商系统预设数量或名称不一致。
 */
enum class AudioEffectPreset(val displayName: String) {
    NORMAL("常规"),
    FLAT("平坦"),
    POP("流行"),
    ROCK("摇滚"),
    JAZZ("爵士"),
    CLASSICAL("古典"),
    VOCAL("人声"),
    CUSTOM("自定义"),
}

/**
 * 单个均衡器频段的展示与可调范围状态。
 */
data class EqualizerBandState(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int,
) {
    /** 便于界面展示的分贝值（单位：dB）。 */
    val levelDb: Float
        get() = levelMb / 100f

    /** 便于界面展示的频率标签（例如 60 Hz、3.6 kHz）。 */
    val formattedFrequency: String
        get() {
            if (centerFreqHz >= 1000) {
                val khz = centerFreqHz / 1000f
                val rounded = (khz * 10f).roundToInt() / 10f
                return if (rounded % 1f == 0f) {
                    "${rounded.toInt()} kHz"
                } else {
                    "$rounded kHz"
                }
            }
            return "$centerFreqHz Hz"
        }
}

/**
 * 播放器音频音效整体状态，供播放页音效抽屉直接订阅渲染。
 */
data class AudioEffectsState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val audioSessionId: Int = 0,
    val selectedPreset: AudioEffectPreset = AudioEffectPreset.NORMAL,
    val bands: List<EqualizerBandState> = emptyList(),
    val minBandLevelMb: Int = -1500,
    val maxBandLevelMb: Int = 1500,
    val bassBoostSupported: Boolean = false,
    val bassBoostStrength: Int = 0,
    val virtualizerSupported: Boolean = false,
    val virtualizerStrength: Int = 0,
) {
    /** 映射为 `:design` 播放页音效面板所需的不可变 UI 状态。 */
    fun toAudioEffectUi(): AudioEffectUi {
        val defaultLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
        val labels = if (bands.isNotEmpty()) bands.map { it.formattedFrequency } else defaultLabels
        val levelsDb = if (bands.isNotEmpty()) bands.map { it.levelDb } else List(labels.size) { 0f }
        return AudioEffectUi(
            enabled = isEnabled,
            equalizerSupported = isSupported,
            presetIndex = selectedPreset.ordinal,
            presetNames = AudioEffectPreset.entries.map { it.displayName },
            bandLabels = labels,
            bandLevelsDb = levelsDb,
            minBandLevelDb = minBandLevelMb / 100f,
            maxBandLevelDb = maxBandLevelMb / 100f,
            bassBoostStrength = bassBoostStrength,
            virtualizerStrength = virtualizerStrength,
        )
    }
}

/**
 * 视频播放音效管理器，封装安卓原生 Equalizer、BassBoost 与 Virtualizer。
 *
 * 设计要点：
 * 1. 保留用户期望的音效配置；当切换软硬解重建播放器导致 audioSessionId 变化时，
 *    自动解绑旧会话并把原有音效参数无缝恢复到新会话。
 * 2. 所有硬件音效 API 均包裹异常保护，在不支持音效引擎的机型或模拟器上优雅降级不崩溃。
 */
class PlayerAudioEffects {

    private val lock = Any()

    private val _state = MutableStateFlow(AudioEffectsState())
    val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

    private var currentAudioSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    @Suppress("DEPRECATION")
    private var virtualizer: Virtualizer? = null

    // 用户期望的配置，重建播放器会话时自动重放
    private var desiredEnabled: Boolean = false
    private var desiredPreset: AudioEffectPreset = AudioEffectPreset.NORMAL
    private val customBandLevelsMb = mutableMapOf<Int, Int>()
    private var desiredBassBoostStrength: Int = 0
    private var desiredVirtualizerStrength: Int = 0

    // 硬件参数缓存
    private var minBandLevelMb: Int = -1500
    private var maxBandLevelMb: Int = 1500
    private var bandCenterFreqsHz: List<Int> = emptyList()
    private var bassBoostSupported: Boolean = false
    private var virtualizerSupported: Boolean = false

    /**
     * 绑定播放器音频会话 ID。
     * 仅在 audioSessionId > 0 时创建音效实例，避免非法绑定全局输出会话 0。
     */
    fun attachToAudioSession(audioSessionId: Int) {
        synchronized(lock) {
            if (audioSessionId <= 0) {
                releaseHardwareEffectsLocked()
                currentAudioSessionId = 0
                publishStateLocked()
                return
            }

            if (audioSessionId == currentAudioSessionId && hasAnyHardwareEffectLocked()) {
                return
            }

            releaseHardwareEffectsLocked()
            currentAudioSessionId = audioSessionId

            initEqualizerLocked(audioSessionId)
            initBassBoostLocked(audioSessionId)
            initVirtualizerLocked(audioSessionId)

            applyAllDesiredSettingsLocked()
            publishStateLocked()
        }
    }

    /**
     * 总开关：启用或关闭全部音频音效。
     */
    fun setEnabled(enabled: Boolean) {
        synchronized(lock) {
            desiredEnabled = enabled
            applyAllDesiredSettingsLocked()
            publishStateLocked()
        }
    }

    /**
     * 按索引切换预设（直接对接 UI 预设标签下标）。
     */
    fun selectPresetByIndex(index: Int) {
        val preset = AudioEffectPreset.entries.getOrNull(index) ?: return
        selectPreset(preset)
    }

    /**
     * 切换均衡器预设。选择非自定义预设时会按频段曲线写入增益。
     */
    fun selectPreset(preset: AudioEffectPreset) {
        synchronized(lock) {
            desiredPreset = preset
            if (preset != AudioEffectPreset.CUSTOM && bandCenterFreqsHz.isNotEmpty()) {
                applyEqualizerBandsLocked()
            }
            publishStateLocked()
        }
    }

    /**
     * 单独调节某个频段的增益（单位：毫贝 mB，100 mB = 1 dB）。
     * 手动调节任一频段后会自动切换为 CUSTOM 预设。
     */
    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        synchronized(lock) {
            if (bandIndex !in bandCenterFreqsHz.indices) {
                return
            }

            val clamped = levelMb.coerceIn(minBandLevelMb, maxBandLevelMb)
            // 先把当前所有频段快照存入自定义表，避免切到自定义时其他频段归零
            if (desiredPreset != AudioEffectPreset.CUSTOM) {
                for (index in bandCenterFreqsHz.indices) {
                    customBandLevelsMb[index] = computeBandLevelLocked(index)
                }
            }

            desiredPreset = AudioEffectPreset.CUSTOM
            customBandLevelsMb[bandIndex] = clamped

            runCatching {
                equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
            }
            publishStateLocked()
        }
    }

    /**
     * 设置低音增强强度，取值范围 0-1000。
     */
    fun setBassBoostStrength(strength: Int) {
        synchronized(lock) {
            desiredBassBoostStrength = strength.coerceIn(MIN_STRENGTH, MAX_STRENGTH)
            applyBassBoostLocked()
            publishStateLocked()
        }
    }

    /**
     * 设置环绕虚拟器强度，取值范围 0-1000。
     */
    fun setVirtualizerStrength(strength: Int) {
        synchronized(lock) {
            desiredVirtualizerStrength = strength.coerceIn(MIN_STRENGTH, MAX_STRENGTH)
            applyVirtualizerLocked()
            publishStateLocked()
        }
    }

    /**
     * 一键重置为平坦曲线并归零低音增强与环绕强度。
     */
    fun reset() {
        synchronized(lock) {
            desiredPreset = AudioEffectPreset.FLAT
            customBandLevelsMb.clear()
            desiredBassBoostStrength = 0
            desiredVirtualizerStrength = 0
            applyAllDesiredSettingsLocked()
            publishStateLocked()
        }
    }

    /**
     * 释放全部底层音频音效句柄，确保页面销毁或服务停止时零泄漏。
     */
    fun release() {
        synchronized(lock) {
            releaseHardwareEffectsLocked()
            currentAudioSessionId = 0
            publishStateLocked()
        }
    }

    private fun initEqualizerLocked(audioSessionId: Int) {
        val created = try {
            Equalizer(0, audioSessionId)
        } catch (_: Throwable) {
            null
        }

        equalizer = created
        if (created == null) {
            bandCenterFreqsHz = emptyList()
            return
        }

        val range = runCatching { created.bandLevelRange }.getOrNull()
        if (range != null && range.size >= 2) {
            minBandLevelMb = range[0].toInt()
            maxBandLevelMb = range[1].toInt()
        } else {
            minBandLevelMb = -1500
            maxBandLevelMb = 1500
        }

        val bandCount = runCatching { created.numberOfBands.toInt() }.getOrDefault(0).coerceAtLeast(0)
        val freqs = ArrayList<Int>(bandCount)
        for (index in 0 until bandCount) {
            // Android Equalizer 返回的是毫赫兹（mHz），转换为 Hz 便于展示与插值计算
            val centerMilliHz = runCatching { created.getCenterFreq(index.toShort()) }.getOrDefault(0)
            freqs.add((centerMilliHz / 1000).coerceAtLeast(1))
        }
        bandCenterFreqsHz = freqs
    }

    private fun initBassBoostLocked(audioSessionId: Int) {
        val created = try {
            BassBoost(0, audioSessionId)
        } catch (_: Throwable) {
            null
        }
        bassBoost = created
        bassBoostSupported = created != null && runCatching { created.strengthSupported }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun initVirtualizerLocked(audioSessionId: Int) {
        val created = try {
            Virtualizer(0, audioSessionId)
        } catch (_: Throwable) {
            null
        }
        virtualizer = created
        virtualizerSupported = created != null && runCatching { created.strengthSupported }.getOrDefault(false)
    }

    private fun applyAllDesiredSettingsLocked() {
        applyEqualizerBandsLocked()
        applyBassBoostLocked()
        applyVirtualizerLocked()
    }

    private fun applyEqualizerBandsLocked() {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = desiredEnabled
        }
        for (index in bandCenterFreqsHz.indices) {
            val targetMb = computeBandLevelLocked(index)
            runCatching {
                eq.setBandLevel(index.toShort(), targetMb.toShort())
            }
        }
    }

    private fun applyBassBoostLocked() {
        val effect = bassBoost ?: return
        val shouldEnable = desiredEnabled && bassBoostSupported && desiredBassBoostStrength > 0
        runCatching {
            effect.enabled = shouldEnable
            if (bassBoostSupported) {
                effect.setStrength(desiredBassBoostStrength.toShort())
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun applyVirtualizerLocked() {
        val effect = virtualizer ?: return
        val shouldEnable = desiredEnabled && virtualizerSupported && desiredVirtualizerStrength > 0
        runCatching {
            effect.enabled = shouldEnable
            if (virtualizerSupported) {
                effect.setStrength(desiredVirtualizerStrength.toShort())
            }
        }
    }

    private fun computeBandLevelLocked(bandIndex: Int): Int {
        if (desiredPreset == AudioEffectPreset.CUSTOM) {
            return (customBandLevelsMb[bandIndex] ?: 0).coerceIn(minBandLevelMb, maxBandLevelMb)
        }

        val freqHz = bandCenterFreqsHz.getOrNull(bandIndex) ?: return 0
        val presetCurve = presetCurvesMb[desiredPreset] ?: return 0
        return interpolateGainMb(freqHz, presetCurve).coerceIn(minBandLevelMb, maxBandLevelMb)
    }

    private fun hasAnyHardwareEffectLocked(): Boolean {
        return equalizer != null || bassBoost != null || virtualizer != null
    }

    private fun releaseHardwareEffectsLocked() {
        equalizer?.let { eq ->
            runCatching { eq.enabled = false }
            runCatching { eq.release() }
        }
        equalizer = null

        bassBoost?.let { bb ->
            runCatching { bb.enabled = false }
            runCatching { bb.release() }
        }
        bassBoost = null

        @Suppress("DEPRECATION")
        virtualizer?.let { vz ->
            runCatching { vz.enabled = false }
            runCatching { vz.release() }
        }
        virtualizer = null

        bandCenterFreqsHz = emptyList()
        bassBoostSupported = false
        virtualizerSupported = false
    }

    private fun publishStateLocked() {
        val bandStates = bandCenterFreqsHz.mapIndexed { index, freqHz ->
            EqualizerBandState(
                index = index,
                centerFreqHz = freqHz,
                levelMb = computeBandLevelLocked(index),
                minLevelMb = minBandLevelMb,
                maxLevelMb = maxBandLevelMb,
            )
        }

        val supported = equalizer != null || bassBoostSupported || virtualizerSupported
        _state.value = AudioEffectsState(
            isSupported = supported,
            isEnabled = desiredEnabled && supported,
            audioSessionId = currentAudioSessionId,
            selectedPreset = desiredPreset,
            bands = bandStates,
            minBandLevelMb = minBandLevelMb,
            maxBandLevelMb = maxBandLevelMb,
            bassBoostSupported = bassBoostSupported,
            bassBoostStrength = desiredBassBoostStrength,
            virtualizerSupported = virtualizerSupported,
            virtualizerStrength = desiredVirtualizerStrength,
        )
    }

    companion object {
        const val MIN_STRENGTH = 0
        const val MAX_STRENGTH = 1000

        // 5 段标准参考中心频率（Hz），用于把预设曲线映射到任意频段数的硬件均衡器
        private val anchorFreqsHz = intArrayOf(60, 230, 910, 3600, 14000)

        private val presetCurvesMb: Map<AudioEffectPreset, IntArray> = mapOf(
            AudioEffectPreset.NORMAL to intArrayOf(200, 0, 0, 0, 200),
            AudioEffectPreset.FLAT to intArrayOf(0, 0, 0, 0, 0),
            AudioEffectPreset.POP to intArrayOf(-100, 200, 500, 100, -200),
            AudioEffectPreset.ROCK to intArrayOf(500, 300, -100, 300, 500),
            AudioEffectPreset.JAZZ to intArrayOf(400, 200, -200, 200, 400),
            AudioEffectPreset.CLASSICAL to intArrayOf(500, 300, -200, 400, 400),
            AudioEffectPreset.VOCAL to intArrayOf(-200, 100, 400, 300, -100),
        )

        /**
         * 按对数频率轴在 5 个锚点之间线性插值，兼容 5 段、7 段、10 段等不同机型硬件均衡器。
         */
        internal fun interpolateGainMb(freqHz: Int, anchorGainsMb: IntArray): Int {
            if (anchorGainsMb.size != anchorFreqsHz.size) {
                return 0
            }
            if (freqHz <= anchorFreqsHz.first()) {
                return anchorGainsMb.first()
            }
            if (freqHz >= anchorFreqsHz.last()) {
                return anchorGainsMb.last()
            }

            val logFreq = ln(freqHz.toDouble())
            for (i in 0 until anchorFreqsHz.lastIndex) {
                val leftFreq = anchorFreqsHz[i]
                val rightFreq = anchorFreqsHz[i + 1]
                if (freqHz in leftFreq..rightFreq) {
                    val leftLog = ln(leftFreq.toDouble())
                    val rightLog = ln(rightFreq.toDouble())
                    val ratio = (logFreq - leftLog) / (rightLog - leftLog)
                    val interpolated = anchorGainsMb[i] + (anchorGainsMb[i + 1] - anchorGainsMb[i]) * ratio
                    return interpolated.roundToInt()
                }
            }
            return 0
        }
    }
}
