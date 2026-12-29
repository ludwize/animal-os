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
        if (r.done) return db
        // A double tap: this repeating reminder was moved forward a moment ago, don't skip the next dose too.
        if (r.repeat != Repeat.NONE && now - r.updatedAt < 1500 && db.reminders.any { it.done && it.doneAt == r.updatedAt }) return db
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

    /** True if a notification shown for the occurrence at [shownAt] still refers to an open one. */
    fun stillOpen(db: Db, id: String, shownAt: Long?): Boolean =
        db.reminders.any { it.id == id && !it.done && (shownAt == null || it.at == shownAt) }

    /** Moves only the current occurrence to [until]; later ones keep the original schedule. */
    fun postpone(db: Db, id: String, until: Long, now: Long): Db {
        val r = db.reminders.firstOrNull { it.id == id } ?: return db
        val moved = r.copy(at = until, baseAt = r.baseAt ?: r.at, notifiedAt = null, updatedAt = now)
        return db.copy(reminders = db.reminders.filterNot { it.id == id } + moved)
    }

    private fun scheduled(r: Reminder) = r.baseAt ?: r.at

    /**
     * Open reminders for treatment [t] after saving it over [old]. [existing] are all its reminders.
     * A dose already given does not come back and an overdue one does not disappear.
     */
    fun treatmentReminders(old: Treatment?, t: Treatment, animalName: String, existing: List<Reminder>, now: Long): List<Reminder> {
        if (!t.active) return emptyList()
        val title = "${t.name}${if (t.dose.isNotBlank()) " — ${t.dose}" else ""}" + if (animalName.isNotBlank()) " ($animalName)" else ""
        val (done, open) = existing.partition { it.done }
        val sameSchedule = old != null && old.active && old.repeat == t.repeat && old.startDay == t.startDay
        val times = t.times.distinct().sorted()
        val kept: Map<Int, Reminder> = if (!sameSchedule) emptyMap() else
            times.mapNotNull { m -> open.firstOrNull { Dates.minutesOf(scheduled(it)) == m }?.let { m to it } }.toMap()
        // A changed time of day takes over the day its old slot had reached (given today -> starts tomorrow).
        val replaced = if (!sameSchedule) emptyList() else (open - kept.values.toSet()).sortedBy { Dates.minutesOf(scheduled(it)) }
        val movedTo = times.filter { it !in kept && it !in old?.times.orEmpty() }.zip(replaced).toMap()
        return times.mapNotNull { minutes ->
            val keep = kept[minutes]
            val at = if (keep != null) keep.at else {
                val from = movedTo[minutes]
                var at = Dates.millisOf(if (from != null) Dates.dayOf(scheduled(from)) else t.startDay, minutes)
                val given = done.filter { Dates.minutesOf(scheduled(it)) == minutes }.maxOfOrNull { scheduled(it) }
                if (t.repeat == Repeat.NONE) {
                    // A one-time dose keeps its time even if it is past (it shows as overdue), unless already done.
                    if (given != null && given >= at) return@mapNotNull null
                } else {
                    while ((from == null && at < now - 60_000) || (given != null && at <= given)) at = Dates.next(at, t.repeat)
                }
                at
            }
            when {
                t.endDay != null && at > endOf(t.endDay) -> null
                keep != null -> keep.copy(title = title)
                else -> Reminder(animalId = t.animalId, title = title, at = at, repeat = t.repeat, sourceId = t.id)
            }
        }
    }

    /** Open reminders of a health entry after saving it over [old]; editing anything but the due date keeps them as they are. */
    fun healthReminders(old: HealthEntry?, e: HealthEntry, title: String, existing: List<Reminder>): List<Reminder> {
        val open = existing.filterNot { it.done }
        if (old != null && old.nextDueDay == e.nextDueDay) return open.map { it.copy(title = title) }
        val due = e.nextDueDay ?: return emptyList()
        return listOf(Reminder(id = open.firstOrNull()?.id ?: newId(), animalId = e.animalId, title = title, at = Dates.millisOf(due, 9 * 60), sourceId = e.id))
    }
}
