package com.github.wangbo96.liquidplayer.cast

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.xml.sax.InputSource
import java.io.File
import java.io.IOException
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * DLNA 远端设备传输状态。
 */
enum class DlnaTransportState {
    PLAYING,
    PAUSED_PLAYBACK,
    STOPPED,
    TRANSITIONING,
    NO_MEDIA_PRESENT,
    UNKNOWN,
}

/**
 * DLNA 设备当前播放进度快照。
 */
data class DlnaPositionInfo(
    val relTimeMs: Long,
    val trackDurationMs: Long,
    val trackUri: String = "",
)

/**
 * 投屏管理器的对外可观测 UI 会话状态。
 */
data class DlnaCastSessionState(
    val isScanning: Boolean = false,
    val discoveredDevices: List<DlnaDevice> = emptyList(),
    val connectedDevice: DlnaDevice? = null,
    val isConnecting: Boolean = false,
    val mediaTitle: String = "",
    val transportState: DlnaTransportState = DlnaTransportState.STOPPED,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 50,
    val errorMessage: String? = null,
) {
    val isConnected: Boolean get() = connectedDevice != null
    val isPlaying: Boolean get() = transportState == DlnaTransportState.PLAYING
}

/**
 * UPnP SOAP 请求拼装与响应解析工具（纯 JVM 实现，便于直接单元测试）。
 */
object DlnaSoapProtocol {
    private const val DLNA_FLAGS =
        "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000"

    /**
     * 对 XML 文本节点与属性值做标准转义。
     */
    fun escapeXml(input: String): String {
        val builder = StringBuilder(input.length + 16)
        for (ch in input) {
            when (ch) {
                '&' -> builder.append("&amp;")
                '<' -> builder.append("&lt;")
                '>' -> builder.append("&gt;")
                '"' -> builder.append("&quot;")
                '\'' -> builder.append("&apos;")
                else -> builder.append(ch)
            }
        }
        return builder.toString()
    }

