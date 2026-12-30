package com.ludwize.animalcare.ui

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/** Below this height (a phone turned sideways) the form and the keyboard don't fit together. */
private const val SHORT_SCREEN_DP = 480

/**
 * On a short screen the keyboard may use its full-screen editor: its own text box above the keys, which
 * shows what is being typed however tall the keyboard is. Compose turns that off for every text field.
 */
fun imeOptionsFor(imeOptions: Int, screenHeightDp: Int): Int =
    if (screenHeightDp < SHORT_SCREEN_DP) imeOptions and EditorInfo.IME_FLAG_NO_FULLSCREEN.inv() else imeOptions

/**
 * Applies [imeOptionsFor] to the text fields inside [content].
 * [hint] names the field in the full-screen editor, [done] labels its close button (for multi-line fields,
 * which have no "Done" key of their own).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ShortScreenKeyboard(hint: String? = null, done: String? = null, content: @Composable () -> Unit) {
    val height = LocalConfiguration.current.screenHeightDp
    InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod(object : PlatformTextInputMethodRequest {
                override fun createInputConnection(outAttributes: EditorInfo): InputConnection {
                    val connection = request.createInputConnection(outAttributes)
                    outAttributes.imeOptions = imeOptionsFor(outAttributes.imeOptions, height)
                    if (height < SHORT_SCREEN_DP) {
                        if (hint != null) outAttributes.hintText = hint
                        if (done != null) {
                            outAttributes.actionLabel = done
                            outAttributes.actionId = EditorInfo.IME_ACTION_DONE
                        }
                    }
                    return connection
                }
            })
        },
        content = content,
    )
}
