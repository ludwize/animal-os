package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveable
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
    var showDone by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Screen(tr("Podsetnici", "Reminders", "Recordatorios", "Promemoria", "Rappels"), pad) {
            if (!Scheduler.canNotify(ctx)) Card(onClick = { openNotificationSettings(ctx) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.NotificationsOff, null, tint = K.Red)
                    Text(tr("Obaveštenja su isključena — dodirni da ih uključiš", "Notifications are off. Tap to turn them on", "Las notificaciones están desactivadas. Toca para activarlas", "Le notifiche sono disattivate. Tocca per attivarle", "Les notifications sont désactivées. Touchez pour les activer"), Modifier.padding(start = 10.dp), fontSize = 14.sp)
                }
            }
            val open = db.reminders.filter { !it.done }.sortedBy { it.at }
            if (open.isEmpty() && db.reminders.none { it.done }) {
                Empty(tr("Nema podsetnika", "No reminders", "No hay recordatorios", "Nessun promemoria", "Aucun rappel"), tr("Napravi ga ovde, ili dodaj terapiju / sledeći termin vakcine u kartonu.", "Create one here, or add a treatment / next vaccine date in the health record.", "Crea uno aquí, o añade un tratamiento / la próxima vacuna en el historial.", "Creane uno qui, oppure aggiungi una terapia / la prossima vaccinazione nel libretto.", "Créez-en un ici, ou ajoutez un traitement / le prochain vaccin dans le carnet."))
            }
            val now = System.currentTimeMillis()
            val today = Dates.today()
            val groups = listOf<Pair<String, (Reminder) -> Boolean>>(
                tr("Kasni", "Overdue", "Atrasados", "In ritardo", "En retard") to { it.at <= now },
                tr("Danas", "Today", "Hoy", "Oggi", "Aujourd'hui") to { it.at > now && Dates.dayOf(it.at) == today },
                tr("Sutra", "Tomorrow", "Mañana", "Domani", "Demain") to { Dates.dayOf(it.at) == today + 1 },
                tr("Narednih 7 dana", "Next 7 days", "Próximos 7 días", "Prossimi 7 giorni", "7 prochains jours") to { Dates.dayOf(it.at) in (today + 2)..(today + 7) },
                tr("Kasnije", "Later", "Más adelante", "Più avanti", "Plus tard") to { Dates.dayOf(it.at) > today + 7 },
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
                SectionTitle(tr("Urađeno", "Done", "Hecho", "Fatto", "Fait"), if (showDone) tr("Sakrij", "Hide", "Ocultar", "Nascondi", "Masquer") else tr("Prikaži", "Show", "Mostrar", "Mostra", "Afficher") + " (${done.size})") { showDone = !showDone }
                if (showDone) done.take(30).forEach { ReminderRow(it, db) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                if (db.animals.isEmpty()) nav.go(Route.AnimalEdit(null)) else nav.go(Route.ReminderEdit(null, null))
            },
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text(tr("Novi podsetnik", "New reminder", "Nuevo recordatorio", "Nuovo promemoria", "Nouveau rappel")) },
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
    var r by rememberKept { existing ?: Reminder(animalId = firstAnimal!!, title = "", at = defaultAt) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val dirty = if (existing == null) r.title.isNotBlank() else r != existing
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = dirty) { confirmLeave = true }

    fun save() { Store.saveReminder(r.copy(title = r.title.trim(), done = false, doneAt = null)); nav.back() }

    Screen(if (existing == null) tr("Novi podsetnik", "New reminder", "Nuevo recordatorio", "Nuovo promemoria", "Nouveau rappel") else tr("Podsetnik", "Reminder", "Recordatorio", "Promemoria", "Rappel"), pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = {
            if (existing != null) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši", "Delete", "Eliminar", "Elimina", "Supprimer")) }
            TextButton(onClick = ::save, enabled = r.title.isNotBlank()) { Text(tr("Sačuvaj", "Save", "Guardar", "Salva", "Enregistrer"), fontWeight = FontWeight.Bold) }
        }) {
        if (existing != null && !existing.done) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp)) {
                SmallButton(tr("Urađeno", "Done", "Hecho", "Fatto", "Fait"), Icons.Filled.Check) { Store.completeReminder(existing.id); nav.back() }
                SmallButton(tr("Za 1 h", "In 1 h", "En 1 h", "Tra 1 h", "Dans 1 h"), Icons.Filled.Snooze) { Store.snoozeReminder(existing.id, 60); nav.back() }
                SmallButton(tr("Sutra", "Tomorrow", "Mañana", "Domani", "Demain")) {
                    Store.postponeReminder(existing.id, Dates.millisOf(Dates.dayOf(existing.at).coerceAtLeast(Dates.today()) + 1, Dates.minutesOf(existing.baseAt ?: existing.at)))
                    nav.back()
                }
            }
        }
        if (existing?.done == true) Hint(tr("Urađeno", "Done", "Hecho", "Fatto", "Fait") + " ${existing.doneAt?.let { Dates.fmtDateTime(it) } ?: ""}. " + tr("Čuvanjem se ponovo aktivira.", "Saving makes it active again.", "Al guardar se vuelve a activar.", "Salvando si riattiva.", "L'enregistrer le réactive."))
        Label(tr("Životinja", "Animal", "Animal", "Animale", "Animal"))
        val animals = db.animals.filter { it.status != com.ludwize.animalcare.data.AnimalStatus.ARCHIVED || it.id == r.animalId }.sortedBy { it.name.lowercase() }
        ChoiceChips(animals.map { it.id }, r.animalId, { aid -> animals.firstOrNull { it.id == aid }?.let { "${it.species.emoji} ${it.name}" } ?: "?" }) { r = r.copy(animalId = it) }
        Field(tr("Šta treba uraditi *", "What needs doing *", "Qué hay que hacer *", "Cosa bisogna fare *", "À faire *"), r.title, { r = r.copy(title = it) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(tr("Kupiti hranu", "Buy food", "Comprar comida", "Comprare il cibo", "Acheter de la nourriture"), tr("Šetnja", "Walk", "Paseo", "Passeggiata", "Promenade"), tr("Kupanje", "Bath", "Baño", "Bagno", "Bain"), tr("Češljanje", "Brushing", "Cepillado", "Spazzolatura", "Brossage"), tr("Zaštita od krpelja", "Tick protection", "Protección contra garrapatas", "Protezione dalle zecche", "Protection contre les tiques"), tr("Kontrola kod veterinara", "Vet checkup", "Revisión veterinaria", "Controllo dal veterinario", "Contrôle chez le vétérinaire")).forEach { s ->
                SmallButton(s) { r = r.copy(title = s) }
            }
        }
        DateField(tr("Datum", "Date", "Fecha", "Data", "Date"), Dates.dayOf(r.at), { d -> if (d != null) r = r.copy(at = Dates.millisOf(d, Dates.minutesOf(r.at))) }, clearable = false)
        TimeField(tr("Vreme", "Time", "Hora", "Ora", "Heure"), Dates.minutesOf(r.at), { m -> r = r.copy(at = Dates.millisOf(Dates.dayOf(r.at), m)) })
        Label(tr("Ponavljanje", "Repeat", "Repetir", "Ripeti", "Répétition"))
        ChoiceChips(Repeat.entries, r.repeat, { it.label }) { r = r.copy(repeat = it) }
        Field(tr("Napomena", "Notes", "Notas", "Note", "Remarques"), r.notes, { r = r.copy(notes = it) }, singleLine = false, minLines = 2)
        if (r.sourceId != null) Hint(tr("Napravljeno iz kartona/terapije — izmene tamo ga mogu ponovo napraviti.", "Made from the health record / a treatment. Changes there can recreate it.", "Creado desde el historial / un tratamiento. Los cambios allí pueden volver a crearlo.", "Creato dal libretto / da una terapia. Le modifiche lì possono ricrearlo.", "Créé depuis le carnet / un traitement. Une modification là-bas peut le recréer."))
    }
    if (confirmDelete && existing != null) Confirm(tr("Obrisati podsetnik?", "Delete reminder?", "¿Eliminar el recordatorio?", "Eliminare il promemoria?", "Supprimer le rappel ?"), existing.title,
        onConfirm = { Store.deleteReminder(existing.id); nav.back() }, onDismiss = { confirmDelete = false })
    if (confirmLeave) Confirm(tr("Odbaciti izmene?", "Discard changes?", "¿Descartar los cambios?", "Annullare le modifiche?", "Abandonner les modifications ?"), tr("Promene neće biti sačuvane.", "Your changes won't be saved.", "Los cambios no se guardarán.", "Le modifiche non verranno salvate.", "Vos modifications ne seront pas enregistrées."), confirm = tr("Odbaci", "Discard", "Descartar", "Scarta", "Abandonner"), onConfirm = { nav.back() }, onDismiss = { confirmLeave = false })
}
