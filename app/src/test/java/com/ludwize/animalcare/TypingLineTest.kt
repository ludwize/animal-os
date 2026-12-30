package com.ludwize.animalcare

import com.ludwize.animalcare.ui.typingLine
import org.junit.Assert.assertEquals
import org.junit.Test

class TypingLineTest {
    private val c = "\u258f"

    @Test fun cursorAtTheEndAndInTheMiddle() {
        assertEquals("Lola$c", typingLine("Lola", 4))
        assertEquals("Lo${c}la", typingLine("Lola", 2))
        assertEquals("${c}Lola", typingLine("Lola", 0))
        assertEquals(c, typingLine("", 0))
    }

    @Test fun onlyTheCursorsLine() {
        assertEquals("two$c", typingLine("one\ntwo\nthree", 7))
        assertEquals("${c}two", typingLine("one\ntwo\nthree", 4))
        assertEquals("one$c", typingLine("one\ntwo", 3))
    }

    @Test fun longTextKeepsTheCursorInSight() {
        val text = "a".repeat(100) + "END"
        assertEquals("a".repeat(37) + "END" + c, typingLine(text, text.length))
        assertEquals("a".repeat(40) + c + "a".repeat(20), typingLine(text, 50))
    }

    @Test fun cursorOutOfRangeIsClamped() = assertEquals("ab$c", typingLine("ab", 9))
}
