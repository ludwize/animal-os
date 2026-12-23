package com.ludwize.animalcare.ui

import com.ludwize.animalcare.data.tr
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Repeat
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.remind.Scheduler
import com.ludwize.animalcare.ui.theme.K

@Composable
fun RemindersScreen(pad: PaddingValues) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val db by Store.db.collectAsState()
    var showDone by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Screen(tr("Podsetnici", "Reminders"), pad) {
            if (!Scheduler.canNotify(ctx)) Card(onClick = { openNotificationSettings(ctx) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.NotificationsOff, null, tint = K.Red)
                    Text(tr("Obaveštenja su isključena — dodirni da ih uključiš", "Notifications are off. Tap to turn them on"), Modifier.padding(start = 10.dp), fontSize = 14.sp)
                }
            }
            val open = db.reminders.filter { !it.done }.sortedBy { it.at }
            if (open.isEmpty() && db.reminders.none { it.done }) {
                Empty(tr("Nema podsetnika", "No reminders"), tr("Napravi ga ovde, ili dodaj terapiju / sledeći termin vakcine u kartonu.", "Create one here, or add a treatment / next vaccine date in the health record."))
            }
            val now = System.currentTimeMillis()
            val today = Dates.today()
            val groups = listOf<Pair<String, (Reminder) -> Boolean>>(
                tr("Kasni", "Overdue") to { it.at <= now },
                tr("Danas", "Today") to { it.at > now && Dates.dayOf(it.at) == today },
                tr("Sutra", "Tomorrow") to { Dates.dayOf(it.at) == today + 1 },
                tr("Narednih 7 dana", "Next 7 days") to { Dates.dayOf(it.at) in (today + 2)..(today + 7) },
                tr("Kasnije", "Later") to { Dates.dayOf(it.at) > today + 7 },
            )
            var shown = emptySet<String>()
            groups.forEach { (title, pred) ->
                val items = open.filter { it.id !in shown && pred(it) }
                shown = shown + items.map { it.id }
                if (items.isNotEmpty()) {
                    SectionTitle("$title (${items.size})")
                    items.forEach { ReminderRow(it, db) }
                }
            }
            val done = db.reminders.filter { it.done }.sortedByDescending { it.doneAt ?: it.at }
            if (done.isNotEmpty()) {
                SectionTitle(tr("Urađeno", "Done"), if (showDone) tr("Sakrij", "Hide") else tr("Prikaži", "Show") + " (${done.size})") { showDone = !showDone }
                if (showDone) done.take(30).forEach { ReminderRow(it, db) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                if (db.animals.isEmpty()) nav.go(Route.AnimalEdit(null)) else nav.go(Route.ReminderEdit(null, null))
            },
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text(tr("Novi podsetnik", "New reminder")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = pad.calculateBottomPadding() + 16.dp),
        )
    }
}

