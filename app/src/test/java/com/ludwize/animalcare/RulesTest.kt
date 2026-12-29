package com.ludwize.animalcare

import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.AnimalStatus
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.Db
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Repeat
import com.ludwize.animalcare.data.Rules
import com.ludwize.animalcare.data.Treatment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RulesTest {
    private val day = LocalDate.of(2026, 6, 10).toEpochDay()
    private fun at(d: Long, hour: Int, min: Int = 0) = Dates.millisOf(day + d, hour * 60 + min)
    private fun daily(at: Long, notifiedAt: Long? = null) =
        Reminder(id = "r", animalId = "a", title = "t", at = at, repeat = Repeat.DAILY, notifiedAt = notifiedAt)
    private fun Db.open() = reminders.single { !it.done }

    @Test(timeout = 5000) fun oneTimeTreatmentInThePastDoesNotLoop() {
        val t = Treatment(id = "t", animalId = "a", name = "x", repeat = Repeat.NONE, startDay = day, times = listOf(8 * 60))
        val r = Rules.treatmentReminders(t, "", emptyList(), at(0, 12)).single()
        assertEquals(at(0, 8), r.at)
        // once done, saving the treatment again does not bring it back
        assertEquals(emptyList<Reminder>(), Rules.treatmentReminders(t, "", listOf(r.copy(done = true)), at(1, 12)))
    }

    @Test fun missedRepeatingDoseNotifiesAgainNextTime() {
        assertEquals(at(0, 8), Rules.nextFire(daily(at(0, 8))))
        assertEquals(at(1, 8), Rules.nextFire(daily(at(0, 8), notifiedAt = at(0, 8))))
        assertEquals(at(3, 8), Rules.nextFire(daily(at(0, 8), notifiedAt = at(2, 9))))
        // not after the treatment has ended
        assertNull(Rules.nextFire(daily(at(0, 8), notifiedAt = at(0, 8)), treatmentEnd = day))
        // a one-time reminder notifies once
        assertNull(Rules.nextFire(daily(at(0, 8), notifiedAt = at(0, 8)).copy(repeat = Repeat.NONE)))
    }

    @Test fun snoozeDoesNotShiftLaterDoses() {
        var db = Db(reminders = listOf(daily(at(0, 8), notifiedAt = at(0, 8))))
        db = Rules.postpone(db, "r", at(0, 8, 30), at(0, 8))
        db = Rules.postpone(db, "r", at(0, 9), at(0, 8, 30))
        assertEquals(at(0, 9), Rules.nextFire(db.open()))
        assertEquals(at(1, 8), Rules.nextFire(db.open().copy(notifiedAt = at(0, 9))))
        db = Rules.complete(db, "r", at(0, 9, 5))
        assertEquals(at(1, 8), db.open().at)
        assertNull(db.open().baseAt)
    }

    @Test fun postponedToTomorrowAndDoneEarlyDoesNotRepeatTheSameDay() {
        var db = Db(reminders = listOf(daily(at(0, 8))))
        db = Rules.postpone(db, "r", at(1, 8), at(0, 8))
        db = Rules.complete(db, "r", at(1, 7, 50))
        assertEquals(at(2, 8), db.open().at)
    }

    @Test fun archivedAnimalsDoNotNotify() {
        val db = Db(animals = listOf(Animal(id = "a", name = "A", status = AnimalStatus.ARCHIVED)), reminders = listOf(daily(at(0, 8))))
        assertEquals(0, Rules.upcoming(db).size)
        assertEquals(1, Rules.upcoming(db.copy(animals = listOf(Animal(id = "a", name = "A")))).size)
    }
}
