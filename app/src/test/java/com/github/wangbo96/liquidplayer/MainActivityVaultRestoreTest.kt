package com.github.wangbo96.liquidplayer

import com.github.wangbo96.liquidplayer.design.screen.VaultScreenMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `MainActivity` 私密保险箱重建恢复鉴权模式与退至桌面/后台自动退出策略单元测试。
 */
class MainActivityVaultRestoreTest {

    @Test
    fun `处于私密保险箱触发返回桌面或切多任务时立即退出且不误伤旋转与合法子跳转`() {
        // 正常处于保险箱界面触发 onUserLeaveHint（按 Home / 上滑返回桌面 / 切多任务）-> 立即退出
        assertTrue(
            shouldExitVaultOnMainUserLeave(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
            )
        )
        // 未打开保险箱 -> 不触发
        assertFalse(
            shouldExitVaultOnMainUserLeave(
                isVaultVisible = false,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
            )
        )
        // 旋转屏幕/切换深浅色等配置变更 -> 不误退
        assertFalse(
            shouldExitVaultOnMainUserLeave(
                isVaultVisible = true,
                isChangingConfigurations = true,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
            )
        )
        // 宿主 Activity 正在结束 -> 不重复触发
        assertFalse(
            shouldExitVaultOnMainUserLeave(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = true,
                isLaunchingVaultChildFlow = false,
            )
        )
        // 保险箱内合法子跳转（播放私密视频 / SAF 导入 / 删除确认 / 全文件权限设置）-> 不误退
        assertFalse(
            shouldExitVaultOnMainUserLeave(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = true,
            )
        )
    }

    @Test
    fun `保险箱界面仅在息屏锁屏触发 onPause 时退出且不误伤亮屏分屏失焦`() {
        // 息屏锁屏（isScreenInteractive = false）-> 立即退出
        assertTrue(
            shouldExitVaultOnMainPause(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
                isScreenInteractive = false,
            )
        )
        // 亮屏状态下的 onPause（例如分屏点击另一应用窗口）-> 不误退
        assertFalse(
            shouldExitVaultOnMainPause(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
                isScreenInteractive = true,
            )
        )
        // 未打开保险箱、配置变更、正在结束或处于合法子跳转 -> 不误退
        assertFalse(
            shouldExitVaultOnMainPause(
                isVaultVisible = false,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
                isScreenInteractive = false,
            )
        )
        assertFalse(
            shouldExitVaultOnMainPause(
                isVaultVisible = true,
                isChangingConfigurations = true,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
                isScreenInteractive = false,
            )
        )
        assertFalse(
            shouldExitVaultOnMainPause(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = true,
                isLaunchingVaultChildFlow = false,
                isScreenInteractive = false,
            )
        )
        assertFalse(
            shouldExitVaultOnMainPause(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = true,
                isScreenInteractive = false,
            )
        )
    }

    @Test
    fun `保险箱界面进入 onStop 退至后台时兜底退出且保留合法子跳转与配置变更`() {
        // 兜底进入后台（例如跳过 onUserLeaveHint 的手势导航、来电或外部应用覆盖）-> 立即退出
        assertTrue(
            shouldExitVaultOnMainStop(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
            )
        )
        // 未打开保险箱 -> 不触发
        assertFalse(
            shouldExitVaultOnMainStop(
                isVaultVisible = false,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
            )
        )
        // 配置变更、正在结束或保险箱内合法子跳转 -> 不误退
        assertFalse(
            shouldExitVaultOnMainStop(
                isVaultVisible = true,
                isChangingConfigurations = true,
                isFinishing = false,
                isLaunchingVaultChildFlow = false,
            )
        )
        assertFalse(
            shouldExitVaultOnMainStop(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = true,
                isLaunchingVaultChildFlow = false,
            )
        )
        assertFalse(
            shouldExitVaultOnMainStop(
                isVaultVisible = true,
                isChangingConfigurations = false,
                isFinishing = false,
                isLaunchingVaultChildFlow = true,
            )
        )
    }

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
