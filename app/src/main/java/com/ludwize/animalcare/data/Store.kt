package com.ludwize.animalcare.data

import android.content.Context
import android.util.Log
import com.ludwize.animalcare.remind.Scheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.LocalDateTime
import java.time.ZoneId

const val TAG = "AnimalOS"

val JsonFmt = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

/** Single source of truth: one JSON file in app storage, exposed as a StateFlow. */
object Store {
    private lateinit var appCtx: Context
    private val _db = MutableStateFlow(Db())
    val db: StateFlow<Db> = _db
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    private val file get() = File(appCtx.filesDir, "data.json")
    val photosDir get() = File(appCtx.filesDir, "photos").apply { mkdirs() }
    val filesDir get() = File(appCtx.filesDir, "files").apply { mkdirs() }

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        _db.value = readFile(file) ?: Db()
    }

    fun readFile(f: File): Db? = runCatching {
        if (f.exists()) JsonFmt.decodeFromString(Db.serializer(), f.readText()) else null
    }.onFailure { Log.e(TAG, "data.json read failed", it) }.getOrNull()

    /** Replaces the whole db (used by restore). */
    fun replace(newDb: Db) { _db.value = newDb; persist() }

    fun reload() { _db.value = readFile(file) ?: Db() }

    private fun update(block: (Db) -> Db) {
        synchronized(this) { _db.value = block(_db.value) }
        persist()
    }

    private fun persist() {
        val snapshot = _db.value
        io.launch {
            writeLock.withLock {
                runCatching {
                    val tmp = File(file.parentFile, "data.json.tmp")
                    tmp.writeText(JsonFmt.encodeToString(Db.serializer(), snapshot))
                    if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
                    Prefs.lastChangeAt = System.currentTimeMillis()
                }.onFailure { Log.e(TAG, "save failed", it) }
            }
            Scheduler.reschedule(appCtx)
        }
    }

    /** Synchronous save used by receivers before the process may die. */
    fun flushBlocking() {
        runCatching { file.writeText(JsonFmt.encodeToString(Db.serializer(), _db.value)) }
    }

    private fun tomb(db: Db, kind: String, ids: Collection<String>) =
        db.tombstones + ids.map { Tombstone(kind, it, System.currentTimeMillis()) }

    // ---------- lookups ----------
    fun animal(id: String) = _db.value.animals.firstOrNull { it.id == id }

    // ---------- animals ----------
    fun saveAnimal(a: Animal) = update { db ->
        val n = a.copy(updatedAt = System.currentTimeMillis())
        db.copy(animals = db.animals.filterNot { it.id == a.id } + n)
    }

    fun deleteAnimal(id: String) {
        val db0 = _db.value
        val a = db0.animals.firstOrNull { it.id == id } ?: return
        val health = db0.health.filter { it.animalId == id }
        a.photos.forEach { File(photosDir, it).delete() }
        health.flatMap { it.attachments }.forEach { File(filesDir, it).delete() }
        update { db ->
            var t = tomb(db, "animal", listOf(id))
            t = t + health.map { Tombstone("health", it.id, System.currentTimeMillis()) }
            db.copy(
                animals = db.animals.filterNot { it.id == id },
                health = db.health.filterNot { it.animalId == id },
                treatments = db.treatments.filterNot { it.animalId == id },
                reminders = db.reminders.filterNot { it.animalId == id },
                cases = db.cases.filterNot { it.animalId == id },
                tombstones = t,
            )
        }
    }

    // ---------- health ----------
    fun saveHealth(e: HealthEntry) = update { db ->
        val n = e.copy(updatedAt = System.currentTimeMillis())
        val animalName = db.animals.firstOrNull { it.id == e.animalId }?.name.orEmpty()
        val others = db.reminders.filterNot { it.sourceId == e.id && !it.done }
        val rem = e.nextDueDay?.let { due ->
            val existing = db.reminders.firstOrNull { it.sourceId == e.id && !it.done }
            Reminder(
                id = existing?.id ?: newId(),
                animalId = e.animalId,
                title = "${e.type.label}: ${e.title}".trim() + if (animalName.isNotBlank()) " ($animalName)" else "",
                at = Dates.millisOf(due, 9 * 60),
                sourceId = e.id,
            )
        }
        db.copy(health = db.health.filterNot { it.id == e.id } + n, reminders = others + listOfNotNull(rem))
    }

    fun deleteHealth(id: String) {
        _db.value.health.firstOrNull { it.id == id }?.attachments?.forEach { File(filesDir, it).delete() }
        update { db ->
            db.copy(
                health = db.health.filterNot { it.id == id },
                reminders = db.reminders.filterNot { it.sourceId == id && !it.done },
                tombstones = tomb(db, "health", listOf(id)),
            )
        }
    }

    // ---------- treatments ----------
    fun saveTreatment(t: Treatment) = update { db ->
        val n = t.copy(updatedAt = System.currentTimeMillis())
        val animalName = db.animals.firstOrNull { it.id == t.animalId }?.name.orEmpty()
        val keep = db.reminders.filterNot { it.sourceId == t.id && !it.done }
        val now = System.currentTimeMillis()
        val rems = if (!t.active) emptyList() else t.times.sorted().mapNotNull { minutes ->
            var at = Dates.millisOf(t.startDay, minutes)
            while (at < now - 60_000) at = Dates.next(at, t.repeat)
            if (t.endDay != null && at > Dates.millisOf(t.endDay, 23 * 60 + 59)) null
            else Reminder(
                animalId = t.animalId,
                title = "${t.name}${if (t.dose.isNotBlank()) " — ${t.dose}" else ""}" + if (animalName.isNotBlank()) " ($animalName)" else "",
                at = at, repeat = t.repeat, sourceId = t.id,
            )
        }
        db.copy(treatments = db.treatments.filterNot { it.id == t.id } + n, reminders = keep + rems)
    }

    fun deleteTreatment(id: String) = update { db ->
        db.copy(
            treatments = db.treatments.filterNot { it.id == id },
            reminders = db.reminders.filterNot { it.sourceId == id && !it.done },
            tombstones = tomb(db, "treatment", listOf(id)),
        )
    }

    // ---------- reminders ----------
    fun saveReminder(r: Reminder) = update { db ->
        db.copy(reminders = db.reminders.filterNot { it.id == r.id } + r.copy(updatedAt = System.currentTimeMillis(), notifiedAt = null))
    }

    fun deleteReminder(id: String) = update { db ->
        db.copy(reminders = db.reminders.filterNot { it.id == id }, tombstones = tomb(db, "reminder", listOf(id)))
    }

    /** Marks a reminder done. Repeating ones move to their next occurrence (and a done copy is kept as history). */
    fun completeReminder(id: String) = update { db ->
        val r = db.reminders.firstOrNull { it.id == id } ?: return@update db
        val now = System.currentTimeMillis()
        val doneCopy = r.copy(id = if (r.repeat == Repeat.NONE) r.id else newId(), done = true, doneAt = now, updatedAt = now)
        if (r.repeat == Repeat.NONE) return@update db.copy(reminders = db.reminders.filterNot { it.id == id } + doneCopy)
        var next = Dates.next(r.at, r.repeat)
        while (next < now) next = Dates.next(next, r.repeat)
        val treatmentEnd = db.treatments.firstOrNull { it.id == r.sourceId }?.endDay
        val moved = if (treatmentEnd != null && next > Dates.millisOf(treatmentEnd, 23 * 60 + 59)) null
        else r.copy(at = next, notifiedAt = null, updatedAt = now)
        db.copy(reminders = db.reminders.filterNot { it.id == id } + doneCopy + listOfNotNull(moved))
    }

    fun snoozeReminder(id: String, minutes: Int) = update { db ->
        val r = db.reminders.firstOrNull { it.id == id } ?: return@update db
        db.copy(reminders = db.reminders.filterNot { it.id == id } +
            r.copy(at = System.currentTimeMillis() + minutes * 60_000L, notifiedAt = null, updatedAt = System.currentTimeMillis()))
    }

    fun markNotified(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        update { db -> db.copy(reminders = db.reminders.map { if (it.id in ids) it.copy(notifiedAt = now) else it }) }
    }

    // ---------- cases ----------
    fun saveCase(c: CaseFile) = update { db ->
        db.copy(cases = db.cases.filterNot { it.id == c.id } + c.copy(updatedAt = System.currentTimeMillis()))
    }

    fun deleteCase(id: String) = update { db ->
        db.copy(cases = db.cases.filterNot { it.id == id }, tombstones = tomb(db, "case", listOf(id)))
    }
}

