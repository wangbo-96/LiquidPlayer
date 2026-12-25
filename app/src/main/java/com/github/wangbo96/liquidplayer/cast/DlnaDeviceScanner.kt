package com.github.wangbo96.liquidplayer.cast

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 局域网中发现的 DLNA 投屏渲染设备信息。
 */
data class DlnaDevice(
    val udn: String,
    val friendlyName: String,
    val manufacturer: String,
    val modelName: String,
    val locationUrl: String,
    val avTransportControlUrl: String,
    val renderingControlUrl: String?,
    val avTransportServiceType: String = DlnaDiscoveryParser.AV_TRANSPORT_SERVICE_TYPE,
    val renderingControlServiceType: String? = DlnaDiscoveryParser.RENDERING_CONTROL_SERVICE_TYPE,
) {
    /**
     * 从设备描述地址提取局域网 IP 地址，便于在投屏列表中直观展示。
     */
    val ipAddress: String
        get() = runCatching { URI(locationUrl).host.orEmpty() }.getOrDefault("")
}

/**
 * SSDP 协议报文构建与 UPnP 设备描述 XML 解析工具（纯 JVM 实现，便于直接单元测试）。
 */
object DlnaDiscoveryParser {
    const val SSDP_MULTICAST_HOST = "239.255.255.250"
    const val SSDP_MULTICAST_PORT = 1900
    const val AV_TRANSPORT_SERVICE_TYPE = "urn:schemas-upnp-org:service:AVTransport:1"
    const val RENDERING_CONTROL_SERVICE_TYPE = "urn:schemas-upnp-org:service:RenderingControl:1"
    const val MEDIA_RENDERER_DEVICE_TYPE = "urn:schemas-upnp-org:device:MediaRenderer:1"

    /**
     * 构造标准的 SSDP M-SEARCH 组播探测报文。
     */
    fun buildMSearchPacket(
        searchTarget: String = AV_TRANSPORT_SERVICE_TYPE,
        mxSeconds: Int = 2,
    ): ByteArray {
        val safeMx = mxSeconds.coerceIn(1, 5)
        val payload = buildString {
            append("M-SEARCH * HTTP/1.1\r\n")
            append("HOST: $SSDP_MULTICAST_HOST:$SSDP_MULTICAST_PORT\r\n")
            append("MAN: \"ssdp:discover\"\r\n")
            append("MX: $safeMx\r\n")
            append("ST: $searchTarget\r\n")
            append("USER-AGENT: LiquidPlayer/1.0 UPnP/1.1\r\n")
            append("\r\n")
        }
        return payload.toByteArray(Charsets.UTF_8)
    }

    /**
     * 解析 SSDP UDP 响应报文头部，键名统一转为大写便于无视大小写读取。
     */
    fun parseSsdpResponseHeaders(rawPacket: String): Map<String, String> {
        val lines = rawPacket.split("\r\n", "\n")
        if (lines.isEmpty()) {
            return emptyMap()
        }
        // 仅接受 HTTP 200 响应或 NOTIFY 广播，忽略本机发出的 M-SEARCH 回环包
        val statusLine = lines.first().trim()
        val isResponse = statusLine.startsWith("HTTP/1.", ignoreCase = true) && statusLine.contains("200")
        val isNotify = statusLine.startsWith("NOTIFY ", ignoreCase = true)
        if (!isResponse && !isNotify) {
            return emptyMap()
        }

        val headers = LinkedHashMap<String, String>()
        for (index in 1 until lines.size) {
            val line = lines[index].trim()
            if (line.isEmpty()) {
                continue
            }
            val colonIndex = line.indexOf(':')
            if (colonIndex <= 0) {
                continue
            }
            val key = line.substring(0, colonIndex).trim().uppercase()
            val value = line.substring(colonIndex + 1).trim()
            if (key.isNotEmpty() && value.isNotEmpty()) {
                headers[key] = value
            }
        }
        return headers
    }

