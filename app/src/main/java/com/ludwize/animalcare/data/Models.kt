package com.ludwize.animalcare.data

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** Whole database. Kept as one JSON file; small enough for a personal / small-shelter MVP. */
@Serializable
data class Db(
    val version: Int = 1,
    val animals: List<Animal> = emptyList(),
    val health: List<HealthEntry> = emptyList(),
    val treatments: List<Treatment> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val cases: List<CaseFile> = emptyList(),
    /** deleted ids, kept so a future cloud sync (Supabase) can propagate deletions */
    val tombstones: List<Tombstone> = emptyList(),
)

@Serializable
data class Tombstone(val kind: String, val id: String, val at: Long)

// Labels are in both UI languages (see Lang.kt); enums are stored by name, so labels can change freely.
enum class Species(private val sr: String, private val en: String, val emoji: String) {
    DOG("Pas", "Dog", "🐕"), CAT("Mačka", "Cat", "🐈"), BIRD("Ptica", "Bird", "🐦"), HEDGEHOG("Jež", "Hedgehog", "🦔"),
    RABBIT("Zec", "Rabbit", "🐇"), REPTILE("Gmizavac", "Reptile", "🦎"), WILD_MAMMAL("Divlji sisar", "Wild mammal", "🦊"), OTHER("Drugo", "Other", "🐾");
    val label: String get() = tr(sr, en)
}

enum class Sex(private val sr: String, private val en: String) {
    UNKNOWN("Nepoznato", "Unknown"), MALE("Mužjak", "Male"), FEMALE("Ženka", "Female");
    val label: String get() = tr(sr, en)
}

enum class AnimalStatus(private val sr: String, private val en: String) {
    HOME("Kod kuće", "At home"), IN_CARE("Na zbrinjavanju", "In care"), FOSTER("Privremeni smeštaj", "Foster"),
    FOR_ADOPTION("Za udomljavanje", "For adoption"), ARCHIVED("Arhiva", "Archive");
    val label: String get() = tr(sr, en)
}

enum class Origin(private val sr: String, private val en: String) {
    UNKNOWN("Nepoznato", "Unknown"), ADOPTED("Udomljen", "Adopted"), FOUND("Pronađen", "Found"), SURRENDERED("Predat", "Surrendered"),
    BOUGHT("Kupljen", "Bought"), BORN("Rođen kod nas", "Born here"), RESCUED("Spašen / povređen", "Rescued / injured");
    val label: String get() = tr(sr, en)
}

@Serializable
data class Animal(
    val id: String = newId(),
    val name: String,
    val species: Species = Species.DOG,
    val breed: String = "",
    val sex: Sex = Sex.UNKNOWN,
    val neutered: Boolean = false,
    /** epoch day of (approximate) birth */
    val birthDay: Long? = null,
    val color: String = "",
    val chip: String = "",
    val status: AnimalStatus = AnimalStatus.HOME,
    val origin: Origin = Origin.UNKNOWN,
    val originDay: Long? = null,
    val originPlace: String = "",
    val notes: String = "",
    /** file names inside app storage (photos/), first one is the cover */
    val photos: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

enum class HealthType(private val sr: String, private val en: String) {
    VACCINE("Vakcina", "Vaccine"), CHECKUP("Pregled", "Checkup"), DEWORM("Zaštita od parazita", "Parasite control"), LAB("Analiza / nalaz", "Lab / test result"),
    SURGERY("Intervencija", "Procedure"), WEIGHT("Merenje težine", "Weight"), SYMPTOM("Simptom", "Symptom"), NOTE("Beleška", "Note");
    val label: String get() = tr(sr, en)
}

@Serializable
data class HealthEntry(
    val id: String = newId(),
    val animalId: String,
    val type: HealthType,
    val day: Long,
    val title: String,
    val vet: String = "",
    val notes: String = "",
    val weightKg: Double? = null,
    val cost: Double? = null,
    /** file names inside app storage (files/) — photos or PDFs */
    val attachments: List<String> = emptyList(),
    /** epoch day of the next due date (e.g. revaccination); creates a reminder */
    val nextDueDay: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class Treatment(
    val id: String = newId(),
    val animalId: String,
    val name: String,
    val dose: String = "",
    /** minutes after midnight for each daily dose, e.g. [480, 1200] = 08:00 and 20:00 */
    val times: List<Int> = listOf(8 * 60),
    /** DAILY, WEEKLY or MONTHLY */
    val repeat: Repeat = Repeat.DAILY,
    val startDay: Long,
    val endDay: Long? = null,
    val notes: String = "",
    val active: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
)

enum class Repeat(private val sr: String, private val en: String) {
    NONE("Jednom", "Once"), DAILY("Svaki dan", "Every day"), WEEKLY("Svake nedelje", "Every week"),
    MONTHLY("Svakog meseca", "Every month"), YEARLY("Svake godine", "Every year");
    val label: String get() = tr(sr, en)
}

@Serializable
data class Reminder(
    val id: String = newId(),
    val animalId: String,
    val title: String,
    /** epoch millis */
    val at: Long,
    val repeat: Repeat = Repeat.NONE,
    val done: Boolean = false,
    val doneAt: Long? = null,
    val notifiedAt: Long? = null,
    /** id of HealthEntry / Treatment this reminder was generated from */
    val sourceId: String? = null,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)

enum class Outcome(private val sr: String, private val en: String, val closed: Boolean) {
    OPEN("U toku", "Ongoing", false), RECOVERED("Oporavljen", "Recovered", true), RELEASED("Pušten u prirodu", "Released", true),
    ADOPTED("Udomljen", "Adopted", true), RETURNED("Vraćen vlasniku", "Returned to owner", true), TRANSFERRED("Prebačen u drugi centar", "Transferred", true),
    DIED("Uginuo", "Died", true), EUTHANIZED("Eutanazija", "Euthanized", true);
    val label: String get() = tr(sr, en)
}

@Serializable
data class CaseEvent(val id: String = newId(), val at: Long, val text: String)

/** A case = one episode of care: intake → treatment → outcome. */
@Serializable
data class CaseFile(
    val id: String = newId(),
    val animalId: String,
    val title: String,
    val openedDay: Long,
    val reason: String = "",
    val place: String = "",
    val events: List<CaseEvent> = emptyList(),
    val outcome: Outcome = Outcome.OPEN,
    val closedDay: Long? = null,
    val outcomeNotes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)
