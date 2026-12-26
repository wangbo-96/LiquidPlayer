package com.github.wangbo96.liquidplayer.vault

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import com.github.wangbo96.liquidplayer.data.db.LiquidDatabase
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.RandomAccessFile
import javax.crypto.Cipher

/**
 * Media3 私密保险箱流式解密数据源：
 *
 * URI 契约：`liquidvault://<vaultId>`（可使用 [buildUri] 构造）。
 * 依托 `AES/CTR/NoPadding` 计数器数学偏移公式（`blockOffset = position / 16` + 块内余数步进），
 * 直接在密文文件上按任意 `dataSpec.position` 毫秒级随机寻址流式解密，全程绝不落地临时明文视频文件。
 */
@OptIn(UnstableApi::class)
class VaultCipherDataSource(
    private val vaultDir: File,
    private val keyWrapper: VaultKeyWrapper = AndroidKeyStoreVaultKeyWrapper(),
    private val fileResolver: ((String) -> File?)? = null,
) : BaseDataSource(/* isNetwork = */ false) {

    private var currentUri: Uri? = null
    private var randomAccessFile: RandomAccessFile? = null
    private var decryptCipher: Cipher? = null
    private var bytesRemaining: Long = 0L
    private var opened: Boolean = false
    private val readBuffer = ByteArray(DECRYPT_CHUNK_SIZE)

    @Throws(IOException::class)
    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        val uri = dataSpec.uri
        if (!isVaultUri(uri)) {
            throw DataSourceException(
                IllegalArgumentException("VaultCipherDataSource 仅支持 $SCHEME:// 协议，当前收到: $uri"),
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            )
        }

        val vaultId = extractVaultId(uri)
            ?: throw DataSourceException(
                IllegalArgumentException("无法从 URI 解析有效的 vaultId: $uri"),
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            )

        val vaultFile = resolveVaultFileForId(vaultId)
        val remaining = openEncryptedFile(
            encryptedFile = vaultFile,
            position = dataSpec.position,
            length = dataSpec.length,
        )
        currentUri = uri
        opened = true
        transferStarted(dataSpec)
        return remaining
    }

    /**
     * 解析指定 `vaultId` 对应的物理文件（优先自定义/数据库解析器，未命中时回退至旧版 `vaultDir`）。
     */
    internal fun resolveVaultFileForId(vaultId: String): File {
        return fileResolver?.invoke(vaultId)
            ?: VaultCipherFormat.resolveVaultFileInDir(vaultDir, vaultId)
    }

    /**
     * 打开指定保险箱文件并按 [position] 与 [length] 定位：
     * - 旧版 `.lvault` 密文文件自动初始化 AES-CTR 随机寻址解密器；
     * - 新版 `.lhide` 未加密隐藏文件直接按明文偏移读取，零解密开销。
     */
    @Throws(IOException::class)
    internal fun openEncryptedFile(
        encryptedFile: File,
        position: Long,
        length: Long = C.LENGTH_UNSET.toLong(),
    ): Long {
        if (!encryptedFile.exists() || !encryptedFile.isFile) {
            throw DataSourceException(
                FileNotFoundException("保险箱视频文件不存在: ${encryptedFile.name}"),
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            )
        }

        var raf: RandomAccessFile? = null
        var unwrappedKey: ByteArray? = null
        try {
            val isEncrypted = VaultCipherFormat.isEncryptedVaultFile(encryptedFile)
            raf = RandomAccessFile(encryptedFile, "r")

            val originalFileSize: Long
            val cipher: Cipher?
            if (isEncrypted) {
                val header = VaultCipherFormat.readHeader(raf)
                if (position < 0L || position > header.originalFileSize) {
                    throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
                }
                unwrappedKey = keyWrapper.unwrap(header.wrapIv, header.wrappedKey)
                cipher = VaultCipherFormat.initDecryptCipherAtPosition(
                    fileKey = unwrappedKey,
                    ctrIv = header.ctrIv,
                    bytePosition = position,
                )
                // 跳过 96 字节密文头部，精确定位到目标密文字节偏移
                raf.seek(VaultCipherFormat.HEADER_SIZE.toLong() + position)
                originalFileSize = header.originalFileSize
            } else {
                originalFileSize = raf.length()
                if (position < 0L || position > originalFileSize) {
                    throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
                }
                raf.seek(position)
                cipher = null
            }

            val availableBytes = originalFileSize - position
            bytesRemaining = if (length != C.LENGTH_UNSET.toLong()) {
                minOf(availableBytes, length)
            } else {
                availableBytes
            }

            randomAccessFile = raf
            decryptCipher = cipher
            return bytesRemaining
        } catch (error: IOException) {
            runCatching { raf?.close() }
            if (error is DataSourceException) {
                throw error
            }
            throw DataSourceException(error, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        } catch (error: Exception) {
            runCatching { raf?.close() }
            throw DataSourceException(error, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        } finally {
            unwrappedKey?.fill(0)
        }
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) {
            return 0
        }
        if (bytesRemaining == 0L) {
            return C.RESULT_END_OF_INPUT
        }

        val raf = randomAccessFile
            ?: throw DataSourceException(
                IOException("数据源尚未打开"),
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            )
        val cipher = decryptCipher
        if (cipher == null) {
            val bytesToRead = minOf(length.toLong(), bytesRemaining).toInt()
            val directRead = try {
                raf.read(buffer, offset, bytesToRead)
            } catch (error: IOException) {
                throw DataSourceException(error, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
            }
            if (directRead == -1) {
                return C.RESULT_END_OF_INPUT
            }
            bytesRemaining -= directRead
            if (opened) {
                bytesTransferred(directRead)
            }
            return directRead
        }

        val bytesToRead = minOf(
            length.toLong(),
            bytesRemaining,
            readBuffer.size.toLong(),
        ).toInt()

        val encryptedRead = try {
            raf.read(readBuffer, 0, bytesToRead)
        } catch (error: IOException) {
            throw DataSourceException(error, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        }

        if (encryptedRead == -1) {
            return C.RESULT_END_OF_INPUT
        }

        val decryptedCount = try {
            cipher.update(readBuffer, 0, encryptedRead, buffer, offset)
        } catch (error: Exception) {
            throw DataSourceException(error, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        }

        bytesRemaining -= decryptedCount
        if (opened) {
            bytesTransferred(decryptedCount)
        }
        return decryptedCount
    }

    override fun getUri(): Uri? = currentUri

    @Throws(IOException::class)
    override fun close() {
        currentUri = null
        decryptCipher = null
        bytesRemaining = 0L
        readBuffer.fill(0)
        try {
            randomAccessFile?.close()
        } catch (error: IOException) {
            throw DataSourceException(error, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        } finally {
            randomAccessFile = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }

    /**
     * 专用于 `liquidvault://` URI 的 Media3 [DataSource.Factory]。
     */
    class Factory(
        private val vaultDir: File,
        private val keyWrapper: VaultKeyWrapper = AndroidKeyStoreVaultKeyWrapper(),
        private val transferListener: TransferListener? = null,
        private val fileResolver: ((String) -> File?)? = null,
    ) : DataSource.Factory {

        constructor(
            context: Context,
            keyWrapper: VaultKeyWrapper = AndroidKeyStoreVaultKeyWrapper(),
            transferListener: TransferListener? = null,
        ) : this(
            vaultDir = File(context.applicationContext.filesDir, VaultCryptoStorage.VAULT_DIR_NAME),
            keyWrapper = keyWrapper,
            transferListener = transferListener,
            fileResolver = createDatabaseFileResolver(context.applicationContext),
        )

        override fun createDataSource(): DataSource {
            val dataSource = VaultCipherDataSource(
                vaultDir = vaultDir,
                keyWrapper = keyWrapper,
                fileResolver = fileResolver,
            )
            if (transferListener != null) {
                dataSource.addTransferListener(transferListener)
            }
            return dataSource
        }
    }

    /**
     * 自动按 URI 协议路由的组合 [DataSource.Factory]：
     * - 遇到 `liquidvault://<vaultId>` 自动交由 [VaultCipherDataSource] 流式解密；
     * - 其他普通协议（`content://`、`file://`、`asset://` 等）无缝委托给 [fallbackFactory]（默认 `DefaultDataSource.Factory`）。
     *
     * 推荐由 `LiquidPlayerController` 直接注入 `DefaultMediaSourceFactory`，让普通视频与保险箱私密视频共用同一套播放器。
     */
    class RoutingFactory(
        private val vaultFactory: DataSource.Factory,
        private val fallbackFactory: DataSource.Factory,
    ) : DataSource.Factory {

        constructor(
            context: Context,
            fallbackFactory: DataSource.Factory = DefaultDataSource.Factory(context.applicationContext),
            keyWrapper: VaultKeyWrapper = AndroidKeyStoreVaultKeyWrapper(),
        ) : this(
            vaultFactory = Factory(context = context, keyWrapper = keyWrapper),
            fallbackFactory = fallbackFactory,
        )

        override fun createDataSource(): DataSource {
            return RoutingVaultDataSource(
                vaultFactory = vaultFactory,
                fallbackFactory = fallbackFactory,
            )
        }
    }

    /**
     * 内部协议路由器实现：按 `open(dataSpec)` 时的 URI scheme 动态选择底层 DataSource。
     */
    private class RoutingVaultDataSource(
        private val vaultFactory: DataSource.Factory,
        private val fallbackFactory: DataSource.Factory,
    ) : DataSource {
        private val listeners = mutableListOf<TransferListener>()
        private var vaultDataSource: DataSource? = null
        private var fallbackDataSource: DataSource? = null
        private var activeDataSource: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            listeners.add(transferListener)
            vaultDataSource?.addTransferListener(transferListener)
            fallbackDataSource?.addTransferListener(transferListener)
        }

        @Throws(IOException::class)
        override fun open(dataSpec: DataSpec): Long {
            val delegate = if (isVaultUri(dataSpec.uri)) {
                vaultDataSource ?: vaultFactory.createDataSource().also { created ->
                    listeners.forEach(created::addTransferListener)
                    vaultDataSource = created
                }
            } else {
                fallbackDataSource ?: fallbackFactory.createDataSource().also { created ->
                    listeners.forEach(created::addTransferListener)
                    fallbackDataSource = created
                }
            }
            activeDataSource = delegate
            return delegate.open(dataSpec)
        }

        @Throws(IOException::class)
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return activeDataSource?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
        }

        override fun getUri(): Uri? = activeDataSource?.uri

        override fun getResponseHeaders(): Map<String, List<String>> {
            return activeDataSource?.responseHeaders ?: emptyMap()
        }

        @Throws(IOException::class)
        override fun close() {
            try {
                activeDataSource?.close()
            } finally {
                activeDataSource = null
            }
        }
    }

    companion object {
        const val SCHEME = "liquidvault"
        private const val DECRYPT_CHUNK_SIZE = 64 * 1024

        /**
         * 通过 Room `VaultVideo` 表同步解析物理文件（支持外部 `.LiquidPlayer/.privateFolder/`、
         * 回退应用目录以及旧版 `filesDir/vault/` 下的 `.lhide`/`.lvault`）；仅在 ExoPlayer 工作线程调用。
         */
        private fun createDatabaseFileResolver(appContext: Context): (String) -> File? {
            val database = LiquidDatabase.getInstance(appContext)
            val storage = VaultCryptoStorage(appContext, database.vaultVideoDao(), vaultFolderDao = database.vaultFolderDao())
            return { vaultId ->
                val entity = database.vaultVideoDao().getByIdSync(vaultId)
                entity?.let { storage.resolveEncryptedFile(it) }
            }
        }

        /**
         * 根据 [vaultId] 构造保险箱流式播放 URI：`liquidvault://<vaultId>`。
         */
        fun buildUri(vaultId: String): Uri {
            val safeId = VaultCryptoStorage.validateVaultId(vaultId)
            return Uri.parse("$SCHEME://$safeId")
        }

        /**
         * 判断给定 [uri] 是否指向私密保险箱流式密文。
         */
        fun isVaultUri(uri: Uri?): Boolean {
            return uri?.scheme.equals(SCHEME, ignoreCase = true)
        }

        /**
         * 从 `liquidvault://<vaultId>` 中安全解析 vaultId 并拦截路径穿越字符。
         */
        fun extractVaultId(uri: Uri): String? {
            if (!isVaultUri(uri)) {
                return null
            }
            val rawId = uri.host?.takeIf { it.isNotBlank() }
                ?: uri.path?.trim('/')?.takeIf { it.isNotBlank() }
                ?: return null
            return runCatching { VaultCryptoStorage.validateVaultId(rawId) }.getOrNull()
        }
    }
}
