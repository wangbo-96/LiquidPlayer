package com.github.wangbo96.liquidplayer.vault

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Size
import com.github.wangbo96.liquidplayer.data.db.VaultFolderDao
import com.github.wangbo96.liquidplayer.data.db.VaultFolderEntity
import com.github.wangbo96.liquidplayer.data.db.VaultVideoDao
import com.github.wangbo96.liquidplayer.data.db.VaultVideoEntity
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
    private const val STREAM_BUFFER_SIZE = 64 * 1024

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
 * 私密视频保险箱加密存储管理器：
 * - 所有密文与缩略图均存放在 App 内部私有沙盒 `context.filesDir/vault/`，系统相册与其他应用不可见；
 * - 移入时流式分块 AES-256-CTR 加密（主密钥受 Android Keystore 保护）并兼容 Android 11+ 分区存储删除；
 * - 导回相册时一键流式解密写回 `MediaStore.Video` 公共目录，确认落盘成功后再清理沙盒文件与数据库记录；
 * - 彻底删除时物理擦除密文、缩略图并同步删除 Room 数据库索引。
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
     * 获取保险箱根目录（确保目录与 .nomedia 防扫描标记存在）。
     */
    fun ensureVaultDirectories(): File {
        if (!vaultDir.exists()) {
            vaultDir.mkdirs()
        }
        if (!thumbsDir.exists()) {
            thumbsDir.mkdirs()
        }
        val nomedia = File(vaultDir, ".nomedia")
        if (!nomedia.exists()) {
            runCatching { nomedia.createNewFile() }
        }
        return vaultDir
    }

    /**
     * 根据 [vaultId] 解析保险箱内部密文文件路径，同时防止路径穿越攻击。
     */
    fun resolveVaultFile(vaultId: String): File {
        val safeId = validateVaultId(vaultId)
        return File(vaultDir, "$safeId$ENCRYPTED_FILE_EXTENSION")
    }

    /**
     * 根据数据库记录 [entity] 解析实际密文文件。
     */
    fun resolveEncryptedFile(entity: VaultVideoEntity): File {
        val fileName = entity.encryptedFileName.trim()
        if (fileName.isNotEmpty() && !fileName.contains('/') && !fileName.contains('\\') && !fileName.contains("..")) {
            return File(vaultDir, fileName)
        }
        return resolveVaultFile(entity.vaultId)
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
     * 将单个视频流式加密导入私密保险箱，生成私有缩略图、写入 Room 索引并尝试安全删除原文件。
     *
     * 若在 Android 11+ 分区存储下没有直接删除外部原文件的权限，本方法不会失败，
     * 而是返回 `pendingDeleteUri`，由页面调用 [createDeleteRequestIntentSender] 弹出系统删除确认框。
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
    ): VaultImportResult = withContext(Dispatchers.IO) {
        ensureVaultDirectories()

        // 校验目标文件夹是否仍然有效，若已被删除则自动回落至保险箱根目录
        val resolvedFolderId = targetFolderId?.takeIf { id ->
            id.isNotBlank() && (vaultFolderDao == null || vaultFolderDao.getById(id) != null)
        }

        val vaultId = UUID.randomUUID().toString()
        val encryptedFileName = "$vaultId$ENCRYPTED_FILE_EXTENSION"
        val thumbnailFileName = "$vaultId.jpg"
        val encryptedFile = File(vaultDir, encryptedFileName)
        val thumbFile = File(thumbsDir, thumbnailFileName)

        // 先在原文件被删除前提取视频封面缩略图与补充分辨率/时长元数据
        val extractedMeta = extractThumbnailAndMeta(contentUri, thumbFile)

        val header = try {
            val inputStream = openSourceInputStream(contentUri)
                ?: throw IOException("无法读取待加密视频: $contentUri")
            inputStream.use { stream ->
                VaultCipherFormat.encryptStreamToFile(
                    input = stream,
                    targetFile = encryptedFile,
                    keyWrapper = keyWrapper,
                )
            }
        } catch (error: Throwable) {
            encryptedFile.delete()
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
            encryptedFileName = encryptedFileName,
            thumbnailFileName = if (extractedMeta.thumbnailSaved) thumbnailFileName else null,
            originalSizeBytes = header.originalFileSize,
            durationMs = finalDuration.coerceAtLeast(0L),
            width = finalWidth.coerceAtLeast(0),
            height = finalHeight.coerceAtLeast(0),
            importedAtMs = System.currentTimeMillis(),
            lastPositionMs = 0L,
            lastPlayedAtMs = 0L,
            folderId = resolvedFolderId,
        )

        try {
            vaultVideoDao?.upsert(entity)
        } catch (error: Throwable) {
            encryptedFile.delete()
            thumbFile.delete()
            throw error
        }

        val deleteOutcome = tryDeleteOriginalVideo(contentUri)
        VaultImportResult(
            entity = entity,
            sourceDeleted = deleteOutcome.deleted,
            pendingDeleteUri = deleteOutcome.pendingDeleteUri,
            recoverableIntentSender = deleteOutcome.recoverableIntentSender,
        )
    }

    /**
     * 批量移入保险箱辅助方法，汇总所有待系统确认删除的 URI 列表以便一次性拉起系统授权框。
     */
    suspend fun importVideosToVault(
        items: List<ImportVideoRequest>,
    ): VaultImportBatchResult = withContext(Dispatchers.IO) {
        val imported = mutableListOf<VaultVideoEntity>()
        val failed = LinkedHashMap<Uri, String>()
        val pendingDeletes = mutableListOf<Uri>()
        val recoverableSenders = mutableListOf<IntentSender>()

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
                )
                imported.add(result.entity)
                if (result.pendingDeleteUri != null) {
                    pendingDeletes.add(result.pendingDeleteUri)
                }
                if (result.recoverableIntentSender != null) {
                    recoverableSenders.add(result.recoverableIntentSender)
                }
            } catch (error: Exception) {
                failed[item.contentUri] = error.message ?: "加密移入失败"
            }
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
     * 单个视频流式解密导回 MediaStore.Video 公共目录。
     */
    private fun exportSingleVideo(entry: VaultVideoEntity): Uri {
        val encryptedFile = resolveEncryptedFile(entry)
        if (!encryptedFile.exists() || !encryptedFile.isFile) {
            throw IOException("保险箱密文文件不存在: ${entry.displayName}")
        }

        val mimeType = entry.mimeType.ifBlank { guessVideoMimeType(entry.displayName) }
        val safeName = entry.displayName.ifBlank { "liquid_export_${entry.vaultId}.mp4" }
        val resolver = appContext.contentResolver

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (entry.durationMs > 0L) {
                    put(MediaStore.Video.Media.DURATION, entry.durationMs)
                }
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    normalizeExportRelativePath(entry.originalRelativePath),
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            } else {
                // Android 7-9（API 24-28）需要显式提供公共目录路径以确保 MediaStore.openOutputStream 可写
                @Suppress("DEPRECATION")
                val exportDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "LiquidPlayer",
                )
                if (!exportDir.exists()) {
                    exportDir.mkdirs()
                }
                val legacyTarget = resolveUniqueExportFile(exportDir, safeName)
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
            ?: throw IOException("无法在系统相册中创建导出目标文件")

        try {
            val outputStream = resolver.openOutputStream(insertedUri)
                ?: throw IOException("无法打开相册输出流")
            outputStream.use { out ->
                VaultCipherFormat.decryptFileToStream(
                    encryptedFile = encryptedFile,
                    output = out,
                    keyWrapper = keyWrapper,
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, publishValues, null, null)
            }
            return insertedUri
        } catch (error: Throwable) {
            // 导出失败时清理相册中不完整的占位条目，绝不删除保险箱密文
            runCatching { resolver.delete(insertedUri, null, null) }
            throw error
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
     * 提取视频封面帧与基础分辨率/时长，将封面压缩保存到 App 内部私密缩略图目录。
     */
    private fun extractThumbnailAndMeta(contentUri: Uri, targetFile: File): ExtractedVideoMeta {
        var bitmap: Bitmap? = null
        var durationMs = 0L
        var width = 0
        var height = 0

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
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

            val retriever = MediaMetadataRetriever()
            try {
                if (contentUri.scheme.equals("file", ignoreCase = true) && !contentUri.path.isNullOrBlank()) {
                    retriever.setDataSource(contentUri.path)
                } else {
                    retriever.setDataSource(appContext, contentUri)
                }
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0

                if (bitmap == null) {
                    bitmap = retriever.getFrameAtTime(
                        1_000_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    ) ?: retriever.frameAtTime
                }
            } catch (_: Exception) {
                // 元数据解析失败时不影响视频正常加密入箱
            } finally {
                runCatching { retriever.release() }
            }

            val rawBitmap = bitmap
            val saved = if (rawBitmap != null) {
                val scaled = scaleBitmapDownIfNeeded(rawBitmap, THUMBNAIL_MAX_PX)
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

    private fun scaleBitmapDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) {
            return bitmap
        }
        val ratio = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetWidth = (width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    /**
     * 规范化导出到 MediaStore 的相对目录：Android 10+ 仅允许写入 Movies/、DCIM/ 或 Pictures/ 公共根目录下。
     */
    private fun normalizeExportRelativePath(originalRelativePath: String): String {
        val normalized = originalRelativePath.trim().replace('\\', '/').trimStart('/')
        if (normalized.isEmpty()) {
            return DEFAULT_EXPORT_RELATIVE_PATH
        }
        val allowedRoots = listOf(
            "${Environment.DIRECTORY_MOVIES}/",
            "${Environment.DIRECTORY_DCIM}/",
            "${Environment.DIRECTORY_PICTURES}/",
        )
        val isAllowed = allowedRoots.any { root ->
            normalized.startsWith(root, ignoreCase = true) ||
                normalized.equals(root.removeSuffix("/"), ignoreCase = true)
        }
        if (!isAllowed || normalized.contains("..")) {
            return DEFAULT_EXPORT_RELATIVE_PATH
        }
        return if (normalized.endsWith('/')) normalized else "$normalized/"
    }

    private fun resolveUniqueExportFile(directory: File, fileName: String): File {
        var candidate = File(directory, fileName)
        if (!candidate.exists()) {
            return candidate
        }
        val dotIndex = fileName.lastIndexOf('.')
        val stem = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val ext = if (dotIndex > 0) fileName.substring(dotIndex) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(directory, "${stem}_$counter$ext")
            counter++
        }
        return candidate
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
        const val ENCRYPTED_FILE_EXTENSION = ".lvault"
        private const val THUMBNAIL_MAX_PX = 512
        private const val THUMBNAIL_JPEG_QUALITY = 82
        private val DEFAULT_EXPORT_RELATIVE_PATH = "${Environment.DIRECTORY_MOVIES}/LiquidPlayer/"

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
