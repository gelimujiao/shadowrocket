package com.shadowrocket.android.core.model

import kotlinx.serialization.Serializable

/**
 * Exact Global Routing options from iOS DLWRoutingViewController.
 */
@Serializable
enum class RoutingMode(val title: String, val subtitle: String, val iosKey: String) {
    CONFIG("配置", "根据配置文件规则转发流量。", "Config"),
    PROXY("代理", "所有流量均通过代理节点转发。", "Proxy"),
    DIRECT("直连", "不使用代理转发流量。", "Direct"),
    SCENE("场景", "根据场景转发流量。", "Scene")
}

@Serializable
enum class RuleType {
    DOMAIN,
    DOMAIN_SUFFIX,
    DOMAIN_KEYWORD,
    IP_CIDR,
    IP_CIDR6,
    GEOIP,
    USER_AGENT,
    FINAL,
    RULE_SET;

    companion object {
        fun fromString(str: String): RuleType? = when (str.trim().uppercase()) {
            "DOMAIN" -> DOMAIN
            "DOMAIN-SUFFIX" -> DOMAIN_SUFFIX
            "DOMAIN-KEYWORD" -> DOMAIN_KEYWORD
            "IP-CIDR" -> IP_CIDR
            "IP-CIDR6" -> IP_CIDR6
            "GEOIP" -> GEOIP
            "USER-AGENT" -> USER_AGENT
            "FINAL" -> FINAL
            "RULE-SET" -> RULE_SET
            else -> null
        }
    }
}

@Serializable
enum class RulePolicy {
    DIRECT,
    PROXY,
    REJECT;

    companion object {
        fun fromString(str: String): RulePolicy = when (str.trim().uppercase()) {
            "DIRECT" -> DIRECT
            "REJECT", "REJECT-TINYGIF", "REJECT-DROP" -> REJECT
            else -> PROXY
        }
    }
}

@Serializable
data class RuleItem(
    val type: RuleType,
    val pattern: String,
    val policy: RulePolicy,
    val noResolve: Boolean = false,
    val comment: String? = null
)

@Serializable
data class RuleMatchResult(
    val input: String,
    val matchedRule: RuleItem?,
    val finalPolicy: RulePolicy,
    val matchReason: String
)
