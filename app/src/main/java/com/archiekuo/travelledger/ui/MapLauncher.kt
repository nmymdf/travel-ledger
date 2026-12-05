package com.archiekuo.travelledger.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** The map app a trip navigates with; null on the trip means "ask each time". */
enum class NavApp(val key: String, val label: String, val pkg: String) {
    GOOGLE("google", "Google 地圖", "com.google.android.apps.maps"),
    NAVER("naver", "Naver Map", "com.nhn.android.nmap"),
    KAKAO("kakao", "KakaoMap", "net.daum.android.map"),
    /** Mainly mainland China. */
    AMAP("amap", "高德地圖", "com.autonavi.minimap");

    companion object {
        fun of(key: String?): NavApp? = entries.firstOrNull { it.key == key }
    }
}

/** Opens a plan item's place in the trip's map app, falling back to any map app when that one is missing. */
object MapLauncher {
    private fun enc(s: String) = Uri.encode(s)

    /** What to search for: the address if one was written, otherwise the place name (a link is opened as is). */
    private fun query(title: String, location: String): String =
        if (location.isNotBlank() && !location.startsWith("http")) location else title

    /** The intents to try in order for [app]; the last one works with whatever map app is installed. */
    fun intents(app: NavApp?, title: String, location: String, ownPackage: String): List<Intent> {
        val q = query(title, location)
        val link = location.takeIf { it.startsWith("http") }
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse(link ?: "geo:0,0?q=" + enc(listOf(title, location).filter { it.isNotBlank() }.joinToString(" "))))
        val specific = when (app) {
            null -> null
            NavApp.GOOGLE -> Intent(
                Intent.ACTION_VIEW,
                Uri.parse(link ?: "https://www.google.com/maps/dir/?api=1&destination=" + enc(q)),
            ).setPackage(app.pkg)
            // Naver, Kakao and Amap don't open Google links: search the place by name there.
            NavApp.NAVER -> Intent(Intent.ACTION_VIEW, Uri.parse("nmap://search?query=${enc(q)}&appname=$ownPackage")).setPackage(app.pkg)
            NavApp.KAKAO -> Intent(Intent.ACTION_VIEW, Uri.parse("kakaomap://search?q=${enc(q)}")).setPackage(app.pkg)
            NavApp.AMAP -> Intent(
                Intent.ACTION_VIEW, Uri.parse("androidamap://poi?sourceApplication=${enc("卡溜趴")}&keywords=${enc(q)}&dev=0"),
            ).setPackage(app.pkg)
        }
        return listOfNotNull(specific, generic)
    }

    fun open(context: Context, app: NavApp?, title: String, location: String) {
        val tries = intents(app, title, location, context.packageName)
        for ((i, intent) in tries.withIndex()) {
            try {
                context.startActivity(intent)
                if (i > 0 && app != null) Toast.makeText(context, "沒有安裝 ${app.label},改用其他地圖", Toast.LENGTH_SHORT).show()
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        Toast.makeText(context, "找不到地圖 App", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Per-trip choice, kept on this phone only (not in the trip or its shared file): turn names and addresses into
 * Simplified Chinese when navigating and when copying them (for apps used in mainland China). Unset follows the
 * navigation app: on for 高德地圖.
 */
object TripPrefs {
    private const val FILE = "trip_prefs"
    private fun key(uuid: String) = "simplified_$uuid"

    /** What was chosen for this trip, or null when it follows the default. */
    fun simplifiedChoice(context: Context, uuid: String): Boolean? {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return if (p.contains(key(uuid))) p.getBoolean(key(uuid), false) else null
    }

    fun setSimplified(context: Context, uuid: String, choice: Boolean?) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().apply {
            if (choice == null) remove(key(uuid)) else putBoolean(key(uuid), choice)
        }.apply()
    }

    fun simplified(context: Context, trip: com.archiekuo.travelledger.data.Trip?): Boolean =
        trip != null && simplifiedOrDefault(simplifiedChoice(context, trip.uuid), trip.navApp)
}

/** The choice if made, otherwise on for 高德地圖. */
fun simplifiedOrDefault(choice: Boolean?, navApp: String?): Boolean = choice ?: (navApp == NavApp.AMAP.key)

/** Text as it should leave the app for [trip]: converted to Simplified when the trip asks for it. */
fun outgoingText(context: Context, trip: com.archiekuo.travelledger.data.Trip?, text: String): String =
    if (text.isNotEmpty() && TripPrefs.simplified(context, trip)) com.archiekuo.travelledger.logic.Simplified.convert(context, text) else text

/** Puts [text] on the clipboard, e.g. to paste a place into 滴滴. */
fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    Toast.makeText(context, "已複製$label", Toast.LENGTH_SHORT).show()
}
