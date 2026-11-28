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

enum class Species(val label: String, val emoji: String) {
    DOG("Pas", "🐕"), CAT("Mačka", "🐈"), BIRD("Ptica", "🐦"), HEDGEHOG("Jež", "🦔"),
    RABBIT("Zec", "🐇"), REPTILE("Gmizavac", "🦎"), WILD_MAMMAL("Divlji sisar", "🦊"), OTHER("Drugo", "🐾")
}

enum class Sex(val label: String) { UNKNOWN("Nepoznato"), MALE("Mužjak"), FEMALE("Ženka") }

enum class AnimalStatus(val label: String) {
    HOME("Kod kuće"), IN_CARE("Na zbrinjavanju"), FOSTER("Privremeni smeštaj"), FOR_ADOPTION("Za udomljavanje"), ARCHIVED("Arhiva")
}

enum class Origin(val label: String) {
    UNKNOWN("Nepoznato"), ADOPTED("Udomljen"), FOUND("Pronađen"), SURRENDERED("Predat"), BOUGHT("Kupljen"), BORN("Rođen kod nas"), RESCUED("Spašen / povređen")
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

enum class HealthType(val label: String) {
    VACCINE("Vakcina"), CHECKUP("Pregled"), DEWORM("Zaštita od parazita"), LAB("Analiza / nalaz"),
    SURGERY("Intervencija"), WEIGHT("Merenje težine"), SYMPTOM("Simptom"), NOTE("Beleška")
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

enum class Repeat(val label: String) { NONE("Jednom"), DAILY("Svaki dan"), WEEKLY("Svake nedelje"), MONTHLY("Svakog meseca"), YEARLY("Svake godine") }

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

enum class Outcome(val label: String, val closed: Boolean) {
    OPEN("U toku", false), RECOVERED("Oporavljen", true), RELEASED("Pušten u prirodu", true),
    ADOPTED("Udomljen", true), RETURNED("Vraćen vlasniku", true), TRANSFERRED("Prebačen u drugi centar", true),
    DIED("Uginuo", true), EUTHANIZED("Eutanazija", true)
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
