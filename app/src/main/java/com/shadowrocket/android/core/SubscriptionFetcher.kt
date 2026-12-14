package com.shadowrocket.android.core

import android.content.Context
import android.util.Base64
import com.shadowrocket.android.core.model.ConfigFileMeta
import com.shadowrocket.android.core.model.ProxyNode
import com.shadowrocket.android.core.parser.NodeUriParser
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fetches remote proxy subscriptions (sub:// or http(s)://) and remote .conf rule files.
 */
object SubscriptionFetcher {

    private const val USER_AGENT = "Shadowrocket/3445 CFNetwork/1494.0.7 Darwin/23.4.0"

    fun normalizeSubscriptionUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("sub://", ignoreCase = true)) {
            val encoded = trimmed.substring("sub://".length).substringBefore("#").substringBefore("?")
            val b64 = encoded.replace("-", "+").replace("_", "/")
            val padded = b64 + "=".repeat((4 - b64.length % 4) % 4)
            return runCatching {
                String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8).trim()
            }.getOrDefault(trimmed)
        }
        return trimmed
    }

    suspend fun fetchSubscription(rawUrl: String, groupName: String? = null): Result<List<ProxyNode>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = normalizeSubscriptionUrl(rawUrl)
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()

                val resolvedGroup = groupName?.takeIf { it.isNotBlank() }
                    ?: runCatching { URL(urlStr).host }.getOrDefault("订阅节点")

                val nodes = NodeUriParser.parseBatch(body).map { node ->
                    node.copy(subscriptionUrl = urlStr, group = resolvedGroup)
                }
                if (nodes.isEmpty()) {
                    throw IllegalStateException("未从订阅中解析到有效节点")
                }
                nodes
            }
        }

    suspend fun downloadConfig(rawUrl: String): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = rawUrl.trim()
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()

                val pathName = runCatching {
                    URL(urlStr).path.substringAfterLast('/').takeIf { it.endsWith(".conf") }
                }.getOrNull() ?: "remote_${SimpleDateFormat("MMdd_HHmm", Locale.US).format(Date())}.conf"

                pathName to body
            }
        }
}

/**
 * Persistent storage for local .conf files under filesDir/configs/.
 */
object ConfigFileStorage {
    private const val DIR_NAME = "configs"
    private const val PREF_ACTIVE = "active_config_file"
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    private fun dir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun ensureDefaultConfig(context: Context) {
        val defaultFile = File(dir(context), "default.conf")
        if (!defaultFile.exists() || defaultFile.length() == 0L) {
            val raw = AssetLoader.loadDefaultConfigRaw(context)
            defaultFile.writeText(raw, Charsets.UTF_8)
        }
    }

    fun restoreDefaultConfig(context: Context): String {
        val raw = AssetLoader.loadDefaultConfigRaw(context)
        File(dir(context), "default.conf").writeText(raw, Charsets.UTF_8)
        setActiveConfigName(context, "default.conf")
        return raw
    }

    fun getActiveConfigName(context: Context): String {
        return context.getSharedPreferences("shadowrocket_prefs", Context.MODE_PRIVATE)
            .getString(PREF_ACTIVE, "default.conf") ?: "default.conf"
    }

    fun setActiveConfigName(context: Context, name: String) {
        context.getSharedPreferences("shadowrocket_prefs", Context.MODE_PRIVATE)
            .edit().putString(PREF_ACTIVE, name).apply()
    }

