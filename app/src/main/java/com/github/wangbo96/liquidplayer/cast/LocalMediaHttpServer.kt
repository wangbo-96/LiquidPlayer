package com.github.wangbo96.liquidplayer.cast

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

/**
 * 可按任意字节偏移随机定位读取的本地媒体数据源抽象。
 */
interface LocalMediaSource {
    val displayName: String
    val mimeType: String
    val contentLength: Long

    /**
     * 打开从 [startOffset] 字节开始的数据流；调用方负责关闭返回的 [InputStream]。
     */
    @Throws(IOException::class)
    fun openStreamAt(startOffset: Long): InputStream
}

/**
 * 基于本地普通文件的媒体数据源实现。
 */
class FileMediaSource(
    private val file: File,
    override val displayName: String = file.name,
    override val mimeType: String = HttpRangeParser.guessVideoMimeType(file.name),
) : LocalMediaSource {

    override val contentLength: Long
        get() = file.length()

    override fun openStreamAt(startOffset: Long): InputStream {
        val raf = RandomAccessFile(file, "r")
        if (startOffset > 0L) {
            raf.seek(startOffset)
        }
        return object : InputStream() {
            override fun read(): Int = raf.read()

            override fun read(b: ByteArray, off: Int, len: Int): Int = raf.read(b, off, len)

            override fun close() {
                raf.close()
            }
        }
    }
}

/**
 * 基于 Android ContentResolver Uri 的媒体数据源实现，支持系统相册视频零拷贝随机定位读取。
 */
class ContentUriMediaSource(
    private val context: Context,
    private val uri: Uri,
    override val displayName: String,
    override val mimeType: String,
    knownSize: Long = -1L,
) : LocalMediaSource {

    override val contentLength: Long = if (knownSize > 0L) {
        knownSize
    } else {
        queryContentLength(context, uri)
    }

    override fun openStreamAt(startOffset: Long): InputStream {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
        if (pfd != null) {
            return openSeekableDescriptorStream(pfd, startOffset)
        }

        // 少数自定义 Provider 不支持文件描述符，退回普通输入流跳过偏移
        val fallbackStream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("无法打开投屏媒体流: $uri")
        if (startOffset > 0L) {
            skipExactBytes(fallbackStream, startOffset)
        }
        return fallbackStream
    }

    private fun openSeekableDescriptorStream(
        pfd: ParcelFileDescriptor,
        startOffset: Long,
    ): InputStream {
        val fileInputStream = FileInputStream(pfd.fileDescriptor)
        try {
            if (startOffset > 0L) {
                try {
                    fileInputStream.channel.position(startOffset)
                } catch (_: IOException) {
                    skipExactBytes(fileInputStream, startOffset)
                }
            }
        } catch (error: Throwable) {
            runCatching { fileInputStream.close() }
            runCatching { pfd.close() }
            throw error
        }

        return object : InputStream() {
            override fun read(): Int = fileInputStream.read()

            override fun read(b: ByteArray, off: Int, len: Int): Int = fileInputStream.read(b, off, len)

            override fun close() {
                try {
                    fileInputStream.close()
                } finally {
                    pfd.close()
                }
            }
        }
    }

    private fun skipExactBytes(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val discard = ByteArray(16 * 1024)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
                continue
            }
            val read = input.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
            if (read == -1) {
                throw IOException("媒体流长度不足，无法定位至偏移量 $bytesToSkip")
            }
            remaining -= read
        }
    }

    private fun queryContentLength(context: Context, uri: Uri): Long {
        // 先查 MediaStore / OpenableColumns
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val size = cursor.getLong(idx)
                        if (size > 0L) {
                            return size
                        }
                    }
                }
            }
        }
        // 再尝试通过文件描述符 statSize 获取
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                if (pfd.statSize > 0L) {
                    return pfd.statSize
                }
            }
        }
        return -1L
    }
}

/**
 * HTTP Range 头解析与请求行解析工具（纯 JVM 实现，便于直接单元测试）。
 */
object HttpRangeParser {