    /**
     * 将毫秒时长格式化为 UPnP 标准 `HH:mm:ss` 时间串（供 Seek REL_TIME 与 DIDL-Lite 使用）。
     */
    fun formatRelTime(positionMs: Long): String {
        val totalSeconds = (positionMs.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    /**
     * 解析 UPnP 返回的 `H:mm:ss` / `HH:mm:ss` / `HH:mm:ss.SSS` 时间串为毫秒。
     */
    fun parseRelTime(timeStr: String?): Long {
        if (timeStr.isNullOrBlank()) {
            return 0L
        }
        val trimmed = timeStr.trim()
        if (trimmed.equals("NOT_IMPLEMENTED", ignoreCase = true)) {
            return 0L
        }

        val parts = trimmed.split(':')
        if (parts.size != 3) {
            return 0L
        }

        val hours = parts[0].toLongOrNull() ?: return 0L
        val minutes = parts[1].toLongOrNull() ?: return 0L
        val secPart = parts[2]
        val seconds: Long
        val millis: Long
        val dotIndex = secPart.indexOf('.')
        if (dotIndex >= 0) {
            seconds = secPart.substring(0, dotIndex).toLongOrNull() ?: return 0L
            val fracRaw = secPart.substring(dotIndex + 1).take(3).padEnd(3, '0')
            millis = fracRaw.toLongOrNull() ?: 0L
        } else {
            seconds = secPart.toLongOrNull() ?: return 0L
            millis = 0L
        }

        if (hours < 0L || minutes < 0L || seconds < 0L) {
            return 0L
        }
        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
    }

    /**
     * 构造 SetAVTransportURI 附带的 DIDL-Lite 视频元数据 XML。
     */
    fun buildDidlLiteMetadata(
        mediaUrl: String,
        title: String,
        mimeType: String,
        fileSizeBytes: Long,
        durationMs: Long,
    ): String {
        val escapedTitle = escapeXml(title.ifBlank { "Liquid Video" })
        val escapedUrl = escapeXml(mediaUrl)
        val safeMime = mimeType.ifBlank { "video/mp4" }
        val protocolInfo = "http-get:*:$safeMime:$DLNA_FLAGS"

        val resAttributes = buildString {
            append("protocolInfo=\"${escapeXml(protocolInfo)}\"")
            if (fileSizeBytes > 0L) {
                append(" size=\"$fileSizeBytes\"")
            }
            if (durationMs > 0L) {
                append(" duration=\"${formatRelTime(durationMs)}\"")
            }
        }

        return buildString {
            append("<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" ")
            append("xmlns:dc=\"http://purl.org/dc/elements/1.1/\" ")
            append("xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">")
            append("<item id=\"0\" parentID=\"-1\" restricted=\"1\">")
            append("<dc:title>$escapedTitle</dc:title>")
            append("<upnp:class>object.item.videoItem</upnp:class>")
            append("<res $resAttributes>$escapedUrl</res>")
            append("</item>")
            append("</DIDL-Lite>")
        }
    }

    /**
     * 构造标准 UPnP SOAP 1.1 请求信封。
     */
    fun buildSoapEnvelope(
        serviceType: String,
        actionName: String,
        arguments: List<Pair<String, String>>,
    ): String {
        return buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            append("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" ")
            append("s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">")
            append("<s:Body>")
            append("<u:$actionName xmlns:u=\"${escapeXml(serviceType)}\">")
            for ((name, value) in arguments) {
                append("<$name>${escapeXml(value)}</$name>")
            }
            append("</u:$actionName>")
            append("</s:Body>")
            append("</s:Envelope>")
        }
    }

    /**
     * 解析 GetPositionInfo 的 SOAP XML 响应。
     */
    fun parsePositionInfo(soapXml: String): DlnaPositionInfo {
        val doc = parseXmlDocument(soapXml)
        val relTimeText = doc?.let { findFirstTagText(it, "RelTime") }
        val durationText = doc?.let { findFirstTagText(it, "TrackDuration") }
        val trackUri = doc?.let { findFirstTagText(it, "TrackURI") }.orEmpty()
        return DlnaPositionInfo(
            relTimeMs = parseRelTime(relTimeText),
            trackDurationMs = parseRelTime(durationText),
            trackUri = trackUri,
        )
    }

    /**
     * 解析 GetTransportInfo 的 SOAP XML 响应。
     */
    fun parseTransportInfo(soapXml: String): DlnaTransportState {
        val doc = parseXmlDocument(soapXml) ?: return DlnaTransportState.UNKNOWN
        val stateText = findFirstTagText(doc, "CurrentTransportState")?.uppercase(Locale.US)
            ?: return DlnaTransportState.UNKNOWN
        return when (stateText) {
            "PLAYING" -> DlnaTransportState.PLAYING
            "PAUSED_PLAYBACK", "PAUSED_RECORDING" -> DlnaTransportState.PAUSED_PLAYBACK
            "STOPPED" -> DlnaTransportState.STOPPED
            "TRANSITIONING" -> DlnaTransportState.TRANSITIONING
            "NO_MEDIA_PRESENT" -> DlnaTransportState.NO_MEDIA_PRESENT
            else -> DlnaTransportState.UNKNOWN
        }
    }

    /**
     * 解析 GetVolume 的 SOAP XML 响应（范围裁剪至 0-100）。
     */
    fun parseVolume(soapXml: String): Int {
        val doc = parseXmlDocument(soapXml) ?: return 0
        val valueText = findFirstTagText(doc, "CurrentVolume") ?: return 0
        val parsed = valueText.toIntOrNull() ?: return 0
        return parsed.coerceIn(0, 100)
    }

    /**
     * 提取 SOAP 500 故障报文中的 UPnP 错误信息，便于诊断电视端拒播原因。
     */
    fun parseSoapFault(soapXml: String): String? {
        val doc = parseXmlDocument(soapXml) ?: return null
        val errorCode = findFirstTagText(doc, "errorCode")
        val errorDesc = findFirstTagText(doc, "errorDescription")
        val faultString = findFirstTagText(doc, "faultstring")
        if (errorCode != null || errorDesc != null) {
            return "UPnP Error ${errorCode.orEmpty()}: ${errorDesc.orEmpty()}".trim()
        }
        return faultString
    }

    private fun parseXmlDocument(xmlText: String): Document? {
        val trimmed = xmlText.trim()
        if (trimmed.isEmpty()) {
            return null
        }
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { isExpandEntityReferences = false }
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(trimmed)))
        } catch (_: Exception) {
            null
        }
    }

    private fun findFirstTagText(document: Document, localTagName: String): String? {
        val allNodes = document.getElementsByTagName("*")
        for (i in 0 until allNodes.length) {
            val node = allNodes.item(i)
            val name = node.localName ?: node.nodeName.substringAfter(':')
            if (name.equals(localTagName, ignoreCase = true)) {
                return node.textContent?.trim()
            }
        }
        return null
    }
}

/**
 * 标准 UPnP AVTransport / RenderingControl SOAP 控制客户端。
 */
class DlnaAvTransportClient {

    /**
     * 下发投屏媒体地址与 DIDL-Lite 元数据。
     */
    suspend fun setAvTransportUri(
        device: DlnaDevice,
        mediaUrl: String,
        title: String,
        mimeType: String,
        fileSizeBytes: Long,
        durationMs: Long,
    ): Result<Unit> {
        val didlMetadata = DlnaSoapProtocol.buildDidlLiteMetadata(
            mediaUrl = mediaUrl,
            title = title,
            mimeType = mimeType,
            fileSizeBytes = fileSizeBytes,
            durationMs = durationMs,
        )
        return sendSoapAction(
            controlUrl = device.avTransportControlUrl,
            serviceType = device.avTransportServiceType,
            actionName = "SetAVTransportURI",
            arguments = listOf(
                "InstanceID" to "0",
                "CurrentURI" to mediaUrl,
                "CurrentURIMetaData" to didlMetadata,
            ),
        ).map { }
    }

    /**
     * 命令远端设备开始播放。
     */
    suspend fun play(device: DlnaDevice): Result<Unit> {
        return sendSoapAction(
            controlUrl = device.avTransportControlUrl,
            serviceType = device.avTransportServiceType,
            actionName = "Play",
            arguments = listOf(
                "InstanceID" to "0",
                "Speed" to "1",
            ),
        ).map { }
    }

    /**
     * 命令远端设备暂停播放。
     */
    suspend fun pause(device: DlnaDevice): Result<Unit> {
        return sendSoapAction(
            controlUrl = device.avTransportControlUrl,
            serviceType = device.avTransportServiceType,
            actionName = "Pause",
            arguments = listOf("InstanceID" to "0"),
        ).map { }
    }

    /**
     * 命令远端设备按相对时间（REL_TIME, HH:mm:ss）跳转播放进度。
     */
    suspend fun seek(device: DlnaDevice, positionMs: Long): Result<Unit> {
        val targetTime = DlnaSoapProtocol.formatRelTime(positionMs)
        return sendSoapAction(
            controlUrl = device.avTransportControlUrl,
            serviceType = device.avTransportServiceType,
            actionName = "Seek",
            arguments = listOf(
                "InstanceID" to "0",
                "Unit" to "REL_TIME",
                "Target" to targetTime,
            ),
        ).map { }
    }

    /**
     * 命令远端设备停止当前投屏播放。
     */
    suspend fun stop(device: DlnaDevice): Result<Unit> {
        return sendSoapAction(
            controlUrl = device.avTransportControlUrl,
            serviceType = device.avTransportServiceType,
            actionName = "Stop",
            arguments = listOf("InstanceID" to "0"),
        ).map { }
    }

    /**
     * 查询远端设备当前播放进度与总时长。
     */
    suspend fun getPositionInfo(device: DlnaDevice): Result<DlnaPositionInfo> {
        return sendSoapAction(
            controlUrl = device.avTransportControlUrl,
            serviceType = device.avTransportServiceType,
            actionName = "GetPositionInfo",
            arguments = listOf("InstanceID" to "0"),
        ).map { responseXml ->
            DlnaSoapProtocol.parsePositionInfo(responseXml)
        }
    }

    /**
     * 查询远端设备当前播放传输状态（PLAYING / PAUSED_PLAYBACK / STOPPED 等）。
     */
    suspend fun getTransportInfo(device: DlnaDevice): Result<DlnaTransportState> {
        return sendSoapAction(
            controlUrl = device.avTransportControlUrl,
            serviceType = device.avTransportServiceType,
            actionName = "GetTransportInfo",
            arguments = listOf("InstanceID" to "0"),
        ).map { responseXml ->
            DlnaSoapProtocol.parseTransportInfo(responseXml)
        }
    }

    /**
     * 设置远端设备主声道音量（0-100）。
     */
    suspend fun setVolume(device: DlnaDevice, volumePercent: Int): Result<Unit> {
        val controlUrl = device.renderingControlUrl
            ?: return Result.failure(UnsupportedOperationException("目标设备未提供 RenderingControl 音量控制服务"))
        val serviceType = device.renderingControlServiceType
            ?: DlnaDiscoveryParser.RENDERING_CONTROL_SERVICE_TYPE
        val clampedVolume = volumePercent.coerceIn(0, 100)

        return sendSoapAction(
            controlUrl = controlUrl,
            serviceType = serviceType,
            actionName = "SetVolume",
            arguments = listOf(
                "InstanceID" to "0",
                "Channel" to "Master",
                "DesiredVolume" to clampedVolume.toString(),
            ),
        ).map { }
    }

    /**
     * 查询远端设备当前主声道音量（0-100）。
     */
    suspend fun getVolume(device: DlnaDevice): Result<Int> {
        val controlUrl = device.renderingControlUrl
            ?: return Result.failure(UnsupportedOperationException("目标设备未提供 RenderingControl 音量控制服务"))
        val serviceType = device.renderingControlServiceType
            ?: DlnaDiscoveryParser.RENDERING_CONTROL_SERVICE_TYPE

        return sendSoapAction(
            controlUrl = controlUrl,
            serviceType = serviceType,
            actionName = "GetVolume",
            arguments = listOf(
                "InstanceID" to "0",
                "Channel" to "Master",
            ),
        ).map { responseXml ->
            DlnaSoapProtocol.parseVolume(responseXml)
        }
    }

    /**
     * 发送标准 UPnP HTTP POST SOAP 请求。
     */
    private suspend fun sendSoapAction(
        controlUrl: String,
        serviceType: String,
        actionName: String,
        arguments: List<Pair<String, String>>,
    ): Result<String> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val bodyXml = DlnaSoapProtocol.buildSoapEnvelope(serviceType, actionName, arguments)
            val bodyBytes = bodyXml.toByteArray(Charsets.UTF_8)

            connection = (URL(controlUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = SOAP_CONNECT_TIMEOUT_MS
                readTimeout = SOAP_READ_TIMEOUT_MS
                setFixedLengthStreamingMode(bodyBytes.size)
                setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
                setRequestProperty("SOAPAction", "\"$serviceType#$actionName\"")
                setRequestProperty("Connection", "close")
                setRequestProperty("User-Agent", "LiquidPlayer/1.0 UPnP/1.1")
            }

            connection.outputStream.use { out ->
                out.write(bodyBytes)
                out.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                Result.success(responseText)
            } else {
                val faultDetail = DlnaSoapProtocol.parseSoapFault(responseText)
                val message = faultDetail ?: "SOAP 请求 $actionName 失败 (HTTP $code)"
                Result.failure(IOException(message))
            }
        } catch (error: Exception) {
            Result.failure(error)
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val SOAP_CONNECT_TIMEOUT_MS = 4_000
        private const val SOAP_READ_TIMEOUT_MS = 6_000
    }
}

/**
 * DLNA 局域网投屏统一编排管理器：
 * 串联设备扫描、本地 Range HTTP 流分发、SOAP 播放/进度/音量控制、定时状态轮询与一键断开清理。
 */
class DlnaCastManager(
    private val context: Context,
    private val scanner: DlnaDeviceScanner = DlnaDeviceScanner(context),
    private val httpServer: LocalMediaHttpServer = LocalMediaHttpServer(),
    private val transportClient: DlnaAvTransportClient = DlnaAvTransportClient(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _sessionState = MutableStateFlow(DlnaCastSessionState())
    val sessionState: StateFlow<DlnaCastSessionState> = _sessionState.asStateFlow()

    private var scanJob: Job? = null
    private var pollJob: Job? = null

    /**
     * 触发局域网 DLNA 设备扫描，扫描期间增量更新 [sessionState] 中的设备列表。
     */
    fun startScan(timeoutMs: Long = 4_000L) {
        scanJob?.cancel()
        scanJob = scope.launch {
            _sessionState.update { it.copy(isScanning = true, errorMessage = null) }
            try {
                scanner.scanDevices(timeoutMs).collect { devices ->
                    _sessionState.update { it.copy(discoveredDevices = devices) }
                }
            } catch (error: Exception) {
                _sessionState.update { it.copy(errorMessage = error.message) }
            } finally {
                _sessionState.update { it.copy(isScanning = false) }
            }
        }
    }

    /**
     * 立即停止设备扫描。
     */
    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _sessionState.update { it.copy(isScanning = false) }
    }

    /**
     * 将系统相册或 ContentResolver 中的视频投屏到指定 DLNA 设备。
     */
    suspend fun castVideo(
        device: DlnaDevice,
        uri: Uri,
        title: String,
        mimeType: String = HttpRangeParser.guessVideoMimeType(title),
        fileSizeBytes: Long = -1L,
        durationMs: Long = 0L,
        startPositionMs: Long = 0L,
    ): Result<Unit> {
        val source = ContentUriMediaSource(
            context = context,
            uri = uri,
            displayName = title,
            mimeType = mimeType,
            knownSize = fileSizeBytes,
        )
        return castMediaSource(
            device = device,
            source = source,
            title = title,
            durationMs = durationMs,
            startPositionMs = startPositionMs,
        )
    }

    /**
     * 将本地视频文件投屏到指定 DLNA 设备。
     */
    suspend fun castFile(
        device: DlnaDevice,
        file: File,
        title: String = file.name,
        mimeType: String = HttpRangeParser.guessVideoMimeType(file.name),
        durationMs: Long = 0L,
        startPositionMs: Long = 0L,
    ): Result<Unit> {
        val source = FileMediaSource(
            file = file,
            displayName = title,
            mimeType = mimeType,
        )
        return castMediaSource(
            device = device,
            source = source,
            title = title,
            durationMs = durationMs,
            startPositionMs = startPositionMs,
        )
    }

    /**
     * 切换远端设备的播放/暂停状态。
     */
    suspend fun togglePlayPause(): Result<Unit> {
        val current = _sessionState.value
        if (current.connectedDevice == null) {
            return Result.failure(IllegalStateException("当前未连接投屏设备"))
        }
        return if (current.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    /**
     * 恢复远端播放。
     */
    suspend fun play(): Result<Unit> {
        val device = _sessionState.value.connectedDevice
            ?: return Result.failure(IllegalStateException("当前未连接投屏设备"))
        return transportClient.play(device).onSuccess {
            _sessionState.update { it.copy(transportState = DlnaTransportState.PLAYING, errorMessage = null) }
        }.onFailure { error ->
            _sessionState.update { it.copy(errorMessage = error.message) }
        }
    }

    /**
     * 暂停远端播放。
     */
    suspend fun pause(): Result<Unit> {
        val device = _sessionState.value.connectedDevice
            ?: return Result.failure(IllegalStateException("当前未连接投屏设备"))
        return transportClient.pause(device).onSuccess {
            _sessionState.update { it.copy(transportState = DlnaTransportState.PAUSED_PLAYBACK, errorMessage = null) }
        }.onFailure { error ->
            _sessionState.update { it.copy(errorMessage = error.message) }
        }
    }

    /**
     * 拖动远端播放进度条至 [positionMs]（毫秒）。
     */
    suspend fun seekTo(positionMs: Long): Result<Unit> {
        val device = _sessionState.value.connectedDevice
            ?: return Result.failure(IllegalStateException("当前未连接投屏设备"))
        val safePosition = positionMs.coerceAtLeast(0L)
        return transportClient.seek(device, safePosition).onSuccess {
            _sessionState.update { it.copy(positionMs = safePosition, errorMessage = null) }
        }.onFailure { error ->
            _sessionState.update { it.copy(errorMessage = error.message) }
        }
    }

    /**
     * 设置远端设备音量（0-100）。
     */
    suspend fun setVolume(volumePercent: Int): Result<Unit> {
        val device = _sessionState.value.connectedDevice
            ?: return Result.failure(IllegalStateException("当前未连接投屏设备"))
        val clamped = volumePercent.coerceIn(0, 100)
        return transportClient.setVolume(device, clamped).onSuccess {
            _sessionState.update { it.copy(volume = clamped, errorMessage = null) }
        }.onFailure { error ->
            _sessionState.update { it.copy(errorMessage = error.message) }
        }
    }

    /**
     * 步进调节远端设备音量（如 +5 或 -5）。
     */
    suspend fun adjustVolume(delta: Int): Result<Unit> {
        val target = (_sessionState.value.volume + delta).coerceIn(0, 100)
        return setVolume(target)
    }

    /**
     * 一键断开投屏：向电视发送 Stop 指令、停止进度轮询并立刻关闭本地 HTTP 流服务。
     */
    suspend fun disconnect() {
        stopPolling()
        val previousDevice = _sessionState.value.connectedDevice
        if (previousDevice != null) {
            runCatching { transportClient.stop(previousDevice) }
        }
        httpServer.stop()
        _sessionState.update {
            it.copy(
                connectedDevice = null,
                isConnecting = false,
                mediaTitle = "",
                transportState = DlnaTransportState.STOPPED,
                positionMs = 0L,
                durationMs = 0L,
                errorMessage = null,
            )
        }
    }

    /**
     * 清理全部协程、停止扫描并关闭 HTTP 服务（在页面或应用生命周期结束时调用）。
     */
    fun release() {
        stopScan()
        stopPolling()
        httpServer.stop()
        scope.cancel()
    }

    private suspend fun castMediaSource(
        device: DlnaDevice,
        source: LocalMediaSource,
        title: String,
        durationMs: Long,
        startPositionMs: Long,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        stopPolling()
        _sessionState.update {
            it.copy(
                isConnecting = true,
                errorMessage = null,
            )
        }

        val mediaUrl = try {
            httpServer.start(source)
        } catch (error: Exception) {
            _sessionState.update {
                it.copy(isConnecting = false, errorMessage = error.message)
            }
            return@withContext Result.failure(error)
        }

        // 先尝试停止远端原有播放，忽略部分电视空闲时 Stop 报错
        runCatching { transportClient.stop(device) }

        val setUriResult = transportClient.setAvTransportUri(
            device = device,
            mediaUrl = mediaUrl,
            title = title,
            mimeType = source.mimeType,
            fileSizeBytes = source.contentLength,
            durationMs = durationMs,
        )
        if (setUriResult.isFailure) {
            httpServer.stop()
            val error = setUriResult.exceptionOrNull() ?: IOException("设置投屏地址失败")
            _sessionState.update { it.copy(isConnecting = false, errorMessage = error.message) }
            return@withContext Result.failure(error)
        }

        val playResult = transportClient.play(device)
        if (playResult.isFailure) {
            httpServer.stop()
            val error = playResult.exceptionOrNull() ?: IOException("启动远端播放失败")
            _sessionState.update { it.copy(isConnecting = false, errorMessage = error.message) }
            return@withContext Result.failure(error)
        }

        val initialVolume = transportClient.getVolume(device).getOrElse { _sessionState.value.volume }
        _sessionState.update {
            it.copy(
                connectedDevice = device,
                isConnecting = false,
                mediaTitle = title,
                transportState = DlnaTransportState.PLAYING,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                volume = initialVolume,
                errorMessage = null,
            )
        }

        // 若本地已播到一定进度，待电视端缓冲片刻后自动续播跳转
        if (startPositionMs > SEEK_AFTER_CAST_THRESHOLD_MS) {
            scope.launch {
                delay(SEEK_AFTER_CAST_DELAY_MS)
                if (_sessionState.value.connectedDevice?.udn == device.udn) {
                    transportClient.seek(device, startPositionMs)
                }
            }
        }

        startPolling(device)
        Result.success(Unit)
    }

    private fun startPolling(device: DlnaDevice) {
        stopPolling()
        pollJob = scope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                val activeDevice = _sessionState.value.connectedDevice
                if (activeDevice == null || activeDevice.udn != device.udn) {
                    break
                }

                val positionResult = transportClient.getPositionInfo(device)
                val transportResult = transportClient.getTransportInfo(device)

                _sessionState.update { current ->
                    val newPos = positionResult.getOrNull()?.relTimeMs ?: current.positionMs
                    val reportedDuration = positionResult.getOrNull()?.trackDurationMs ?: 0L
                    val newDuration = if (reportedDuration > 0L) reportedDuration else current.durationMs
                    val newState = transportResult.getOrNull() ?: current.transportState
                    current.copy(
                        positionMs = newPos,
                        durationMs = newDuration,
                        transportState = newState,
                    )
                }
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    companion object {
        private const val POLL_INTERVAL_MS = 1_000L
        private const val SEEK_AFTER_CAST_THRESHOLD_MS = 1_500L
        private const val SEEK_AFTER_CAST_DELAY_MS = 1_200L
    }
}