    fun saveConfig(context: Context, fileName: String, content: String): File {
        val safeName = if (fileName.endsWith(".conf")) fileName else "$fileName.conf"
        val file = File(dir(context), safeName)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun deleteConfig(context: Context, fileName: String): Boolean {
        if (fileName == "default.conf") return false
        val deleted = File(dir(context), fileName).delete()
        if (deleted && getActiveConfigName(context) == fileName) {
            setActiveConfigName(context, "default.conf")
        }
        return deleted
    }

    fun listConfigs(context: Context): List<ConfigFileMeta> {
        ensureDefaultConfig(context)
        val activeName = getActiveConfigName(context)
        val files = dir(context).listFiles { f -> f.isFile && f.name.endsWith(".conf") }
            ?.sortedWith(compareBy<File> { it.name != "default.conf" }.thenBy { it.name.lowercase() })
            ?: emptyList()

        return files.map { f ->
            val kb = String.format(Locale.US, "%.1f KB", f.length() / 1024.0)
            ConfigFileMeta(
                fileName = f.name,
                modifiedText = dateFmt.format(Date(f.lastModified())),
                sizeText = kb,
                isDefault = f.name == "default.conf",
                isActive = f.name == activeName,
                rawContent = runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("")
            )
        }
    }
}

/**
 * Lightweight embedded HTTP server for "Wi-Fi 上传" (mirrors iOS GCDWebServer / DLWWebUploader).
 */
class LocalWifiUploadServer(
    private val context: Context,
    private val port: Int = 8080,
    private val onConfigUploaded: (String) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    private var job: Job? = null

    fun start(scope: CoroutineScope): Boolean {
        if (serverSocket != null) return true
        return try {
            val ss = ServerSocket(port)
            serverSocket = ss
            job = scope.launch(Dispatchers.IO) {
                while (isActive && !ss.isClosed) {
                    try {
                        val client = ss.accept()
                        launch { handleClient(client) }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0) ?: "GET"
            var contentLength = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }

            if (method == "POST" && contentLength > 0 && contentLength < 5_000_000) {
                val buf = CharArray(contentLength)
                var total = 0
                while (total < contentLength) {
                    val read = reader.read(buf, total, contentLength - total)
                    if (read <= 0) break
                    total += read
                }
                val body = String(buf, 0, total)
                val name = "wifi_${SimpleDateFormat("HHmmss", Locale.US).format(Date())}.conf"
                ConfigFileStorage.saveConfig(context, name, body)
                onConfigUploaded(name)
                sendHtml(s, "200 OK", "<h3>Uploaded $name successfully!</h3><a href='/'>Back</a>")
                return
            }

            val configs = ConfigFileStorage.listConfigs(context)
            val listHtml = configs.joinToString("") { "<li><b>${it.fileName}</b> (${it.sizeText})</li>" }
            val html = """
                <!DOCTYPE html><html><head><meta charset="utf-8"><title>Shadowrocket Wi-Fi Upload</title>
                <style>body{font-family:-apple-system,sans-serif;max-width:640px;margin:32px auto;padding:0 16px;background:#f5f5f5;}
                .card{background:#fff;padding:20px;border-radius:10px;}button{background:#2473BD;color:#fff;border:0;padding:10px 18px;border-radius:8px;cursor:pointer;}
                textarea{width:100%;height:220px;font-family:monospace;}</style></head>
                <body><div class="card"><h2>Shadowrocket Wi-Fi 配置管理</h2>
                <ul>$listHtml</ul>
                <form method="POST" action="/upload"><p>粘贴 .conf 配置内容并上传：</p>
                <textarea name="content" placeholder="[General]..."></textarea><br/><br/>
                <button type="submit">上传配置</button></form></div></body></html>
            """.trimIndent()
            sendHtml(s, "200 OK", html)
        }
    }

    private fun sendHtml(socket: Socket, status: String, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(header.toByteArray(Charsets.UTF_8))
            write(bytes)
            flush()
        }
    }

    companion object {
        fun getLocalWifiIpAddress(): String {
            return try {
                val ifaces = NetworkInterface.getNetworkInterfaces()
                while (ifaces.hasMoreElements()) {
                    val iface = ifaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            return addr.hostAddress ?: "127.0.0.1"
                        }
                    }
                }
                "127.0.0.1"
            } catch (_: Exception) {
                "127.0.0.1"
            }
        }
    }
}
