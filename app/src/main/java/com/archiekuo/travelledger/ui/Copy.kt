package com.archiekuo.travelledger.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import com.archiekuo.travelledger.data.Trip
import com.archiekuo.travelledger.logic.Links
import com.archiekuo.travelledger.logic.Phrase
import com.archiekuo.travelledger.logic.Simplified

/** Puts [text] on the clipboard and says what was copied, so it is plain whether it became Simplified. */
fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    val shown = text.replace('\n', ' ').let { if (it.length > 40) it.take(40) + "…" else it }
    Toast.makeText(context, "已複製:$shown", Toast.LENGTH_SHORT).show()
}

/**
 * The copy buttons for [trip]: copy all of a field at once, converted to Simplified when [simplified] says so (or,
 * when null, the trip's 導航和複製用簡體字 setting). Just a part is copied by long-pressing the text ([PhraseText]).
 */
@Composable
fun rememberCopier(trip: Trip?, simplified: Boolean? = null): (label: String, text: String) -> Unit {
    val context = LocalContext.current
    val currentTrip by rememberUpdatedState(trip)
    val currentSimplified by rememberUpdatedState(simplified)
    return remember(context) {
        { label, text ->
            val convert = currentSimplified ?: TripPrefs.simplified(context, currentTrip)
            val whole = text.trim()
            copyText(context, label, if (convert && whole.isNotEmpty()) Simplified.convert(context, whole) else whole)
        }
    }
}

/** This trip's 導航和複製用簡體字, kept up to date when it is switched anywhere. */
@Composable
fun simplifiedFor(trip: Trip?): Boolean {
    TripPrefs.changes.intValue // read so a switch elsewhere updates this screen
    return TripPrefs.simplified(LocalContext.current, trip)
}

/** 「簡」: copy and navigate with Simplified Chinese (for 高德地圖, 滴滴). Filled when on; the same setting everywhere. */
@Composable
fun SimplifiedToggle(trip: Trip, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val on = simplifiedFor(trip)
    val cs = MaterialTheme.colorScheme
    IconToggleButton(
        on, { TripPrefs.setSimplified(context, trip.uuid, it) },
        modifier.semantics { contentDescription = if (on) "導航和複製用簡體字:開" else "導航和複製用簡體字:關" },
        colors = IconButtonDefaults.iconToggleButtonColors(checkedContainerColor = cs.primary, checkedContentColor = cs.onPrimary),
    ) {
        Text("簡", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, softWrap = false)
    }
}

/**
 * Text to read and copy from. A long-press selects the phrase there: out to the nearest space, line break or
 * punctuation (see [Phrase]), so a place name is selected whole; the handles then adjust it, and the phone's 「複製」
 * copies it, converted to Simplified when [simplified], and says what was copied. Web addresses and phone numbers
 * are underlined and open when tapped.
 *
 * Shown with a read-only text field, because plain text gives no say in what a long-press selects.
 */
@Composable
fun PhraseText(
    text: String,
    simplified: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
) {
    val context = LocalContext.current
    val links = remember(text) { Links.find(text) }
    var value by remember(text) { mutableStateOf(TextFieldValue(text)) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val linkColor = MaterialTheme.colorScheme.primary
    val textColor = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val linkStyle = remember(links, linkColor) {
        VisualTransformation { shown ->
            TransformedText(
                buildAnnotatedString {
                    append(shown.text)
                    for (l in links) if (l.end <= shown.length) addStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline), l.start, l.end)
                },
                OffsetMapping.Identity,
            )
        }
    }

    // The phone's 「複製」 on the selection writes through this clipboard.
    val base = LocalClipboardManager.current
    val currentSimplified by rememberUpdatedState(simplified)
    val clipboard = remember(base, context) {
        object : ClipboardManager by base {
            override fun setText(annotatedString: AnnotatedString) {
                val t = annotatedString.text
                copyText(context, "文字", if (currentSimplified && t.isNotEmpty()) Simplified.convert(context, t) else t)
            }
        }
    }

    CompositionLocalProvider(LocalClipboardManager provides clipboard) {
        BasicTextField(
            value = value,
            onValueChange = { new ->
                var sel = new.selection
                // A fresh selection (a long-press) grows to the phrase; dragging the handles afterwards is left alone.
                if (value.selection.collapsed && !sel.collapsed) {
                    val r = Phrase.around(text, sel.min, sel.max, links)
                    sel = TextRange(r.first, r.last + 1)
                }
                value = TextFieldValue(text, sel) // read-only: the text never changes
            },
            modifier = modifier.pointerInput(links) {
                if (links.isEmpty()) return@pointerInput
                // A short tap on a link opens it (before the field sees the tap); anything else is the field's.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
                    if (up.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) return@awaitEachGesture
                    val hit = layout?.let { linkAt(it, links, down.position) } ?: return@awaitEachGesture
                    up.consume()
                    openLink(context, hit.uri)
                }
            },
            readOnly = true,
            textStyle = style.copy(color = textColor),
            visualTransformation = linkStyle,
            cursorBrush = SolidColor(Color.Transparent),
            onTextLayout = { layout = it },
        )
    }
}
