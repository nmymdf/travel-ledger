package com.archiekuo.travelledger.logic

import org.junit.Assert.assertEquals
import org.junit.Test

/** What a long-press selects: the phrase between spaces / punctuation around the word the phone picked. */
class PhraseTest {
    /** The phrase when the phone picked [picked] (its first occurrence) inside [text]. */
    private fun phrase(text: String, picked: String): String {
        val at = text.indexOf(picked)
        require(at >= 0) { "$picked not in $text" }
        return text.substring(Phrase.around(text, at, at + picked.length))
    }

    @Test fun placeAndAddressOnOneLine() {
        val line = "豫園 上海市黃浦區安仁街137號"
        assertEquals("豫園", phrase(line, "豫"))
        assertEquals("上海市黃浦區安仁街137號", phrase(line, "黃浦"))
        assertEquals("上海市黃浦區安仁街137號", phrase(line, "137"))
    }

    @Test fun listOfPlaces() {
        val note = "1. 外灘\n2、豫園\n・南翔饅頭店\n- 城隍廟"
        assertEquals("外灘", phrase(note, "外"))
        assertEquals("豫園", phrase(note, "園"))
        assertEquals("南翔饅頭店", phrase(note, "饅頭"))
        assertEquals("城隍廟", phrase(note, "隍"))
    }

    @Test fun punctuationEndsAPhrase() {
        assertEquals("珠江夜遊", phrase("天字碼頭「珠江夜遊」", "珠江"))
        assertEquals("天字碼頭", phrase("天字碼頭「珠江夜遊」", "碼頭"))
        assertEquals("再走南京東路", phrase("先去外灘,再走南京東路。", "東路"))
        assertEquals("先去外灘", phrase("先去外灘,再走南京東路。", "先"))
        assertEquals("必點特選牛舌", phrase("敘敘苑(新宿店):必點特選牛舌!", "牛舌"))
        assertEquals("新宿店", phrase("敘敘苑(新宿店):必點特選牛舌!", "新宿"))
        assertEquals("小籠包", phrase("鼎泰豐【小籠包】、蟹黃湯包", "籠"))
        assertEquals("蟹黃湯包", phrase("鼎泰豐【小籠包】、蟹黃湯包", "湯包"))
    }

    @Test fun timesNumbersAndCodesStayWhole() {
        assertEquals("18:00", phrase("天字碼頭 18:00 集合", "18"))
        assertEquals("1,280", phrase("門票 1,280 元", "1"))
        assertEquals("2024.6.1", phrase("出發 2024.6.1 早上", "6"))
        assertEquals("1-26-2", phrase("新宿區西新宿 1-26-2", "26"))
        assertEquals("T3", phrase("首都機場 T3 航廈", "T3"))
    }

    @Test fun webAddressesAndPhonesAreOnePhrase() {
        val text = "官網:https://www.amap.com/place/B00155 電話 021-6372-1234"
        assertEquals("https://www.amap.com/place/B00155", phrase(text, "amap"))
        assertEquals("021-6372-1234", phrase(text, "6372"))
        assertEquals("官網", phrase(text, "官"))
        // Written right against the address, the words stop where it starts.
        assertEquals("官網", phrase("官網https://tabelog.com/a", "官"))
    }

    @Test fun pickingOnlyPunctuationOrSpaceLeavesIt() {
        assertEquals(2 until 3, Phrase.around("外灘,豫園", 2, 3)) // just the comma
        assertEquals(" ", phrase("外灘 豫園", " "))
    }

    @Test fun phoneWordWithPunctuationIsTrimmedFirst() {
        // The phone picked "「珠江夜遊" (with the bracket); the phrase is the name inside it.
        assertEquals("珠江夜遊", phrase("天字碼頭「珠江夜遊」", "「珠江夜遊"))
    }

    @Test fun edges() {
        assertEquals("外灘", phrase("外灘", "外"))
        assertEquals("外灘", phrase("外灘", "外灘"))
        assertEquals("𠮷野家", phrase("去 𠮷野家 吃飯", "野")) // a character two chars long
        assertEquals("全部選取", phrase("全部選取", "全部選取"))
        assertEquals(0 until 0, Phrase.around("", 0, 0))
    }
}
