package com.shadowrocket.android.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class AppearanceMode(val label: String) {
    DEFAULT("默认"),
    LIGHT("浅色"),
    DARK("深色")
}

@Serializable
enum class LatencyTestMethod(val label: String, val subtitle: String) {
    CONNECT("CONNECT", "通过 HTTP/TCP 连接握手测试节点实际可用延迟"),
    PING("PING", "通过 TCP 端口直连测试服务器往返延迟")
}

@Serializable
data class ConfigFileMeta(
    val fileName: String,
    val modifiedText: String,
    val sizeText: String,
    val isDefault: Boolean = false,
    val isActive: Boolean = false,
    val rawContent: String = ""
)

@Serializable
data class ModuleItem(
    val id: String,
    val name: String,
    val description: String,
    val enabled: Boolean = false
)

@Serializable
data class LogEntry(
    val id: String,
    val timestamp: String,
    val method: String,
    val host: String,
    val rule: String,
    val policy: RulePolicy,
    val durationMs: Long,
    val isDns: Boolean = false
)

@Serializable
data class AppSettings(
    val language: String = "默认",
    val appearanceMode: AppearanceMode = AppearanceMode.DEFAULT,
    val legacyStyle: Boolean = false,
    val customAccentHex: String = "#2473BD",
    val customNavBarHex: String = "#2473BD",
    val testMethod: LatencyTestMethod = LatencyTestMethod.CONNECT,
    val testUrl: String = "http://www.gstatic.com/generate_204",
    val enableFallback: Boolean = false,
    val enforceRoutes: Boolean = false,
    val includeAllNetworks: Boolean = false,
    val includeLocalNetworks: Boolean = true,
    val compatibilityMode: Boolean = false,
    val proxyShareEnabled: Boolean = false,
    val proxySharePort: Int = 1082,
    val locationPermission: Boolean = false,
    val notificationPermission: Boolean = true,
    val pasteboardPermission: Boolean = false, // When false, paste icon shows on Home header just like iOS!
    val vpnReminder: Boolean = false,
    val moderatedPolicy: Boolean = true,
    val autorotate: Boolean = true,
    val hapticFeedback: Boolean = true,
    val logsAutoDelete: Boolean = true,
    val overwriteExisting: Boolean = false,
    val autoRename: Boolean = true,
    val enableStatsArchive: Boolean = false
)
