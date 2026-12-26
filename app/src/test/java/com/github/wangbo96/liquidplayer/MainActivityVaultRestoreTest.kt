package com.github.wangbo96.liquidplayer

import com.github.wangbo96.liquidplayer.design.screen.VaultScreenMode
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * `MainActivity` 重建恢复时私密保险箱鉴权模式决策逻辑单元测试。
 */
class MainActivityVaultRestoreTest {

    @Test
    fun `已设 PIN 且同进程重建时保持 Unlocked`() {
        val restored = resolveRestoredVaultMode(
            savedMode = VaultScreenMode.Unlocked,
            isPinSet = true,
            isSessionUnlockedInProcess = true,
        )
        assertEquals(VaultScreenMode.Unlocked, restored)
    }

    @Test
    fun `已设 PIN 但整进程冷启恢复时强制降级为 VerifyPin`() {
        val restored = resolveRestoredVaultMode(
            savedMode = VaultScreenMode.Unlocked,
            isPinSet = true,
            isSessionUnlockedInProcess = false,
        )
        assertEquals(VaultScreenMode.VerifyPin, restored)
    }

    @Test
    fun `已设 PIN 时保留认证相关模式并将无效或 SetupPin 归入 VerifyPin`() {
        assertEquals(
            VaultScreenMode.VerifyPin,
            resolveRestoredVaultMode(VaultScreenMode.VerifyPin, isPinSet = true, isSessionUnlockedInProcess = false),
        )
        assertEquals(
            VaultScreenMode.ChangePin,
            resolveRestoredVaultMode(VaultScreenMode.ChangePin, isPinSet = true, isSessionUnlockedInProcess = true),
        )
        assertEquals(
            VaultScreenMode.RemovePin,
            resolveRestoredVaultMode(VaultScreenMode.RemovePin, isPinSet = true, isSessionUnlockedInProcess = false),
        )
        assertEquals(
            VaultScreenMode.VerifyPin,
            resolveRestoredVaultMode(VaultScreenMode.SetupPin, isPinSet = true, isSessionUnlockedInProcess = true),
        )
        assertEquals(
            VaultScreenMode.VerifyPin,
            resolveRestoredVaultMode(null, isPinSet = true, isSessionUnlockedInProcess = true),
        )
    }

    @Test
    fun `未设 PIN 时保留 SetupPin 且其余均恢复为 Unlocked`() {
        assertEquals(
            VaultScreenMode.SetupPin,
            resolveRestoredVaultMode(VaultScreenMode.SetupPin, isPinSet = false, isSessionUnlockedInProcess = false),
        )
        assertEquals(
            VaultScreenMode.Unlocked,
            resolveRestoredVaultMode(VaultScreenMode.Unlocked, isPinSet = false, isSessionUnlockedInProcess = false),
        )
        assertEquals(
            VaultScreenMode.Unlocked,
            resolveRestoredVaultMode(VaultScreenMode.VerifyPin, isPinSet = false, isSessionUnlockedInProcess = false),
        )
        assertEquals(
            VaultScreenMode.Unlocked,
            resolveRestoredVaultMode(null, isPinSet = false, isSessionUnlockedInProcess = false),
        )
    }
}
