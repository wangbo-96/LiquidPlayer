package com.github.wangbo96.liquidplayer.vault

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Size
import androidx.core.content.ContextCompat
import com.github.wangbo96.liquidplayer.data.db.VaultFolderDao
import com.github.wangbo96.liquidplayer.data.db.VaultFolderEntity
import com.github.wangbo96.liquidplayer.data.db.VaultVideoDao
import com.github.wangbo96.liquidplayer.data.db.VaultVideoEntity
import com.github.wangbo96.liquidplayer.data.media.ExtractedPreviewFrame
import com.github.wangbo96.liquidplayer.data.media.Media3PreviewFrameExtractor
import com.github.wangbo96.liquidplayer.data.media.VideoMediaInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 包裹后的单文件 256-bit 密钥密文与对应 GCM 初始向量。
 */
data class WrappedFileKey(
    val wrapIv: ByteArray,
    val wrappedKeyBytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WrappedFileKey) return false
        return wrapIv.contentEquals(other.wrapIv) &&
            wrappedKeyBytes.contentEquals(other.wrappedKeyBytes)
    }

    override fun hashCode(): Int {
        return 31 * wrapIv.contentHashCode() + wrappedKeyBytes.contentHashCode()
    }
}

/**
 * 主密钥包裹器接口：用于使用主密钥（Android Keystore）加密/解包每个视频独立的 256-bit 文件密钥。
 */
interface VaultKeyWrapper {
    fun wrap(plainFileKey: ByteArray): WrappedFileKey
    fun unwrap(wrapIv: ByteArray, wrappedKeyBytes: ByteArray): ByteArray
}

/**
 * 基于 Android Keystore 的 AES-256-GCM 主密钥包裹器：
 * 主密钥永不离开系统安全存储区，每个私密视频均持有独立随机的 256-bit 数据密钥。
 */
class AndroidKeyStoreVaultKeyWrapper(
    private val keyAlias: String = DEFAULT_MASTER_KEY_ALIAS,
) : VaultKeyWrapper {

    override fun wrap(plainFileKey: ByteArray): WrappedFileKey {
        require(plainFileKey.size == VaultCipherFormat.AES_KEY_SIZE_BYTES) {
            "文件密钥必须为 32 字节（AES-256）"
        }
        val masterKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val wrappedBytes = cipher.doFinal(plainFileKey)
        val iv = cipher.iv
        if (iv.size != VaultCipherFormat.GCM_IV_SIZE_BYTES ||
            wrappedBytes.size != VaultCipherFormat.WRAPPED_KEY_SIZE_BYTES
        ) {
            throw IOException("Keystore 包裹文件密钥格式异常: iv=${iv.size}, wrapped=${wrappedBytes.size}")
        }
        return WrappedFileKey(wrapIv = iv, wrappedKeyBytes = wrappedBytes)
    }

    override fun unwrap(wrapIv: ByteArray, wrappedKeyBytes: ByteArray): ByteArray {
        require(wrapIv.size == VaultCipherFormat.GCM_IV_SIZE_BYTES) { "GCM IV 必须为 12 字节" }
        require(wrappedKeyBytes.size == VaultCipherFormat.WRAPPED_KEY_SIZE_BYTES) { "包裹密钥长度必须为 48 字节" }
        val masterKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, wrapIv))
        return cipher.doFinal(wrappedKeyBytes)
    }

    private fun getOrCreateMasterKey(): SecretKey {
        synchronized(keyLock) {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }
            val existing = keyStore.getKey(keyAlias, null) as? SecretKey
            if (existing != null) {
                return existing
            }
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE_PROVIDER,
            )
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
            generator.init(spec)
            return generator.generateKey()
        }
    }

    companion object {
        const val DEFAULT_MASTER_KEY_ALIAS = "liquid_player_vault_master_key_v1"
        private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private val keyLock = Any()
    }
}

/**
 * 保险箱密文文件的固定 96 字节头部元数据。
 *
 * 二进制布局（大端序）：
 * - [0..7]   8 字节：魔数 "LIQVAULT"
 * - [8..11]  4 字节：格式版本号（当前为 1）
 * - [12..27] 16 字节：负载 AES/CTR/NoPadding 初始 IV
 * - [28..35] 8 字节：原始视频明文字节数（originalFileSize）
 * - [36..47] 12 字节：包裹文件密钥所用的 AES-GCM IV
 * - [48..95] 48 字节：被主密钥包裹后的 32 字节文件密钥 + 16 字节 GCM 认证标签
 */
data class VaultFileHeader(
    val version: Int,
    val ctrIv: ByteArray,
    val originalFileSize: Long,
    val wrapIv: ByteArray,
    val wrappedKey: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VaultFileHeader) return false
        return version == other.version &&
            originalFileSize == other.originalFileSize &&
            ctrIv.contentEquals(other.ctrIv) &&
            wrapIv.contentEquals(other.wrapIv) &&
            wrappedKey.contentEquals(other.wrappedKey)
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + ctrIv.contentHashCode()
        result = 31 * result + originalFileSize.hashCode()
        result = 31 * result + wrapIv.contentHashCode()
        result = 31 * result + wrappedKey.contentHashCode()
        return result
    }
}

/**
 * 保险箱加密容器格式与 AES/CTR/NoPadding 任意字节偏移寻址引擎（纯 JVM 实现，便于直接单元测试）。
 */
object VaultCipherFormat {
    private val MAGIC_BYTES = "LIQVAULT".toByteArray(Charsets.US_ASCII)
    const val CURRENT_VERSION = 1
    const val AES_KEY_SIZE_BYTES = 32
    const val AES_BLOCK_SIZE = 16
    const val GCM_IV_SIZE_BYTES = 12
    const val WRAPPED_KEY_SIZE_BYTES = 48
    const val FILE_SIZE_HEADER_OFFSET = 28L
    const val HEADER_SIZE = 96
    const val CTR_TRANSFORMATION = "AES/CTR/NoPadding"
    // 与 Arc Player LNR0.O 保持一致的 512 KiB 流式拷贝缓冲区，提升大视频跨分区回退拷贝吞吐
    private const val STREAM_BUFFER_SIZE = 512 * 1024

    /**
     * 将头部元数据序列化为固定 96 字节数组。
     */
    fun encodeHeader(header: VaultFileHeader): ByteArray {
        require(header.ctrIv.size == AES_BLOCK_SIZE) { "CTR IV 必须为 16 字节" }
        require(header.wrapIv.size == GCM_IV_SIZE_BYTES) { "GCM Wrap IV 必须为 12 字节" }
        require(header.wrappedKey.size == WRAPPED_KEY_SIZE_BYTES) { "包裹密钥必须为 48 字节" }
        require(header.originalFileSize >= 0L) { "原始文件大小不能为负数" }

        val out = ByteArrayOutputStream(HEADER_SIZE)
        DataOutputStream(out).use { dos ->
            dos.write(MAGIC_BYTES)
            dos.writeInt(header.version)
            dos.write(header.ctrIv)
            dos.writeLong(header.originalFileSize)
            dos.write(header.wrapIv)
            dos.write(header.wrappedKey)
        }
        val bytes = out.toByteArray()
        check(bytes.size == HEADER_SIZE) { "头部长度错误: ${bytes.size}" }
        return bytes
    }

    /**
     * 从 96 字节数组中解析并校验密文头部。
     */
    @Throws(IOException::class)
    fun decodeHeader(headerBytes: ByteArray): VaultFileHeader {
        if (headerBytes.size < HEADER_SIZE) {
            throw IOException("密文文件头不完整（长度 ${headerBytes.size} < $HEADER_SIZE）")
        }
        val buffer = ByteBuffer.wrap(headerBytes, 0, HEADER_SIZE).order(ByteOrder.BIG_ENDIAN)
        val magic = ByteArray(MAGIC_BYTES.size)
        buffer.get(magic)
        if (!magic.contentEquals(MAGIC_BYTES)) {
            throw IOException("非法保险箱文件：魔数校验失败")
        }

        val version = buffer.int
        if (version != CURRENT_VERSION) {
            throw IOException("不支持的保险箱文件版本: $version")
        }

        val ctrIv = ByteArray(AES_BLOCK_SIZE)
        buffer.get(ctrIv)
        val originalSize = buffer.long
        if (originalSize < 0L) {
            throw IOException("保险箱文件头中的原始大小非法: $originalSize")
        }

        val wrapIv = ByteArray(GCM_IV_SIZE_BYTES)
        buffer.get(wrapIv)
        val wrappedKey = ByteArray(WRAPPED_KEY_SIZE_BYTES)
        buffer.get(wrappedKey)

        return VaultFileHeader(
            version = version,
            ctrIv = ctrIv,
            originalFileSize = originalSize,
            wrapIv = wrapIv,
            wrappedKey = wrappedKey,
        )
    }

    /**
     * 从 [RandomAccessFile] 起始位置读取固定 96 字节头部。
     */
    @Throws(IOException::class)
    fun readHeader(raf: RandomAccessFile): VaultFileHeader {
        if (raf.length() < HEADER_SIZE) {
            throw IOException("密文文件大小异常，不足文件头长度")
        }
        raf.seek(0L)
        val headerBytes = ByteArray(HEADER_SIZE)
        raf.readFully(headerBytes)
        return decodeHeader(headerBytes)
    }

    /**
     * 从顺序输入流读取固定 96 字节头部。
     */
    @Throws(IOException::class)
    fun readHeader(input: InputStream): VaultFileHeader {
        val headerBytes = ByteArray(HEADER_SIZE)
        DataInputStream(input).readFully(headerBytes)
        return decodeHeader(headerBytes)
    }

