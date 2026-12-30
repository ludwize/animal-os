package com.ludwize.animalcare.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/*
 * A phone turned sideways with a tall keyboard has no room left for the form: the keyboard can leave
 * only a strip about 60 dp high, status bar included. While typing there, [Screen] covers the form with
 * a bar that shows the line being typed and the screen's actions, and hides the status bar.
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
    return text.substring(maxOf(start, at - 40), at) + "|" + text.substring(at, minOf(end, at + 20))
}

/** Has to fit the strip above the keyboard even if the status bar stays. */
private val BAR_HEIGHT = 36.dp

@Composable
fun TypingBar(field: Typing, actions: @Composable RowScope.() -> Unit) {
    HideStatusBar()
    // opaque over the whole screen, so nothing of the form shows around the bar; taps stop here
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pointerInput(Unit) { detectTapGestures { } }) {
        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(
                Modifier.statusBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .height(BAR_HEIGHT).padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val v = field.value()
                Text(field.label.removeSuffix(" *") + ": ", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 200.dp))
                Text(typingLine(v.text, v.selection.end), fontSize = 16.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
                // the buttons keep their own height (centred in the bar): squeezed into it they cut off the letters' tails
                Row(Modifier.wrapContentHeight(unbounded = true), verticalAlignment = Alignment.CenterVertically) { actions() }
            }
        }
    }
}

/** For as long as this is shown. A swipe from the top still peeks at the status bar. */
@Composable
private fun HideStatusBar() {
    val view = LocalView.current
    DisposableEffect(view) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { bars?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}