    /**
     * HTTP Range 头解析结果。
     */
    sealed interface RangeParseResult {
        data object NoRange : RangeParseResult
        data class ValidRange(val start: Long, val endInclusive: Long) : RangeParseResult {
            val length: Long get() = endInclusive - start + 1L
        }
        data object Unsatisfiable : RangeParseResult
    }

    /**
     * 解析后的 HTTP 请求起始行。
     */
    data class HttpRequestLine(
        val method: String,
        val rawPath: String,
        val pathWithoutQuery: String,
        val protocol: String,
    )

    /**
     * 解析 HTTP 请求首行（例如 "GET /media/abc/movie.mp4 HTTP/1.1"）。
     */
    fun parseRequestLine(requestLine: String): HttpRequestLine? {
        val parts = requestLine.trim().split(' ').filter { it.isNotEmpty() }
        if (parts.size < 3) {
            return null
        }
        val method = parts[0].uppercase(Locale.US)
        val rawPath = parts[1]
        val pathWithoutQuery = rawPath.substringBefore('?')
        val protocol = parts[2]
        if (!protocol.startsWith("HTTP/", ignoreCase = true)) {
            return null
        }
        return HttpRequestLine(
            method = method,
            rawPath = rawPath,
            pathWithoutQuery = pathWithoutQuery,
            protocol = protocol,
        )
    }

    /**
     * 解析 HTTP `Range` 请求头，支持标准 `bytes=start-end`、`bytes=start-` 以及 `bytes=-suffix`。
     */
    fun parseRangeHeader(rangeHeader: String?, totalLength: Long): RangeParseResult {
        if (rangeHeader.isNullOrBlank()) {
            return RangeParseResult.NoRange
        }
        if (totalLength <= 0L) {
            return RangeParseResult.Unsatisfiable
        }

        val trimmed = rangeHeader.trim()
        if (!trimmed.startsWith("bytes=", ignoreCase = true)) {
            return RangeParseResult.Unsatisfiable
        }

        // 仅取第一段范围（DLNA 电视播放器均使用单段字节 Range 请求）
        val spec = trimmed.substring(6).substringBefore(',').trim()
        val dashIndex = spec.indexOf('-')
        if (dashIndex < 0) {
            return RangeParseResult.Unsatisfiable
        }

        val startPart = spec.substring(0, dashIndex).trim()
        val endPart = spec.substring(dashIndex + 1).trim()

        // 情况 1：后缀范围 bytes=-500（读取最后 500 字节）
        if (startPart.isEmpty()) {
            val suffixLength = endPart.toLongOrNull() ?: return RangeParseResult.Unsatisfiable
            if (suffixLength <= 0L) {
                return RangeParseResult.Unsatisfiable
            }
            val start = (totalLength - suffixLength).coerceAtLeast(0L)
            return RangeParseResult.ValidRange(start = start, endInclusive = totalLength - 1L)
        }

        val start = startPart.toLongOrNull() ?: return RangeParseResult.Unsatisfiable
        if (start < 0L || start >= totalLength) {
            return RangeParseResult.Unsatisfiable
        }

        // 情况 2：开放区间 bytes=start-
        if (endPart.isEmpty()) {
            return RangeParseResult.ValidRange(start = start, endInclusive = totalLength - 1L)
        }

        // 情况 3：闭区间 bytes=start-end（end 超出总长时按 RFC 9110 截断至 totalLength - 1）
        val parsedEnd = endPart.toLongOrNull() ?: return RangeParseResult.Unsatisfiable
        if (parsedEnd < start) {
            return RangeParseResult.Unsatisfiable
        }
        val clampedEnd = parsedEnd.coerceAtMost(totalLength - 1L)
        return RangeParseResult.ValidRange(start = start, endInclusive = clampedEnd)
    }

    /**
     * 构造带一次性安全 Token 的投屏路径：`/media/<token>/<safeAsciiName>`。
     * 将路径中的文件名统一清洗为纯 ASCII（保留原始扩展名），避免部分老旧电视端解析中文或百分号 URL 失败；
     * 电视界面展示的原始中文标题由 DIDL-Lite 元数据中的 `<dc:title>` 提供。
     */
    fun buildSafeMediaPath(token: String, displayName: String): String {
        val safeName = sanitizeDisplayName(displayName)
        return "/media/$token/$safeName"
    }