fun openNotificationSettings(ctx: android.content.Context) {
    runCatching {
        ctx.startActivity(
            android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

@Composable
fun ReminderEditScreen(animalId: String?, id: String?, pad: PaddingValues) {
    val nav = LocalNav.current
    val db by Store.db.collectAsState()
    val existing = remember(id) { id?.let { i -> Store.db.value.reminders.firstOrNull { it.id == i } } }
    val firstAnimal = remember { animalId ?: Store.db.value.animals.filter { it.status != com.ludwize.animalcare.data.AnimalStatus.ARCHIVED }.minByOrNull { it.name.lowercase() }?.id ?: Store.db.value.animals.firstOrNull()?.id }
    if (existing == null && firstAnimal == null) { LaunchedEffect(Unit) { nav.replace(Route.AnimalEdit(null)) }; return }
    val defaultAt = remember { Dates.millisOf(Dates.today() + 1, 9 * 60) }
    var r by rememberKept("r") { existing ?: Reminder(animalId = firstAnimal!!, title = "", at = defaultAt) }
    var confirmDelete by remember { mutableStateOf(false) }
    val dirty = if (existing == null) r.title.isNotBlank() else r != existing
    var confirmLeave by remember { mutableStateOf(false) }
    BackHandler(enabled = dirty) { confirmLeave = true }

    fun save() { Store.saveReminder(r.copy(title = r.title.trim(), done = false, doneAt = null)); nav.back() }

    Screen(if (existing == null) tr("Novi podsetnik", "New reminder") else tr("Podsetnik", "Reminder"), pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = {
            if (existing != null) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši", "Delete")) }
            TextButton(onClick = ::save, enabled = r.title.isNotBlank()) { Text(tr("Sačuvaj", "Save"), fontWeight = FontWeight.Bold) }
        }) {
        if (existing != null && !existing.done) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp)) {
                SmallButton(tr("Urađeno", "Done"), Icons.Filled.Check) { Store.completeReminder(existing.id); nav.back() }
                SmallButton(tr("Za 1 h", "In 1 h"), Icons.Filled.Snooze) { Store.snoozeReminder(existing.id, 60); nav.back() }
                SmallButton(tr("Sutra", "Tomorrow")) {
                    Store.saveReminder(existing.copy(at = Dates.millisOf(Dates.dayOf(existing.at).coerceAtLeast(Dates.today()) + 1, Dates.minutesOf(existing.at))))
                    nav.back()
                }
            }
        }
        if (existing?.done == true) Hint(tr("Urađeno", "Done") + " ${existing.doneAt?.let { Dates.fmtDateTime(it) } ?: ""}. " + tr("Čuvanjem se ponovo aktivira.", "Saving makes it active again."))
        Label(tr("Životinja", "Animal"))
        val animals = db.animals.filter { it.status != com.ludwize.animalcare.data.AnimalStatus.ARCHIVED || it.id == r.animalId }.sortedBy { it.name.lowercase() }
        ChoiceChips(animals.map { it.id }, r.animalId, { aid -> animals.firstOrNull { it.id == aid }?.let { "${it.species.emoji} ${it.name}" } ?: "?" }) { r = r.copy(animalId = it) }
        Field(tr("Šta treba uraditi *", "What needs doing *"), r.title, { r = r.copy(title = it) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(tr("Kupiti hranu", "Buy food"), tr("Šetnja", "Walk"), tr("Kupanje", "Bath"), tr("Češljanje", "Brushing"), tr("Zaštita od krpelja", "Tick protection"), tr("Kontrola kod veterinara", "Vet checkup")).forEach { s ->
                SmallButton(s) { r = r.copy(title = s) }
            }
        }
        DateField(tr("Datum", "Date"), Dates.dayOf(r.at), { d -> if (d != null) r = r.copy(at = Dates.millisOf(d, Dates.minutesOf(r.at))) }, clearable = false)
        TimeField(tr("Vreme", "Time"), Dates.minutesOf(r.at), { m -> r = r.copy(at = Dates.millisOf(Dates.dayOf(r.at), m)) })
        Label(tr("Ponavljanje", "Repeat"))
        ChoiceChips(Repeat.entries, r.repeat, { it.label }) { r = r.copy(repeat = it) }
        Field(tr("Napomena", "Notes"), r.notes, { r = r.copy(notes = it) }, singleLine = false, minLines = 2)
        if (r.sourceId != null) Hint(tr("Napravljeno iz kartona/terapije — izmene tamo ga mogu ponovo napraviti.", "Made from the health record / a treatment. Changes there can recreate it."))
    }
    if (confirmDelete && existing != null) Confirm(tr("Obrisati podsetnik?", "Delete reminder?"), existing.title,
        onConfirm = { Store.deleteReminder(existing.id); nav.back() }, onDismiss = { confirmDelete = false })
    if (confirmLeave) Confirm(tr("Odbaciti izmene?", "Discard changes?"), tr("Promene neće biti sačuvane.", "Your changes won't be saved."), confirm = tr("Odbaci", "Discard"), onConfirm = { nav.back() }, onDismiss = { confirmLeave = false })
}
