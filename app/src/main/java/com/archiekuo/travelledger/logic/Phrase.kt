package com.archiekuo.travelledger.logic

/**
 * The phrase a long-press should select: from the word the phone picked, outwards to the nearest space, line break
 * or punctuation on each side, so pressing on a place name selects the whole name (e.g. to paste it into 滴滴).
 * A web address or phone number is one phrase. ",", "." and ":" between ASCII letters or digits (18:00, 1,000,
 * 2024.6.1, maps.app) do not end a phrase.
 */
object Phrase {
    private const val STRONG = "，。、；：！？（）「」『』【】《》〈〉〔〕［］｛｝“”‘’;!?()[]<>{}\"|·・•…～~"
    private const val WEAK = ",.:"

    private fun Char?.isAsciiAlnum() = this != null && (this in '0'..'9' || this in 'a'..'z' || this in 'A'..'Z')

    fun isSeparator(text: String, i: Int): Boolean {
        val c = text[i]
        if (c.isWhitespace() || c == '　') return true
        if (c in STRONG) return true
        if (c in WEAK) return !(text.getOrNull(i - 1).isAsciiAlnum() && text.getOrNull(i + 1).isAsciiAlnum())
        return false
    }

    /** The phrase around the selection [start], [end] (end exclusive), as start until end. */
    fun around(text: String, start: Int, end: Int, links: List<FoundLink> = Links.find(text)): IntRange {
        val lo = start.coerceIn(0, text.length)
        val hi = end.coerceIn(lo, text.length)
        links.firstOrNull { it.start < maxOf(hi, lo + 1) && it.end > lo }?.let { return it.start until it.end }
        fun inLink(i: Int) = links.any { i >= it.start && i < it.end }
        var s = lo
        var e = hi
        while (s < e && isSeparator(text, s)) s++
        while (e > s && isSeparator(text, e - 1)) e--
        if (s == e) return lo until hi // only punctuation or spaces was picked: leave it
        while (s > 0 && !isSeparator(text, s - 1) && !inLink(s - 1)) s--
        while (e < text.length && !isSeparator(text, e) && !inLink(e)) e++
        return s until e
    }
}