    /**
     * 根据文件名后缀推测常见视频 MIME 类型，确保电视端播放器能正确选择解码器。
     */
    fun guessVideoMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "ts", "m2ts", "mts" -> "video/mp2t"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "flv" -> "video/x-flv"
            "wmv" -> "video/x-ms-wmv"
            "3gp" -> "video/3gpp"
            "mpg", "mpeg" -> "video/mpeg"
            else -> "video/mp4"
        }
    }

    private fun sanitizeDisplayName(displayName: String): String {
        val base = displayName.substringAfterLast('/').substringAfterLast('\\').trim()
        if (base.isEmpty()) {
            return "video.mp4"
        }
        val dotIndex = base.lastIndexOf('.')
        val rawStem = if (dotIndex > 0) base.substring(0, dotIndex) else base
        val rawExt = if (dotIndex > 0 && dotIndex < base.length - 1) {
            base.substring(dotIndex + 1).filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }
                .lowercase(Locale.US)
        } else {
            ""
        }
        val asciiStem = rawStem
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_', '.')
            .take(48)
            .ifEmpty { "video" }
        val finalExt = rawExt.ifEmpty { "mp4" }
        return "$asciiStem.$finalExt"
    }
}

/**
 * 轻量协程本地媒体 HTTP 服务器：
 * - 仅绑定局域网 Wi-Fi IPv4 的随机可用端口，不暴露在公网或 0.0.0.0；
 * - 每次投屏生成一次性 128-bit 随机安全 Token 路径，校验不通过直接拒绝；
 * - 完整支持 HEAD 与 GET 的 HTTP 206 Partial Content 分段流，满足电视拖动进度条秒级响应；
 * - 断开投屏或发生异常时立即关闭所有连接与监听端口。
 */
class LocalMediaHttpServer {
    private val secureRandom = SecureRandom()
    private val activeSockets = CopyOnWriteArraySet<Socket>()
    private val lock = Any()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var activeSource: LocalMediaSource? = null

    @Volatile
    private var activePath: String? = null

    private var serverScope: CoroutineScope? = null
    private var acceptJob: Job? = null

    /**
     * 当前正在提供服务的完整局域网 HTTP 地址；未启动时为 null。
     */
    @Volatile
    var currentStreamUrl: String? = null
        private set

