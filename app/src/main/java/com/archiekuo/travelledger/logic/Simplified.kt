package com.archiekuo.travelledger.logic

import android.content.Context

/**
 * Traditional Chinese (as written in Taiwan) to Simplified, for navigating and copying text to apps used in
 * mainland China (高德地圖, 滴滴). Works offline from the OpenCC table in assets/opencc/tw2cn.txt: the stages run
 * in order, and within a stage the longest matching word wins (as OpenCC does). Anything not in the table, such as
 * Latin letters, digits and links, is left as it is.
 */
class ChineseConverter(stages: List<Map<String, String>>) {
    private val stages = stages.map { dict -> dict to (dict.keys.maxOfOrNull { it.codePointCount(0, it.length) } ?: 0) }

    fun convert(text: String): String = stages.fold(text) { s, (dict, longest) -> pass(s, dict, longest) }

    private fun pass(s: String, dict: Map<String, String>, longest: Int): String {
        if (dict.isEmpty() || s.isEmpty()) return s
        val out = StringBuilder(s.length)
        val ends = IntArray(longest)
        var i = 0
        while (i < s.length) {
            // Ends of the next 1..longest characters (a character may be two chars long).
            var n = 0
            var j = i
            while (n < longest && j < s.length) {
                j = s.offsetByCodePoints(j, 1)
                ends[n++] = j
            }
            var matched = false
            for (k in n - 1 downTo 0) {
                val word = dict[s.substring(i, ends[k])] ?: continue
                out.append(word)
                i = ends[k]
                matched = true
                break
            }
            if (!matched) {
                out.append(s, i, ends[0])
                i = ends[0]
            }
        }
        return out.toString()
    }

    companion object {
        /** Reads the table format: "@stage" lines start a stage, other lines are "traditional<TAB>simplified", "#" comments. */
        fun parse(table: String): ChineseConverter {
            val stages = mutableListOf<MutableMap<String, String>>()
            for (line in table.lineSequence()) {
                when {
                    line.isBlank() || line.startsWith("#") -> Unit
                    line.startsWith("@stage") -> stages += HashMap()
                    else -> {
                        val tab = line.indexOf('\t')
                        if (tab > 0) stages.last()[line.substring(0, tab)] = line.substring(tab + 1)
                    }
                }
            }
            return ChineseConverter(stages)
        }
    }
}

/** The app's Traditional → Simplified converter, loaded from the assets on first use. */
object Simplified {
    @Volatile private var converter: ChineseConverter? = null

    fun converter(context: Context): ChineseConverter = converter ?: synchronized(this) {
        converter ?: ChineseConverter.parse(
            context.assets.open("opencc/tw2cn.txt").bufferedReader(Charsets.UTF_8).use { it.readText() },
        ).also { converter = it }
    }

    fun convert(context: Context, text: String): String = converter(context).convert(text)
}