    /**
     * 计算 AES-CTR 寻址后的 16 字节计数向量：`initialIv + blockOffset`（128 位大端无符号加法）。
     */
    fun addCounterToIv(initialIv: ByteArray, blockOffset: Long): ByteArray {
        require(initialIv.size == AES_BLOCK_SIZE) { "CTR IV 必须为 16 字节" }
        require(blockOffset >= 0L) { "块偏移量不能为负数: $blockOffset" }

        val shifted = initialIv.copyOf()
        var carry = blockOffset
        for (index in AES_BLOCK_SIZE - 1 downTo 0) {
            if (carry == 0L) {
                break
            }
            val sum = (shifted[index].toInt() and 0xFF).toLong() + (carry and 0xFFL)
            shifted[index] = (sum and 0xFFL).toByte()
            carry = (carry ushr 8) + (sum ushr 8)
        }
        return shifted
    }

    /**
     * 将 `AES/CTR/NoPadding` 解密器精确初始化到明文第 [bytePosition] 字节：
     * - 块编号 `counterOffset = bytePosition / 16`
     * - 块内偏移 `offsetInBlock = (bytePosition % 16).toInt()`，通过空字节步进跳过块内前导密钥流。
     */
    fun initDecryptCipherAtPosition(
        fileKey: ByteArray,
        ctrIv: ByteArray,
        bytePosition: Long,
    ): Cipher {
        require(fileKey.size == AES_KEY_SIZE_BYTES) { "文件密钥必须为 32 字节" }
        require(bytePosition >= 0L) { "寻址偏移不能为负数: $bytePosition" }

        val blockOffset = bytePosition / AES_BLOCK_SIZE
        val offsetInBlock = (bytePosition % AES_BLOCK_SIZE).toInt()
        val seekIv = addCounterToIv(ctrIv, blockOffset)

        val cipher = Cipher.getInstance(CTR_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(fileKey, "AES"), IvParameterSpec(seekIv))

        // 若目标字节不在 16 字节块边界上，推进块内密钥流对齐至精确字节
        if (offsetInBlock > 0) {
            val dummy = ByteArray(offsetInBlock)
            cipher.update(dummy, 0, offsetInBlock, ByteArray(offsetInBlock), 0)
        }
        return cipher
    }

    /**
     * 流式分块加密写入保险箱目标文件（先写临时文件，写完回填精确大小并原子重命名，绝不留下损坏密文）。
     */
    @Throws(IOException::class)
    fun encryptStreamToFile(
        input: InputStream,
        targetFile: File,
        keyWrapper: VaultKeyWrapper,
        random: SecureRandom = SecureRandom(),
    ): VaultFileHeader {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }

        val fileKey = ByteArray(AES_KEY_SIZE_BYTES)
        val ctrIv = ByteArray(AES_BLOCK_SIZE)
        random.nextBytes(fileKey)
        random.nextBytes(ctrIv)

        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        if (tempFile.exists()) {
            tempFile.delete()
        }

        try {
            val wrapped = keyWrapper.wrap(fileKey)
            val placeholderHeader = VaultFileHeader(
                version = CURRENT_VERSION,
                ctrIv = ctrIv,
                originalFileSize = 0L,
                wrapIv = wrapped.wrapIv,
                wrappedKey = wrapped.wrappedKeyBytes,
            )

            val cipher = Cipher.getInstance(CTR_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(fileKey, "AES"), IvParameterSpec(ctrIv))

            var totalPlainBytes = 0L
            FileOutputStream(tempFile).use { fos ->
                fos.write(encodeHeader(placeholderHeader))

                val plainBuffer = ByteArray(STREAM_BUFFER_SIZE)
                val encryptedBuffer = ByteArray(STREAM_BUFFER_SIZE)
                while (true) {
                    val readCount = input.read(plainBuffer)
                    if (readCount == -1) {
                        break
                    }
                    if (readCount == 0) {
                        continue
                    }
                    val produced = cipher.update(plainBuffer, 0, readCount, encryptedBuffer, 0)
                    if (produced > 0) {
                        fos.write(encryptedBuffer, 0, produced)
                    }
                    totalPlainBytes += readCount
                }

                val tail = cipher.doFinal()
                if (tail != null && tail.isNotEmpty()) {
                    fos.write(tail)
                }
                fos.fd.sync()
            }

            // 回填文件头中的精确原始字节数
            RandomAccessFile(tempFile, "rw").use { raf ->
                raf.seek(FILE_SIZE_HEADER_OFFSET)
                raf.writeLong(totalPlainBytes)
                raf.fd.sync()
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                throw IOException("密文临时文件原子重命名失败: ${targetFile.absolutePath}")
            }

            return placeholderHeader.copy(originalFileSize = totalPlainBytes)
        } catch (error: Throwable) {
            tempFile.delete()
            throw error
        } finally {
            fileKey.fill(0)
        }
    }

    /**
     * 将输入流原样拷贝至目标文件（先写临时文件后原子重命名，绝不留下损坏文件）。
     * @param syncDisk 为 true 时在重命名前执行 `fd.sync()`（适合视频主体拷贝）；小封面文件可传 false 减少刷盘停顿。
     */
    @Throws(IOException::class)
    fun copyStreamToFile(
        input: InputStream,
        targetFile: File,
        syncDisk: Boolean = true,
    ): Long {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }

        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        if (tempFile.exists()) {
            tempFile.delete()
        }

        try {
            var totalBytes = 0L
            FileOutputStream(tempFile).use { fos ->
                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                while (true) {
                    val readCount = input.read(buffer)
                    if (readCount == -1) {
                        break
                    }
                    if (readCount == 0) {
                        continue
                    }
                    fos.write(buffer, 0, readCount)
                    totalBytes += readCount
                }
                if (syncDisk) {
                    fos.fd.sync()
                }
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                throw IOException("隐藏视频临时文件原子重命名失败: ${targetFile.absolutePath}")
            }
            return totalBytes
        } catch (error: Throwable) {
            tempFile.delete()
            throw error
        }
    }

    /**
     * 将未加密隐藏文件完整流式拷贝到目标输出流（用于恢复/导回相册）。
     */
    @Throws(IOException::class)
    fun copyFileToStream(
        sourceFile: File,
        output: OutputStream,
    ): Long {
        var totalBytes = 0L
        FileInputStream(sourceFile).use { fis ->
            val buffer = ByteArray(STREAM_BUFFER_SIZE)
            while (true) {
                val readCount = fis.read(buffer)
                if (readCount == -1) {
                    break
                }
                if (readCount == 0) {
                    continue
                }
                output.write(buffer, 0, readCount)
                totalBytes += readCount
            }
            output.flush()
        }
        return totalBytes
    }

    /**
     * 判断保险箱内文件是否为旧版 AES-CTR 加密格式（优先按扩展名判断，未知扩展名回退校验魔数）。
     */
    fun isEncryptedVaultFile(file: File): Boolean {
        val nameLower = file.name.lowercase(Locale.US)
        if (nameLower.endsWith(VaultCryptoStorage.HIDDEN_FILE_EXTENSION)) {
            return false
        }
        if (nameLower.endsWith(VaultCryptoStorage.ENCRYPTED_FILE_EXTENSION)) {
            return true
        }
        if (!file.exists() || !file.isFile || file.length() < HEADER_SIZE) {
            return false
        }
        return runCatching {
            FileInputStream(file).use { fis ->
                val magic = ByteArray(MAGIC_BYTES.size)
                DataInputStream(fis).readFully(magic)
                magic.contentEquals(MAGIC_BYTES)
            }
        }.getOrDefault(false)
    }

    /**
     * 判断给定 [rawPath] 是否位于允许的私密目录根列表中且不包含路径穿越片段。
     */
    fun isSafeStoragePath(rawPath: String, allowedRoots: Collection<File>): Boolean {
        val trimmed = rawPath.trim()
        if (trimmed.isEmpty() || trimmed.contains("..")) {
            return false
        }
        val candidateCanonical = runCatching { File(trimmed).canonicalPath }.getOrNull() ?: return false
        return allowedRoots.any { root ->
            val rootCanonical = runCatching { root.canonicalPath }.getOrNull() ?: return@any false
            candidateCanonical == rootCanonical ||
                candidateCanonical.startsWith(rootCanonical + File.separator)
        }
    }

    /**
     * 根据数据库记录在允许目录内解析实际物理文件：
     * 优先返回 `storagePath`（新式 `.LiquidPlayer/.privateFolder/<时间戳>`），为空时回退至旧版 `vaultDir`。
     */
    fun resolveVaultFileForEntity(
        vaultId: String,
        encryptedFileName: String,
        storagePath: String,
        vaultDir: File,
        allowedRoots: Collection<File>,
    ): File {
        val cleanStoragePath = storagePath.trim()
        if (cleanStoragePath.isNotEmpty() && isSafeStoragePath(cleanStoragePath, allowedRoots)) {
            return File(cleanStoragePath)
        }
        val fileName = encryptedFileName.trim()
        if (fileName.isNotEmpty() && !fileName.contains('/') && !fileName.contains('\\') && !fileName.contains("..")) {
            return File(vaultDir, fileName)
        }
        return resolveVaultFileInDir(vaultDir, vaultId)
    }

    /**
     * 在目标目录内生成不冲突的无扩展名毫秒时间戳文件（对齐 Arc Player `PrivateVideoData.f`）。
     */
    fun resolveUniqueTimestampFile(directory: File, baseTimestampMs: Long): File {
        var timestamp = baseTimestampMs.coerceAtLeast(1L)
        var candidate = File(directory, timestamp.toString())
        while (candidate.exists()) {
            timestamp++
            candidate = File(directory, timestamp.toString())
        }
        return candidate
    }

    /**
     * 移出重名避让（对齐 Arc Player `Lig0`）：若原名已存在，依次尝试 `stem_2.ext`、`stem_3.ext`…。
     */
    fun resolveArcStyleExportFile(directory: File, fileName: String): File {
        var candidate = File(directory, fileName)
        if (!candidate.exists()) {
            return candidate
        }
        val dotIndex = fileName.lastIndexOf('.')
        val stem = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val ext = if (dotIndex > 0) fileName.substring(dotIndex) else ""
        var counter = 1
        while (candidate.exists()) {
            counter++
            candidate = File(directory, "${stem}_$counter$ext")
        }
        return candidate
    }

    /**
     * 文件移动执行结果：区分“目标文件是否落盘成功”与“原文件是否已删除”。
     */
    data class MoveFileOutcome(
        val movedToTarget: Boolean,
        val sourceDeleted: Boolean,
    )

    /**
     * 参照 Arc Player `Lws0.b` / `Lig0` 移动单个文件：
     * 1. 优先尝试 `renameTo`（同分区毫秒级瞬移），成功后若原文件残留则补删；
     * 2. `renameTo` 失败（跨分区/挂载点）时回退 512 KiB 缓冲流式拷贝（写 `.tmp` + sync + 原子重命名），成功后删除原文件。
     */
    fun moveFilePreferRename(sourceFile: File, targetFile: File): MoveFileOutcome {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return MoveFileOutcome(movedToTarget = false, sourceDeleted = false)
        }
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val renamed = sourceFile.renameTo(targetFile)
        if (renamed && targetFile.exists()) {
            val sourceRemoved = if (sourceFile.exists()) sourceFile.delete() else true
            return MoveFileOutcome(movedToTarget = true, sourceDeleted = sourceRemoved)
        }
        val copied = try {
            FileInputStream(sourceFile).use { fis ->
                copyStreamToFile(fis, targetFile)
            }
            targetFile.exists()
        } catch (_: Throwable) {
            false
        }
        if (!copied) {
            return MoveFileOutcome(movedToTarget = false, sourceDeleted = false)
        }
        val sourceRemoved = if (sourceFile.exists()) sourceFile.delete() else true
        return MoveFileOutcome(movedToTarget = true, sourceDeleted = sourceRemoved)
    }

    /**
     * 根据 [vaultId] 解析保险箱根目录下的实际文件（优先查找新格式 `.lhide`，兼容旧格式 `.lvault`）。
     */
    fun resolveVaultFileInDir(vaultDir: File, vaultId: String): File {
        val safeId = VaultCryptoStorage.validateVaultId(vaultId)
        val hiddenFile = File(vaultDir, "$safeId${VaultCryptoStorage.HIDDEN_FILE_EXTENSION}")
        if (hiddenFile.exists() && hiddenFile.isFile) {
            return hiddenFile
        }
        val legacyEncryptedFile = File(vaultDir, "$safeId${VaultCryptoStorage.ENCRYPTED_FILE_EXTENSION}")
        if (legacyEncryptedFile.exists() && legacyEncryptedFile.isFile) {
            return legacyEncryptedFile
        }
        return hiddenFile
    }

    /**
     * 将保险箱密文完整流式解密输出到目标流（用于批量导回系统相册，绝不产生临时明文文件）。
     */
    @Throws(IOException::class)
    fun decryptFileToStream(
        encryptedFile: File,
        output: OutputStream,
        keyWrapper: VaultKeyWrapper,
    ): Long {
        val fileKey: ByteArray
        val header: VaultFileHeader
        FileInputStream(encryptedFile).use { fis ->
            header = readHeader(fis)
            fileKey = keyWrapper.unwrap(header.wrapIv, header.wrappedKey)
            try {
                val cipher = initDecryptCipherAtPosition(
                    fileKey = fileKey,
                    ctrIv = header.ctrIv,
                    bytePosition = 0L,
                )
                val encryptedBuffer = ByteArray(STREAM_BUFFER_SIZE)
                val plainBuffer = ByteArray(STREAM_BUFFER_SIZE)
                var remaining = header.originalFileSize

                while (remaining > 0L) {
                    val toRead = minOf(encryptedBuffer.size.toLong(), remaining).toInt()
                    val readCount = fis.read(encryptedBuffer, 0, toRead)
                    if (readCount == -1) {
                        throw IOException("密文文件提前结束，已损坏或被截断")
                    }
                    val decryptedCount = cipher.update(encryptedBuffer, 0, readCount, plainBuffer, 0)
                    if (decryptedCount > 0) {
                        output.write(plainBuffer, 0, decryptedCount)
                    }
                    remaining -= readCount
                }
                output.flush()
                return header.originalFileSize
            } finally {
                fileKey.fill(0)
            }
        }
    }

    /**
     * 按任意明文起始偏移 [startPosition] 与长度 [length] 随机寻址解密片段（供快速校验与单元测试复用）。
     */
    @Throws(IOException::class)
    fun decryptRangeFromFile(
        encryptedFile: File,
        startPosition: Long,
        length: Int,
        keyWrapper: VaultKeyWrapper,
    ): ByteArray {
        require(startPosition >= 0L) { "起始偏移不能为负数" }
        require(length >= 0) { "读取长度不能为负数" }
        if (length == 0) {
            return ByteArray(0)
        }

        RandomAccessFile(encryptedFile, "r").use { raf ->
            val header = readHeader(raf)
            if (startPosition >= header.originalFileSize) {
                return ByteArray(0)
            }
            val actualLength = minOf(length.toLong(), header.originalFileSize - startPosition).toInt()
            val fileKey = keyWrapper.unwrap(header.wrapIv, header.wrappedKey)
            try {
                val cipher = initDecryptCipherAtPosition(
                    fileKey = fileKey,
                    ctrIv = header.ctrIv,
                    bytePosition = startPosition,
                )
                raf.seek(HEADER_SIZE.toLong() + startPosition)

                val result = ByteArray(actualLength)
                val encryptedBuffer = ByteArray(minOf(STREAM_BUFFER_SIZE, actualLength))
                var written = 0
                while (written < actualLength) {
                    val toRead = minOf(encryptedBuffer.size, actualLength - written)
                    val readCount = raf.read(encryptedBuffer, 0, toRead)
                    if (readCount == -1) {
                        break
                    }
                    val produced = cipher.update(encryptedBuffer, 0, readCount, result, written)
                    written += produced
                }
                return if (written == actualLength) result else result.copyOf(written)
            } finally {
                fileKey.fill(0)
            }
        }
    }
}

