package com.ludwize.animalcare

import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.AnimalStatus
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.Db
import com.ludwize.animalcare.data.HealthEntry
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Repeat
import com.ludwize.animalcare.data.Rules
import com.ludwize.animalcare.data.Treatment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
        val r = Rules.treatmentReminders(null, t, "", emptyList(), at(0, 12)).single()
        assertEquals(at(0, 8), r.at)
        // once done, saving the treatment again does not bring it back
        assertEquals(emptyList<Reminder>(), Rules.treatmentReminders(t, t, "", listOf(r.copy(done = true)), at(1, 12)))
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

    private val meds = Treatment(id = "t", animalId = "a", name = "x", startDay = day, times = listOf(8 * 60))
    private fun medsDb(at: Long) = Db(treatments = listOf(meds), reminders = listOf(daily(at).copy(sourceId = "t", updatedAt = 0)))
    private fun edit(db: Db, t: Treatment, now: Long) =
        Rules.treatmentReminders(db.treatments.single(), t, "", db.reminders, now)

    @Test fun doubleTapDoesNotSkipTheNextDose() {
        val once = Rules.complete(medsDb(at(0, 8)), "r", at(0, 8, 5))
        assertEquals(once, Rules.complete(once, "r", at(0, 8, 5) + 300))
        assertEquals(at(2, 8), Rules.complete(once, "r", at(0, 8, 10)).open().at)
    }

    @Test fun oldNotificationDoesNotTouchTheNextDose() {
        val db = medsDb(at(0, 8))
        assertTrue(Rules.stillOpen(db, "r", at(0, 8)))
        assertFalse(Rules.stillOpen(Rules.complete(db, "r", at(0, 8, 5)), "r", at(0, 8)))
    }

    @Test fun editingTreatmentKeepsGivenAndOverdueDoses() {
        // given early at 7:00, then edited: today's 8:00 does not come back
        val given = Rules.complete(medsDb(at(0, 8)), "r", at(0, 7))
        assertEquals(at(1, 8), edit(given, meds.copy(dose = "2"), at(0, 7, 30)).single().at)
        // same when the time of day changes
        assertEquals(at(1, 9), edit(given, meds.copy(times = listOf(9 * 60)), at(0, 7, 30)).single().at)
        // an overdue dose stays
        val overdue = edit(medsDb(at(0, 8)), meds.copy(dose = "2"), at(0, 12)).single()
        assertEquals(at(0, 8), overdue.at)
        assertEquals("r", overdue.id)
        // an added time starts from now
        assertEquals(listOf(at(0, 8), at(0, 20)), edit(medsDb(at(0, 8)), meds.copy(times = listOf(8 * 60, 20 * 60)), at(0, 12)).map { it.at })
    }

    @Test fun editingOldVaccineDoesNotReviveDoneReminder() {
        val e = HealthEntry(id = "h", animalId = "a", type = HealthType.VACCINE, day = day, title = "v", nextDueDay = day + 1)
        val first = Rules.healthReminders(null, e, "v", emptyList()).single()
        assertEquals(emptyList<Reminder>(), Rules.healthReminders(e, e.copy(notes = "n"), "v", listOf(first.copy(done = true))))
        assertEquals(at(5, 9), Rules.healthReminders(e, e.copy(nextDueDay = day + 5), "v", listOf(first.copy(done = true))).single().at)
    }
}