object Dates {
    val zone: ZoneId get() = ZoneId.systemDefault()
    fun today(): Long = LocalDate.now().toEpochDay()
    fun millisOf(epochDay: Long, minutes: Int): Long =
        LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).plusMinutes(minutes.toLong()).toInstant().toEpochMilli()

    fun dayOf(millis: Long): Long = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()
    fun minutesOf(millis: Long): Int = java.time.Instant.ofEpochMilli(millis).atZone(zone).let { it.hour * 60 + it.minute }

    fun next(millis: Long, r: Repeat): Long {
        val t = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), zone)
        val n = when (r) {
            Repeat.NONE -> return millis
            Repeat.DAILY -> t.plusDays(1)
            Repeat.WEEKLY -> t.plusWeeks(1)
            Repeat.MONTHLY -> t.plusMonths(1)
            Repeat.YEARLY -> t.plusYears(1)
        }
        return n.atZone(zone).toInstant().toEpochMilli()
    }

    private val months = listOf("jan", "feb", "mar", "apr", "maj", "jun", "jul", "avg", "sep", "okt", "nov", "dec")
    private val monthsEn = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    /** "24. dec 2026." / "24 Dec 2026"; Spanish, Italian and French use the locale's short month ("24 dic 2026", "24 déc. 2026"). */
    fun fmtDay(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).let {
        when (L.current) {
            AppLang.SR -> "${it.dayOfMonth}. ${months[it.monthValue - 1]} ${it.year}."
            AppLang.EN -> "${it.dayOfMonth} ${monthsEn[it.monthValue - 1]} ${it.year}"
            else -> it.format(DateTimeFormatter.ofPattern("d MMM yyyy", L.locale))
        }
    }
    fun fmtTime(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)
    fun fmtDateTime(millis: Long) = "${fmtDay(dayOf(millis))} ${tr("u", "at", "a las", "alle", "à")} ${fmtTime(minutesOf(millis))}"

    /** "3 god. 2 mes." / "3 y 2 mo" style age; Spanish, Italian and French spell the words out ("3 años 2 meses"). */
    fun age(birthDay: Long?): String {
        if (birthDay == null) return ""
        val p = java.time.Period.between(LocalDate.ofEpochDay(birthDay), LocalDate.now())
        val y = "${p.years} ${Words.year.of(p.years)}"
        val m = "${p.months} ${Words.month.of(p.months)}"
        return when {
            p.years > 0 && p.months > 0 -> tr("${p.years} god. ${p.months} mes.", "${p.years} y ${p.months} mo", "$y $m", "$y $m", "$y $m")
            p.years > 0 -> tr("${p.years} god.", "${p.years} y", y, y, y)
            p.months > 0 -> tr("${p.months} mes.", "${p.months} mo", m, m, m)
            else -> "${p.days} ${Words.day.of(p.days)}"
        }
    }

    fun relative(millis: Long): String {
        val d = dayOf(millis) - today()
        val time = fmtTime(minutesOf(millis))
        return when (d) {
            0L -> tr("Danas u $time", "Today at $time", "Hoy a las $time", "Oggi alle $time", "Aujourd'hui à $time")
            1L -> tr("Sutra u $time", "Tomorrow at $time", "Mañana a las $time", "Domani alle $time", "Demain à $time")
            -1L -> tr("Juče u $time", "Yesterday at $time", "Ayer a las $time", "Ieri alle $time", "Hier à $time")
            in 2..6 -> tr("Za $d dana, $time", "In $d days, $time", "En $d días, $time", "Tra $d giorni, $time", "Dans $d jours, $time")
            else -> fmtDateTime(millis)
        }
    }
}