/**
 * 单个视频移入保险箱的执行结果。
 */
data class VaultImportResult(
    val entity: VaultVideoEntity,
    val sourceDeleted: Boolean,
    val pendingDeleteUri: Uri? = null,
    val recoverableIntentSender: IntentSender? = null,
)

/**
 * 批量移入保险箱的执行结果，汇总需要通过系统 MediaStore.createDeleteRequest 授权删除的原文件 URI 列表。
 */
data class VaultImportBatchResult(
    val importedEntities: List<VaultVideoEntity>,
    val failedUris: Map<Uri, String>,
    val pendingDeleteUris: List<Uri>,
    val recoverableIntentSenders: List<IntentSender>,
)

/**
 * 批量导回相册结果。
 */
data class VaultExportResult(
    val exportedIds: List<String>,
    val failedIds: Map<String, String>,
    val exportedUris: List<Uri>,
)

/**
 * 私密视频文件夹存储管理器（存储机制完全参照 Arc Player，并保留虚拟目录与旧版密文兼容）：
 * - 有全文件访问权限（Android 11+）或旧存储权限时，存放在 `<外部存储根>/.LiquidPlayer/.privateFolder/`
 *   （卸载应用不丢失，依靠 `.` 前缀隐藏目录避开系统媒体库，不主动写 `.nomedia`）；
 * - 无权限时依次回退至 `getExternalFilesDir(null)/.LiquidPlayer/.privateFolder/` 或 `filesDir/.LiquidPlayer/.privateFolder/`；
 * - 新移入视频命名为无扩展名的毫秒时间戳，优先 `File.renameTo` 瞬移，失败再 512 KiB 缓冲拷贝并删除原文件；
 * - 移出时统一移至 `Movies/LiquidPlayer/<原文件名>`（重名追加 `_2`、`_3`…），并对目标文件触发媒体扫描；
 * - 每次解锁进入私密文件夹可扫描 `.privateFolder/` 找回未登记的视频（自动命名为 `Video N.mp4`）；
 * - 缩略图保存在 App 内部 `filesDir/vault/thumbs/`，旧版 `filesDir/vault/` 下的 `.lhide` / `.lvault` 仍无缝兼容播放与移出。
 */
