package com.github.wangbo96.liquidplayer.vault

import android.content.Context
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 设备生物识别（指纹/面容）可用性状态。
 */
enum class BiometricAvailability {
    AVAILABLE,
    NOT_ENROLLED,
    UNAVAILABLE,
}

/**
 * 生物识别解锁回调结果，便于界面无缝回退至 PIN 码。
 */
sealed interface BiometricAuthResult {
    data object Success : BiometricAuthResult
    data class FallbackToPin(val reason: String? = null) : BiometricAuthResult
    data object Cancelled : BiometricAuthResult
    data class Error(val errorCode: Int, val message: String) : BiometricAuthResult
}

/**
 * PIN 码密钥派生工具（纯 JVM 实现，全 API 级别保证输出与标准 PBKDF2WithHmacSHA256 逐字节一致）。
 */
object VaultPinHasher {
    const val PIN_LENGTH = 4
    const val SALT_SIZE_BYTES = 16
    const val HASH_SIZE_BYTES = 32
    const val DEFAULT_ITERATIONS = 100_000

    /**
     * 校验 PIN 码格式：必须为 4 位纯数字。
     */
    fun isValidPinFormat(pin: String): Boolean {
        if (pin.length != PIN_LENGTH) {
            return false
        }
        return pin.all { it in '0'..'9' }
    }

    /**
     * 生成 16 字节密码学安全随机盐。
     */
    fun generateSalt(random: SecureRandom = SecureRandom()): ByteArray {
        val salt = ByteArray(SALT_SIZE_BYTES)
        random.nextBytes(salt)
        return salt
    }

