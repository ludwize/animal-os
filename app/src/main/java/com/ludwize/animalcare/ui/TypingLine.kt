package com.ludwize.animalcare.ui

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.input.TextFieldValue

/*
 * A phone turned sideways with a tall keyboard has no room left for the form: the keyboard can cover
 * everything but a strip under the status bar. While typing there, [Screen] shows the line being typed
 * in that strip, instead of its top bar.
 */

/** Below this screen height the form and the keyboard don't fit together. */
const val SHORT_SCREEN_DP = 480

/** The focused field: its label and what is in it right now. */
class Typing(val label: String, val value: () -> TextFieldValue)

/** Set by [Screen]; the focused [Field] puts itself here. */
val LocalTyping = compositionLocalOf<MutableState<Typing?>?> { null }

/** The part of the cursor's line around the cursor, with the cursor drawn in. */
fun typingLine(text: String, cursor: Int): String {
    val at = cursor.coerceIn(0, text.length)
    val start = text.lastIndexOf('\n', at - 1) + 1
    val end = text.indexOf('\n', at).let { if (it < 0) text.length else it }
    return text.substring(maxOf(start, at - 40), at) + "\u258f" + text.substring(at, minOf(end, at + 20))
}
