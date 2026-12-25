package com.github.wangbo96.liquidplayer.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * 自更新核心逻辑（节流判断、清单解析与文件名安全校验）的本地 JVM 单元测试。
 */
class AppUpdaterTest {

    private val validSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    @Test
    fun shouldAutoCheck_respectsToggleAndInterval() {
        val now = 10_000_000_000L
        assertFalse(AppUpdater.shouldAutoCheck(false, 0L, now))
        assertTrue(AppUpdater.shouldAutoCheck(true, 0L, now))
        assertFalse(AppUpdater.shouldAutoCheck(true, now - AppUpdater.AUTO_CHECK_INTERVAL_MS + 1L, now))
        assertTrue(AppUpdater.shouldAutoCheck(true, now - AppUpdater.AUTO_CHECK_INTERVAL_MS, now))
        // 系统时间回调时允许重新检查
        assertTrue(AppUpdater.shouldAutoCheck(true, now + 5_000L, now))
    }

    @Test
    fun parseUpdateManifest_validPayload_succeeds() {
        val json = """
            {
              "versionCode": 10001,
              "versionName": "v1.0.1",
              "releaseNotes": "1. 优化播放流畅度\n2. 新增自动更新",
              "apkName": "LiquidPlayer-1.0.1-arm64-v8a-release.apk",
              "apkUrl": "https://github.com/wangbo-96/LiquidPlayer/releases/download/v1.0.1/LiquidPlayer-1.0.1-arm64-v8a-release.apk",
              "apkSize": 25165824,
              "sha256": "${validSha256.uppercase()}"
            }
        """.trimIndent()

        val info = AppUpdater.parseUpdateManifest(json)
        assertEquals(10001, info.versionCode)
        assertEquals("1.0.1", info.versionName)
        assertEquals("LiquidPlayer-1.0.1-arm64-v8a-release.apk", info.apkName)
        assertEquals(25165824L, info.apkSize)
        assertEquals(validSha256, info.sha256)
    }

    @Test(expected = IOException::class)
    fun parseUpdateManifest_httpUrl_rejected() {
        val json = """
            {
              "versionCode": 10001,
              "versionName": "1.0.1",
              "apkName": "app.apk",
              "apkUrl": "http://example.com/app.apk",
              "sha256": "$validSha256"
            }
        """.trimIndent()
        AppUpdater.parseUpdateManifest(json)
    }

    @Test(expected = IOException::class)
    fun parseUpdateManifest_pathTraversalApkName_rejected() {
        val json = """
            {
              "versionCode": 10001,
              "versionName": "1.0.1",
              "apkName": "../evil.apk",
              "apkUrl": "https://example.com/app.apk",
              "sha256": "$validSha256"
            }
        """.trimIndent()
        AppUpdater.parseUpdateManifest(json)
    }

    @Test(expected = IOException::class)
    fun parseUpdateManifest_invalidSha256_rejected() {
        val json = """
            {
              "versionCode": 10001,
              "versionName": "1.0.1",
              "apkName": "app.apk",
              "apkUrl": "https://example.com/app.apk",
              "sha256": "1234"
            }
        """.trimIndent()
        AppUpdater.parseUpdateManifest(json)
    }
}
