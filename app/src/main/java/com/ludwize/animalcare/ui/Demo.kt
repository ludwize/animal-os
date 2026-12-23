package com.ludwize.animalcare.ui

import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.AnimalStatus
import com.ludwize.animalcare.data.CaseEvent
import com.ludwize.animalcare.data.CaseFile
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.HealthEntry
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.Origin
import com.ludwize.animalcare.data.Outcome
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Repeat
import com.ludwize.animalcare.data.Sex
import com.ludwize.animalcare.data.Species
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.data.Treatment

/** Sample data, only used by the emulator smoke test (launched with --ez demo true) on an empty install. */
object Demo {
    /** Demo data is only for the CI emulator: a real phone ignores the "demo" launch extra. */
    fun isEmulator(): Boolean =
        android.os.Build.HARDWARE in setOf("ranchu", "goldfish") || android.os.Build.PRODUCT.startsWith("sdk_gphone")

    fun seedIfEmpty() {
        if (Store.db.value.animals.isNotEmpty()) return
        // demo data and the smoke test are in Serbian
        com.ludwize.animalcare.data.Prefs.lang = com.ludwize.animalcare.data.AppLang.SR
        com.ludwize.animalcare.data.Prefs.setMode(com.ludwize.animalcare.data.AppMode.SHELTER) // demo has cases
        val t = Dates.today()
        val dog = Animal(
            name = "Lola", species = Species.DOG, breed = "Mešanka", sex = Sex.FEMALE, neutered = true,
            birthDay = t - 365 * 4 - 40, color = "Crno-bela", chip = "688038000123456",
            status = AnimalStatus.HOME, origin = Origin.ADOPTED, originDay = t - 365 * 3, originPlace = "Azil Beograd",
            notes = "Voli šetnje pored reke. Plaši se petardi.",
        )
        Store.saveAnimal(dog)
        listOf(24.1 to 300L, 23.6 to 200L, 23.2 to 120L, 22.8 to 45L, 22.5 to 5L).forEach { (kg, ago) ->
            Store.saveHealth(HealthEntry(animalId = dog.id, type = HealthType.WEIGHT, day = t - ago, title = "Merenje", weightKg = kg))
        }
        Store.saveHealth(HealthEntry(animalId = dog.id, type = HealthType.VACCINE, day = t - 350, title = "Besnilo", vet = "Vet ambulanta Novi Beograd", nextDueDay = t + 15, cost = 2500.0))
        Store.saveHealth(HealthEntry(animalId = dog.id, type = HealthType.CHECKUP, day = t - 20, title = "Kontrola kože", vet = "dr Petrović", notes = "Blaga alergija, prati se."))
        Store.saveTreatment(Treatment(animalId = dog.id, name = "Apoquel", dose = "1/2 tablete", times = listOf(8 * 60, 20 * 60), startDay = t - 3, endDay = t + 10))
        Store.saveReminder(Reminder(animalId = dog.id, title = "Kupiti hranu (Lola)", at = System.currentTimeMillis() - 2 * 3_600_000L))

        val hedgehog = Animal(
            name = "Bodljko", species = Species.HEDGEHOG, sex = Sex.UNKNOWN, status = AnimalStatus.IN_CARE,
            origin = Origin.RESCUED, originDay = t - 6, originPlace = "Slankamen, pored puta",
        )
        Store.saveAnimal(hedgehog)
        Store.saveCase(
            CaseFile(
                animalId = hedgehog.id, title = "Povreda noge", openedDay = t - 6, reason = "Pronađen kako šepa pored puta", place = "Slankamen",
                events = listOf(
                    CaseEvent(at = System.currentTimeMillis() - 6 * 86_400_000L, text = "Prijem, očišćena rana"),
                    CaseEvent(at = System.currentTimeMillis() - 2 * 86_400_000L, text = "Jede samostalno, rana zarasta"),
                ),
            ),
        )
        Store.saveReminder(Reminder(animalId = hedgehog.id, title = "Previjanje (Bodljko)", at = Dates.millisOf(t + 1, 10 * 60), repeat = Repeat.DAILY))

        val cat = Animal(name = "Mrki", species = Species.CAT, status = AnimalStatus.ARCHIVED, origin = Origin.FOUND)
        Store.saveAnimal(cat)
        Store.saveCase(CaseFile(animalId = cat.id, title = "Prehlada", openedDay = t - 90, outcome = Outcome.ADOPTED, closedDay = t - 60, outcomeNotes = "Udomljen kod komšije"))
    }
}
