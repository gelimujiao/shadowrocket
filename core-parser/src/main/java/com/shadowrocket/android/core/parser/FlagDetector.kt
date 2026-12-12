package com.shadowrocket.android.core.parser

/**
 * Detects ISO 3166-1 alpha-2 FlagKit codes from regional indicator emojis or node name keywords,
 * mirroring iOS DLWServerTableViewCell emojiFlag + stringByTrimmingFlag behavior.
 */
object FlagDetector {

    private val keywordMap = listOf(
        "HK" to listOf("香港", "hong kong", "hongkong", "hkg", " hk"),
        "TW" to listOf("台湾", "台灣", "taiwan", "tpe", " tw"),
        "JP" to listOf("日本", "东京", "大阪", "japan", "tokyo", "osaka", " jp"),
        "SG" to listOf("新加坡", "狮城", "singapore", " sg"),
        "US" to listOf("美国", "美國", "洛杉矶", "圣何塞", "西雅图", "纽约", "united states", "usa", " us"),
        "KR" to listOf("韩国", "韓國", "首尔", "korea", "seoul", " kr"),
        "GB" to listOf("英国", "英國", "伦敦", "united kingdom", "london", " uk", " gb"),
        "DE" to listOf("德国", "德國", "法兰克福", "germany", "frankfurt", " de"),
        "FR" to listOf("法国", "法國", "巴黎", "france", "paris", " fr"),
        "CA" to listOf("加拿大", "多伦多", "温哥华", "canada", " ca"),
        "AU" to listOf("澳大利亚", "澳洲", "悉尼", "australia", "sydney", " au"),
        "NL" to listOf("荷兰", "荷蘭", "阿姆斯特丹", "netherlands", " nl"),
        "RU" to listOf("俄罗斯", "俄羅斯", "莫斯科", "russia", " ru"),
        "IN" to listOf("印度", "孟买", "india", " in"),
        "TR" to listOf("土耳其", "turkey", " tr"),
        "BR" to listOf("巴西", "brazil", " br"),
        "CH" to listOf("瑞士", "switzerland", " ch"),
        "SE" to listOf("瑞典", "sweden", " se"),
        "IT" to listOf("意大利", "italy", " it"),
        "ES" to listOf("西班牙", "spain", " es"),
        "VN" to listOf("越南", "vietnam", " vn"),
        "TH" to listOf("泰国", "thailand", " th"),
        "MY" to listOf("马来西亚", "malaysia", " my"),
        "PH" to listOf("菲律宾", "philippines", " ph"),
        "ID" to listOf("印尼", "印度尼西亚", "indonesia", " id"),
        "AR" to listOf("阿根廷", "argentina", " ar"),
        "CN" to listOf("中国", "中國", "china", "回国", " cn")
    )

    fun detectFlagCode(name: String, server: String = ""): String {
        // 1. Check Regional Indicator Symbol pairs (U+1F1E6..U+1F1FF)
        val cps = name.codePoints().toArray()
        for (i in 0 until cps.size - 1) {
            val a = cps[i]
            val b = cps[i + 1]
            if (a in 0x1F1E6..0x1F1FF && b in 0x1F1E6..0x1F1FF) {
                val c1 = ('A'.code + (a - 0x1F1E6)).toChar()
                val c2 = ('A'.code + (b - 0x1F1E6)).toChar()
                return "$c1$c2"
            }
        }
        // 2. Keyword match against name and server
        val hay = " ${name.lowercase()} ${server.lowercase()} "
        for ((code, keywords) in keywordMap) {
            if (keywords.any { hay.contains(it) }) {
                return code
            }
        }
        return "WW"
    }

    fun stripLeadingFlagEmoji(name: String): String {
        val cps = name.codePoints().toArray()
        if (cps.size >= 2 && cps[0] in 0x1F1E6..0x1F1FF && cps[1] in 0x1F1E6..0x1F1FF) {
            val sb = StringBuilder()
            for (i in 2 until cps.size) {
                sb.appendCodePoint(cps[i])
            }
            return sb.toString().trim()
        }
        return name.trim()
    }
}
