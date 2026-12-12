package com.shadowrocket.android.core.parser

import com.shadowrocket.android.core.model.*

/**
 * Evaluates a domain or IPv4 address against parsed Shadowrocket rules,
 * powering the interactive "测试规则" (Test Rule) feature.
 */
object RuleMatcher {

    fun match(input: String, config: ShadowrocketConfig): RuleMatchResult {
        val clean = input.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
            .lowercase()

        if (clean.isEmpty()) {
            return RuleMatchResult(input, null, RulePolicy.DIRECT, "输入为空")
        }

        val ipInt = parseIpv4(clean)

        for (rule in config.rules) {
            val pat = rule.pattern.lowercase()
            val matched = when (rule.type) {
                RuleType.DOMAIN -> clean == pat
                RuleType.DOMAIN_SUFFIX -> clean == pat || clean.endsWith(".$pat")
                RuleType.DOMAIN_KEYWORD -> clean.contains(pat)
                RuleType.IP_CIDR -> ipInt != null && matchIpv4Cidr(ipInt, pat)
                RuleType.FINAL -> true
                else -> false
            }
            if (matched) {
                val reason = if (rule.type == RuleType.FINAL) {
                    "命中兜底规则 FINAL,${rule.policy.name}"
                } else {
                    "命中规则 ${rule.type.name.replace('_', '-')},${rule.pattern},${rule.policy.name}"
                }
                return RuleMatchResult(clean, rule, rule.policy, reason)
            }
        }

        return RuleMatchResult(clean, null, RulePolicy.PROXY, "未命中显式规则，回退默认策略 PROXY")
    }

    private fun parseIpv4(text: String): Long? {
        val parts = text.split(".")
        if (parts.size != 4) return null
        var res = 0L
        for (p in parts) {
            val octet = p.toIntOrNull() ?: return null
            if (octet !in 0..255) return null
            res = (res shl 8) or octet.toLong()
        }
        return res
    }

    private fun matchIpv4Cidr(ip: Long, cidr: String): Boolean {
        val parts = cidr.split("/")
        if (parts.size != 2) return false
        val base = parseIpv4(parts[0]) ?: return false
        val prefix = parts[1].toIntOrNull() ?: return false
        if (prefix !in 0..32) return false
        val mask = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
        return (ip and mask) == (base and mask)
    }
}
