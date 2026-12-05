package com.archiekuo.travelledger.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.archiekuo.travelledger.data.Trip
import com.archiekuo.travelledger.logic.Simplified

/** A list marker at the start of a line: "1." "2、" "3)" "(4)" "・" "-" "*" "●" … (not "2024.6.1" or "3號"). */
private val listMarker = Regex("""^\s*(?:\d{1,2}[.、)）](?!\d)|[(（]\d{1,2}[)）]|[・•‧·●○▪■□◆◇★☆*>\-–—])\s*""")

/** The parts of [text] one may want to copy on their own: each non-blank line, without its list marker. */
fun copyPieces(text: String): List<String> =
    text.lines().map { it.replaceFirst(listMarker, "").trim() }.filter { it.isNotEmpty() }.distinct()

/** Puts [text] on the clipboard and says what was copied, so it is plain whether it became Simplified. */
fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    val shown = text.replace('\n', ' ').let { if (it.length > 40) it.take(40) + "…" else it }
    Toast.makeText(context, "已複製:$shown", Toast.LENGTH_SHORT).show()
}

/**
 * Copying for [trip]: text is converted to Simplified when [simplified] says so (or, when null, the trip's
 * 導航和複製用簡體字 setting). Text of one line is copied at once; longer text first asks which part: all of it or
 * one line (e.g. a single place to paste into 滴滴), shown as it will be copied.
 */
@Composable
fun rememberCopier(trip: Trip?, simplified: Boolean? = null): (label: String, text: String) -> Unit {
    val context = LocalContext.current
    val currentTrip by rememberUpdatedState(trip)
    val currentSimplified by rememberUpdatedState(simplified)
    var choosing by remember { mutableStateOf<Pair<String, List<String>>?>(null) }

    choosing?.let { (label, choices) ->
        CopyChoiceDialog(label, choices, onDismiss = { choosing = null }) { picked ->
            choosing = null
            copyText(context, label, picked)
        }
    }

    return remember(context) {
        { label, text ->
            val convert = currentSimplified ?: TripPrefs.simplified(context, currentTrip)
            fun out(s: String) = if (convert && s.isNotEmpty()) Simplified.convert(context, s) else s
            val whole = text.trim()
            val pieces = copyPieces(whole)
            if (pieces.size <= 1) copyText(context, label, out(whole))
            else choosing = label to (listOf(out(whole)) + pieces.map(::out))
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
 * Text that can be long-pressed to select part of it. The phone's own 「複製」 on the selection goes through
 * [copyText] too: converted to Simplified when [simplified], and the copied text is shown.
 */
@Composable
fun CopySelection(simplified: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val base = LocalClipboardManager.current
    val currentSimplified by rememberUpdatedState(simplified)
    val clipboard = remember(base, context) {
        object : ClipboardManager by base {
            override fun setText(annotatedString: AnnotatedString) {
                val text = annotatedString.text
                copyText(context, "文字", if (currentSimplified && text.isNotEmpty()) Simplified.convert(context, text) else text)
            }
        }
    }
    CompositionLocalProvider(LocalClipboardManager provides clipboard) { SelectionContainer(content = content) }
}

/** "要複製哪一段?": the first choice is all of it, then each line. */
@Composable
internal fun CopyChoiceDialog(label: String, choices: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("複製$label:要哪一段?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "點一行就複製那一行。只要其中幾個字:按「取消」,再長按文字、拖曳選取後按「複製」。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                choices.forEachIndexed { i, choice ->
                    if (i > 0) HorizontalDivider()
                    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onPick(choice) }.padding(vertical = 10.dp)) {
                        if (i == 0) {
                            Text("全部", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(
                                choice.replace('\n', ' '), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Text(choice, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("取消") } },
    )
}