    /**
     * 解析设备 LOCATION 返回的 UPnP 描述 XML，提取设备名称、厂商、UDN 与控制地址。
     * 支持根设备及嵌套子设备（如 MediaRenderer 位于 deviceList 下）。
     */
    fun parseDeviceDescriptionXml(xmlText: String, locationUrl: String): DlnaDevice? {
        val trimmedXml = xmlText.trim()
        if (trimmedXml.isEmpty()) {
            return null
        }

        val document = try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                // 尽量关闭外部实体，兼容不同 Android DOM 实现不支持部分特性时静默忽略
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { isExpandEntityReferences = false }
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(trimmedXml)))
        } catch (_: Exception) {
            return null
        }

        val rootElement = document.documentElement ?: return null
        val urlBase = findDirectChildText(rootElement, "URLBase")?.takeIf { it.isNotBlank() } ?: locationUrl
        val rootDeviceElement = findDirectChildElement(rootElement, "device") ?: return null

        // 遍历根设备及所有子设备，找到第一个提供 AVTransport 服务的渲染设备
        val allDevices = collectDeviceElements(rootDeviceElement)
        for (deviceElement in allDevices) {
            val services = collectServices(deviceElement)
            val avTransport = services.firstOrNull {
                it.serviceType.contains("AVTransport", ignoreCase = true)
            } ?: continue

            val resolvedAvUrl = resolveControlUrl(urlBase, avTransport.controlUrl) ?: continue
            val renderingControl = services.firstOrNull {
                it.serviceType.contains("RenderingControl", ignoreCase = true)
            }
            val resolvedRenderingUrl = renderingControl?.let { resolveControlUrl(urlBase, it.controlUrl) }

            val friendlyName = findDirectChildText(deviceElement, "friendlyName")
                ?.takeIf { it.isNotBlank() }
                ?: findDirectChildText(rootDeviceElement, "friendlyName")
                ?.takeIf { it.isNotBlank() }
                ?: extractHostFallbackName(locationUrl)

            val manufacturer = findDirectChildText(deviceElement, "manufacturer")
                ?.takeIf { it.isNotBlank() }
                ?: findDirectChildText(rootDeviceElement, "manufacturer")
                .orEmpty()

            val modelName = findDirectChildText(deviceElement, "modelName")
                ?.takeIf { it.isNotBlank() }
                ?: findDirectChildText(rootDeviceElement, "modelName")
                .orEmpty()

            val udn = findDirectChildText(deviceElement, "UDN")
                ?.takeIf { it.isNotBlank() }
                ?: findDirectChildText(rootDeviceElement, "UDN")
                ?.takeIf { it.isNotBlank() }
                ?: resolvedAvUrl

            return DlnaDevice(
                udn = udn.trim(),
                friendlyName = friendlyName.trim(),
                manufacturer = manufacturer.trim(),
                modelName = modelName.trim(),
                locationUrl = locationUrl,
                avTransportControlUrl = resolvedAvUrl,
                renderingControlUrl = resolvedRenderingUrl,
                avTransportServiceType = avTransport.serviceType,
                renderingControlServiceType = renderingControl?.serviceType,
            )
        }
        return null
    }

    /**
     * 将 UPnP XML 中的相对或绝对 controlURL 解析为完整 HTTP URL。
     */
    fun resolveControlUrl(baseUrl: String, controlUrl: String): String? {
        val trimmedControl = controlUrl.trim()
        if (trimmedControl.isEmpty()) {
            return null
        }
        if (trimmedControl.startsWith("http://", ignoreCase = true) ||
            trimmedControl.startsWith("https://", ignoreCase = true)
        ) {
            return trimmedControl
        }
        return try {
            val baseUri = URI(baseUrl.trim())
            val normalizedControl = if (trimmedControl.startsWith("/")) {
                trimmedControl
            } else {
                "/$trimmedControl"
            }
            val resolved = if (baseUri.path.isNullOrEmpty() || trimmedControl.startsWith("/")) {
                baseUri.resolve(normalizedControl)
            } else {
                baseUri.resolve(trimmedControl)
            }
            resolved.toString()
        } catch (_: Exception) {
            null
        }
    }

    private data class ParsedService(
        val serviceType: String,
        val controlUrl: String,
    )

    private fun collectDeviceElements(deviceElement: Element): List<Element> {
        val result = mutableListOf(deviceElement)
        val deviceList = findDirectChildElement(deviceElement, "deviceList") ?: return result
        val childNodes = deviceList.childNodes
        for (i in 0 until childNodes.length) {
            val child = childNodes.item(i)
            if (child is Element && localTagName(child).equals("device", ignoreCase = true)) {
                result.addAll(collectDeviceElements(child))
            }
        }
        return result
    }

    private fun collectServices(deviceElement: Element): List<ParsedService> {
        val serviceList = findDirectChildElement(deviceElement, "serviceList") ?: return emptyList()
        val result = mutableListOf<ParsedService>()
        val childNodes = serviceList.childNodes
        for (i in 0 until childNodes.length) {
            val node = childNodes.item(i)
            if (node !is Element || !localTagName(node).equals("service", ignoreCase = true)) {
                continue
            }
            val serviceType = findDirectChildText(node, "serviceType")?.trim().orEmpty()
            val controlUrl = findDirectChildText(node, "controlURL")?.trim().orEmpty()
            if (serviceType.isNotEmpty() && controlUrl.isNotEmpty()) {
                result.add(ParsedService(serviceType = serviceType, controlUrl = controlUrl))
            }
        }
        return result
    }

    private fun findDirectChildElement(parent: Element, tagName: String): Element? {
        val childNodes = parent.childNodes
        for (i in 0 until childNodes.length) {
            val node = childNodes.item(i)
            if (node is Element && localTagName(node).equals(tagName, ignoreCase = true)) {
                return node
            }
        }
        return null
    }

    private fun findDirectChildText(parent: Element, tagName: String): String? {
        val element = findDirectChildElement(parent, tagName) ?: return null
        return element.textContent?.trim()
    }

    private fun localTagName(node: Node): String {
        val local = node.localName
        if (!local.isNullOrEmpty()) {
            return local
        }
        return node.nodeName.substringAfter(':')
    }

    private fun extractHostFallbackName(locationUrl: String): String {
        return try {
            val host = URI(locationUrl).host
            if (!host.isNullOrBlank()) "DLNA ($host)" else "DLNA Device"
        } catch (_: Exception) {
            "DLNA Device"
        }
    }
}

