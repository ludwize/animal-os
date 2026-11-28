package com.ludwize.animalcare.ui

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
        Screen("Podsetnici", pad) {
            if (!Scheduler.canNotify(ctx)) Card(onClick = { openNotificationSettings(ctx) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.NotificationsOff, null, tint = K.Red)
                    Text("Obaveštenja su isključena — dodirni da ih uključiš", Modifier.padding(start = 10.dp), fontSize = 14.sp)
                }
            }
            val open = db.reminders.filter { !it.done }.sortedBy { it.at }
            if (open.isEmpty() && db.reminders.none { it.done }) {
                Empty("Nema podsetnika", "Napravi ga ovde, ili dodaj terapiju / sledeći termin vakcine u kartonu.")
            }
            val now = System.currentTimeMillis()
            val today = Dates.today()
            val groups = listOf<Pair<String, (Reminder) -> Boolean>>(
                "Kasni" to { it.at <= now },
                "Danas" to { it.at > now && Dates.dayOf(it.at) == today },
                "Sutra" to { Dates.dayOf(it.at) == today + 1 },
                "Narednih 7 dana" to { Dates.dayOf(it.at) in (today + 2)..(today + 7) },
                "Kasnije" to { Dates.dayOf(it.at) > today + 7 },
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
                SectionTitle("Urađeno", if (showDone) "Sakrij" else "Prikaži (${done.size})") { showDone = !showDone }
                if (showDone) done.take(30).forEach { ReminderRow(it, db) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                if (db.animals.isEmpty()) nav.go(Route.AnimalEdit(null)) else nav.go(Route.ReminderEdit(null, null))
            },
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Novi podsetnik") },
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

    Screen(if (existing == null) "Novi podsetnik" else "Podsetnik", pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = {
            if (existing != null) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, "Obriši") }
            TextButton(onClick = ::save, enabled = r.title.isNotBlank()) { Text("Sačuvaj", fontWeight = FontWeight.Bold) }
        }) {
        if (existing != null && !existing.done) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp)) {
                SmallButton("Urađeno", Icons.Filled.Check) { Store.completeReminder(existing.id); nav.back() }
                SmallButton("Za 1 h", Icons.Filled.Snooze) { Store.snoozeReminder(existing.id, 60); nav.back() }
                SmallButton("Sutra") {
                    Store.saveReminder(existing.copy(at = Dates.millisOf(Dates.dayOf(existing.at).coerceAtLeast(Dates.today()) + 1, Dates.minutesOf(existing.at))))
                    nav.back()
                }
            }
        }
        if (existing?.done == true) Hint("Urađeno ${existing.doneAt?.let { Dates.fmtDateTime(it) } ?: ""}. Čuvanjem se ponovo aktivira.")
        Label("Životinja")
        val animals = db.animals.filter { it.status != com.ludwize.animalcare.data.AnimalStatus.ARCHIVED || it.id == r.animalId }.sortedBy { it.name.lowercase() }
        ChoiceChips(animals.map { it.id }, r.animalId, { aid -> animals.firstOrNull { it.id == aid }?.let { "${it.species.emoji} ${it.name}" } ?: "?" }) { r = r.copy(animalId = it) }
        Field("Šta treba uraditi *", r.title, { r = r.copy(title = it) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Kupiti hranu", "Šetnja", "Kupanje", "Češljanje", "Zaštita od krpelja", "Kontrola kod veterinara").forEach { s ->
                SmallButton(s) { r = r.copy(title = s) }
            }
        }
        DateField("Datum", Dates.dayOf(r.at), { d -> if (d != null) r = r.copy(at = Dates.millisOf(d, Dates.minutesOf(r.at))) }, clearable = false)
        TimeField("Vreme", Dates.minutesOf(r.at), { m -> r = r.copy(at = Dates.millisOf(Dates.dayOf(r.at), m)) })
        Label("Ponavljanje")
        ChoiceChips(Repeat.entries, r.repeat, { it.label }) { r = r.copy(repeat = it) }
        Field("Napomena", r.notes, { r = r.copy(notes = it) }, singleLine = false, minLines = 2)
        if (r.sourceId != null) Hint("Napravljeno iz kartona/terapije — izmene tamo ga mogu ponovo napraviti.")
    }
    if (confirmDelete && existing != null) Confirm("Obrisati podsetnik?", existing.title,
        onConfirm = { Store.deleteReminder(existing.id); nav.back() }, onDismiss = { confirmDelete = false })
    if (confirmLeave) Confirm("Odbaciti izmene?", "Promene neće biti sačuvane.", confirm = "Odbaci", onConfirm = { nav.back() }, onDismiss = { confirmLeave = false })
}
