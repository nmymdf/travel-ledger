package com.archiekuo.travelledger.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import com.archiekuo.travelledger.data.Category
import com.archiekuo.travelledger.data.PlanItem
import com.archiekuo.travelledger.data.Trip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 複製文字 and 導航和複製用簡體字: the copy buttons on a plan put the right text on the clipboard (Simplified when the
 * trip asks for it, as written otherwise), links still open from the selectable text, and the switch on the trip
 * editor follows the navigation app until it is chosen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1600dp", shadows = [NoMagnifierShadow::class])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class CopyAndSimplifiedTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context get() = rule.activity
    private val categories = listOf(Category(1, "景點", 0))
    private val url = "https://www.amap.com/place/B00155"
    private val note = "門票 80 元,官網 $url 記得帶護照"
    private val plan = PlanItem(1, 1, "外灘觀光隧道", 1, 19885, location = "上海市黃浦區中山東一路", note = note)

    @Before fun clear() {
        context.getSharedPreferences("trip_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun clip(): String? =
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.text?.toString()

    private fun show(trip: Trip, item: PlanItem = plan) {
        rule.setContent { AppTheme { PlanViewScreen(item, trip, categories, emptyList(), true, PlanViewActions()) } }
    }

    private fun copy(label: String) {
        rule.onNodeWithContentDescription("複製$label").performScrollTo().performClick()
        rule.waitForIdle()
    }

    // ---- copy buttons ----

    @Test fun amapTripCopiesSimplified() {
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"))
        copy("名稱")
        assertEquals("外滩观光隧道", clip())
        copy("地點")
        assertEquals("上海市黄浦区中山东一路", clip())
        copy("筆記")
        assertEquals("门票 80 元,官网 $url 记得带护照", clip())
        // What is shown (and stored) stays as written.
        rule.onNodeWithText("外灘觀光隧道").assertExists()
        rule.onNodeWithText("上海市黃浦區中山東一路").assertExists()
    }

    @Test fun otherTripsCopyAsWritten() {
        for (nav in listOf(null, "google", "naver", "kakao")) {
            context.getSharedPreferences("trip_prefs", Context.MODE_PRIVATE).edit().clear().commit()
            val trip = Trip(1, "首爾", 19884, 19889, navApp = nav)
            assertFalse(nav.toString(), TripPrefs.simplified(context, trip))
            assertEquals(nav.toString(), "外灘觀光隧道", outgoingText(context, trip, "外灘觀光隧道"))
        }
        show(Trip(1, "首爾", 19884, 19889, navApp = "google"))
        copy("名稱")
        assertEquals("外灘觀光隧道", clip())
        copy("地點")
        assertEquals("上海市黃浦區中山東一路", clip())
        copy("筆記")
        assertEquals(note, clip())
    }

    @Test fun theChoiceWinsOverTheDefault() {
        val google = Trip(1, "上海", 19884, 19889, navApp = "google")
        TripPrefs.setSimplified(context, google.uuid, true)
        assertEquals("外滩", outgoingText(context, google, "外灘"))
        val amap = Trip(2, "上海", 19884, 19889, navApp = "amap")
        TripPrefs.setSimplified(context, amap.uuid, false)
        assertEquals("外灘", outgoingText(context, amap, "外灘"))
        show(amap)
        copy("名稱")
        assertEquals("外灘觀光隧道", clip())
    }

    @Test fun choiceIsKeptPerTripAndCanBeCleared() {
        val a = Trip(1, "上海", 19884, 19889)
        val b = Trip(2, "北京", 19884, 19889)
        assertNull(TripPrefs.simplifiedChoice(context, a.uuid))
        TripPrefs.setSimplified(context, a.uuid, true)
        assertEquals(true, TripPrefs.simplifiedChoice(context, a.uuid))
        assertNull(TripPrefs.simplifiedChoice(context, b.uuid))
        TripPrefs.setSimplified(context, a.uuid, false)
        assertEquals(false, TripPrefs.simplifiedChoice(context, a.uuid))
        TripPrefs.setSimplified(context, a.uuid, null)
        assertNull(TripPrefs.simplifiedChoice(context, a.uuid))
        // No trip (nothing to go by): never converted.
        assertEquals("外灘", outgoingText(context, null, "外灘"))
        assertEquals("", outgoingText(context, a.copy(navApp = "amap"), ""))
    }

    @Test fun defaultFollowsTheNavigationApp() {
        assertTrue(simplifiedOrDefault(null, "amap"))
        for (nav in listOf(null, "google", "naver", "kakao", "something-new")) assertFalse(simplifiedOrDefault(null, nav))
        assertTrue(simplifiedOrDefault(true, "google"))
        assertFalse(simplifiedOrDefault(false, "amap"))
    }

    @Test fun noLocationOrNoteMeansNoButtonForThem() {
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"), plan.copy(location = "", note = ""))
        rule.onNodeWithContentDescription("複製名稱").assertExists()
        rule.onNodeWithContentDescription("複製地點").assertDoesNotExist()
        rule.onNodeWithContentDescription("複製筆記").assertDoesNotExist()
    }

    @Test fun readOnlyCopiesToo() {
        rule.setContent {
            AppTheme { PlanViewScreen(plan, Trip(1, "上海", 19884, 19889, navApp = "amap", sharedBy = "小美"), categories, emptyList(), false, PlanViewActions()) }
        }
        copy("地點")
        assertEquals("上海市黄浦区中山东一路", clip())
    }

    // ---- links inside the selectable text still open ----

    @Test fun linkInNoteStillOpens() {
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"))
        val node = rule.onNode(hasText(note) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        val box = results.single().getBoundingBox(note.indexOf(url) + url.length / 2)
        node.performTouchInput { click(Offset(box.center.x, box.center.y)) }
        val started: Intent = shadowOf(rule.activity).nextStartedActivity!!
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(url, started.dataString) // the link itself is never converted
    }

    // ---- the switch on the trip editor ----

    private fun editor(trip: Trip?, choice: Boolean?, saved: MutableList<Pair<String, Boolean?>>, savedTrip: MutableList<Trip>) {
        rule.setContent {
            AppTheme {
                TripEditScreen(
                    trip, listOf("我"), emptyList(), null, false, {}, {}, {}, { t, _, _ -> savedTrip += t },
                    simplifiedChoice = choice, onSimplified = { uuid, c -> saved += uuid to c },
                )
            }
        }
    }

    private fun switch() = rule.onAllNodes(isToggleable())[0] // 簡體字 comes before 分帳

    private fun save() {
        rule.onNodeWithContentDescription("儲存").performClick()
        rule.waitForIdle()
    }

    @Test fun switchFollowsAmapUntilChosen() {
        val saved = mutableListOf<Pair<String, Boolean?>>()
        val trips = mutableListOf<Trip>()
        val trip = Trip(1, "上海", 19884, 19889, navApp = "google")
        editor(trip, null, saved, trips)
        switch().performScrollTo().assertIsOff()
        rule.onNodeWithText("高德地圖").performScrollTo().performClick()
        switch().assertIsOn()
        rule.onNodeWithText("Google 地圖").performScrollTo().performClick()
        switch().assertIsOff()
        save()
        // Never touched: saved as "follow the default", so it keeps following the navigation app.
        assertEquals(listOf(trip.uuid to null), saved)
        assertEquals(trip.uuid, trips.single().uuid)
    }

    @Test fun turningItOffForAmapIsSaved() {
        val saved = mutableListOf<Pair<String, Boolean?>>()
        val trips = mutableListOf<Trip>()
        val trip = Trip(1, "上海", 19884, 19889, navApp = "amap")
        editor(trip, null, saved, trips)
        switch().performScrollTo().assertIsOn()
        switch().performClick()
        switch().assertIsOff()
        save()
        assertEquals(listOf(trip.uuid to false), saved)
    }

    @Test fun tappingTheTitleTogglesToo() {
        val saved = mutableListOf<Pair<String, Boolean?>>()
        val trip = Trip(1, "上海", 19884, 19889)
        editor(trip, null, saved, mutableListOf())
        rule.onNodeWithText("導航和複製用簡體字").performScrollTo().performClick()
        switch().assertIsOn()
        save()
        assertEquals(listOf(trip.uuid to true), saved)
    }

    @Test fun savedChoiceIsShown() {
        val saved = mutableListOf<Pair<String, Boolean?>>()
        val trip = Trip(1, "上海", 19884, 19889, navApp = "google")
        editor(trip, true, saved, mutableListOf())
        switch().performScrollTo().assertIsOn()
        save()
        assertEquals(listOf(trip.uuid to true), saved)
    }

    @Test fun newTripSavesUnderItsOwnUuid() {
        val saved = mutableListOf<Pair<String, Boolean?>>()
        val trips = mutableListOf<Trip>()
        editor(null, null, saved, trips)
        rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction())[0].performTextInput("上海")
        rule.onNodeWithText("高德地圖").performScrollTo().performClick()
        save()
        assertEquals(1, trips.size)
        assertEquals(listOf(trips.single().uuid to null), saved)
        // And the app reads it back as on (高德地圖, not chosen).
        TripPrefs.setSimplified(context, saved.single().first, saved.single().second)
        assertTrue(TripPrefs.simplified(context, trips.single()))
    }

    // ---- v0.10.10 follow-up: 「簡」 on the plan, what was copied is shown, pick a line, 當日筆記 ----

    private fun toast(): String? = org.robolectric.shadows.ShadowToast.getTextOfLatestToast()

    @Test fun toastShowsWhatWasCopied() {
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"))
        copy("名稱")
        assertEquals("已複製:外滩观光隧道", toast())
    }

    @Test fun simplifiedToggleOnThePlan() {
        val trip = Trip(1, "上海", 19884, 19889, navApp = "google")
        show(trip)
        rule.onNodeWithContentDescription("導航和複製用簡體字:關").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("導航和複製用簡體字:開").assertExists()
        assertEquals(true, TripPrefs.simplifiedChoice(context, trip.uuid)) // kept for this trip, and used by 導航
        assertEquals("外滩", outgoingText(context, trip, "外灘"))
        copy("名稱")
        assertEquals("外滩观光隧道", clip())
        rule.onNodeWithContentDescription("導航和複製用簡體字:開").performClick()
        rule.waitForIdle()
        assertEquals(false, TripPrefs.simplifiedChoice(context, trip.uuid))
        copy("名稱")
        assertEquals("外灘觀光隧道", clip())
    }

    @Test fun simplifiedToggleOnASharedTrip() {
        // A trip someone shared has no 編輯旅程, so the plan is where to switch it.
        val trip = Trip(1, "上海", 19884, 19889, sharedBy = "小美")
        rule.setContent { AppTheme { PlanViewScreen(plan, trip, categories, emptyList(), false, PlanViewActions()) } }
        rule.onNodeWithContentDescription("導航和複製用簡體字:關").performClick()
        rule.waitForIdle()
        copy("地點")
        assertEquals("上海市黄浦区中山东一路", clip())
    }

    private val list = "1. 外灘\n2、豫園 上海市黃浦區安仁街137號\n\n・南翔饅頭店"

    @Test fun copyButtonCopiesAllAtOnce() {
        // No more "要哪一段?": the button takes everything; a part is taken with a long-press.
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"), plan.copy(note = list))
        copy("筆記")
        assertEquals("1. 外滩\n2、豫园 上海市黄浦区安仁街137号\n\n・南翔馒头店", clip())
        rule.onNodeWithText("要哪一段", substring = true).assertDoesNotExist()
    }

    @Test fun dayNoteCopyButton() {
        val trip = Trip(1, "上海", 19884, 19889, navApp = "amap")
        rule.setContent { AppTheme { DayNoteCard(list, startOpen = true, canEdit = true, trip = trip) {} } }
        rule.onNodeWithContentDescription("複製當日筆記").performClick()
        rule.waitForIdle()
        assertEquals("1. 外滩\n2、豫园 上海市黄浦区安仁街137号\n\n・南翔馒头店", clip())
    }

    @Test fun dayNoteOnASharedTripCopiesToo() {
        val trip = Trip(1, "首爾", 19884, 19889, sharedBy = "小美")
        rule.setContent { AppTheme { DayNoteCard("明洞餃子", startOpen = true, canEdit = false, trip = trip) {} } }
        rule.onNodeWithContentDescription("編輯當日筆記").assertDoesNotExist()
        rule.onNodeWithContentDescription("複製當日筆記").performClick()
        rule.waitForIdle()
        assertEquals("明洞餃子", clip())
    }

    // ---- long-press: selects the phrase there; the phone's 「複製」 follows 簡 ----

    private fun textNode(whole: String) =
        rule.onNode(hasText(whole) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)

    /** Long-press the middle of [piece] inside the text showing [whole], as a person would. */
    private fun longPress(whole: String, piece: String) {
        val node = textNode(whole)
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        val at = whole.indexOf(piece).also { require(it >= 0) } + piece.length / 2
        val box = results.single().getBoundingBox(at)
        node.performTouchInput { longClick(Offset(box.center.x, box.center.y)) }
        rule.waitForIdle()
    }

    /** What is selected in the text showing [whole]. */
    private fun selected(whole: String): String {
        val r = textNode(whole).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.TextSelectionRange]
        return whole.substring(r.min, r.max)
    }

    /**
     * Copy the selection with the 「複製」 the phone shows on it (the same copy action). The clipboard is emptied
     * first, so nothing left from an earlier copy can pass for this one.
     */
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    private fun copySelection(whole: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("", "(空)"))
        textNode(whole).performSemanticsAction(SemanticsActions.CopyText)
        rule.waitForIdle()
    }

    private fun longPressAndCopy(whole: String, piece: String) {
        longPress(whole, piece)
        copySelection(whole)
    }

    @Test fun longPressSelectsTheWholePlaceOrAddress() {
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"), plan.copy(note = list))
        longPress(list, "饅頭")
        assertEquals("南翔饅頭店", selected(list))
        copySelection(list)
        assertEquals("南翔馒头店", clip())
        assertEquals("已複製:南翔馒头店", toast())

        longPressAndCopy(list, "黃浦")
        assertEquals("上海市黄浦区安仁街137号", clip())
        longPressAndCopy(list, "豫")
        assertEquals("豫园", clip())
        longPressAndCopy(list, "外")
        assertEquals("外滩", clip())
    }

    @Test fun longPressOnTheNameStopsAtPunctuation() {
        show(Trip(1, "廣州", 19884, 19889, navApp = "amap"), plan.copy(title = "天字碼頭「珠江夜遊」"))
        longPressAndCopy("天字碼頭「珠江夜遊」", "夜遊")
        assertEquals("珠江夜游", clip())
        longPressAndCopy("天字碼頭「珠江夜遊」", "碼頭")
        assertEquals("天字码头", clip())
    }

    @Test fun longPressOnThePlace() {
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"), plan.copy(location = "南京東路步行街 黃浦區"))
        longPressAndCopy("南京東路步行街 黃浦區", "步行")
        assertEquals("南京东路步行街", clip())
    }

    @Test fun longPressCopiesAsWrittenWhenOff() {
        show(Trip(1, "首爾", 19884, 19889, navApp = "naver"), plan.copy(title = "天字碼頭「珠江夜遊」"))
        longPressAndCopy("天字碼頭「珠江夜遊」", "夜遊")
        assertEquals("珠江夜遊", clip())
        assertEquals("已複製:珠江夜遊", toast())
    }

    @Test fun longPressFollowsTheToggle() {
        val trip = Trip(1, "廣州", 19884, 19889, navApp = "google")
        show(trip, plan.copy(title = "天字碼頭「珠江夜遊」"))
        longPressAndCopy("天字碼頭「珠江夜遊」", "夜遊")
        assertEquals("珠江夜遊", clip())
        rule.onNodeWithContentDescription("導航和複製用簡體字:關").performClick()
        rule.waitForIdle()
        longPressAndCopy("天字碼頭「珠江夜遊」", "夜遊")
        assertEquals("珠江夜游", clip())
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test fun adjustingTheSelectionIsKept() {
        // After the phrase is selected, moving the handles (here: setting the selection) is not undone.
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"), plan.copy(note = list))
        longPress(list, "黃浦")
        assertEquals("上海市黃浦區安仁街137號", selected(list))
        val start = list.indexOf("黃浦區")
        textNode(list).performTextInputSelection(androidx.compose.ui.text.TextRange(start, start + 3))
        rule.waitForIdle()
        assertEquals("黃浦區", selected(list))
        copySelection(list)
        assertEquals("黄浦区", clip())
    }

    @Test fun phoneNumberInTheNoteStillDials() {
        val withPhone = "訂位電話 020-8333-1234 晚上 7 點"
        show(Trip(1, "廣州", 19884, 19889, navApp = "amap"), plan.copy(note = withPhone))
        val node = rule.onNode(hasText(withPhone) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        val box = results.single().getBoundingBox(withPhone.indexOf("8333"))
        node.performTouchInput { click(Offset(box.center.x, box.center.y)) }
        val started: Intent = shadowOf(rule.activity).nextStartedActivity!!
        assertEquals(Intent.ACTION_DIAL, started.action)
        assertEquals("tel:02083331234", started.dataString)
        // Long-pressing it selects the whole number, to copy.
        longPressAndCopy(withPhone, "8333")
        assertEquals("020-8333-1234", clip())
        assertNull("a long-press does not dial", shadowOf(rule.activity).nextStartedActivity)
    }

    @Test fun tappingPlainWordsOpensNothing() {
        show(Trip(1, "上海", 19884, 19889, navApp = "amap"), plan.copy(note = list))
        val node = textNode(list)
        node.performTouchInput { click(center) }
        rule.waitForIdle()
        assertNull(shadowOf(rule.activity).nextStartedActivity)
    }

    @Test fun dayNoteHasTheToggle() {
        val trip = Trip(1, "廣州", 19884, 19889, navApp = "google")
        rule.setContent { AppTheme { DayNoteCard("天字碼頭 18:00 集合", startOpen = true, canEdit = true, trip = trip) {} } }
        rule.onNodeWithContentDescription("複製當日筆記").performClick()
        rule.waitForIdle()
        assertEquals("天字碼頭 18:00 集合", clip())

        rule.onNodeWithContentDescription("導航和複製用簡體字:關").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("導航和複製用簡體字:開").assertExists()
        assertEquals(true, TripPrefs.simplifiedChoice(context, trip.uuid)) // the same setting as on the plan
        // Copying still works with it on: the button, and the phone's own copy after a long-press.
        rule.onNodeWithContentDescription("複製當日筆記").performClick()
        rule.waitForIdle()
        assertEquals("天字码头 18:00 集合", clip())
        longPressAndCopy("天字碼頭 18:00 集合", "碼頭")
        assertEquals("天字码头", clip())
    }

    @Test fun dayNoteToggleFollowsAChangeElsewhere() {
        val trip = Trip(1, "廣州", 19884, 19889, navApp = "google")
        rule.setContent { AppTheme { DayNoteCard("天字碼頭", startOpen = true, canEdit = false, trip = trip) {} } }
        rule.onNodeWithContentDescription("導航和複製用簡體字:關").assertExists()
        rule.runOnIdle { TripPrefs.setSimplified(context, trip.uuid, true) } // e.g. switched on a plan
        rule.waitForIdle()
        rule.onNodeWithContentDescription("導航和複製用簡體字:開").assertExists()
        rule.onNodeWithContentDescription("複製當日筆記").performClick()
        rule.waitForIdle()
        assertEquals("天字码头", clip())
    }
}
