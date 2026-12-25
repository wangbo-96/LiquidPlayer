package com.github.wangbo96.liquidplayer.cast

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

/**
 * DLNA 协议解析（SSDP / UPnP XML / SOAP / DIDL-Lite / HTTP Range）及本地 HTTP 206 流服务单元测试。
 */
class DlnaProtocolTest {

    @Test
    fun `buildMSearchPacket 包含标准 SSDP 组播头与搜索目标`() {
        val raw = String(
            DlnaDiscoveryParser.buildMSearchPacket(
                searchTarget = DlnaDiscoveryParser.AV_TRANSPORT_SERVICE_TYPE,
                mxSeconds = 3,
            ),
            Charsets.UTF_8,
        )
        assertTrue(raw.startsWith("M-SEARCH * HTTP/1.1\r\n"))
        assertTrue(raw.contains("HOST: 239.255.255.250:1900\r\n"))
        assertTrue(raw.contains("MAN: \"ssdp:discover\"\r\n"))
        assertTrue(raw.contains("MX: 3\r\n"))
        assertTrue(raw.contains("ST: urn:schemas-upnp-org:service:AVTransport:1\r\n"))
        assertTrue(raw.endsWith("\r\n\r\n"))
    }

    @Test
    fun `parseSsdpResponseHeaders 大小写无关解析 LOCATION 与忽略 M-SEARCH 回环`() {
        val response = """
            HTTP/1.1 200 OK
            CACHE-CONTROL: max-age=1800
            location: http://192.168.1.88:49152/description.xml
            ST: urn:schemas-upnp-org:service:AVTransport:1
            USN: uuid:tv-living-room::urn:schemas-upnp-org:service:AVTransport:1
        """.trimIndent().replace("\n", "\r\n")

        val headers = DlnaDiscoveryParser.parseSsdpResponseHeaders(response)
        assertEquals("http://192.168.1.88:49152/description.xml", headers["LOCATION"])
        assertEquals("urn:schemas-upnp-org:service:AVTransport:1", headers["ST"])
        assertTrue(headers["USN"]?.contains("uuid:tv-living-room") == true)

        val selfEcho = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n\r\n"
        assertTrue(DlnaDiscoveryParser.parseSsdpResponseHeaders(selfEcho).isEmpty())
    }

    @Test
    fun `parseDeviceDescriptionXml 正确解析根设备与相对 controlURL`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <root xmlns="urn:schemas-upnp-org:device-1-0">
              <device>
                <deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType>
                <friendlyName>客厅小米电视</friendlyName>
                <manufacturer>Xiaomi</manufacturer>
                <modelName>MiTV-AX1</modelName>
                <UDN>uuid:12345678-aaaa-bbbb-cccc-001122334455</UDN>
                <serviceList>
                  <service>
                    <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                    <serviceId>urn:upnp-org:serviceId:AVTransport</serviceId>
                    <controlURL>/upnp/control/AVTransport1</controlURL>
                  </service>
                  <service>
                    <serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>
                    <serviceId>urn:upnp-org:serviceId:RenderingControl</serviceId>
                    <controlURL>upnp/control/RenderingControl1</controlURL>
                  </service>
                </serviceList>
              </device>
            </root>
        """.trimIndent()

        val device = DlnaDiscoveryParser.parseDeviceDescriptionXml(
            xmlText = xml,
            locationUrl = "http://192.168.31.100:49152/desc/device.xml",
        )
        assertNotNull(device)
        assertEquals("uuid:12345678-aaaa-bbbb-cccc-001122334455", device!!.udn)
        assertEquals("客厅小米电视", device.friendlyName)
        assertEquals("Xiaomi", device.manufacturer)
        assertEquals("MiTV-AX1", device.modelName)
        assertEquals("192.168.31.100", device.ipAddress)
        assertEquals("http://192.168.31.100:49152/upnp/control/AVTransport1", device.avTransportControlUrl)
        assertEquals("http://192.168.31.100:49152/desc/upnp/control/RenderingControl1", device.renderingControlUrl)
    }

    @Test
    fun `parseDeviceDescriptionXml 支持 URLBase 与嵌套子设备 MediaRenderer`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <root xmlns="urn:schemas-upnp-org:device-1-0">
              <URLBase>http://192.168.2.50:8200/</URLBase>
              <device>
                <friendlyName>客厅媒体盒</friendlyName>
                <manufacturer>Sony</manufacturer>
                <UDN>uuid:root-box-01</UDN>
                <deviceList>
                  <device>
                    <friendlyName>卧室投影仪</friendlyName>
                    <UDN>uuid:child-renderer-02</UDN>
                    <serviceList>
                      <service>
                        <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                        <controlURL>/ctl/AVTransport</controlURL>
                      </service>
                    </serviceList>
                  </device>
                </deviceList>
              </device>
            </root>
        """.trimIndent()

