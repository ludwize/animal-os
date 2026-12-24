package com.ludwize.animalcare.ui

import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.AnimalStatus
import com.ludwize.animalcare.data.AppLang
import com.ludwize.animalcare.data.AppMode
import com.ludwize.animalcare.data.CaseEvent
import com.ludwize.animalcare.data.CaseFile
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.HealthEntry
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.Origin
import com.ludwize.animalcare.data.Prefs
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Repeat
import com.ludwize.animalcare.data.Sex
import com.ludwize.animalcare.data.Species
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.data.Treatment

/** Made-up English data for Play Store screenshots (store-shots branch only, emulator only). */
object DemoEn {
    fun seedIfEmpty() {
        if (Store.db.value.animals.isNotEmpty()) return
        Prefs.lang = AppLang.EN
        Prefs.currency = "EUR"
        Prefs.introDone = true
        Prefs.onboarded = true
        Prefs.setMode(AppMode.OWNER)
        val t = Dates.today()
        val now = System.currentTimeMillis()
        val vet = "Greenfield Vet Clinic"

        val max = Animal(
            name = "Max", species = Species.DOG, breed = "Labrador mix", sex = Sex.MALE, neutered = true,
            birthDay = t - 365 * 5 - 70, color = "Black", chip = "999000000000001",
            status = AnimalStatus.HOME, origin = Origin.ADOPTED, originDay = t - 365 * 4, originPlace = "Happy Tails Rescue",
            notes = "Loves long walks and tennis balls. Scared of fireworks.",
        )
        Store.saveAnimal(max)
        listOf(31.8 to 330L, 31.2 to 240L, 30.6 to 150L, 30.1 to 60L, 29.7 to 4L).forEach { (kg, ago) ->
            Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.WEIGHT, day = t - ago, title = "Weigh-in", weightKg = kg))
        }
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.VACCINE, day = t - 352, title = "Rabies", vet = vet, nextDueDay = t + 13, cost = 35.0))
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.VACCINE, day = t - 120, title = "DHPP booster", vet = vet, nextDueDay = t + 245, cost = 40.0))
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.DEWORM, day = t - 25, title = "Flea and tick tablet", nextDueDay = t + 5))
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.CHECKUP, day = t - 18, title = "Ear check", vet = "Dr. Sample, $vet", notes = "Mild ear infection, drops for 10 days.", cost = 45.0))
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.LAB, day = t - 18, title = "Ear swab", vet = vet, notes = "Yeast, no bacteria."))
        Store.saveTreatment(Treatment(animalId = max.id, name = "Ear drops", dose = "4 drops, left ear", times = listOf(8 * 60, 20 * 60), startDay = t - 3, endDay = t + 7))
        Store.saveReminder(Reminder(animalId = max.id, title = "Buy dog food (Max)", at = Dates.millisOf(t + 1, 17 * 60)))

        val luna = Animal(
            name = "Luna", species = Species.CAT, breed = "Tabby", sex = Sex.FEMALE, neutered = true,
            birthDay = t - 365 * 3 - 10, color = "Grey tabby", chip = "999000000000002",
            status = AnimalStatus.HOME, origin = Origin.FOUND, originDay = t - 365 * 3 + 60,
        )
        Store.saveAnimal(luna)
        Store.saveHealth(HealthEntry(animalId = luna.id, type = HealthType.VACCINE, day = t - 200, title = "Cat flu vaccine", vet = vet, nextDueDay = t + 165, cost = 30.0))
        Store.saveHealth(HealthEntry(animalId = luna.id, type = HealthType.WEIGHT, day = t - 30, title = "Weigh-in", weightKg = 4.3))
        Store.saveReminder(Reminder(animalId = luna.id, title = "Deworming (Luna)", at = Dates.millisOf(t + 9, 9 * 60), repeat = Repeat.MONTHLY))

        val bella = Animal(
            name = "Bella", species = Species.DOG, breed = "Beagle", sex = Sex.FEMALE, neutered = false,
            birthDay = t - 300, color = "Tricolour", status = AnimalStatus.HOME, origin = Origin.BOUGHT, originDay = t - 220,
        )
        Store.saveAnimal(bella)
        Store.saveHealth(HealthEntry(animalId = bella.id, type = HealthType.VACCINE, day = t - 200, title = "Puppy vaccines", vet = vet, nextDueDay = t + 30))

        // shelter part: a rescued hedgehog with a case, shown after switching to shelter mode
        val pip = Animal(
            name = "Pip", species = Species.HEDGEHOG, sex = Sex.UNKNOWN, status = AnimalStatus.IN_CARE,
            origin = Origin.RESCUED, originDay = t - 6, originPlace = "Found by the road",
        )
        Store.saveAnimal(pip)
        Store.saveCase(
            CaseFile(
                animalId = pip.id, title = "Injured leg", openedDay = t - 6, reason = "Found limping by the road", place = "Riverside path",
                events = listOf(
                    CaseEvent(at = now - 6 * 86_400_000L, text = "Intake, wound cleaned"),
                    CaseEvent(at = now - 4 * 86_400_000L, text = "Vet check, no fracture"),
                    CaseEvent(at = now - 2 * 86_400_000L, text = "Eating on its own, wound healing"),
                ),
            ),
        )
        Store.saveReminder(Reminder(animalId = pip.id, title = "Change bandage (Pip)", at = Dates.millisOf(t + 1, 10 * 60), repeat = Repeat.DAILY))
        val kitten = Animal(name = "Oscar", species = Species.CAT, status = AnimalStatus.FOR_ADOPTION, origin = Origin.FOUND, originDay = t - 40)
        Store.saveAnimal(kitten)
        Store.saveCase(CaseFile(animalId = kitten.id, title = "Found kitten", openedDay = t - 40, reason = "Found alone in a park", place = "City park"))
    }
}
