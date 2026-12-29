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
enum class Species(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String, val emoji: String) {
    DOG("Pas", "Dog", "Perro", "Cane", "Chien", "🐕"), CAT("Mačka", "Cat", "Gato", "Gatto", "Chat", "🐈"), BIRD("Ptica", "Bird", "Ave", "Uccello", "Oiseau", "🐦"), HEDGEHOG("Jež", "Hedgehog", "Erizo", "Riccio", "Hérisson", "🦔"),
    RABBIT("Zec", "Rabbit", "Conejo", "Coniglio", "Lapin", "🐇"), REPTILE("Gmizavac", "Reptile", "Reptil", "Rettile", "Reptile", "🦎"), WILD_MAMMAL("Divlji sisar", "Wild mammal", "Mamífero salvaje", "Mammifero selvatico", "Mammifère sauvage", "🦊"), OTHER("Drugo", "Other", "Otro", "Altro", "Autre", "🐾");
    val label: String get() = tr(sr, en, es, it, fr)
}

enum class Sex(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    UNKNOWN("Nepoznato", "Unknown", "Desconocido", "Sconosciuto", "Inconnu"), MALE("Mužjak", "Male", "Macho", "Maschio", "Mâle"), FEMALE("Ženka", "Female", "Hembra", "Femmina", "Femelle");
    val label: String get() = tr(sr, en, es, it, fr)
}

enum class AnimalStatus(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    HOME("Kod kuće", "At home", "En casa", "A casa", "À la maison"), IN_CARE("Na zbrinjavanju", "In care", "En cuidado", "In cura", "En soins"), FOSTER("Privremeni smeštaj", "Foster", "Casa de acogida", "Stallo", "Famille d'accueil"),
    FOR_ADOPTION("Za udomljavanje", "For adoption", "En adopción", "In adozione", "À adopter"), ARCHIVED("Arhiva", "Archive", "Archivo", "Archivio", "Archives");
    val label: String get() = tr(sr, en, es, it, fr)
}

enum class Origin(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    UNKNOWN("Nepoznato", "Unknown", "Desconocido", "Sconosciuto", "Inconnu"), ADOPTED("Udomljen", "Adopted", "Adoptado", "Adottato", "Adopté"), FOUND("Pronađen", "Found", "Encontrado", "Trovato", "Trouvé"), SURRENDERED("Predat", "Surrendered", "Entregado", "Ceduto", "Cédé"),
    BOUGHT("Kupljen", "Bought", "Comprado", "Acquistato", "Acheté"), BORN("Rođen kod nas", "Born here", "Nacido aquí", "Nato da noi", "Né chez nous"), RESCUED("Spašen / povređen", "Rescued / injured", "Rescatado / herido", "Soccorso / ferito", "Secouru / blessé");
    val label: String get() = tr(sr, en, es, it, fr)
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

enum class HealthType(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    VACCINE("Vakcina", "Vaccine", "Vacuna", "Vaccino", "Vaccin"), CHECKUP("Pregled", "Checkup", "Consulta", "Visita", "Consultation"), DEWORM("Zaštita od parazita", "Parasite control", "Antiparasitario", "Antiparassitario", "Antiparasitaire"), LAB("Analiza / nalaz", "Lab / test result", "Análisis / resultado", "Analisi / referto", "Analyse / résultat"),
    SURGERY("Intervencija", "Procedure", "Intervención", "Intervento", "Intervention"), WEIGHT("Merenje težine", "Weight", "Peso", "Peso", "Poids"), SYMPTOM("Simptom", "Symptom", "Síntoma", "Sintomo", "Symptôme"), NOTE("Beleška", "Note", "Nota", "Nota", "Note");
    val label: String get() = tr(sr, en, es, it, fr)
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

enum class Repeat(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    NONE("Jednom", "Once", "Una vez", "Una volta", "Une fois"), DAILY("Svaki dan", "Every day", "Cada día", "Ogni giorno", "Tous les jours"), WEEKLY("Svake nedelje", "Every week", "Cada semana", "Ogni settimana", "Toutes les semaines"),
    MONTHLY("Svakog meseca", "Every month", "Cada mes", "Ogni mese", "Tous les mois"), YEARLY("Svake godine", "Every year", "Cada año", "Ogni anno", "Tous les ans");
    val label: String get() = tr(sr, en, es, it, fr)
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
    /** scheduled time of a postponed reminder (`at` then holds the postponed time); null when not postponed */
    val baseAt: Long? = null,
    /** id of HealthEntry / Treatment this reminder was generated from */
    val sourceId: String? = null,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)

enum class Outcome(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String, val closed: Boolean) {
    OPEN("U toku", "Ongoing", "En curso", "In corso", "En cours", false), RECOVERED("Oporavljen", "Recovered", "Recuperado", "Guarito", "Rétabli", true), RELEASED("Pušten u prirodu", "Released", "Liberado", "Liberato", "Relâché", true),
    ADOPTED("Udomljen", "Adopted", "Adoptado", "Adottato", "Adopté", true), RETURNED("Vraćen vlasniku", "Returned to owner", "Devuelto al propietario", "Restituito al proprietario", "Rendu au propriétaire", true), TRANSFERRED("Prebačen u drugi centar", "Transferred", "Trasladado", "Trasferito", "Transféré", true),
    DIED("Uginuo", "Died", "Fallecido", "Deceduto", "Décédé", true), EUTHANIZED("Eutanazija", "Euthanized", "Eutanasia", "Eutanasia", "Euthanasie", true);
    val label: String get() = tr(sr, en, es, it, fr)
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
