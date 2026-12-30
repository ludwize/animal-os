package com.ludwize.animalcare

import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.ui.ImportQueue
import com.ludwize.animalcare.ui.fmt
import com.ludwize.animalcare.ui.toDoubleOrNullLoose
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.CoroutineContext

class SmallFixesTest {
    @Test fun chosenTimeStaysTheSameOnClockChangeDays() {
        val old = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Belgrade"))
        try {
            for (day in listOf(LocalDate.of(2027, 3, 28), LocalDate.of(2027, 10, 31))) {
                val epochDay = day.toEpochDay()
                for (minutes in listOf(8 * 60, 9 * 60, 23 * 60 + 59)) {
                    val at = Dates.millisOf(epochDay, minutes)
                    assertEquals(minutes, Dates.minutesOf(at))
                    assertEquals(epochDay, Dates.dayOf(at))
                }
            }
        } finally {
            TimeZone.setDefault(old)
        }
    }

    @Test fun weightKeepsItsGramsThroughTheForm() {
        val old = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            for (kg in listOf(0.345, 0.085, 4.125, 29.7, 12.0)) assertEquals(kg, kg.fmt().toDoubleOrNullLoose()!!, 0.0)
            assertEquals("0.345", 0.345.fmt())
            assertEquals("29.7", 29.7.fmt())
            assertEquals("-2.1", (29.7 - 31.8).fmt())
        } finally {
            Locale.setDefault(old)
        }
    }

    /** Runs what was dispatched only when asked, so a copy can be left unfinished. */
    private class Manual : CoroutineDispatcher() {
        private val queue = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { queue.addLast(block) }
        fun run() { while (queue.isNotEmpty()) queue.removeFirst().run() }
    }

    @Test fun importedFileWaitsForTheFormAndIsDeletedIfTheFormCloses() {
        val dispatcher = Manual()
        val deleted = mutableListOf<String>()
        val queue = ImportQueue(CoroutineScope(dispatcher), dispatcher) { deleted.add(it) }

        queue.add("entry", listOf("a", "bad")) { if (it == "bad") null else "$it.pdf" }
        assertTrue(queue.busy("entry"))
        assertEquals(0, queue.ready("entry"))
        dispatcher.run()
        // whichever screen shows this entry now (also one recreated by a rotation) gets the file, once
        assertFalse(queue.busy("entry"))
        assertEquals(listOf("a.pdf"), queue.take("entry"))
        assertEquals(emptyList<String>(), queue.take("entry"))

        queue.add("entry", listOf("b")) { "$it.pdf" }
        queue.drop("entry")
        dispatcher.run()
        assertEquals(listOf("b.pdf"), deleted)
        assertEquals(emptyList<String>(), queue.take("entry"))
    }
}
