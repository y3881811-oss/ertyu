package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

/**
 * 极简 DLNA 投屏（独立新文件）。
 * SSDP 发现局域网里的 MediaRenderer（电视盒子/智能电视），再通过 AVTransport SOAP 让电视播放本地 HTTP 地址。
 */
object DlnaCaster {

    data class Renderer(
        val name: String,
        val controlUrl: String,
        val serviceType: String,
        val location: String
    )

    suspend fun discover(timeoutMs: Long = 2500L): List<Renderer> = withContext(Dispatchers.IO) {
        val locations = ssdpSearch(timeoutMs)
        val out = ArrayList<Renderer>()
        for (loc in locations) {
            parseRenderer(loc)?.let { out.add(it) }
        }
        out
    }

    suspend fun play(
        renderer: Renderer,
        mediaUrl: String,
        title: String,
        mime: String = "video/mp4"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val meta = "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" " +
                "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
                "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">" +
                "<item id=\"1\" parentID=\"0\" restricted=\"1\">" +
                "<dc:title>${xmlEscape(title)}</dc:title>" +
                "<upnp:class>object.item.videoItem</upnp:class>" +
                "<res protocolInfo=\"http-get:*:$mime:*\">${xmlEscape(mediaUrl)}</res>" +
                "</item></DIDL-Lite>"
            val setUri = "<InstanceID>0</InstanceID>" +
                "<CurrentURI>${xmlEscape(mediaUrl)}</CurrentURI>" +
                "<CurrentURIMetaData>${xmlEscape(meta)}</CurrentURIMetaData>"
            if (!soap(renderer, "SetAVTransportURI", setUri)) {
                throw IllegalStateException("电视拒绝播放地址（SetAVTransportURI 失败）")
            }
            if (!soap(renderer, "Play", "<InstanceID>0</InstanceID><Speed>1</Speed>")) {
                throw IllegalStateException("电视无法开始播放（Play 失败）")
            }
        }
    }

    suspend fun stop(renderer: Renderer): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!soap(renderer, "Stop", "<InstanceID>0</InstanceID>")) {
                throw IllegalStateException("停止投屏失败")
            }
        }
    }

    // ==================== SSDP ====================

    private fun ssdpSearch(timeoutMs: Long): List<String> {
        val result = LinkedHashSet<String>()
        val sock = try {
            DatagramSocket()
        } catch (_: Exception) {
            return emptyList()
        }
        try {
            val msg = "M-SEARCH * HTTP/1.1\r\n" +
                "HOST: 239.255.255.250:1900\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: 3\r\n" +
                "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n"
            val addr = InetAddress.getByName("239.255.255.250")
            val data = msg.toByteArray()
            repeat(2) {
                try {
                    sock.send(DatagramPacket(data, data.size, addr, 1900))
                } catch (_: Exception) {
                }
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                val buf = ByteArray(4096)
                val packet = DatagramPacket(buf, buf.size)
                sock.soTimeout = (deadline - System.currentTimeMillis()).toInt().coerceAtLeast(50)
                try {
                    sock.receive(packet)
                } catch (_: Exception) {
                    break
                }
                val text = String(packet.data, 0, packet.length)
                text.lineSequence().firstOrNull { it.startsWith("LOCATION:", true) }
                    ?.substringAfter(':')?.trim()
                    ?.takeIf { it.startsWith("http://", true) }
                    ?.let { result.add(it) }
            }
        } catch (_: Exception) {
        } finally {
            try { sock.close() } catch (_: Exception) {}
        }
        return result.toList()
    }

    private fun parseRenderer(location: String): Renderer? {
        val xml = try {
            val conn = URL(location).openConnection() as HttpURLConnection
            conn.connectTimeout = 3000
            conn.readTimeout = 3000
            conn.requestMethod = "GET"
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            return null
        }
        val name = Regex("<friendlyName>([^<]*)</friendlyName>")
            .find(xml)?.groupValues?.get(1)?.trim()?.ifBlank { "DLNA 设备" } ?: "DLNA 设备"
        val serviceRegex = Regex("<service>([\\s\\S]*?)</service>", RegexOption.IGNORE_CASE)
        for (m in serviceRegex.findAll(xml)) {
            val s = m.groupValues[1]
            val type = Regex("<serviceType>([^<]*)</serviceType>").find(s)?.groupValues?.get(1)?.trim()
                ?: continue
            if (!type.contains("AVTransport", ignoreCase = true)) continue
            val control = Regex("<controlURL>([^<]*)</controlURL>").find(s)?.groupValues?.get(1)?.trim()
                ?: continue
            val url = try {
                URL(URL(location), control).toString()
            } catch (_: Exception) {
                continue
            }
            return Renderer(name, url, type, location)
        }
        return null
    }

    // ==================== SOAP ====================

    private fun soap(renderer: Renderer, action: String, args: String): Boolean {
        val body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
            "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
            "<s:Body><u:$action xmlns:u=\"${renderer.serviceType}\">$args</u:$action></s:Body>" +
            "</s:Envelope>"
        return try {
            val conn = URL(renderer.controlUrl).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
            conn.setRequestProperty("SOAPACTION", "\"${renderer.serviceType}#$action\"")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            try { conn.inputStream?.close() } catch (_: Exception) {}
            conn.disconnect()
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    private fun xmlEscape(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
