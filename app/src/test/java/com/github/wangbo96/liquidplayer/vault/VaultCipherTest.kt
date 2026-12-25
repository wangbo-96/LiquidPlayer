package com.github.wangbo96.liquidplayer.vault

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 私密保险箱加解密引擎、任意字节偏移 AES-CTR 随机寻址、Media3 DataSource 与 PIN 哈希单元测试。
 */
@UnstableApi
class VaultCipherTest {

    /**
     * 仅用于本地 JVM 单元测试的内存 AES-256-GCM 主密钥包裹器，与生产 Android Keystore 逻辑完全等价。
     */
    private class LocalAesGcmKeyWrapper(
        masterKeyBytes: ByteArray = ByteArray(32) { index -> (0xA5 xor (index * 7)).toByte() },
    ) : VaultKeyWrapper {
        private val masterKey = SecretKeySpec(masterKeyBytes, "AES")
        private val random = SecureRandom()

        override fun wrap(plainFileKey: ByteArray): WrappedFileKey {
            val iv = ByteArray(VaultCipherFormat.GCM_IV_SIZE_BYTES)
            random.nextBytes(iv)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
            return WrappedFileKey(wrapIv = iv, wrappedKeyBytes = cipher.doFinal(plainFileKey))
        }

        override fun unwrap(wrapIv: ByteArray, wrappedKeyBytes: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, wrapIv))
            return cipher.doFinal(wrappedKeyBytes)
        }
    }

    @Test
    fun `addCounterToIv 正确处理多字节进位与 128 位回绕`() {
        val ivCarry = byteArrayOf(
            0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08,
            0x09, 0x0A, 0x0B, 0x0C, 0x00, 0x00, 0xFF.toByte(), 0xFF.toByte(),
        )
        // 0x0000FFFF + 0x0102 = 0x00010101
        val shifted = VaultCipherFormat.addCounterToIv(ivCarry, 0x0102L)
        assertEquals(0x01.toByte(), shifted[13])
        assertEquals(0x01.toByte(), shifted[14])
        assertEquals(0x01.toByte(), shifted[15])
        // 确认未篡改输入数组
        assertEquals(0xFF.toByte(), ivCarry[15])

        // 128 位全 0xFF 加 1 回绕为全 0x00
        val allOnes = ByteArray(16) { 0xFF.toByte() }
        val wrapped = VaultCipherFormat.addCounterToIv(allOnes, 1L)
        assertArrayEquals(ByteArray(16), wrapped)
    }

    @Test
    fun `流式加密文件头格式正确且完整解密与明文逐字节一致`() {
        val tempDir = Files.createTempDirectory("liquid_vault_full_").toFile()
        try {
            val encryptedFile = File(tempDir, "sample${VaultCryptoStorage.ENCRYPTED_FILE_EXTENSION}")
            val plainData = ByteArray(180_000) { index -> ((index * 31 + 17) and 0xFF).toByte() }
            val wrapper = LocalAesGcmKeyWrapper()

            val header = VaultCipherFormat.encryptStreamToFile(
                input = ByteArrayInputStream(plainData),
                targetFile = encryptedFile,
                keyWrapper = wrapper,
            )

            assertEquals(VaultCipherFormat.CURRENT_VERSION, header.version)
            assertEquals(plainData.size.toLong(), header.originalFileSize)
            // 总长度必须严格等于 96 字节固定头 + 原明文长度（CTR 无填充）
            assertEquals(
                VaultCipherFormat.HEADER_SIZE.toLong() + plainData.size.toLong(),
                encryptedFile.length(),
            )

            val decryptedOut = ByteArrayOutputStream()
            val decryptedLen = VaultCipherFormat.decryptFileToStream(
                encryptedFile = encryptedFile,
                output = decryptedOut,
                keyWrapper = wrapper,
            )
            assertEquals(plainData.size.toLong(), decryptedLen)
            assertArrayEquals(plainData, decryptedOut.toByteArray())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `不同字节偏移随机寻址解密与原明文逐字节完全一致（含非对齐与高进位 IV）`() {
        val tempDir = Files.createTempDirectory("liquid_vault_seek_").toFile()
        try {
            val encryptedFile = File(tempDir, "seek_test${VaultCryptoStorage.ENCRYPTED_FILE_EXTENSION}")
            val plainSize = 131_093 // 非 16 字节与非 64KB 对齐的奇数长度
            val plainData = ByteArray(plainSize) { index -> ((index * 131 + 7) and 0xFF).toByte() }
            val wrapper = LocalAesGcmKeyWrapper()

            // 使用强制末尾多字节 0xFF 的确定性随机源，刻意触发 CTR 计数器跨字节进位
            val carryTriggerRandom = object : SecureRandom() {
                private var callCount = 0
                override fun nextBytes(bytes: ByteArray) {
                    callCount++
                    if (callCount == 1) {
                        for (i in bytes.indices) bytes[i] = (i * 9 + 3).toByte()
                    } else {
                        for (i in bytes.indices) bytes[i] = 0x10
                        bytes[14] = 0xFF.toByte()
                        bytes[15] = 0xFE.toByte()
                    }
                }
            }

            VaultCipherFormat.encryptStreamToFile(
                input = ByteArrayInputStream(plainData),
                targetFile = encryptedFile,
                keyWrapper = wrapper,
                random = carryTriggerRandom,
            )

            val testCases = listOf(
                0L to 1,
                0L to 16,
                0L to 17,
                1L to 15,
                7L to 33,
                15L to 1,
                15L to 64,
                16L to 16,
                17L to 100,
                31L to 4097,
                32L to 65_536,
                4095L to 4099,
                65_537L to 20_000,
                (plainSize - 17).toLong() to 17,
                (plainSize - 1).toLong() to 1,
                (plainSize - 5).toLong() to 500, // 超出尾部的请求应自然截断到 EOF
            )

            for ((offset, length) in testCases) {
                val expectedEnd = minOf(plainSize, offset.toInt() + length)
                val expectedSlice = plainData.copyOfRange(offset.toInt(), expectedEnd)
                val actualSlice = VaultCipherFormat.decryptRangeFromFile(
                    encryptedFile = encryptedFile,
                    startPosition = offset,
                    length = length,
                    keyWrapper = wrapper,
                )
                assertArrayEquals(
                    "随机寻址偏移 offset=$offset, length=$length 解密结果不匹配",
                    expectedSlice,
                    actualSlice,
                )
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `VaultCipherDataSource 支持任意偏移与非对齐小块循环 read 并准确识别 EOF 与越界`() {
        val tempDir = Files.createTempDirectory("liquid_vault_ds_").toFile()
        try {
            val vaultId = "clip-4k-demo-001"
            val encryptedFile = File(tempDir, "$vaultId${VaultCryptoStorage.ENCRYPTED_FILE_EXTENSION}")
            val plainData = ByteArray(98_765) { index -> ((index * 19 + 5) and 0xFF).toByte() }
            val wrapper = LocalAesGcmKeyWrapper()

            VaultCipherFormat.encryptStreamToFile(
                input = ByteArrayInputStream(plainData),
                targetFile = encryptedFile,
                keyWrapper = wrapper,
            )

            val factory = VaultCipherDataSource.Factory(
                vaultDir = tempDir,
                keyWrapper = wrapper,
            )

            val testRanges = listOf(
                0L to C.LENGTH_UNSET.toLong(),
                1L to 31L,
                13L to 500L,
                4096L to 12_345L,
                70_001L to C.LENGTH_UNSET.toLong(),
                plainData.size.toLong() to C.LENGTH_UNSET.toLong(), // 恰好在 EOF 打开
            )
            // 使用不同大小的不规则块循环读取，覆盖跨 16 字节块边界与跨 64KB 缓冲边界的场景
            val readChunkSizes = intArrayOf(7, 13, 16, 17, 255, 4097, 16_384)

            for ((pos, reqLen) in testRanges) {
                val ds = factory.createDataSource() as VaultCipherDataSource
                try {
                    val expectedLen = if (reqLen == C.LENGTH_UNSET.toLong()) {
                        plainData.size - pos.toInt()
                    } else {
                        minOf(reqLen.toInt(), plainData.size - pos.toInt())
                    }
                    val reportedLen = ds.openEncryptedFile(encryptedFile, pos, reqLen)
                    assertEquals("偏移 $pos 报告的可读长度不一致", expectedLen.toLong(), reportedLen)

                    val collected = ByteArrayOutputStream(expectedLen)
                    var chunkIdx = 0
                    while (true) {
                        val chunkSize = readChunkSizes[chunkIdx % readChunkSizes.size]
                        chunkIdx++
                        // 刻意写入目标缓冲区非零起始偏移，检验 offset 处理正确性
                        val buf = ByteArray(chunkSize + 5)
                        val readCount = ds.read(buf, 3, chunkSize)
                        if (readCount == C.RESULT_END_OF_INPUT) {
                            break
                        }
                        assertTrue(readCount > 0)
                        collected.write(buf, 3, readCount)
                    }

                    val expected = plainData.copyOfRange(pos.toInt(), pos.toInt() + expectedLen)
                    assertArrayEquals("DataSource 偏移 $pos 长度 $reqLen 解密不一致", expected, collected.toByteArray())
                } finally {
                    ds.close()
                }
            }

            // 验证超过原文件长度的 position 抛出标准 ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
            val outOfRangeDs = factory.createDataSource() as VaultCipherDataSource
            var gotOutOfRange = false
            try {
                outOfRangeDs.openEncryptedFile(encryptedFile, plainData.size.toLong() + 1L)
            } catch (e: DataSourceException) {
                gotOutOfRange = (e.reason == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
            } finally {
                outOfRangeDs.close()
            }
            assertTrue("越界偏移必须抛出 ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE", gotOutOfRange)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `VaultPinHasher 校验 4-6 位格式且 PBKDF2WithHmacSHA256 与回退实现逐字节一致`() {
        assertFalse(VaultPinHasher.isValidPinFormat("123"))
        assertTrue(VaultPinHasher.isValidPinFormat("1234"))
        assertTrue(VaultPinHasher.isValidPinFormat("123456"))
        assertFalse(VaultPinHasher.isValidPinFormat("1234567"))
        assertFalse(VaultPinHasher.isValidPinFormat("12a4"))

        val salt = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16)
        val primaryHash = VaultPinHasher.derivePinHash("246810", salt, iterations = 2_000)
        val fallbackHash = VaultPinHasher.derivePbkdf2HmacSha256Fallback(
            password = "246810".toByteArray(Charsets.UTF_8),
            salt = salt,
            iterations = 2_000,
        )
        assertEquals(VaultPinHasher.HASH_SIZE_BYTES, primaryHash.size)
        assertArrayEquals(primaryHash, fallbackHash)
        assertTrue(VaultPinHasher.constantTimeEquals(primaryHash, fallbackHash))

        val wrongHash = VaultPinHasher.derivePinHash("246811", salt, iterations = 2_000)
        assertFalse(VaultPinHasher.constantTimeEquals(primaryHash, wrongHash))
    }

    @Test
    fun `VaultCryptoStorage 拒绝非法路径穿越 vaultId`() {
        assertEquals("abc-123_XYZ", VaultCryptoStorage.validateVaultId("abc-123_XYZ"))
        var rejected = false
        try {
            VaultCryptoStorage.validateVaultId("../secret")
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue("路径穿越 vaultId 必须被拒绝", rejected)
    }
}