/**
 * 局域网 DLNA 设备扫描器：通过 UDP 组播 SSDP M-SEARCH 发现支持 AVTransport 的电视与盒子。
 */
class DlnaDeviceScanner(
    private val context: Context,
) {
    /**
     * 持续扫描指定时长，并在每解析出一台新设备时增量发送去重后的设备列表。
     */
    fun scanDevices(timeoutMs: Long = DEFAULT_SCAN_TIMEOUT_MS): Flow<List<DlnaDevice>> = channelFlow {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = runCatching {
            wifiManager?.createMulticastLock(MULTICAST_LOCK_TAG)?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        val seenLocations = ConcurrentHashMap.newKeySet<String>()
        val discoveredByUdn = ConcurrentHashMap<String, DlnaDevice>()
        var socket: DatagramSocket? = null

        try {
            socket = createLanBoundDatagramSocket()
            socket.soTimeout = SOCKET_READ_TIMEOUT_MS
            val multicastAddress = InetAddress.getByName(DlnaDiscoveryParser.SSDP_MULTICAST_HOST)

            val searchTargets = listOf(
                DlnaDiscoveryParser.AV_TRANSPORT_SERVICE_TYPE,
                DlnaDiscoveryParser.MEDIA_RENDERER_DEVICE_TYPE,
            )

            // 连续发送两轮探测包以降低无线网络 UDP 丢包率
            val senderJob = launch(Dispatchers.IO) {
                for (round in 0 until 2) {
                    if (!isActive) {
                        break
                    }
                    for (target in searchTargets) {
                        val packetBytes = DlnaDiscoveryParser.buildMSearchPacket(
                            searchTarget = target,
                            mxSeconds = 2,
                        )
                        val packet = DatagramPacket(
                            packetBytes,
                            packetBytes.size,
                            multicastAddress,
                            DlnaDiscoveryParser.SSDP_MULTICAST_PORT,
                        )
                        runCatching { socket.send(packet) }
                    }
                    if (round == 0) {
                        delay(SECOND_SEARCH_DELAY_MS)
                    }
                }
            }

            val deadlineMs = System.currentTimeMillis() + timeoutMs.coerceAtLeast(1_000L)
            val receiveBuffer = ByteArray(4096)

            coroutineScope {
                while (currentCoroutineContext().isActive && System.currentTimeMillis() < deadlineMs) {
                    val receivePacket = DatagramPacket(receiveBuffer, receiveBuffer.size)
                    try {
                        socket.receive(receivePacket)
                    } catch (_: SocketTimeoutException) {
                        continue
                    } catch (_: Exception) {
                        break
                    }

                    val rawText = String(receivePacket.data, 0, receivePacket.length, Charsets.UTF_8)
                    val headers = DlnaDiscoveryParser.parseSsdpResponseHeaders(rawText)
                    val locationUrl = headers["LOCATION"] ?: continue
                    if (!seenLocations.add(locationUrl)) {
                        continue
                    }

                    // 异步拉取设备 XML，避免某台响应慢的路由器或设备阻塞继续接收其他 UDP 包
                    launch(Dispatchers.IO) {
                        val device = fetchAndParseDevice(locationUrl) ?: return@launch
                        val dedupKey = device.udn.lowercase()
                        val previous = discoveredByUdn.putIfAbsent(dedupKey, device)
                        if (previous == null) {
                            val sortedSnapshot = discoveredByUdn.values
                                .sortedBy { it.friendlyName.lowercase() }
                            trySend(sortedSnapshot)
                        }
                    }
                }
            }

            senderJob.cancel()
        } finally {
            runCatching { socket?.close() }
            runCatching {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * 执行一次完整扫描并返回最终去重后的设备列表。
     */
    suspend fun scanDevicesOnce(timeoutMs: Long = DEFAULT_SCAN_TIMEOUT_MS): List<DlnaDevice> =
        withContext(Dispatchers.IO) {
            var latestDevices: List<DlnaDevice> = emptyList()
            scanDevices(timeoutMs).collect { devices ->
                latestDevices = devices
            }
            latestDevices
        }

    /**
     * 拉取并解析设备描述 XML。
     */
    private suspend fun fetchAndParseDevice(locationUrl: String): DlnaDevice? {
        return withTimeoutOrNull(XML_FETCH_TIMEOUT_MS) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(locationUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = XML_CONNECT_TIMEOUT_MS
                    readTimeout = XML_READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", "LiquidPlayer/1.0 UPnP/1.1")
                }
                if (connection.responseCode !in 200..299) {
                    return@withTimeoutOrNull null
                }
                val xmlText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                DlnaDiscoveryParser.parseDeviceDescriptionXml(xmlText, locationUrl)
            } catch (_: Exception) {
                null
            } finally {
                connection?.disconnect()
            }
        }
    }

    /**
     * 优先将 UDP Socket 绑定到局域网 Wi-Fi IPv4 网卡，避免手机同时开移动数据时组播走错网卡。
     */
    private fun createLanBoundDatagramSocket(): DatagramSocket {
        val lanAddress = findLocalLanIpv4Address()
        if (lanAddress != null) {
            val bound = runCatching { DatagramSocket(InetSocketAddress(lanAddress, 0)) }.getOrNull()
            if (bound != null) {
                return bound
            }
        }
        return DatagramSocket()
    }

    companion object {
        private const val MULTICAST_LOCK_TAG = "liquid_player_dlna_ssdp"
        private const val DEFAULT_SCAN_TIMEOUT_MS = 4_000L
        private const val SECOND_SEARCH_DELAY_MS = 600L
        private const val SOCKET_READ_TIMEOUT_MS = 400
        private const val XML_CONNECT_TIMEOUT_MS = 2_500
        private const val XML_READ_TIMEOUT_MS = 2_500
        private const val XML_FETCH_TIMEOUT_MS = 3_500L

        /**
         * 查找手机当前的局域网 Wi-Fi（或以太网）IPv4 地址，供 SSDP 绑定和本地 HTTP 流服务器复用。
         */
        fun findLocalLanIpv4Address(): InetAddress? {
            val interfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }
                .getOrNull()
                ?: return null

            var fallbackSiteLocal: InetAddress? = null
            for (networkInterface in interfaces) {
                if (!networkInterface.isUp || networkInterface.isLoopback || networkInterface.isVirtual) {
                    continue
                }
                val name = networkInterface.name.lowercase()
                val isPreferredLan = name.startsWith("wlan") ||
                    name.startsWith("wifi") ||
                    name.startsWith("eth") ||
                    name.startsWith("en")

                val addresses = networkInterface.inetAddresses.toList()
                for (address in addresses) {
                    if (address !is Inet4Address || address.isLoopbackAddress || address.isLinkLocalAddress) {
                        continue
                    }
                    if (isPreferredLan) {
                        return address
                    }
                    if (fallbackSiteLocal == null && address.isSiteLocalAddress) {
                        fallbackSiteLocal = address
                    }
                }
            }
            return fallbackSiteLocal
        }
    }
}
