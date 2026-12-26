package com.github.wangbo96.liquidplayer

import android.content.Context
import com.github.wangbo96.liquidplayer.cast.DlnaCastManager
import com.github.wangbo96.liquidplayer.data.db.LiquidDatabase
import com.github.wangbo96.liquidplayer.data.media.VideoLibraryRepository
import com.github.wangbo96.liquidplayer.data.prefs.PlayerPreferencesRepository
import com.github.wangbo96.liquidplayer.player.LiquidPlayerSessionStore
import com.github.wangbo96.liquidplayer.vault.VaultAuthManager
import com.github.wangbo96.liquidplayer.vault.VaultCryptoStorage

/**
 * 应用级轻量化依赖容器。
 * 统一持有数据层、私密保险箱引擎、DLNA 局域网投屏管理器与播放会话协调器，
 * 避免引入重型依赖注入框架，让启动装配流程从上到下一目了然。
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val database: LiquidDatabase by lazy {
        LiquidDatabase.getInstance(appContext)
    }

    val preferencesRepository: PlayerPreferencesRepository by lazy {
        PlayerPreferencesRepository(appContext)
    }

    val videoLibraryRepository: VideoLibraryRepository by lazy {
        VideoLibraryRepository(appContext, database)
    }

    val vaultAuthManager: VaultAuthManager by lazy {
        VaultAuthManager(appContext)
    }

    val vaultCryptoStorage: VaultCryptoStorage by lazy {
        VaultCryptoStorage(
            context = appContext,
            vaultVideoDao = database.vaultVideoDao(),
            vaultFolderDao = database.vaultFolderDao(),
        )
    }

    val dlnaCastManager: DlnaCastManager by lazy {
        DlnaCastManager(appContext)
    }

    /** 进程内共享的 Media3 播放引擎与后台伴音会话协调器。 */
    val playerSessionStore: LiquidPlayerSessionStore = LiquidPlayerSessionStore

    /**
     * 进程级私密保险箱已解锁会话标记（仅驻留内存、不落盘）：
     * - 用于区分“同进程 Activity 重建”（如“不保留活动”、内存回收、配置变更）与“整进程被杀冷启恢复”；
     * - 仅在当前进程处于保险箱已解锁会话期间为 true，退出保险箱或清除 PIN 时立即复位。
     */
    @Volatile
    var isVaultSessionUnlocked: Boolean = false
        private set

    fun setVaultSessionUnlocked(unlocked: Boolean) {
        isVaultSessionUnlocked = unlocked
    }

    /**
     * 统一同步保险箱生物识别开关至 DataStore 与 VaultAuthManager，
     * 避免双份持久化偏好失步（对应质量核验备忘 #17）。
     */
    suspend fun setVaultBiometricEnabled(enabled: Boolean) {
        preferencesRepository.setVaultBiometricEnabled(enabled)
        vaultAuthManager.setBiometricEnabled(enabled)
    }

    /**
     * 启动时以 DataStore 为准对齐 VaultAuthManager 的生物识别开关状态。
     */
    fun syncBiometricFlagToVaultAuth(enabled: Boolean) {
        if (vaultAuthManager.isBiometricEnabled() != enabled) {
            vaultAuthManager.setBiometricEnabled(enabled)
        }
    }
}
