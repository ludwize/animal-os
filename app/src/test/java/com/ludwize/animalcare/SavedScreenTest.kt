package com.ludwize.animalcare

import androidx.compose.runtime.saveable.SaverScope
import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.CaseFile
import com.ludwize.animalcare.data.HealthEntry
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Treatment
import com.ludwize.animalcare.ui.Navigator
import com.ludwize.animalcare.ui.Route
import com.ludwize.animalcare.ui.Tab
import com.ludwize.animalcare.ui.jsonSaver
import org.junit.Assert.assertEquals
import org.junit.Test

/** What is written into saved state before the activity is recreated (rotation) must read back the same. */
class SavedScreenTest {
    private inline fun <reified T> roundTrip(value: T): T {
        val saver = jsonSaver<T>()
        val saved = with(saver) { SaverScope { true }.save(value) }!!
        return saver.restore(saved)!!
    }

    @Test fun typedInputOfEveryFormSurvives() {
        val animal = Animal(name = "Rex \"mali\"\nšđčćž", notes = "alergija")
        val health = HealthEntry(animalId = "a", type = HealthType.VACCINE, day = 20000, title = "Besnilo", notes = "nalaz", attachments = listOf("x.pdf"))
        val treatment = Treatment(animalId = "a", name = "Apoquel", dose = "1/2", times = listOf(480, 1200), startDay = 20000)
        val reminder = Reminder(animalId = "a", title = "Šetnja", at = 1_800_000_000_000)
        val case = CaseFile(animalId = "a", title = "Povreda", openedDay = 20000, reason = "šapa")
        assertEquals(animal, roundTrip(animal))
        assertEquals(health, roundTrip(health))
        assertEquals(treatment, roundTrip(treatment))
        assertEquals(reminder, roundTrip(reminder))
        assertEquals(case, roundTrip(case))
    }

    @Test fun openScreensComeBackWithTheSameKeys() {
        val nav = Navigator()
        nav.tab(Tab.CASES)
        nav.go(Route.CaseDetail("c1"))
        nav.go(Route.CaseEdit("a1", null))
        val again = Navigator().apply { restore(nav.save()) }
        assertEquals(Tab.CASES, again.tab.value)
        assertEquals(listOf(Route.CaseDetail("c1"), Route.CaseEdit("a1", null)), again.stack.map { it.route })
        // the same key means the same saved input is found again
        assertEquals(nav.screenKey(), again.screenKey())
    }

    @Test fun inputOfAClosedScreenIsDropped() {
        val nav = Navigator()
        val dropped = mutableListOf<String>()
        nav.onDrop = { dropped.add(it) }
        nav.go(Route.AnimalEdit(null))
        val form = nav.screenKey()
        nav.replace(Route.AnimalDetail("a1"))
        val detail = nav.screenKey()
        nav.back()
        assertEquals(listOf(form, detail), dropped)
    }

    @Test fun brokenSavedStateIsIgnored() {
        val nav = Navigator()
        nav.restore("not json")
        assertEquals(Tab.ANIMALS, nav.tab.value)
        assertEquals(0, nav.stack.size)
    }
}
