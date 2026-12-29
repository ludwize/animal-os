package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveable
import com.ludwize.animalcare.data.tr
import com.ludwize.animalcare.data.Words
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ludwize.animalcare.data.AnimalStatus
import com.ludwize.animalcare.data.CaseEvent
import com.ludwize.animalcare.data.CaseFile
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.Db
import com.ludwize.animalcare.data.Outcome
import com.ludwize.animalcare.data.Store

@Composable
fun CasesScreen(pad: PaddingValues) {
    val nav = LocalNav.current
    val db by Store.db.collectAsState()
    var filter by rememberSaveable { mutableStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        Screen(tr("Slučajevi", "Cases", "Casos", "Casi", "Dossiers"), pad) {
            if (db.cases.isEmpty()) {
                Empty(tr("Nema slučajeva", "No cases", "No hay casos", "Nessun caso", "Aucun dossier"), tr("Slučaj je jedna epizoda zbrinjavanja: prijem → događaji → ishod. Npr. povreda, bolest, pronađena životinja.", "A case is one episode of care: intake → events → outcome. For example an injury, an illness, a found animal.", "Un caso es un episodio de atención: ingreso → eventos → resultado. Por ejemplo, una lesión, una enfermedad, un animal encontrado.", "Un caso è un episodio di cura: ingresso → eventi → esito. Per esempio una ferita, una malattia, un animale trovato.", "Un dossier est un épisode de soins : admission → événements → issue. Par exemple une blessure, une maladie, un animal trouvé."))
            } else {
                val openCount = db.cases.count { !it.outcome.closed }
                ChoiceChips(listOf(0, 1, 2), filter, { listOf(tr("U toku", "Ongoing", "En curso", "In corso", "En cours") + " ($openCount)", tr("Zatvoreni", "Closed", "Cerrados", "Chiusi", "Clôturés") + " (${db.cases.size - openCount})", tr("Svi", "All", "Todos", "Tutti", "Tous"))[it] }) { filter = it }
                val list = db.cases.filter { when (filter) { 0 -> !it.outcome.closed; 1 -> it.outcome.closed; else -> true } }
                    .sortedWith(compareBy<CaseFile> { it.outcome.closed }.thenByDescending { it.openedDay })
                if (list.isEmpty()) Empty(if (filter == 0) tr("Nema otvorenih slučajeva", "No open cases", "No hay casos abiertos", "Nessun caso aperto", "Aucun dossier en cours") else tr("Nema zatvorenih slučajeva", "No closed cases", "No hay casos cerrados", "Nessun caso chiuso", "Aucun dossier clôturé"))
                list.forEach { CaseRow(it, db) }
                if (filter == 1 || filter == 2) Stats(db)
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                val a = db.animals.filter { it.status != AnimalStatus.ARCHIVED }.minByOrNull { it.name.lowercase() } ?: db.animals.firstOrNull()
                if (a == null) nav.go(Route.AnimalEdit(null)) else nav.go(Route.CaseEdit(a.id, null))
            },
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text(tr("Novi slučaj", "New case", "Nuevo caso", "Nuovo caso", "Nouveau dossier")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = pad.calculateBottomPadding() + 16.dp),
        )
    }
}

