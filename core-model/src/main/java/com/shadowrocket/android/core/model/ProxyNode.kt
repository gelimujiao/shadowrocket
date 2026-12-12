package com.shadowrocket.android.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ProxyProtocol(val scheme: String, val displayName: String, val shortLabel: String) {
    SHADOWSOCKS("ss", "Shadowsocks", "SHADOWSOCKS"),
    SHADOWSOCKS_R("ssr", "ShadowsocksR", "SHADOWSOCKSR"),
    VMESS("vmess", "VMess", "VMESS"),
    VLESS("vless", "VLESS", "VLESS"),
    TROJAN("trojan", "Trojan", "TROJAN"),
    HYSTERIA2("hysteria2", "Hysteria 2", "HYSTERIA2"),
    TUIC("tuic", "TUIC", "TUIC"),
    WIREGUARD("wireguard", "WireGuard", "WIREGUARD"),
    SNELL("snell", "Snell", "SNELL"),
    HTTP("http", "HTTP", "HTTP"),
    HTTPS("https", "HTTPS", "HTTPS"),
    SOCKS5("socks5", "Socks5", "SOCKS5"),
    SUBSCRIBE("sub", "Subscribe", "SUBSCRIBE");

    companion object {
        fun fromScheme(scheme: String): ProxyProtocol? {
            val lower = scheme.lowercase().removeSuffix("://")
            return entries.firstOrNull { it.scheme == lower }
                ?: when (lower) {
                    "hy2", "hysteria" -> HYSTERIA2
                    "socks" -> SOCKS5
                    else -> null
                }
        }
    }
}

@Serializable
data class ProxyNode(
    val id: String,
    val name: String,
    val protocol: ProxyProtocol,
    val server: String,
    val port: Int,
    val password: String = "",
    val method: String = "", // encryption method (e.g., aes-128-gcm, chacha20-poly1305)
    val uuid: String = "", // for vmess / vless / tuic
    val alterId: Int = 0,
    val network: String = "tcp", // tcp, ws, grpc, h2, quic
    val wsPath: String = "",
    val wsHost: String = "",
    val tlsEnabled: Boolean = false,
    val allowInsecure: Boolean = false,
    val sni: String = "",
    val alpn: List<String> = emptyList(),
    val flow: String = "", // xtls-rprx-vision
    val realityPublicKey: String = "",
    val realityShortId: String = "",
    val obfs: String = "", // http, tls, websocket, none
    val obfsHost: String = "",
    val udpRelay: Boolean = true,
    val tfo: Boolean = false,
    val flagCode: String = "WW", // ISO 3166-1 alpha-2 code for FlagKit (HK, JP, US, SG, WW...)
    val pingMs: Long = -1L, // -1 untested, -2 timeout, >=0 RTT ms
    val subscriptionUrl: String? = null,
    val group: String = "Local Servers"
) {
    /**
     * Exact uppercase subtitle shown beneath the node name in DLWServerTableViewCell.
     */
    fun detailTypeText(): String {
        val base = protocol.shortLabel
        return if (obfs.isNotEmpty() && obfs.lowercase() != "none") {
            "$base · ${obfs.uppercase()}"
        } else {
            base
        }
    }
}
