package com.ludwize.animalcare

import android.view.inputmethod.EditorInfo
import com.ludwize.animalcare.ui.imeOptionsFor
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortScreenKeyboardTest {
    // what Compose sends for a single-line field
    private val compose = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_FULLSCREEN

    @Test fun landscapePhoneAllowsTheFullScreenEditor() =
        assertEquals(EditorInfo.IME_ACTION_DONE, imeOptionsFor(compose, 384))

    @Test fun portraitPhoneAndTabletStayAsTheyWere() {
        assertEquals(compose, imeOptionsFor(compose, 800))
        assertEquals(compose, imeOptionsFor(compose, 600))
    }
}