/** Outcome counts — the start of shelter statistics. */
@Composable
private fun Stats(db: Db) {
    val closed = db.cases.filter { it.outcome.closed }
    if (closed.size < 2) return
    SectionTitle(tr("Ishodi", "Outcomes", "Resultados", "Esiti", "Issues"))
    Card {
        closed.groupBy { it.outcome }.entries.sortedByDescending { it.value.size }.forEach { (o, l) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Dot(outcomeColor(o))
                Text(o.label, Modifier.padding(start = 8.dp).weight(1f), fontSize = 14.sp)
                Text("${l.size}", fontWeight = FontWeight.SemiBold)
            }
        }
        val durations = closed.mapNotNull { c -> c.closedDay?.let { it - c.openedDay } }
        if (durations.isNotEmpty()) Text(tr("Prosečno trajanje: ${durations.average().toInt()} dana", "Average length: ${durations.average().toInt()} days", "Duración media: ${durations.average().toInt()} días", "Durata media: ${durations.average().toInt()} giorni", "Durée moyenne : ${durations.average().toInt()} jours"), fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun CaseRow(c: CaseFile, db: Db, showAnimal: Boolean = true) {
    val nav = LocalNav.current
    val animal = db.animals.firstOrNull { it.id == c.animalId }
    Card(onClick = { nav.go(Route.CaseDetail(c.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showAnimal) { Avatar(animal, 46.dp); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(c.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val days = (c.closedDay ?: Dates.today()) - c.openedDay
                Text(
                    listOfNotNull(if (showAnimal) animal?.name else null, Dates.fmtDay(c.openedDay), "$days ${Words.day.of(days.toInt())}").joinToString(" · "),
                    // two lines: on a small screen "· 6 giorni" no longer fits next to the outcome pill
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            ColorPill(c.outcome.label, outcomeColor(c.outcome))
        }
    }
}

@Composable
fun CaseDetailScreen(id: String, pad: PaddingValues) {
    val nav = LocalNav.current
    val db by Store.db.collectAsState()
    val c = db.cases.firstOrNull { it.id == id }
    if (c == null) { LaunchedEffect(Unit) { nav.back() }; return }
    val animal = db.animals.firstOrNull { it.id == c.animalId }
    var note by rememberSaveable { mutableStateOf("") }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var deleteEventId by rememberSaveable { mutableStateOf<String?>(null) }

    Screen(c.title, pad, onBack = { nav.back() }, actions = {
        IconButton({ nav.go(Route.CaseEdit(c.animalId, c.id)) }) { Icon(Icons.Filled.Edit, tr("Izmeni", "Edit", "Editar", "Modifica", "Modifier")) }
        IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši", "Delete", "Eliminar", "Elimina", "Supprimer")) }
    }) {
        if (animal != null) Card(onClick = { nav.go(Route.AnimalDetail(animal.id)) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(animal, 48.dp)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(animal.name, fontWeight = FontWeight.SemiBold)
                    Text(animalSubtitle(animal), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.ChevronRight, null)
            }
        }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Ishod", "Outcome", "Resultado", "Esito", "Issue"), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                ColorPill(c.outcome.label, outcomeColor(c.outcome))
            }
            InfoRow(tr("Prijem", "Intake", "Ingreso", "Ingresso", "Admission"), Dates.fmtDay(c.openedDay))
            InfoRow(tr("Mesto", "Place", "Lugar", "Luogo", "Lieu"), c.place)
            InfoRow(tr("Razlog", "Reason", "Motivo", "Motivo", "Motif"), c.reason)
            InfoRow(tr("Zatvoren", "Closed", "Cerrados", "Chiusi", "Clôturés"), c.closedDay?.let { "${Dates.fmtDay(it)} (${it - c.openedDay} ${tr("dana", "days", "días", "giorni", "jours")})" } ?: "")
            InfoRow(tr("Napomena o ishodu", "Outcome notes", "Notas sobre el resultado", "Note sull'esito", "Remarques sur l'issue"), c.outcomeNotes)
        }
        if (!c.outcome.closed) Button(onClick = { nav.go(Route.CaseEdit(c.animalId, c.id)) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Icon(Icons.Filled.TaskAlt, null); Spacer(Modifier.width(8.dp)); Text(tr("Upiši ishod / zatvori slučaj", "Record outcome / close case", "Anotar resultado / cerrar caso", "Registra esito / chiudi caso", "Noter l'issue / clôturer le dossier"))
        }

        SectionTitle(tr("Tok", "Log", "Evolución", "Decorso", "Suivi") + " (${c.events.size})")
        Field(tr("Novi događaj (npr. dobio antibiotik, jede sam…)", "New event (e.g. got antibiotics, eats on its own…)", "Nuevo evento (p. ej., recibió antibiótico, come solo…)", "Nuovo evento (es. ha ricevuto l'antibiotico, mangia da solo…)", "Nouvel événement (ex. a reçu un antibiotique, mange seul…)"), note, { note = it }, singleLine = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SmallButton(tr("Dodaj u tok", "Add to log", "Añadir a la evolución", "Aggiungi al decorso", "Ajouter au suivi"), Icons.Filled.Add) {
                if (note.isNotBlank()) {
                    Store.saveCase(c.copy(events = c.events + CaseEvent(at = System.currentTimeMillis(), text = note.trim())))
                    note = ""
                }
            }
        }
        val events = c.events.sortedByDescending { it.at }
        if (events.isEmpty()) Hint(tr("Još nema upisa.", "No entries yet.", "Aún no hay anotaciones.", "Ancora nessuna annotazione.", "Aucune entrée pour l'instant."))
        events.forEach { ev ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 6.dp, end = 12.dp)) { Dot(MaterialTheme.colorScheme.primary, 10) }
                Column(Modifier.weight(1f)) {
                    Text(Dates.fmtDateTime(ev.at), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(ev.text, fontSize = 15.sp)
                }
                IconButton({ deleteEventId = ev.id }, Modifier.size(32.dp)) { Icon(Icons.Filled.Close, tr("Obriši upis", "Delete entry", "Eliminar anotación", "Elimina annotazione", "Supprimer l'entrée"), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
    c.events.firstOrNull { it.id == deleteEventId }?.let { ev ->
        Confirm(tr("Obrisati upis?", "Delete entry?", "¿Eliminar la anotación?", "Eliminare l'annotazione?", "Supprimer l'entrée ?"), ev.text, onConfirm = { Store.saveCase(c.copy(events = c.events.filterNot { it.id == ev.id })) }, onDismiss = { deleteEventId = null })
    }
    if (confirmDelete) Confirm(tr("Obrisati slučaj?", "Delete case?", "¿Eliminar el caso?", "Eliminare il caso?", "Supprimer le dossier ?"), tr("${c.title} i ceo njegov tok.", "${c.title} and its whole log.", "${c.title} y toda su evolución.", "${c.title} e tutto il suo decorso.", "${c.title} et tout son suivi."), onConfirm = { Store.deleteCase(c.id); nav.back() }, onDismiss = { confirmDelete = false })
}

@Composable
fun CaseEditScreen(animalId: String, id: String?, pad: PaddingValues) {
    val nav = LocalNav.current
    val db by Store.db.collectAsState()
    val existing = remember(id) { id?.let { i -> Store.db.value.cases.firstOrNull { it.id == i } } }
    var c by rememberKept { existing ?: CaseFile(animalId = animalId, title = "", openedDay = Dates.today()) }
    var archiveAnimal by rememberSaveable { mutableStateOf(true) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val dirty = if (existing == null) c.title.isNotBlank() else c != existing
    BackHandler(enabled = dirty) { confirmLeave = true }
    val animal = db.animals.firstOrNull { it.id == c.animalId }
    val leavesCare = c.outcome.closed && c.outcome != Outcome.RECOVERED && animal != null && animal.status != AnimalStatus.ARCHIVED

    fun save() {
        val clean = c.copy(title = c.title.trim(), closedDay = if (c.outcome.closed) (c.closedDay ?: Dates.today()) else null)
        Store.saveCase(clean)
        if (leavesCare && archiveAnimal && animal != null) Store.saveAnimal(animal.copy(status = AnimalStatus.ARCHIVED))
        if (existing == null) nav.replace(Route.CaseDetail(clean.id)) else nav.back()
    }

    Screen(if (existing == null) tr("Novi slučaj", "New case", "Nuevo caso", "Nuovo caso", "Nouveau dossier") else tr("Izmena slučaja", "Edit case", "Editar caso", "Modifica caso", "Modifier le dossier"), pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = { TextButton(onClick = ::save, enabled = c.title.isNotBlank()) { Text(tr("Sačuvaj", "Save", "Guardar", "Salva", "Enregistrer"), fontWeight = FontWeight.Bold) } }) {
        Label(tr("Životinja", "Animal", "Animal", "Animale", "Animal"))
        val animals = db.animals.filter { it.status != AnimalStatus.ARCHIVED || it.id == c.animalId }.sortedBy { it.name.lowercase() }
        ChoiceChips(animals.map { it.id }, c.animalId, { aid -> animals.firstOrNull { it.id == aid }?.let { "${it.species.emoji} ${it.name}" } ?: "?" }) { c = c.copy(animalId = it) }
        TextButton({ nav.go(Route.AnimalEdit(null)) }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(4.dp)); Text(tr("Nova životinja", "New animal", "Nuevo animal", "Nuovo animale", "Nouvel animal")) }
        Field(tr("Naslov * (npr. Povreda šape, Prijem — ptić)", "Title * (e.g. Paw injury, Intake — fledgling)", "Título * (p. ej., Lesión en la pata, Ingreso — polluelo)", "Titolo * (es. Ferita alla zampa, Ingresso — nidiaceo)", "Titre * (ex. Blessure à la patte, Admission — oisillon)"), c.title, { c = c.copy(title = it) })
        DateField(tr("Datum prijema / početka", "Intake / start date", "Fecha de ingreso / inicio", "Data di ingresso / inizio", "Date d'admission / de début"), c.openedDay, { if (it != null) c = c.copy(openedDay = it) }, clearable = false)
        Field(tr("Mesto", "Place", "Lugar", "Luogo", "Lieu"), c.place, { c = c.copy(place = it) })
        Field(tr("Razlog / stanje na prijemu", "Reason / condition at intake", "Motivo / estado al ingreso", "Motivo / condizioni all'ingresso", "Motif / état à l'admission"), c.reason, { c = c.copy(reason = it) }, singleLine = false, minLines = 2)
        Label(tr("Ishod", "Outcome", "Resultado", "Esito", "Issue"))
        ChoiceChips(Outcome.entries, c.outcome, { it.label }) { o -> c = c.copy(outcome = o, closedDay = if (o.closed) (c.closedDay ?: Dates.today()) else null) }
        if (c.outcome.closed) {
            DateField(tr("Datum zatvaranja", "Closing date", "Fecha de cierre", "Data di chiusura", "Date de clôture"), c.closedDay ?: Dates.today(), { if (it != null) c = c.copy(closedDay = it) }, clearable = false)
            Field(tr("Napomena o ishodu", "Outcome notes", "Notas sobre el resultado", "Note sull'esito", "Remarques sur l'issue"), c.outcomeNotes, { c = c.copy(outcomeNotes = it) }, singleLine = false, minLines = 2)
            if (leavesCare) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(tr("Prebaci ${animal?.name} u arhivu", "Move ${animal?.name} to the archive", "Mover a ${animal?.name} al archivo", "Sposta ${animal?.name} nell'archivio", "Déplacer ${animal?.name} dans les archives"), Modifier.weight(1f))
                Switch(archiveAnimal, { archiveAnimal = it })
            }
        }
    }
    if (confirmLeave) Confirm(tr("Odbaciti izmene?", "Discard changes?", "¿Descartar los cambios?", "Annullare le modifiche?", "Abandonner les modifications ?"), tr("Promene neće biti sačuvane.", "Your changes won't be saved.", "Los cambios no se guardarán.", "Le modifiche non verranno salvate.", "Vos modifications ne seront pas enregistrées."), confirm = tr("Odbaci", "Discard", "Descartar", "Scarta", "Abandonner"), onConfirm = { nav.back() }, onDismiss = { confirmLeave = false })
}
