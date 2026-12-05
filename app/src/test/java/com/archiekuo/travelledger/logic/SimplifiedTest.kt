package com.archiekuo.travelledger.logic

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Traditional → Simplified for navigating and copying in mainland China (高德地圖, 滴滴), with the table the app ships.
 * Plain JVM test: reads the asset file directly.
 */
class SimplifiedTest {
    private val converter = ChineseConverter.parse(File("src/main/assets/opencc/tw2cn.txt").readText())
    private fun s(text: String) = converter.convert(text)

    @Test fun placesAndAddressesUsedOnTheTrip() {
        assertEquals("外滩观光隧道", s("外灘觀光隧道"))
        assertEquals("上海迪士尼乐园", s("上海迪士尼樂園"))
        assertEquals("南京东路步行街", s("南京東路步行街"))
        assertEquals("东方明珠广播电视塔", s("東方明珠廣播電視塔"))
        assertEquals("北京首都国际机场 T3 航站楼", s("北京首都國際機場 T3 航站樓"))
        assertEquals("成都大熊猫繁育研究基地", s("成都大熊貓繁育研究基地"))
        assertEquals("重庆洪崖洞", s("重慶洪崖洞"))
        assertEquals("广州塔", s("廣州塔"))
        assertEquals("深圳湾口岸", s("深圳灣口岸"))
        assertEquals("上海虹桥火车站 2 号出口", s("上海虹橋火車站 2 號出口"))
        assertEquals("静安寺地铁站", s("靜安寺地鐵站"))
        assertEquals("长城 八达岭", s("長城 八達嶺"))
        assertEquals("药妆店", s("藥妝店"))
    }

    @Test fun foodAndRides() {
        assertEquals("海底捞火锅(人民广场店)", s("海底撈火鍋(人民廣場店)"))
        assertEquals("鼎泰丰 新天地店", s("鼎泰豐 新天地店"))
        assertEquals("小笼包", s("小籠包"))
        assertEquals("面条 饺子 烧卖", s("麵條 餃子 燒賣")) // 麵 goes through the Taiwan-variant stage first
        assertEquals("滴滴 叫车 到 饭店", s("滴滴 叫車 到 飯店"))
    }

    @Test fun wordsWhereOneCharacterHasTwoMeanings() {
        assertEquals("头发 发票", s("頭髮 發票"))
        assertEquals("干净", s("乾淨"))
        assertEquals("乾坤", s("乾坤")) // the phrase keeps 乾
        assertEquals("一目了然", s("一目瞭然"))
        assertEquals("里面 后天", s("裡面 後天"))
        assertEquals("台北 台湾", s("臺北 台灣"))
        assertEquals("周末 钟表", s("週末 鐘錶"))
    }

    @Test fun whatIsNotChineseStaysExactlyTheSame() {
        assertEquals("", s(""))
        assertEquals("https://maps.app.goo.gl/AbC123", s("https://maps.app.goo.gl/AbC123"))
        assertEquals("021-6372-1234", s("021-6372-1234"))
        assertEquals("Wi-Fi 12345678 abc", s("Wi-Fi 12345678 abc"))
        assertEquals("😀 开心 😀", s("😀 開心 😀"))
        assertEquals("𠮷野家", s("𠮷野家")) // a character outside the basic plane is kept whole
        assertEquals("第一行\n第二行 记得带护照", s("第一行\n第二行 記得帶護照"))
        assertEquals("链接 https://www.dianping.com/shop/12345 店名", s("鏈接 https://www.dianping.com/shop/12345 店名"))
    }

    @Test fun simplifiedTextIsLeftAsItIs() {
        assertEquals("外滩观光隧道", s("外滩观光隧道"))
        assertEquals("上海虹桥火车站", s("上海虹桥火车站"))
    }

    @Test fun moreChinaPlaces() {
        val pairs = listOf(
            "北京故宮博物院" to "北京故宫博物院", "頤和園" to "颐和园", "八達嶺長城" to "八达岭长城",
            "首都國際機場 T3 航廈" to "首都国际机场 T3 航厦", "上海虹橋站" to "上海虹桥站", "浦東機場" to "浦东机场",
            "陸家嘴" to "陆家嘴", "豫園" to "豫园", "廣州塔" to "广州塔", "麗江古城" to "丽江古城",
            "鼓浪嶼" to "鼓浪屿", "張家界國家森林公園" to "张家界国家森林公园", "杭州西湖" to "杭州西湖",
            "成都大熊貓繁育研究基地" to "成都大熊猫繁育研究基地", "重慶解放碑" to "重庆解放碑", "後海酒吧街" to "后海酒吧街",
            "西安鐘樓" to "西安钟楼", "蘇州園林" to "苏州园林", "黃山風景區" to "黄山风景区", "廈門" to "厦门",
            "地鐵2號線 南京東路站 3號出口" to "地铁2号线 南京东路站 3号出口", "飯店" to "饭店", "麵館" to "面馆",
            "藥局" to "药局", "銀行" to "银行", "便利商店" to "便利商店", "停車場" to "停车场",
        )
        for ((tw, cn) in pairs) assertEquals(tw, cn, s(tw))
    }

    @Test fun converterRulesOnASmallTable() {
        val c = ChineseConverter.parse("# test\n@stage 1\n裡\t裏\n@stage 2\n裏\t里\n頭髮\t头发\n髮\t发\n頭\t头\n")
        assertEquals("里头发头", c.convert("裡頭髮頭")) // stages in order; longest word first
        assertEquals("x𠮷y", c.convert("x𠮷y"))
        assertEquals("", ChineseConverter(emptyList()).convert(""))
        assertEquals("不變", ChineseConverter(emptyList()).convert("不變"))
    }

    @Test fun tableLoadsBothStages() {
        val text = File("src/main/assets/opencc/tw2cn.txt").readText()
        assertEquals(2, text.lines().count { it.startsWith("@stage") })
        assertEquals(true, text.lines().count { '\t' in it } > 4000)
    }
}