    /**
     * 使用 PBKDF2WithHmacSHA256 派生 256-bit 哈希；
     * 若在 Android 7.x（API 24-25）遇到系统不支持该算法名，自动采用 RFC 2898 同算法 HmacSHA256 实现。
     */
    fun derivePinHash(
        pin: String,
        salt: ByteArray,
        iterations: Int = DEFAULT_ITERATIONS,
    ): ByteArray {
        val passwordChars = pin.toCharArray()
        val spec = PBEKeySpec(passwordChars, salt, iterations, HASH_SIZE_BYTES * 8)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } catch (_: NoSuchAlgorithmException) {
            derivePbkdf2HmacSha256Fallback(
                password = pin.toByteArray(Charsets.UTF_8),
                salt = salt,
                iterations = iterations,
                keyLengthBytes = HASH_SIZE_BYTES,
            )
        } finally {
            spec.clearPassword()
            passwordChars.fill('\u0000')
        }
    }

    /**
     * 标准 RFC 2898 PBKDF2-HMAC-SHA256 兼容实现（用于 API 24-25 兜底，以及单元测试交叉校验）。
     */
    internal fun derivePbkdf2HmacSha256Fallback(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
        keyLengthBytes: Int = HASH_SIZE_BYTES,
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        val hashLen = mac.macLength
        val blockCount = (keyLengthBytes + hashLen - 1) / hashLen
        val derived = ByteArray(blockCount * hashLen)

        val saltWithIndex = ByteArray(salt.size + 4)
        System.arraycopy(salt, 0, saltWithIndex, 0, salt.size)

        for (block in 1..blockCount) {
            saltWithIndex[salt.size] = (block ushr 24).toByte()
            saltWithIndex[salt.size + 1] = (block ushr 16).toByte()
            saltWithIndex[salt.size + 2] = (block ushr 8).toByte()
            saltWithIndex[salt.size + 3] = block.toByte()

            var u = mac.doFinal(saltWithIndex)
            val t = u.copyOf()
            for (iter in 2..iterations) {
                u = mac.doFinal(u)
                for (i in t.indices) {
                    t[i] = (t[i].toInt() xor u[i].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, derived, (block - 1) * hashLen, hashLen)
        }
        return derived.copyOf(keyLengthBytes)
    }

    /**
     * 常量时间字节数组比对，防止计时侧信道攻击。
     */
    fun constantTimeEquals(first: ByteArray, second: ByteArray): Boolean {
        return MessageDigest.isEqual(first, second)
    }
}

/**
 * 私密视频保险箱身份鉴权管理器：
 * 1. 负责 4 位数字 PIN 码设置、修改与校验（PBKDF2WithHmacSHA256 + 16 字节随机盐 + 安全比对，绝不落盘明文）；
 * 2. 封装 androidx.biometric.BiometricPrompt 实现指纹/面容解锁，并在未录入生物特征或用户取消时平滑回退至 PIN 码。
 */
class VaultAuthManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    /**
     * 是否已经设置过保险箱 PIN 码。
     */
    fun isPinSet(): Boolean {
        val hash = prefs.getString(KEY_PIN_HASH, null)
        val salt = prefs.getString(KEY_PIN_SALT, null)
        return !hash.isNullOrBlank() && !salt.isNullOrBlank()
    }

    /**
     * 初次设置或重置 4 位数字 PIN 码。仅持久化随机盐、迭代次数与 PBKDF2 哈希，绝不保存明文。
     */
    fun setupPin(pin: String): Boolean {
        if (!VaultPinHasher.isValidPinFormat(pin)) {
            return false
        }
        val salt = VaultPinHasher.generateSalt(secureRandom)
        val hash = VaultPinHasher.derivePinHash(
            pin = pin,
            salt = salt,
            iterations = VaultPinHasher.DEFAULT_ITERATIONS,
        )
        return try {
            prefs.edit()
                .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .putInt(KEY_PIN_ITERATIONS, VaultPinHasher.DEFAULT_ITERATIONS)
                .commit()
        } finally {
            hash.fill(0)
        }
    }

    /**
     * 校验用户输入的 PIN 码是否正确。
     */
    fun verifyPin(pin: String): Boolean {
        if (!VaultPinHasher.isValidPinFormat(pin)) {
            return false
        }
        val saltBase64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hashBase64 = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val iterations = prefs.getInt(KEY_PIN_ITERATIONS, VaultPinHasher.DEFAULT_ITERATIONS)
            .coerceAtLeast(10_000)

        val salt = runCatching { Base64.decode(saltBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.decode(hashBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val candidateHash = VaultPinHasher.derivePinHash(pin, salt, iterations)

        return try {
            VaultPinHasher.constantTimeEquals(expectedHash, candidateHash)
        } finally {
            expectedHash.fill(0)
            candidateHash.fill(0)
        }
    }

    /**
     * 修改 PIN 码：需先验证旧 PIN 码通过，再以新随机盐覆写新 PIN 哈希。
     */
    fun changePin(oldPin: String, newPin: String): Boolean {
        if (!VaultPinHasher.isValidPinFormat(newPin)) {
            return false
        }
        if (!verifyPin(oldPin)) {
            return false
        }
        return setupPin(newPin)
    }

    /**
     * 清除已保存的 PIN 凭证（例如重置保险箱配置时使用）。
     */
    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_ITERATIONS)
            .apply()
    }

    /**
     * 用户是否在设置中启用了指纹/面容快捷解锁（默认开启，且仅在设备支持时生效）。
     */
    fun isBiometricEnabled(): Boolean {
        return prefs.getBoolean(KEY_BIOMETRIC_ENABLED, true)
    }

    /**
     * 开关指纹/面容快捷解锁偏好。
     */
    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    /**
     * 查询当前设备是否具备并录入了可用的生物特征。
     */
    fun checkBiometricAvailability(): BiometricAvailability {
        val manager = BiometricManager.from(appContext)
        return when (manager.canAuthenticate(ALLOWED_BIOMETRIC_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NOT_ENROLLED
            else -> BiometricAvailability.UNAVAILABLE
        }
    }

    /**
     * 是否可以直接发起生物识别解锁（用户开启开关且设备已录入生物特征）。
     */
    fun canPromptBiometric(): Boolean {
        return isBiometricEnabled() && checkBiometricAvailability() == BiometricAvailability.AVAILABLE
    }

    /**
     * 唤起系统指纹/面容识别弹窗；若设备未录入生物特征、被锁定或用户点击回退按钮，
     * 通过 [BiometricAuthResult.FallbackToPin] 通知界面无缝切换回 PIN 码输入。
     *
     * @return 成功拉起生物识别弹窗时返回取消回调，供宿主退出保险箱或销毁时主动关闭弹窗；未拉起时返回 null。
     */
    fun authenticateWithBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String? = null,
        negativeButtonText: String,
        onResult: (BiometricAuthResult) -> Unit,
    ): (() -> Unit)? {
        val availability = checkBiometricAvailability()
        if (availability != BiometricAvailability.AVAILABLE) {
            val reason = if (availability == BiometricAvailability.NOT_ENROLLED) {
                "设备尚未录入指纹或面容，已切换至 PIN 码解锁"
            } else {
                "当前设备不支持生物识别，已切换至 PIN 码解锁"
            }
            onResult(BiometricAuthResult.FallbackToPin(reason))
            return null
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(BiometricAuthResult.Success)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val message = errString.toString()
                when (errorCode) {
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON -> {
                        onResult(BiometricAuthResult.FallbackToPin(null))
                    }
                    BiometricPrompt.ERROR_NO_BIOMETRICS,
                    BiometricPrompt.ERROR_HW_NOT_PRESENT,
                    BiometricPrompt.ERROR_HW_UNAVAILABLE,
                    BiometricPrompt.ERROR_LOCKOUT,
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                        onResult(BiometricAuthResult.FallbackToPin(message))
                    }
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_CANCELED -> {
                        onResult(BiometricAuthResult.Cancelled)
                    }
                    else -> {
                        onResult(BiometricAuthResult.Error(errorCode, message))
                    }
                }
            }

            override fun onAuthenticationFailed() {
                // 单次指纹/面容识别未匹配时由系统弹窗自动提示重试，不主动关闭弹窗
            }
        }

        val promptBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(ALLOWED_BIOMETRIC_AUTHENTICATORS)

        if (!subtitle.isNullOrBlank()) {
            promptBuilder.setSubtitle(subtitle)
        }

        return try {
            val biometricPrompt = BiometricPrompt(activity, executor, callback)
            biometricPrompt.authenticate(promptBuilder.build())
            val cancelAuth: () -> Unit = {
                runCatching { biometricPrompt.cancelAuthentication() }
            }
            cancelAuth
        } catch (error: Exception) {
            onResult(BiometricAuthResult.FallbackToPin(error.message))
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "liquid_vault_auth_prefs"
        private const val KEY_PIN_SALT = "pin_salt_b64"
        private const val KEY_PIN_HASH = "pin_hash_b64"
        private const val KEY_PIN_ITERATIONS = "pin_iterations"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val ALLOWED_BIOMETRIC_AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
    }
}