        val device = DlnaDiscoveryParser.parseDeviceDescriptionXml(
            xmlText = xml,
            locationUrl = "http://192.168.2.50:9999/rootDesc.xml",
        )
        assertNotNull(device)
        assertEquals("卧室投影仪", device!!.friendlyName)
        assertEquals("Sony", device.manufacturer)
        assertEquals("uuid:child-renderer-02", device.udn)
        assertEquals("http://192.168.2.50:8200/ctl/AVTransport", device.avTransportControlUrl)
        assertNull(device.renderingControlUrl)
    }

    @Test
    fun `formatRelTime 与 parseRelTime 双向时间解析准确`() {
        assertEquals("00:00:00", DlnaSoapProtocol.formatRelTime(0L))
        assertEquals("00:00:00", DlnaSoapProtocol.formatRelTime(-5000L))
        assertEquals("01:02:03", DlnaSoapProtocol.formatRelTime(((1 * 3600 + 2 * 60 + 3) * 1000L)))

        assertEquals(3723000L, DlnaSoapProtocol.parseRelTime("01:02:03"))
        assertEquals(3723450L, DlnaSoapProtocol.parseRelTime("1:02:03.45"))
        assertEquals(0L, DlnaSoapProtocol.parseRelTime("NOT_IMPLEMENTED"))
        assertEquals(0L, DlnaSoapProtocol.parseRelTime(""))
    }

    @Test
    fun `buildDidlLiteMetadata 与 buildSoapEnvelope 正确转义特殊字符`() {
        val didl = DlnaSoapProtocol.buildDidlLiteMetadata(
            mediaUrl = "http://192.168.1.5:43210/media/tok/Tom%20&%20Jerry.mp4",
            title = "Tom & Jerry <HD> \"2025\"",
            mimeType = "video/mp4",
            fileSizeBytes = 1048576L,
            durationMs = 95_000L,
        )
        assertTrue(didl.contains("<dc:title>Tom &amp; Jerry &lt;HD&gt; &quot;2025&quot;</dc:title>"))
        assertTrue(didl.contains("size=\"1048576\""))
        assertTrue(didl.contains("duration=\"00:01:35\""))
        assertTrue(didl.contains("http-get:*:video/mp4:"))

        val soap = DlnaSoapProtocol.buildSoapEnvelope(
            serviceType = DlnaDiscoveryParser.AV_TRANSPORT_SERVICE_TYPE,
            actionName = "SetAVTransportURI",
            arguments = listOf(
                "InstanceID" to "0",
                "CurrentURI" to "http://192.168.1.5:43210/media/tok/movie.mp4",
                "CurrentURIMetaData" to didl,
            ),
        )
        assertTrue(soap.contains("<u:SetAVTransportURI xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"))
        assertTrue(soap.contains("<InstanceID>0</InstanceID>"))
        assertTrue(soap.contains("&lt;DIDL-Lite"))
    }

    @Test
    fun `SOAP 响应解析 PositionInfo TransportInfo Volume 与 Fault`() {
        val positionXml = """
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
              <s:Body>
                <u:GetPositionInfoResponse xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                  <Track>1</Track>
                  <TrackDuration>01:30:00</TrackDuration>
                  <TrackURI>http://192.168.1.5:40000/media/abc/demo.mp4</TrackURI>
                  <RelTime>00:12:34</RelTime>
                </u:GetPositionInfoResponse>
              </s:Body>
            </s:Envelope>
        """.trimIndent()
        val pos = DlnaSoapProtocol.parsePositionInfo(positionXml)
        assertEquals(754_000L, pos.relTimeMs)
        assertEquals(5_400_000L, pos.trackDurationMs)
        assertEquals("http://192.168.1.5:40000/media/abc/demo.mp4", pos.trackUri)

        val transportXml = """
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
              <s:Body>
                <u:GetTransportInfoResponse xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                  <CurrentTransportState>PAUSED_PLAYBACK</CurrentTransportState>
                </u:GetTransportInfoResponse>
              </s:Body>
            </s:Envelope>
        """.trimIndent()
        assertEquals(DlnaTransportState.PAUSED_PLAYBACK, DlnaSoapProtocol.parseTransportInfo(transportXml))

        val volumeXml = """
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
              <s:Body>
                <u:GetVolumeResponse xmlns:u="urn:schemas-upnp-org:service:RenderingControl:1">
                  <CurrentVolume>68</CurrentVolume>
                </u:GetVolumeResponse>
              </s:Body>
            </s:Envelope>
        """.trimIndent()
        assertEquals(68, DlnaSoapProtocol.parseVolume(volumeXml))

        val faultXml = """
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
              <s:Body>
                <s:Fault>
                  <faultstring>UPnPError</faultstring>
                  <detail>
                    <UPnPError xmlns="urn:schemas-upnp-org:control-1-0">
                      <errorCode>716</errorCode>
                      <errorDescription>Resource not found</errorDescription>
                    </UPnPError>
                  </detail>
                </s:Fault>
              </s:Body>
            </s:Envelope>
        """.trimIndent()
        assertEquals("UPnP Error 716: Resource not found", DlnaSoapProtocol.parseSoapFault(faultXml))
    }

    @Test
    fun `HttpRangeParser 正确处理完整区间 开放区间 后缀区间 截断与越界`() {
        val total = 1000L

        assertEquals(HttpRangeParser.RangeParseResult.NoRange, HttpRangeParser.parseRangeHeader(null, total))
        assertEquals(
            HttpRangeParser.RangeParseResult.ValidRange(0L, 499L),
            HttpRangeParser.parseRangeHeader("bytes=0-499", total),
        )
        assertEquals(
            HttpRangeParser.RangeParseResult.ValidRange(500L, 999L),
            HttpRangeParser.parseRangeHeader("bytes=500-", total),
        )
        assertEquals(
            HttpRangeParser.RangeParseResult.ValidRange(800L, 999L),
            HttpRangeParser.parseRangeHeader("bytes=-200", total),
        )
        // end 超出总大小按 RFC 9110 截断到 total - 1
        assertEquals(
            HttpRangeParser.RangeParseResult.ValidRange(900L, 999L),
            HttpRangeParser.parseRangeHeader("bytes=900-5000", total),
        )
        // 越界与倒序区间返回 Unsatisfiable
        assertEquals(
            HttpRangeParser.RangeParseResult.Unsatisfiable,
            HttpRangeParser.parseRangeHeader("bytes=1000-1200", total),
        )
        assertEquals(
            HttpRangeParser.RangeParseResult.Unsatisfiable,
            HttpRangeParser.parseRangeHeader("bytes=400-100", total),
        )
        assertEquals(
            HttpRangeParser.RangeParseResult.Unsatisfiable,
            HttpRangeParser.parseRangeHeader("items=0-10", total),
        )

        // 验证中文文件名清洗为纯 ASCII 且保留正确扩展名
        assertEquals(
            "/media/deadbeef/video.mkv",
            HttpRangeParser.buildSafeMediaPath("deadbeef", "我的电影.mkv"),
        )
        assertEquals(
            "/media/deadbeef/demo_2025.mp4",
            HttpRangeParser.buildSafeMediaPath("deadbeef", "../demo 2025.mp4"),
        )
    }

    @Test
    fun `LocalMediaHttpServer 支持 HEAD 200 与 Range 206 分段精确传输及非法 Token 拦截`() {
        val tempFile = File.createTempFile("liquid_dlna_test_", ".mp4")
        val payload = ByteArray(1024) { index -> (index % 251).toByte() }
        tempFile.writeBytes(payload)

        val server = LocalMediaHttpServer()
        try {
            val streamUrl = server.startForFile(
                file = tempFile,
                displayName = "demo video.mp4",
                mimeType = "video/mp4",
                bindAddress = InetAddress.getLoopbackAddress(),
            )

            // 1. 验证 HEAD 返回 200 与正确 Content-Length / Accept-Ranges
            val headConn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 3_000
                readTimeout = 3_000
            }
            assertEquals(200, headConn.responseCode)
            assertEquals("1024", headConn.getHeaderField("Content-Length"))
            assertEquals("bytes", headConn.getHeaderField("Accept-Ranges"))
            headConn.disconnect()

            // 2. 验证 GET Range: bytes=100-299 返回 206 Partial Content 与精确字节片段
            val rangeConn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Range", "bytes=100-299")
                connectTimeout = 3_000
                readTimeout = 3_000
            }
            assertEquals(206, rangeConn.responseCode)
            assertEquals("bytes 100-299/1024", rangeConn.getHeaderField("Content-Range"))
            assertEquals("200", rangeConn.getHeaderField("Content-Length"))
            val partialBytes = rangeConn.inputStream.use { it.readBytes() }
            assertArrayEquals(payload.copyOfRange(100, 300), partialBytes)
            rangeConn.disconnect()

            // 3. 验证越界 Range 返回 416
            val badRangeConn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Range", "bytes=2000-2500")
                connectTimeout = 3_000
                readTimeout = 3_000
            }
            assertEquals(416, badRangeConn.responseCode)
            badRangeConn.disconnect()

            // 4. 验证伪造 Token 路径被 403 拒绝
            val forgedUrl = streamUrl.replace(Regex("/media/[0-9a-f]+/"), "/media/0000000000000000/")
            val forgedConn = (URL(forgedUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3_000
                readTimeout = 3_000
            }
            assertEquals(403, forgedConn.responseCode)
            forgedConn.disconnect()
        } finally {
            server.stop()
            tempFile.delete()
        }
    }
}