class VaultCryptoStorage(
    context: Context,
    private val vaultVideoDao: VaultVideoDao? = null,
    private val keyWrapper: VaultKeyWrapper = AndroidKeyStoreVaultKeyWrapper(),
    private val vaultFolderDao: VaultFolderDao? = null,
) {
    private val appContext = context.applicationContext
    private val vaultDir: File = File(appContext.filesDir, VAULT_DIR_NAME)
    private val thumbsDir: File = File(vaultDir, THUMBS_DIR_NAME)

    /**
     * 判断当前是否具备直接读写公共外部存储根目录的能力（对齐 Arc Player `od.i()` 的权限判断）。
     */
    fun hasAllFilesOrLegacyAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager() || Environment.isExternalStorageLegacy()
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            Environment.isExternalStorageLegacy() || hasLegacyWritePermission()
        } else {
            hasLegacyWritePermission()
        }
    }

    /**
     * 当前新建隐藏视频是否会存放在公共外部存储根目录（true 表示卸载应用不会丢失文件）。
     */
    fun isUsingExternalPublicPrivateFolder(): Boolean {
        return hasAllFilesOrLegacyAccess()
    }

    /**
     * 计算当前私密根目录父路径（有权限取外部存储根目录，否则回退应用目录）。
     */
    fun resolvePrivateBaseDir(): File {
        if (hasAllFilesOrLegacyAccess()) {
            @Suppress("DEPRECATION")
            return Environment.getExternalStorageDirectory()
        }
        return appContext.getExternalFilesDir(null) ?: appContext.filesDir
    }

    /**
     * 解析当前生效的 `.LiquidPlayer/.privateFolder` 目录（不创建目录，也不主动写 `.nomedia`）。
     */
    fun resolvePrivateFolderDir(): File {
        return File(File(resolvePrivateBaseDir(), HIDDEN_ROOT_DIR_NAME), PRIVATE_FOLDER_NAME)
    }

    /**
     * 创建并确保当前私密隐藏目录存在（参照 Arc Player：仅创建 `.LiquidPlayer/.privateFolder`，不主动写 `.nomedia`）。
     */
    fun ensurePrivateFolderDir(): File {
        val dir = resolvePrivateFolderDir()
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * 获取移出私密文件夹的目标目录（参照 Arc Player：`Movies/LiquidPlayer/`，为空时回退 `<私密根目录父路径>/LiquidPlayer/`）。
     */
    fun resolveExportTargetDir(): File {
        @Suppress("DEPRECATION")
        val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        return if (moviesDir != null) {
            File(moviesDir, PUBLIC_EXPORT_DIR_NAME)
        } else {
            File(resolvePrivateBaseDir(), PUBLIC_EXPORT_DIR_NAME)
        }
    }

    /**
     * 返回所有合法的私密存储根目录（含外部公共目录、应用回退目录与旧版 `filesDir/vault/`），用于路径安全校验。
     */
    fun listAllowedPrivateRoots(): List<File> {
        val roots = mutableListOf<File>()
        roots.add(vaultDir)
        @Suppress("DEPRECATION")
        Environment.getExternalStorageDirectory()?.let { extRoot ->
            roots.add(File(File(extRoot, HIDDEN_ROOT_DIR_NAME), PRIVATE_FOLDER_NAME))
        }
        appContext.getExternalFilesDir(null)?.let { appExt ->
            roots.add(File(File(appExt, HIDDEN_ROOT_DIR_NAME), PRIVATE_FOLDER_NAME))
        }
        roots.add(File(File(appContext.filesDir, HIDDEN_ROOT_DIR_NAME), PRIVATE_FOLDER_NAME))
        return roots.distinctBy { it.absolutePath }
    }

    /**
     * 确保内部缩略图目录存在（同时保持旧版 `filesDir/vault/` 结构兼容）。
     */
    fun ensureVaultDirectories(): File {
        if (!vaultDir.exists()) {
            vaultDir.mkdirs()
        }
        if (!thumbsDir.exists()) {
            thumbsDir.mkdirs()
        }
        return vaultDir
    }

    /**
     * 根据 [vaultId] 解析保险箱内部视频文件路径（优先 `.lhide`，兼容旧版 `.lvault`），同时防止路径穿越攻击。
     */
    fun resolveVaultFile(vaultId: String): File {
        return VaultCipherFormat.resolveVaultFileInDir(vaultDir, vaultId)
    }

    /**
     * 根据数据库记录 [entity] 解析实际物理文件（优先 `storagePath`，为空时回退旧版 `filesDir/vault/`）。
     */
    fun resolveEncryptedFile(entity: VaultVideoEntity): File {
        return VaultCipherFormat.resolveVaultFileForEntity(
            vaultId = entity.vaultId,
            encryptedFileName = entity.encryptedFileName,
            storagePath = entity.storagePath,
            vaultDir = vaultDir,
            allowedRoots = listAllowedPrivateRoots(),
        )
    }

    /**
     * 根据 [vaultId] 解析保险箱私有缩略图文件路径。
     */
    fun resolveThumbnailFile(vaultId: String): File {
        val safeId = validateVaultId(vaultId)
        return File(thumbsDir, "$safeId.jpg")
    }

    /**
     * 根据数据库记录 [entity] 解析已存在的私有缩略图文件（供 Coil 加载展示）。
     */
    fun resolveThumbnailFile(entity: VaultVideoEntity): File? {
        val thumbName = entity.thumbnailFileName?.trim().orEmpty()
        if (thumbName.isEmpty() || thumbName.contains('/') || thumbName.contains('\\') || thumbName.contains("..")) {
            return null
        }
        val file = File(thumbsDir, thumbName)
        return if (file.exists() && file.isFile) file else null
    }

    /**
     * 将单个视频移入 `.LiquidPlayer/.privateFolder/`（无后缀毫秒时间戳命名）：
     * - 具备直接写权限且有真实源文件路径时，优先 `File.renameTo` 瞬移（O(1) 元数据操作），失败回退 512 KiB 缓冲拷贝并删除原文件；
     * - 参照 Arc Player 移入时不阻塞在抽帧/FFmpeg 元数据解析上，缩略图与缺失属性交由 [backfillMissingThumbnails] 异步补齐；
     * - 无直接写权限时回退至应用目录拷贝，并尝试删除 `content://` 源（Android 11+ 无权限时回传系统确认框 URI）；
     * - 批量调用方可传 `persistToDb = false`、`notifyScanner = false`，完成后统一调用 [persistImportedEntities] 与 [notifyMediaScannerPaths]。
     */
    suspend fun importVideoToVault(
        contentUri: Uri,
        displayName: String,
        originalRelativePath: String,
        durationMs: Long,
        originalFilePath: String = "",
        mimeType: String = guessVideoMimeType(displayName),
        width: Int = 0,
        height: Int = 0,
        targetFolderId: String? = null,
        existingCoverPath: String = "",
        deferThumbnail: Boolean = true,
        persistToDb: Boolean = true,
        notifyScanner: Boolean = true,
    ): VaultImportResult = withContext(Dispatchers.IO) {
        ensureVaultDirectories()
        val privateDir = ensurePrivateFolderDir()

        // 校验目标文件夹是否仍然有效，若已被删除则自动回落至保险箱根目录
        val resolvedFolderId = targetFolderId?.takeIf { id ->
            id.isNotBlank() && (vaultFolderDao == null || vaultFolderDao.getById(id) != null)
        }

        val vaultId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()
        val storedFile = VaultCipherFormat.resolveUniqueTimestampFile(privateDir, nowMs)
        val storedFileName = storedFile.name
        val actualImportedAtMs = storedFileName.toLongOrNull() ?: nowMs
        val thumbnailFileName = "$vaultId.jpg"
        val thumbFile = File(thumbsDir, thumbnailFileName)

        // 若原视频已有自定义封面，直接拷贝继承（跳过 fd.sync() 避免批量停顿）
        val inheritedCover = existingCoverPath.trim()
            .takeIf { it.isNotEmpty() }
            ?.let(::File)
            ?.takeIf { it.exists() && it.isFile && it.length() > 0L }
            ?.let { src ->
                runCatching {
                    FileInputStream(src).use { input ->
                        VaultCipherFormat.copyStreamToFile(input, thumbFile, syncDisk = false)
                    }
                    thumbFile.exists() && thumbFile.length() > 0L
                }.getOrDefault(false)
            } ?: false

        // 仅在显式要求立即抽帧时才阻塞在移入前执行抽帧/FFmpeg，默认与 Arc Player 一致直接走移动
        val extractedMeta = if (inheritedCover || deferThumbnail) {
            ExtractedVideoMeta(
                thumbnailSaved = inheritedCover,
                durationMs = durationMs,
                width = width,
                height = height,
            )
        } else {
            extractThumbnailAndMeta(
                contentUri = contentUri,
                targetFile = thumbFile,
                originalFilePath = originalFilePath,
                knownDurationMs = durationMs,
            )
        }

        val directSourceFile = originalFilePath.trim()
            .takeIf { it.isNotEmpty() && !it.contains("..") }
            ?.let(::File)
            ?.takeIf { it.exists() && it.isFile }
        val canDirectMove = hasAllFilesOrLegacyAccess() && directSourceFile != null

        var movedByDirectPath = false
        var directSourceDeleted = false
        val originalSizeBytes = try {
            if (canDirectMove) {
                val moveOutcome = VaultCipherFormat.moveFilePreferRename(directSourceFile!!, storedFile)
                if (moveOutcome.movedToTarget) {
                    movedByDirectPath = true
                    directSourceDeleted = moveOutcome.sourceDeleted
                    storedFile.length()
                } else {
                    val inputStream = openSourceInputStream(contentUri)
                        ?: throw IOException("无法读取待移入视频: $contentUri")
                    inputStream.use { stream ->
                        VaultCipherFormat.copyStreamToFile(input = stream, targetFile = storedFile)
                    }
                }
            } else {
                val inputStream = openSourceInputStream(contentUri)
                    ?: throw IOException("无法读取待移入视频: $contentUri")
                inputStream.use { stream ->
                    VaultCipherFormat.copyStreamToFile(input = stream, targetFile = storedFile)
                }
            }
        } catch (error: Throwable) {
            storedFile.delete()
            thumbFile.delete()
            throw error
        }

        val finalDuration = if (durationMs > 0L) durationMs else extractedMeta.durationMs
        val finalWidth = if (width > 0) width else extractedMeta.width
        val finalHeight = if (height > 0) height else extractedMeta.height

        val entity = VaultVideoEntity(
            vaultId = vaultId,
            displayName = displayName.ifBlank { "vault_$vaultId.mp4" },
            mimeType = mimeType.ifBlank { guessVideoMimeType(displayName) },
            originalRelativePath = originalRelativePath,
            originalFilePath = originalFilePath,
            encryptedFileName = storedFileName,
            thumbnailFileName = if (extractedMeta.thumbnailSaved) thumbnailFileName else null,
            originalSizeBytes = originalSizeBytes,
            durationMs = finalDuration.coerceAtLeast(0L),
            width = finalWidth.coerceAtLeast(0),
            height = finalHeight.coerceAtLeast(0),
            importedAtMs = actualImportedAtMs,
            lastPositionMs = 0L,
            lastPlayedAtMs = 0L,
            folderId = resolvedFolderId,
            storagePath = storedFile.absolutePath,
        )

        if (persistToDb) {
            try {
                vaultVideoDao?.upsert(entity)
            } catch (error: Throwable) {
                // 落库失败时尽量回滚物理文件，避免用户视频失联
                if (movedByDirectPath && directSourceDeleted && directSourceFile != null) {
                    VaultCipherFormat.moveFilePreferRename(storedFile, directSourceFile)
                } else {
                    storedFile.delete()
                }
                thumbFile.delete()
                throw error
            }
        }

        val deleteOutcome = if (movedByDirectPath && directSourceDeleted) {
            DeleteSourceOutcome(deleted = true)
        } else {
            tryDeleteOriginalVideo(contentUri)
        }

        // 原文件已移除后，参照 Arc Player 对原文件路径触发媒体扫描以清理系统媒体库索引
        if (notifyScanner && deleteOutcome.deleted && originalFilePath.isNotBlank()) {
            notifyMediaScanner(originalFilePath)
        }

        VaultImportResult(
            entity = entity,
            sourceDeleted = deleteOutcome.deleted,
            pendingDeleteUri = deleteOutcome.pendingDeleteUri,
            recoverableIntentSender = deleteOutcome.recoverableIntentSender,
        )
    }

    /**
     * 批量写入已移入的私密视频索引（减少大文件夹移动时的 SQLite 事务开销）。
     */
    suspend fun persistImportedEntities(entities: List<VaultVideoEntity>) = withContext(Dispatchers.IO) {
        if (entities.isEmpty()) {
            return@withContext
        }
        vaultVideoDao?.upsertAll(entities)
    }

    /**
     * 批量通知系统媒体库重新扫描已移走或已恢复的文件路径（单次 IPC 替代逐条广播）。
     */
    fun notifyMediaScannerPaths(filePaths: Collection<String>) {
        val cleaned = filePaths.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) {
            return
        }
        runCatching {
            MediaScannerConnection.scanFile(appContext, cleaned.toTypedArray(), null, null)
        }
    }

    /**
     * 后台异步为尚未生成缩略图（或缺少时长/分辨率）的私密视频补抽封面与元数据，
     * 避免阻塞移入操作；同时兼容无后缀隐藏文件与旧版 `.lvault` AES-CTR 密文。
     */
    suspend fun backfillMissingThumbnails(
        targetVaultIds: Collection<String>? = null,
    ): Int = withContext(Dispatchers.IO) {
        val videoDao = vaultVideoDao ?: return@withContext 0
        ensureVaultDirectories()

        val idFilter = targetVaultIds?.takeIf { it.isNotEmpty() }?.toSet()
        val candidates = if (idFilter != null) {
            videoDao.getByIds(idFilter.toList())
        } else {
            videoDao.getAll()
        }

        var updatedCount = 0
        for (entry in candidates) {
            val existingThumb = resolveThumbnailFile(entry)
            val missingThumb = existingThumb == null
            val missingMeta = entry.durationMs <= 0L || entry.width <= 0 || entry.height <= 0
            if (!missingThumb && !missingMeta) {
                continue
            }

            val vaultFile = resolveEncryptedFile(entry)
            if (!vaultFile.exists() || !vaultFile.isFile) {
                continue
            }

            val isEncrypted = VaultCipherFormat.isEncryptedVaultFile(vaultFile)
            val thumbName = entry.thumbnailFileName?.takeIf { it.isNotBlank() } ?: "${entry.vaultId}.jpg"
            val thumbFile = File(thumbsDir, thumbName)

            val meta = if (isEncrypted) {
                val frame = previewVaultCoverFrame(
                    entry = entry,
                    positionMs = -1L,
                    maxDimensionPx = THUMBNAIL_MAX_PX,
                    preferClosest = false,
                )
                val bitmap = frame.bitmap
                val saved = if (bitmap != null && missingThumb) {
                    try {
                        VideoMediaInspector.saveBitmapAsJpegAtomically(
                            bitmap = bitmap,
                            targetFile = thumbFile,
                            quality = THUMBNAIL_JPEG_QUALITY,
                        )
                    } finally {
                        bitmap.recycle()
                    }
                } else {
                    bitmap?.recycle()
                    !missingThumb
                }
                ExtractedVideoMeta(
                    thumbnailSaved = saved,
                    durationMs = frame.durationMs,
                    width = frame.width,
                    height = frame.height,
                )
            } else {
                extractThumbnailAndMeta(
                    contentUri = Uri.fromFile(vaultFile),
                    targetFile = thumbFile,
                    originalFilePath = vaultFile.absolutePath,
                    knownDurationMs = entry.durationMs,
                )
            }

            val nextThumbName = if (meta.thumbnailSaved) thumbName else entry.thumbnailFileName
            val nextDuration = if (entry.durationMs > 0L) entry.durationMs else meta.durationMs
            val nextWidth = if (entry.width > 0) entry.width else meta.width
            val nextHeight = if (entry.height > 0) entry.height else meta.height
            if (nextThumbName != entry.thumbnailFileName ||
                nextDuration != entry.durationMs ||
                nextWidth != entry.width ||
                nextHeight != entry.height
            ) {
                videoDao.updateThumbnailAndBounds(
                    vaultId = entry.vaultId,
                    thumbnailFileName = nextThumbName,
                    durationMs = nextDuration,
                    width = nextWidth,
                    height = nextHeight,
                )
                updatedCount++
            }
        }
        updatedCount
    }

    /**
     * 抽取私密保险箱视频指定时间点的预览帧：
     * - 新版无加密隐藏文件直接复用 `VideoMediaInspector` 三级抽帧管线；
     * - 旧版 AES-CTR 密文文件通过 `VaultCipherDataSource.Factory` 内存流式解密抽帧，全程绝不落地临时明文文件。
     */
    suspend fun previewVaultCoverFrame(
        entry: VaultVideoEntity,
        positionMs: Long,
        maxDimensionPx: Int = 540,
        preferClosest: Boolean = false,
    ): ExtractedPreviewFrame = withContext(Dispatchers.IO) {
        val vaultFile = resolveEncryptedFile(entry)
        if (!vaultFile.exists() || !vaultFile.isFile) {
            return@withContext ExtractedPreviewFrame(durationMs = entry.durationMs)
        }
        val frame = if (VaultCipherFormat.isEncryptedVaultFile(vaultFile)) {
            val vaultFactory = VaultCipherDataSource.Factory(
                vaultDir = vaultDir,
                keyWrapper = keyWrapper,
                fileResolver = { requestedId ->
                    if (requestedId == entry.vaultId) vaultFile else null
                },
            )
            val vaultUri = VaultCipherDataSource.buildUri(entry.vaultId)
            if (positionMs < 0L) {
                Media3PreviewFrameExtractor.extractBestPreviewFrame(
                    context = appContext,
                    uri = vaultUri,
                    maxDimensionPx = maxDimensionPx,
                    initialDurationMs = entry.durationMs,
                    dataSourceFactory = vaultFactory,
                )
            } else {
                Media3PreviewFrameExtractor.extractFrameAtPosition(
                    context = appContext,
                    uri = vaultUri,
                    positionMs = positionMs,
                    maxDimensionPx = maxDimensionPx,
                    initialDurationMs = entry.durationMs,
                    preferClosest = preferClosest,
                    dataSourceFactory = vaultFactory,
                )
            }
        } else {
            VideoMediaInspector.extractFrameAtPosition(
                context = appContext,
                uri = Uri.fromFile(vaultFile),
                positionMs = positionMs,
                filePath = vaultFile.absolutePath,
                maxDimensionPx = maxDimensionPx,
                knownDurationMs = entry.durationMs,
                preferClosest = preferClosest,
            )
        }

        if ((entry.durationMs <= 0L && frame.durationMs > 0L) ||
            (entry.width <= 0 && frame.width > 0) ||
            (entry.height <= 0 && frame.height > 0)
        ) {
            vaultVideoDao?.updateThumbnailAndBounds(
                vaultId = entry.vaultId,
                thumbnailFileName = entry.thumbnailFileName,
                durationMs = frame.durationMs,
                width = frame.width,
                height = frame.height,
            )
        }
        frame
    }

    /**
     * 将私密保险箱视频指定时间点的画面保存为内部私有封面（`filesDir/vault/thumbs/<vaultId>_<ts>.jpg`），
     * 更新数据库文件名以自动刷新 Coil 缓存，并清理旧缩略图。
     */
    suspend fun saveVaultCustomCover(
        entry: VaultVideoEntity,
        positionMs: Long,
    ): Result<VaultVideoEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val extracted = previewVaultCoverFrame(
                entry = entry,
                positionMs = positionMs,
                maxDimensionPx = CUSTOM_COVER_SAVE_MAX_PX,
                preferClosest = true,
            )
            persistVaultCoverFrame(entry, extracted)
        }
    }

    /**
     * 将私密保险箱视频封面恢复为自动抽帧（重新选取智能代表帧写入内部私有缩略图目录）。
     */
    suspend fun resetVaultCover(
        entry: VaultVideoEntity,
    ): Result<VaultVideoEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val extracted = previewVaultCoverFrame(
                entry = entry,
                positionMs = -1L,
                maxDimensionPx = THUMBNAIL_MAX_PX,
                preferClosest = false,
            )
            persistVaultCoverFrame(entry, extracted)
        }
    }

    private suspend fun persistVaultCoverFrame(
        entry: VaultVideoEntity,
        extracted: ExtractedPreviewFrame,
    ): VaultVideoEntity {
        val bitmap = extracted.bitmap ?: throw IllegalStateException("无法解码该时间点的视频画面")
        try {
            ensureVaultDirectories()
            val safeId = validateVaultId(entry.vaultId)
            val newThumbName = "${safeId}_${System.currentTimeMillis()}.jpg"
            val targetFile = File(thumbsDir, newThumbName)
            val saved = VideoMediaInspector.saveBitmapAsJpegAtomically(
                bitmap = bitmap,
                targetFile = targetFile,
                quality = CUSTOM_COVER_JPEG_QUALITY,
            )
            if (!saved) {
                throw IllegalStateException("保存私密视频封面失败")
            }

            val oldThumb = resolveThumbnailFile(entry)
            val defaultThumb = resolveThumbnailFile(entry.vaultId)
            val nextDuration = if (entry.durationMs > 0L) entry.durationMs else extracted.durationMs
            val nextWidth = if (entry.width > 0) entry.width else extracted.width
            val nextHeight = if (entry.height > 0) entry.height else extracted.height

            vaultVideoDao?.updateThumbnailAndBounds(
                vaultId = entry.vaultId,
                thumbnailFileName = newThumbName,
                durationMs = nextDuration,
                width = nextWidth,
                height = nextHeight,
            )
            if (oldThumb != null && oldThumb.absolutePath != targetFile.absolutePath) {
                runCatching { oldThumb.delete() }
            }
            if (defaultThumb.exists() && defaultThumb.absolutePath != targetFile.absolutePath) {
                runCatching { defaultThumb.delete() }
            }
            return entry.copy(
                thumbnailFileName = newThumbName,
                durationMs = nextDuration,
                width = nextWidth,
                height = nextHeight,
            )
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * 扫描 `.LiquidPlayer/.privateFolder/`（同时兼容公共外部目录与回退目录）中未被数据库登记的视频文件，
     * 对时长 `> 0` 的文件按 Arc Player 规则自动命名 `Video N.mp4` 并补录进 `VaultVideo`。
     */
    suspend fun reconcileOrphanPrivateFiles(): Int = withContext(Dispatchers.IO) {
        val videoDao = vaultVideoDao ?: return@withContext 0
        ensureVaultDirectories()

        val existingEntities = videoDao.getAll()
        val knownPaths = existingEntities
            .mapNotNull { entity ->
                runCatching { resolveEncryptedFile(entity).canonicalPath.lowercase(Locale.ROOT) }.getOrNull()
            }
            .toMutableSet()
        val existingNames = existingEntities
            .map { it.displayName.lowercase(Locale.ROOT) }
            .toMutableSet()

        val scanDirs = listAllowedPrivateRoots()
            .filter { it != vaultDir && it.exists() && it.isDirectory && it.canRead() }
            .distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
        if (scanDirs.isEmpty()) {
            return@withContext 0
        }

        val exportDir = resolveExportTargetDir()
        var recoveredCount = 0
        var nextVideoNumber = 1

        for (dir in scanDirs) {
            val files = dir.listFiles() ?: continue
            for (file in files) {
                if (!file.isFile || file.length() <= 0L) {
                    continue
                }
                val name = file.name
                if (name.equals(".nomedia", ignoreCase = true) || name.endsWith(".tmp", ignoreCase = true)) {
                    continue
                }
                val canonical = runCatching { file.canonicalPath.lowercase(Locale.ROOT) }.getOrNull() ?: continue
                if (canonical in knownPaths) {
                    continue
                }

                val vaultId = UUID.randomUUID().toString()
                val thumbName = "$vaultId.jpg"
                val thumbFile = File(thumbsDir, thumbName)
                val meta = extractThumbnailAndMeta(
                    contentUri = Uri.fromFile(file),
                    targetFile = thumbFile,
                    originalFilePath = file.absolutePath,
                    knownDurationMs = 0L,
                )
                if (meta.durationMs <= 0L) {
                    thumbFile.delete()
                    continue
                }

                var generatedName: String
                do {
                    generatedName = "Video $nextVideoNumber.mp4"
                    nextVideoNumber++
                } while (generatedName.lowercase(Locale.ROOT) in existingNames)
                existingNames.add(generatedName.lowercase(Locale.ROOT))

                val entity = VaultVideoEntity(
                    vaultId = vaultId,
                    displayName = generatedName,
                    mimeType = "video/mp4",
                    originalRelativePath = DEFAULT_EXPORT_RELATIVE_PATH,
                    originalFilePath = File(exportDir, generatedName).absolutePath,
                    encryptedFileName = file.name,
                    thumbnailFileName = if (meta.thumbnailSaved) thumbName else null,
                    originalSizeBytes = file.length(),
                    durationMs = meta.durationMs,
                    width = meta.width,
                    height = meta.height,
                    importedAtMs = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                    lastPositionMs = 0L,
                    lastPlayedAtMs = 0L,
                    folderId = null,
                    storagePath = file.absolutePath,
                )
                videoDao.upsert(entity)
                knownPaths.add(canonical)
                recoveredCount++
            }
        }
        recoveredCount
    }

    /**
     * 批量移入私密文件夹（延迟抽帧并合并数据库写入与媒体库扫描通知，显著提升大文件夹移入速度）。
     */
    suspend fun importVideosToVault(
        items: List<ImportVideoRequest>,
    ): VaultImportBatchResult = withContext(Dispatchers.IO) {
        val imported = mutableListOf<VaultVideoEntity>()
        val failed = LinkedHashMap<Uri, String>()
        val pendingDeletes = mutableListOf<Uri>()
        val recoverableSenders = mutableListOf<IntentSender>()
        val movedOriginalPaths = mutableListOf<String>()

        try {
            for (item in items) {
                try {
                    val result = importVideoToVault(
                        contentUri = item.contentUri,
                        displayName = item.displayName,
                        originalRelativePath = item.originalRelativePath,
                        durationMs = item.durationMs,
                        originalFilePath = item.originalFilePath,
                        mimeType = item.mimeType,
                        width = item.width,
                        height = item.height,
                        targetFolderId = item.targetFolderId,
                        deferThumbnail = true,
                        persistToDb = false,
                        notifyScanner = false,
                    )
                    imported.add(result.entity)
                    if (result.sourceDeleted && item.originalFilePath.isNotBlank()) {
                        movedOriginalPaths.add(item.originalFilePath)
                    }
                    if (result.pendingDeleteUri != null) {
                        pendingDeletes.add(result.pendingDeleteUri)
                    }
                    if (result.recoverableIntentSender != null) {
                        recoverableSenders.add(result.recoverableIntentSender)
                    }
                } catch (error: Exception) {
                    failed[item.contentUri] = error.message ?: "移入私密文件夹失败"
                }
            }
        } finally {
            persistImportedEntities(imported)
            notifyMediaScannerPaths(movedOriginalPaths)
        }

        VaultImportBatchResult(
            importedEntities = imported,
            failedUris = failed,
            pendingDeleteUris = pendingDeletes,
            recoverableIntentSenders = recoverableSenders,
        )
    }

    /**
     * Android 11+（API 30+）构造系统批量删除原视频确认弹窗的 [IntentSender]。
     * 调用方使用 `ActivityResultContracts.StartIntentSenderForResult` 启动即可安全删除分区存储原文件。
     */
    fun createDeleteRequestIntentSender(uris: Collection<Uri>): IntentSender? {
        if (uris.isEmpty()) {
            return null
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null
        }
        val contentUris = uris.filter { it.scheme.equals("content", ignoreCase = true) }
        if (contentUris.isEmpty()) {
            return null
        }
        return MediaStore.createDeleteRequest(appContext.contentResolver, contentUris).intentSender
    }

    /**
     * 一键批量流式解密导回手机相册（MediaStore.Video 公共目录），
     * 仅在每个视频完整写入公共相册成功后才清理对应的沙盒密文、缩略图与数据库索引，确保绝不丢片。
     */
    suspend fun exportVideosFromVault(
        entries: List<VaultVideoEntity>,
    ): VaultExportResult = withContext(Dispatchers.IO) {
        val exportedIds = mutableListOf<String>()
        val failedIds = LinkedHashMap<String, String>()
        val exportedUris = mutableListOf<Uri>()

        for (entry in entries) {
            try {
                val exportedUri = exportSingleVideo(entry)
                exportedIds.add(entry.vaultId)
                exportedUris.add(exportedUri)
                // 导回成功并落盘后，再物理清理沙盒密文、缩略图与 Room 记录
                deleteVaultFilesQuietly(entry)
                vaultVideoDao?.deleteById(entry.vaultId)
            } catch (error: Exception) {
                failedIds[entry.vaultId] = error.message ?: "解密导出失败"
            }
        }

        VaultExportResult(
            exportedIds = exportedIds,
            failedIds = failedIds,
            exportedUris = exportedUris,
        )
    }

    /**
     * 彻底物理擦除保险箱中的密文视频、临时文件、缩略图并同步删除数据库索引。
     */
    suspend fun deleteVaultVideos(entries: List<VaultVideoEntity>): Int = withContext(Dispatchers.IO) {
        val deletedIds = mutableListOf<String>()
        for (entry in entries) {
            if (deleteVaultFilesQuietly(entry)) {
                deletedIds.add(entry.vaultId)
            }
        }
        if (deletedIds.isNotEmpty()) {
            vaultVideoDao?.deleteByIds(deletedIds)
        }
        deletedIds.size
    }

    /**
     * 在保险箱指定上级目录 [parentFolderId]（为空代表根目录）下新建文件夹。
     */
    suspend fun createFolder(
        name: String,
        parentFolderId: String? = null,
    ): VaultFolderEntity = withContext(Dispatchers.IO) {
        val folderDao = checkNotNull(vaultFolderDao) { "未配置保险箱文件夹数据访问对象" }
        val validationError = VaultFolderTreeHelper.validateFolderName(name)
        if (validationError != null) {
            throw IllegalArgumentException(validationError)
        }
        val cleanName = VaultFolderTreeHelper.normalizeFolderName(name)

        if (!parentFolderId.isNullOrBlank()) {
            val parent = folderDao.getById(parentFolderId)
                ?: throw IllegalArgumentException("目标上级文件夹不存在")
            if (parent.folderId.isBlank()) {
                throw IllegalArgumentException("目标上级文件夹无效")
            }
        }

        val normalizedParentId = parentFolderId?.takeIf { it.isNotBlank() }
        val duplicateCount = folderDao.countSiblingWithName(
            parentFolderId = normalizedParentId,
            name = cleanName,
        )
        if (duplicateCount > 0) {
            throw IllegalArgumentException("当前目录已存在同名文件夹「$cleanName」")
        }

        val now = System.currentTimeMillis()
        val folder = VaultFolderEntity(
            folderId = UUID.randomUUID().toString(),
            name = cleanName,
            parentFolderId = normalizedParentId,
            createdAtMs = now,
            updatedAtMs = now,
        )
        folderDao.upsert(folder)
        folder
    }

    /**
     * 重命名保险箱文件夹（校验名称合法性与同级目录防重名）。
     */
    suspend fun renameFolder(
        folderId: String,
        newName: String,
    ): VaultFolderEntity = withContext(Dispatchers.IO) {
        val folderDao = checkNotNull(vaultFolderDao) { "未配置保险箱文件夹数据访问对象" }
        val existing = folderDao.getById(folderId)
            ?: throw IllegalArgumentException("要重命名的文件夹不存在")

        val validationError = VaultFolderTreeHelper.validateFolderName(newName)
        if (validationError != null) {
            throw IllegalArgumentException(validationError)
        }
        val cleanName = VaultFolderTreeHelper.normalizeFolderName(newName)
        val duplicateCount = folderDao.countSiblingWithName(
            parentFolderId = existing.parentFolderId,
            name = cleanName,
            excludeFolderId = folderId,
        )
        if (duplicateCount > 0) {
            throw IllegalArgumentException("同级目录已存在同名文件夹「$cleanName」")
        }

        val now = System.currentTimeMillis()
        folderDao.rename(folderId = folderId, newName = cleanName, updatedAtMs = now)
        existing.copy(name = cleanName, updatedAtMs = now)
    }

    /**
     * 将文件夹移动到新的上级目录 [targetParentId]（为空表示移回保险箱根目录），自动拦截循环嵌套与重名冲突。
     */
    suspend fun moveFolder(
        folderId: String,
        targetParentId: String?,
    ) = withContext(Dispatchers.IO) {
        val folderDao = checkNotNull(vaultFolderDao) { "未配置保险箱文件夹数据访问对象" }
        val allFolders = folderDao.getAll()
        val targetFolder = allFolders.firstOrNull { it.folderId == folderId }
            ?: throw IllegalArgumentException("要移动的文件夹不存在")

        val normalizedTargetParent = targetParentId?.takeIf { it.isNotBlank() }
        if (targetFolder.parentFolderId == normalizedTargetParent) {
            return@withContext
        }
        if (!VaultFolderTreeHelper.canMoveFolder(allFolders, folderId, normalizedTargetParent)) {
            throw IllegalArgumentException("不能将文件夹移动到自身或其子文件夹下")
        }

        val duplicateCount = folderDao.countSiblingWithName(
            parentFolderId = normalizedTargetParent,
            name = targetFolder.name,
            excludeFolderId = folderId,
        )
        if (duplicateCount > 0) {
            throw IllegalArgumentException("目标目录已存在同名文件夹「${targetFolder.name}」")
        }

        folderDao.moveFolder(
            folderId = folderId,
            newParentFolderId = normalizedTargetParent,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    /**
     * 批量将保险箱加密视频移动到指定文件夹（[targetFolderId] 为空表示移回保险箱根目录）。
     * 仅更新数据库目录索引，不搬迁物理密文，毫秒级完成且不破坏播放链接。
     */
    suspend fun moveVideosToFolder(
        vaultIds: List<String>,
        targetFolderId: String?,
    ): Int = withContext(Dispatchers.IO) {
        if (vaultIds.isEmpty()) {
            return@withContext 0
        }
        val videoDao = checkNotNull(vaultVideoDao) { "未配置保险箱视频数据访问对象" }
        val normalizedTarget = targetFolderId?.takeIf { it.isNotBlank() }
        if (normalizedTarget != null) {
            val folderDao = checkNotNull(vaultFolderDao) { "未配置保险箱文件夹数据访问对象" }
            if (folderDao.getById(normalizedTarget) == null) {
                throw IllegalArgumentException("目标文件夹不存在")
            }
        }
        videoDao.updateFolderForVideos(vaultIds = vaultIds, targetFolderId = normalizedTarget)
    }

    /**
     * 仅删除文件夹但安全保留全部内容：
     * 将该文件夹下的视频与子文件夹全部上移至原上级目录（或根目录）；若上移的子文件夹与上级目录重名则自动追加序号。
     */
    suspend fun deleteFolderKeepVideos(folderId: String) = withContext(Dispatchers.IO) {
        val folderDao = checkNotNull(vaultFolderDao) { "未配置保险箱文件夹数据访问对象" }
        val allFolders = folderDao.getAll()
        val targetFolder = allFolders.firstOrNull { it.folderId == folderId } ?: return@withContext
        val parentId = targetFolder.parentFolderId
        val now = System.currentTimeMillis()

        // 检查将被上移的直接子文件夹是否与上级目录已有文件夹重名，避免上移后出现同级重名
        val existingParentSiblingNames = allFolders
            .filter { it.parentFolderId == parentId && it.folderId != folderId }
            .map { it.name }
            .toMutableSet()
        val directChildren = allFolders.filter { it.parentFolderId == folderId }
        for (child in directChildren) {
            val resolvedName = VaultFolderTreeHelper.resolveUniqueSiblingName(
                baseName = child.name,
                existingSiblingNames = existingParentSiblingNames,
            )
            existingParentSiblingNames.add(resolvedName)
            if (resolvedName != child.name) {
                folderDao.rename(folderId = child.folderId, newName = resolvedName, updatedAtMs = now)
            }
        }

        folderDao.deleteFolderAndReparentContents(
            folderId = folderId,
            targetParentId = parentId,
            updatedAtMs = now,
        )
    }

    /**
     * 彻底删除指定文件夹及其全部子文件夹与加密视频（先物理擦除密文与缩略图，确认清理成功后再删目录索引）。
     */
    suspend fun deleteFolderWithContents(folderId: String): Int = withContext(Dispatchers.IO) {
        val folderDao = checkNotNull(vaultFolderDao) { "未配置保险箱文件夹数据访问对象" }
        val videoDao = checkNotNull(vaultVideoDao) { "未配置保险箱视频数据访问对象" }

        val allFolders = folderDao.getAll()
        if (allFolders.none { it.folderId == folderId }) {
            return@withContext 0
        }
        val subtreeFolderIds = VaultFolderTreeHelper.collectSubtreeFolderIds(allFolders, folderId).toList()
        val subtreeVideos = videoDao.getByFolderIds(subtreeFolderIds)

        val deletedVideoCount = if (subtreeVideos.isNotEmpty()) {
            deleteVaultVideos(subtreeVideos)
        } else {
            0
        }
        if (deletedVideoCount < subtreeVideos.size) {
            throw IOException("部分加密视频未能彻底删除，已保留原文件夹结构以防文件失联")
        }

        folderDao.deleteByIds(subtreeFolderIds)
        deletedVideoCount
    }

    /**
     * 查询指定文件夹及其全部子文件夹内的所有私密视频（用于一键将整个文件夹解密导回相册）。
     */
    suspend fun getVideosInFolderTree(folderId: String): List<VaultVideoEntity> = withContext(Dispatchers.IO) {
        val folderDao = checkNotNull(vaultFolderDao) { "未配置保险箱文件夹数据访问对象" }
        val videoDao = checkNotNull(vaultVideoDao) { "未配置保险箱视频数据访问对象" }

        val allFolders = folderDao.getAll()
        if (allFolders.none { it.folderId == folderId }) {
            return@withContext emptyList()
        }
        val subtreeFolderIds = VaultFolderTreeHelper.collectSubtreeFolderIds(allFolders, folderId).toList()
        videoDao.getByFolderIds(subtreeFolderIds)
    }

    /**
     * 单个视频移出私密文件夹（完全参照 Arc Player `Lig0`）：
     * - 统一移回 `Movies/LiquidPlayer/<原文件名>`（`DIRECTORY_MOVIES` 为空时回退 `<私密根目录父路径>/LiquidPlayer/`）；
     * - 重名时按 `_2`、`_3`… 递增避让；
     * - 非加密且有直接写权限时优先 `File.renameTo` 瞬移，失败回退 512 KiB 缓冲拷贝并删除隐藏文件；
     * - 无直接写权限或旧版 `.lvault` 密文时，通过 `MediaStore.Video` 安全写入 `Movies/LiquidPlayer/`。
     */
    private fun exportSingleVideo(entry: VaultVideoEntity): Uri {
        val vaultFile = resolveEncryptedFile(entry)
        if (!vaultFile.exists() || !vaultFile.isFile) {
            throw IOException("私密视频文件不存在: ${entry.displayName}")
        }

        val mimeType = entry.mimeType.ifBlank { guessVideoMimeType(entry.displayName) }
        val safeName = entry.displayName.ifBlank { "liquid_export_${entry.vaultId}.mp4" }
        val isEncrypted = VaultCipherFormat.isEncryptedVaultFile(vaultFile)

        if (!isEncrypted && hasAllFilesOrLegacyAccess()) {
            val exportDir = resolveExportTargetDir()
            if (!exportDir.exists()) {
                exportDir.mkdirs()
            }
            val targetFile = VaultCipherFormat.resolveArcStyleExportFile(exportDir, safeName)
            val outcome = VaultCipherFormat.moveFilePreferRename(vaultFile, targetFile)
            if (outcome.movedToTarget) {
                notifyMediaScanner(targetFile.absolutePath, mimeType)
                return Uri.fromFile(targetFile)
            }
        }

        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (entry.durationMs > 0L) {
                    put(MediaStore.Video.Media.DURATION, entry.durationMs)
                }
                put(MediaStore.Video.Media.RELATIVE_PATH, DEFAULT_EXPORT_RELATIVE_PATH)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                val exportDir = resolveExportTargetDir()
                if (!exportDir.exists()) {
                    exportDir.mkdirs()
                }
                val legacyTarget = VaultCipherFormat.resolveArcStyleExportFile(exportDir, safeName)
                @Suppress("DEPRECATION")
                put(MediaStore.Video.Media.DATA, legacyTarget.absolutePath)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val insertedUri = resolver.insert(collection, values)
            ?: throw IOException("无法在 Movies/LiquidPlayer 中创建恢复文件")

        try {
            val outputStream = resolver.openOutputStream(insertedUri)
                ?: throw IOException("无法打开目标文件输出流")
            outputStream.use { out ->
                writeVaultFileToStream(vaultFile, out)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(insertedUri, publishValues, null, null)
            }
            return insertedUri
        } catch (error: Throwable) {
            // 导出失败时清理不完整的占位条目，绝不删除保险箱内文件
            runCatching { resolver.delete(insertedUri, null, null) }
            throw error
        }
    }

    private fun writeVaultFileToStream(vaultFile: File, output: OutputStream): Long {
        return if (VaultCipherFormat.isEncryptedVaultFile(vaultFile)) {
            VaultCipherFormat.decryptFileToStream(
                encryptedFile = vaultFile,
                output = output,
                keyWrapper = keyWrapper,
            )
        } else {
            VaultCipherFormat.copyFileToStream(
                sourceFile = vaultFile,
                output = output,
            )
        }
    }

    private fun hasLegacyWritePermission(): Boolean {
        return if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
    }

    private fun notifyMediaScanner(filePath: String, mimeType: String? = null) {
        if (filePath.isBlank()) {
            return
        }
        val mimeTypes = mimeType?.takeIf { it.isNotBlank() }?.let { arrayOf(it) }
        runCatching {
            MediaScannerConnection.scanFile(appContext, arrayOf(filePath), mimeTypes, null)
        }
    }

    private fun deleteVaultFilesQuietly(entry: VaultVideoEntity): Boolean {
        val mainFile = resolveEncryptedFile(entry)
        val tempFile = File("${mainFile.absolutePath}.tmp")
        val defaultThumb = resolveThumbnailFile(entry.vaultId)

        val mainDeleted = !mainFile.exists() || mainFile.delete()
        if (tempFile.exists()) {
            tempFile.delete()
        }
        if (defaultThumb.exists()) {
            defaultThumb.delete()
        }
        val recordedThumb = resolveThumbnailFile(entry)
        if (recordedThumb != null && recordedThumb.exists()) {
            recordedThumb.delete()
        }
        return mainDeleted
    }

    private fun openSourceInputStream(uri: Uri): InputStream? {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: return null
            return FileInputStream(File(path))
        }
        return appContext.contentResolver.openInputStream(uri)
    }

    private data class DeleteSourceOutcome(
        val deleted: Boolean,
        val pendingDeleteUri: Uri? = null,
        val recoverableIntentSender: IntentSender? = null,
    )

    private fun tryDeleteOriginalVideo(contentUri: Uri): DeleteSourceOutcome {
        if (contentUri.scheme.equals("file", ignoreCase = true)) {
            val path = contentUri.path ?: return DeleteSourceOutcome(deleted = false)
            val file = File(path)
            val removed = !file.exists() || file.delete()
            return DeleteSourceOutcome(deleted = removed)
        }

        if (!contentUri.scheme.equals("content", ignoreCase = true)) {
            return DeleteSourceOutcome(deleted = false)
        }

        return try {
            val rows = appContext.contentResolver.delete(contentUri, null, null)
            if (rows > 0) {
                DeleteSourceOutcome(deleted = true)
            } else {
                // 未删除到记录时，若处于 Android 11+ 则回传 URI 交由系统确认框处理
                val pending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) contentUri else null
                DeleteSourceOutcome(deleted = false, pendingDeleteUri = pending)
            }
        } catch (recoverable: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                DeleteSourceOutcome(deleted = false, pendingDeleteUri = contentUri)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                recoverable is RecoverableSecurityException
            ) {
                DeleteSourceOutcome(
                    deleted = false,
                    recoverableIntentSender = recoverable.userAction.actionIntent.intentSender,
                )
            } else {
                DeleteSourceOutcome(deleted = false)
            }
        } catch (_: Exception) {
            DeleteSourceOutcome(deleted = false)
        }
    }

    private data class ExtractedVideoMeta(
        val thumbnailSaved: Boolean,
        val durationMs: Long,
        val width: Int,
        val height: Int,
    )

    /**
     * 提取智能预览封面帧与基础分辨率/时长，将封面压缩保存到 App 内部私密缩略图目录：
     * 优先在时长 12%（暗帧自动跳 28%/45%）处取帧并在原生失败时回退 FFmpeg，最后再以系统 `loadThumbnail` 兜底。
     */
    private fun extractThumbnailAndMeta(
        contentUri: Uri,
        targetFile: File,
        originalFilePath: String = "",
        knownDurationMs: Long = 0L,
    ): ExtractedVideoMeta {
        var bitmap: Bitmap? = null
        var durationMs = knownDurationMs.coerceAtLeast(0L)
        var width = 0
        var height = 0

        try {
            val preview = VideoMediaInspector.extractBestPreviewFrame(
                context = appContext,
                uri = contentUri,
                filePath = originalFilePath,
                maxDimensionPx = THUMBNAIL_MAX_PX,
                knownDurationMs = durationMs,
            )
            bitmap = preview.bitmap
            if (preview.durationMs > 0L) durationMs = preview.durationMs
            if (preview.width > 0) width = preview.width
            if (preview.height > 0) height = preview.height

            // 若仍缺少时长或分辨率（极少数仅含元数据或异常容器），用 FFmpeg 再补读一次
            if (durationMs <= 0L || width <= 0 || height <= 0) {
                val ffmpegMeta = VideoMediaInspector.readFfmpegMetadata(
                    context = appContext,
                    uri = contentUri,
                    filePath = originalFilePath,
                )
                if (ffmpegMeta != null) {
                    if (durationMs <= 0L && ffmpegMeta.durationMs > 0L) durationMs = ffmpegMeta.durationMs
                    if (width <= 0 && ffmpegMeta.width > 0) width = ffmpegMeta.width
                    if (height <= 0 && ffmpegMeta.height > 0) height = ffmpegMeta.height
                }
            }

            // 最终兜底：若上述抽帧路径均未产出封面，再尝试系统缓存的 loadThumbnail
            if (bitmap == null &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                contentUri.scheme.equals("content", ignoreCase = true)
            ) {
                bitmap = runCatching {
                    appContext.contentResolver.loadThumbnail(
                        contentUri,
                        Size(THUMBNAIL_MAX_PX, THUMBNAIL_MAX_PX),
                        null,
                    )
                }.getOrNull()
            }

            val rawBitmap = bitmap
            val saved = if (rawBitmap != null) {
                val scaled = VideoMediaInspector.scaleBitmapDownIfNeeded(rawBitmap, THUMBNAIL_MAX_PX)
                try {
                    FileOutputStream(targetFile).use { fos ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_JPEG_QUALITY, fos)
                    }
                    true
                } finally {
                    if (scaled !== rawBitmap) {
                        scaled.recycle()
                    }
                }
            } else {
                false
            }
            return ExtractedVideoMeta(
                thumbnailSaved = saved,
                durationMs = durationMs,
                width = width,
                height = height,
            )
        } catch (_: Exception) {
            targetFile.delete()
            return ExtractedVideoMeta(
                thumbnailSaved = false,
                durationMs = durationMs,
                width = width,
                height = height,
            )
        } finally {
            bitmap?.recycle()
        }
    }

    private fun guessVideoMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "ts", "m2ts" -> "video/mp2t"
            "flv" -> "video/x-flv"
            "3gp" -> "video/3gpp"
            else -> "video/mp4"
        }
    }

    /**
     * 单个视频的批量导入请求参数。
     */
    data class ImportVideoRequest(
        val contentUri: Uri,
        val displayName: String,
        val originalRelativePath: String,
        val durationMs: Long,
        val originalFilePath: String = "",
        val mimeType: String = "",
        val width: Int = 0,
        val height: Int = 0,
        val targetFolderId: String? = null,
    )

    companion object {
        const val VAULT_DIR_NAME = "vault"
        const val THUMBS_DIR_NAME = "thumbs"
        const val HIDDEN_ROOT_DIR_NAME = ".LiquidPlayer"
        const val PRIVATE_FOLDER_NAME = ".privateFolder"
        const val PUBLIC_EXPORT_DIR_NAME = "LiquidPlayer"
        const val HIDDEN_FILE_EXTENSION = ".lhide"
        const val ENCRYPTED_FILE_EXTENSION = ".lvault"
        private const val THUMBNAIL_MAX_PX = 512
        private const val THUMBNAIL_JPEG_QUALITY = 82
        private const val CUSTOM_COVER_SAVE_MAX_PX = 720
        private const val CUSTOM_COVER_JPEG_QUALITY = 85
        private val DEFAULT_EXPORT_RELATIVE_PATH = "${Environment.DIRECTORY_MOVIES}/$PUBLIC_EXPORT_DIR_NAME/"

        /**
         * 校验 vaultId 格式，禁止包含路径分隔符或相对路径片段。
         */
        fun validateVaultId(vaultId: String): String {
            val trimmed = vaultId.trim()
            require(
                trimmed.isNotEmpty() &&
                    !trimmed.contains("..") &&
                    !trimmed.contains('/') &&
                    !trimmed.contains('\\'),
            ) {
                "非法的保险箱视频标识: $vaultId"
            }
            return trimmed
        }
    }
}