    /**
     * 启动本地流服务器并返回供电视拉流的一次性 URL。
     *
     * @param source 待分发的媒体数据源
     * @param bindAddress 可选显式绑定地址（生产环境留空自动绑定 Wi-Fi IPv4；单测可传入 loopback）
     */
    @Throws(IOException::class)
    fun start(
        source: LocalMediaSource,
        bindAddress: InetAddress? = null,
    ): String {
        if (source.contentLength <= 0L) {
            throw IOException("投屏媒体文件大小无效，无法启动本地 HTTP 流服务")
        }

        // 若已有旧投屏会话，先彻底停止并释放端口与旧 Token
        stop()

        val targetAddress = bindAddress
            ?: DlnaDeviceScanner.findLocalLanIpv4Address()
            ?: throw IOException("未检测到可用局域网 Wi-Fi IPv4 地址，请先连接无线局域网")

        val token = generateRandomToken()
        val mediaPath = HttpRangeParser.buildSafeMediaPath(token, source.displayName)
        val socket = ServerSocket(0, SERVER_BACKLOG, targetAddress)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        synchronized(lock) {
            serverSocket = socket
            activeSource = source
            activePath = mediaPath
            serverScope = scope
        }

        val hostIp = targetAddress.hostAddress ?: "127.0.0.1"
        val streamUrl = "http://$hostIp:${socket.localPort}$mediaPath"
        currentStreamUrl = streamUrl

        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val clientSocket = try {
                    socket.accept()
                } catch (_: SocketException) {
                    break
                } catch (_: IOException) {
                    break
                }

                activeSockets.add(clientSocket)
                launch {
                    try {
                        handleClient(clientSocket)
                    } finally {
                        activeSockets.remove(clientSocket)
                        runCatching { clientSocket.close() }
                    }
                }
            }
        }

        return streamUrl
    }

    /**
     * 便捷方法：直接共享 Android ContentResolver Uri。
     */
    @Throws(IOException::class)
    fun startForUri(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String = HttpRangeParser.guessVideoMimeType(displayName),
        knownSize: Long = -1L,
    ): String {
        val source = ContentUriMediaSource(
            context = context,
            uri = uri,
            displayName = displayName,
            mimeType = mimeType,
            knownSize = knownSize,
        )
        return start(source)
    }

    /**
     * 便捷方法：直接共享本地文件。
     */
    @Throws(IOException::class)
    fun startForFile(
        file: File,
        displayName: String = file.name,
        mimeType: String = HttpRangeParser.guessVideoMimeType(displayName),
        bindAddress: InetAddress? = null,
    ): String {
        val source = FileMediaSource(
            file = file,
            displayName = displayName,
            mimeType = mimeType,
        )
        return start(source, bindAddress)
    }

    /**
     * 立即停止服务，关闭监听端口和所有进行中的客户端传输连接，并清除一次性 Token。
     */
    fun stop() {
        val socketToClose: ServerSocket?
        val scopeToCancel: CoroutineScope?
        synchronized(lock) {
            socketToClose = serverSocket
            scopeToCancel = serverScope
            serverSocket = null
            serverScope = null
            acceptJob = null
            activeSource = null
            activePath = null
            currentStreamUrl = null
        }

        runCatching { socketToClose?.close() }
        for (client in activeSockets) {
            runCatching { client.close() }
        }
        activeSockets.clear()
        scopeToCancel?.cancel()
    }

    /**
     * 处理单个 HTTP 客户端请求（支持 HEAD 与 GET，完整实现 Range 206 分段传输）。
     */
    private fun handleClient(clientSocket: Socket) {
        clientSocket.soTimeout = CLIENT_READ_TIMEOUT_MS
        clientSocket.tcpNoDelay = true

        val input = BufferedInputStream(clientSocket.getInputStream())
        val output = BufferedOutputStream(clientSocket.getOutputStream())

        val requestLineRaw = readHttpLine(input) ?: return
        val requestLine = HttpRangeParser.parseRequestLine(requestLineRaw)
        if (requestLine == null) {
            writeErrorResponse(output, 400, "Bad Request")
            return
        }

        // 读取所有请求头直到空行
        val headers = LinkedHashMap<String, String>()
        var headerCount = 0
        while (headerCount < MAX_HEADER_LINES) {
            val line = readHttpLine(input) ?: break
            if (line.isEmpty()) {
                break
            }
            val colonIndex = line.indexOf(':')
            if (colonIndex > 0) {
                val key = line.substring(0, colonIndex).trim().lowercase(Locale.US)
                val value = line.substring(colonIndex + 1).trim()
                headers[key] = value
            }
            headerCount++
        }

        if (requestLine.method != "GET" && requestLine.method != "HEAD") {
            writeErrorResponse(output, 405, "Method Not Allowed")
            return
        }

        val expectedPath = activePath
        val source = activeSource
        if (expectedPath == null || source == null) {
            writeErrorResponse(output, 404, "Not Found")
            return
        }

        // 严格采用常量时间比对校验一次性安全 Token 路径，不匹配直接拒绝
        val pathMatched = MessageDigest.isEqual(
            requestLine.pathWithoutQuery.toByteArray(Charsets.UTF_8),
            expectedPath.toByteArray(Charsets.UTF_8),
        )
        if (!pathMatched) {
            writeErrorResponse(output, 403, "Forbidden")
            return
        }

        val totalLength = source.contentLength
        val rangeResult = HttpRangeParser.parseRangeHeader(headers["range"], totalLength)

        when (rangeResult) {
            HttpRangeParser.RangeParseResult.Unsatisfiable -> {
                val extra = "Content-Range: bytes */$totalLength\r\n"
                writeErrorResponse(output, 416, "Range Not Satisfiable", extra)
                return
            }

            HttpRangeParser.RangeParseResult.NoRange -> {
                writeMediaHeaders(
                    output = output,
                    statusCode = 200,
                    statusText = "OK",
                    mimeType = source.mimeType,
                    contentLength = totalLength,
                    contentRange = null,
                )
                if (requestLine.method == "GET") {
                    streamRangeBody(source, output, startOffset = 0L, bytesToSend = totalLength)
                }
            }

            is HttpRangeParser.RangeParseResult.ValidRange -> {
                val contentRange = "bytes ${rangeResult.start}-${rangeResult.endInclusive}/$totalLength"
                writeMediaHeaders(
                    output = output,
                    statusCode = 206,
                    statusText = "Partial Content",
                    mimeType = source.mimeType,
                    contentLength = rangeResult.length,
                    contentRange = contentRange,
                )
                if (requestLine.method == "GET") {
                    streamRangeBody(
                        source = source,
                        output = output,
                        startOffset = rangeResult.start,
                        bytesToSend = rangeResult.length,
                    )
                }
            }
        }
    }

    private fun writeMediaHeaders(
        output: BufferedOutputStream,
        statusCode: Int,
        statusText: String,
        mimeType: String,
        contentLength: Long,
        contentRange: String?,
    ) {
        val headerText = buildString {
            append("HTTP/1.1 $statusCode $statusText\r\n")
            append("Content-Type: $mimeType\r\n")
            append("Content-Length: $contentLength\r\n")
            if (contentRange != null) {
                append("Content-Range: $contentRange\r\n")
            }
            append("Accept-Ranges: bytes\r\n")
            append("transferMode.dlna.org: Streaming\r\n")
            append("contentFeatures.dlna.org: $DLNA_CONTENT_FEATURES\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        output.write(headerText.toByteArray(Charsets.US_ASCII))
        output.flush()
    }

    private fun streamRangeBody(
        source: LocalMediaSource,
        output: BufferedOutputStream,
        startOffset: Long,
        bytesToSend: Long,
    ) {
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var remaining = bytesToSend
        try {
            source.openStreamAt(startOffset).use { mediaStream ->
                while (remaining > 0L) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val readCount = mediaStream.read(buffer, 0, toRead)
                    if (readCount == -1) {
                        break
                    }
                    output.write(buffer, 0, readCount)
                    remaining -= readCount
                }
                output.flush()
            }
        } catch (_: IOException) {
            // 电视端拖动进度条或切源时会主动断开当前连接，属正常现象
        }
    }

    private fun writeErrorResponse(
        output: BufferedOutputStream,
        statusCode: Int,
        statusText: String,
        extraHeaders: String = "",
    ) {
        runCatching {
            val response = buildString {
                append("HTTP/1.1 $statusCode $statusText\r\n")
                append("Content-Length: 0\r\n")
                if (extraHeaders.isNotEmpty()) {
                    append(extraHeaders)
                }
                append("Connection: close\r\n")
                append("\r\n")
            }
            output.write(response.toByteArray(Charsets.US_ASCII))
            output.flush()
        }
    }

    private fun readHttpLine(input: InputStream): String? {
        val bytes = ByteArrayOutputStream(128)
        while (bytes.size() < MAX_LINE_BYTES) {
            val b = input.read()
            if (b == -1) {
                return if (bytes.size() == 0) null else bytes.toString(Charsets.UTF_8.name())
            }
            if (b == '\n'.code) {
                break
            }
            if (b != '\r'.code) {
                bytes.write(b)
            }
        }
        return bytes.toString(Charsets.UTF_8.name())
    }

    private fun generateRandomToken(): String {
        val raw = ByteArray(16)
        secureRandom.nextBytes(raw)
        val hex = StringBuilder(32)
        for (byte in raw) {
            hex.append(String.format(Locale.US, "%02x", byte.toInt() and 0xFF))
        }
        return hex.toString()
    }

    companion object {
        private const val SERVER_BACKLOG = 16
        private const val CLIENT_READ_TIMEOUT_MS = 10_000
        private const val STREAM_BUFFER_SIZE = 64 * 1024
        private const val MAX_HEADER_LINES = 64
        private const val MAX_LINE_BYTES = 4096
        private const val DLNA_CONTENT_FEATURES =
            "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000"
    }
}
