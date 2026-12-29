package com.ludwize.animalcare.data

/** Reminder rules as plain functions of the database, so they can be unit tested. */
object Rules {
    private fun endOf(day: Long): Long = Dates.millisOf(day, 23 * 60 + 59)

    /** When this reminder should notify next, or null if never (again). */
    fun nextFire(r: Reminder, treatmentEnd: Long? = null): Long? {
        if (r.done) return null
        val notified = r.notifiedAt
        if (notified == null || notified < r.at) return r.at
        if (r.repeat == Repeat.NONE) return null
        // Already notified but not marked done: notify again at the next scheduled occurrence.
        var next = r.baseAt ?: r.at
        while (next <= maxOf(notified, r.at)) next = Dates.next(next, r.repeat)
        return if (treatmentEnd != null && next > endOf(treatmentEnd)) null else next
    }

    /** Every reminder that can still notify, with its time. Archived animals are left out. */
    fun upcoming(db: Db): List<Pair<Reminder, Long>> {
        val archived = db.animals.filter { it.status == AnimalStatus.ARCHIVED }.mapTo(HashSet()) { it.id }
        val ends = db.treatments.associate { it.id to it.endDay }
        return db.reminders.filterNot { it.animalId in archived }
            .mapNotNull { r -> nextFire(r, ends[r.sourceId])?.let { r to it } }
    }

    /** Marks a reminder done. Repeating ones move to their next occurrence (and a done copy is kept as history). */
    fun complete(db: Db, id: String, now: Long): Db {
        val r = db.reminders.firstOrNull { it.id == id } ?: return db
        val doneCopy = r.copy(id = if (r.repeat == Repeat.NONE) r.id else newId(), done = true, doneAt = now, updatedAt = now)
        val others = db.reminders.filterNot { it.id == id }
        if (r.repeat == Repeat.NONE) return db.copy(reminders = others + doneCopy)
        var next = Dates.next(r.baseAt ?: r.at, r.repeat)
        while (next < now || next <= r.at) next = Dates.next(next, r.repeat)
        val treatmentEnd = db.treatments.firstOrNull { it.id == r.sourceId }?.endDay
        val moved = if (treatmentEnd != null && next > endOf(treatmentEnd)) null
        else r.copy(at = next, baseAt = null, notifiedAt = null, updatedAt = now)
        return db.copy(reminders = others + doneCopy + listOfNotNull(moved))
    }

    /** Moves only the current occurrence to [until]; later ones keep the original schedule. */
    fun postpone(db: Db, id: String, until: Long, now: Long): Db {
        val r = db.reminders.firstOrNull { it.id == id } ?: return db
        val moved = r.copy(at = until, baseAt = r.baseAt ?: r.at, notifiedAt = null, updatedAt = now)
        return db.copy(reminders = db.reminders.filterNot { it.id == id } + moved)
    }

    /** Open reminders for a treatment, one per daily time. [history] is this treatment's done reminders. */
    fun treatmentReminders(t: Treatment, animalName: String, history: List<Reminder>, now: Long): List<Reminder> {
        if (!t.active) return emptyList()
        val title = "${t.name}${if (t.dose.isNotBlank()) " — ${t.dose}" else ""}" + if (animalName.isNotBlank()) " ($animalName)" else ""
        return t.times.sorted().mapNotNull { minutes ->
            var at = Dates.millisOf(t.startDay, minutes)
            if (t.repeat == Repeat.NONE) {
                // A one-time dose keeps its time even if it is past (it shows as overdue), unless already done.
                if (history.any { (it.baseAt ?: it.at) == at }) return@mapNotNull null
            } else {
                while (at < now - 60_000) at = Dates.next(at, t.repeat)
            }
            if (t.endDay != null && at > endOf(t.endDay)) null
            else Reminder(animalId = t.animalId, title = title, at = at, repeat = t.repeat, sourceId = t.id)
        }
    }
}
