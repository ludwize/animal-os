package com.ludwize.animalcare.ui

import com.ludwize.animalcare.data.tr
import com.ludwize.animalcare.data.Money
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.HealthEntry
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.MediaFiles
import com.ludwize.animalcare.data.Repeat
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.data.Treatment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun HealthEditScreen(animalId: String, id: String?, pad: PaddingValues) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing = remember(id) { id?.let { i -> Store.db.value.health.firstOrNull { it.id == i } } }
    val animal = remember(animalId) { Store.animal(animalId) }
    var e by rememberKept("e") { existing ?: HealthEntry(animalId = animalId, type = HealthType.CHECKUP, day = Dates.today(), title = "") }
    var weight by rememberKept("w") { existing?.weightKg?.fmt() ?: "" }
    var cost by rememberKept("c") { existing?.cost?.fmt() ?: "" }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    // attachments imported during this edit; deleted again if the edit is discarded
    val added by rememberKept("added") { mutableStateListOf<String>() }

    val pick = rememberMediaPick { uris ->
        importing = true
        scope.launch(Dispatchers.IO) {
            val names = uris.mapNotNull { MediaFiles.importAttachment(ctx, it) }
            added.addAll(names)
            e = e.copy(attachments = e.attachments + names)
            importing = false
        }
    }
    val dirty = existing == null || e != existing || weight != (existing.weightKg?.fmt() ?: "") || cost != (existing.cost?.fmt() ?: "")
    fun discard() { added.forEach { MediaFiles.attachment(it).delete() }; nav.back() }
    BackHandler(enabled = dirty) { confirmLeave = true }

    fun save() {
        val w = weight.toDoubleOrNullLoose()
        val title = e.title.trim().ifBlank { if (e.type == HealthType.WEIGHT && w != null) tr("Merenje", "Weighing") else e.type.label }
        val removed = (existing?.attachments ?: emptyList()) - e.attachments.toSet()
        removed.forEach { MediaFiles.attachment(it).delete() }
        Store.saveHealth(e.copy(title = title, weightKg = w, cost = cost.toDoubleOrNullLoose(), vet = e.vet.trim()))
        nav.back()
    }

    Screen(if (existing == null) tr("Novi unos", "New entry") + (animal?.let { " — ${it.name}" } ?: "") else tr("Izmena unosa", "Edit entry"), pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = {
            if (existing != null) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši", "Delete")) }
            TextButton(onClick = ::save) { Text(tr("Sačuvaj", "Save"), fontWeight = FontWeight.Bold) }
        }) {
        Label(tr("Vrsta unosa", "Entry type"))
        ChoiceChips(HealthType.entries, e.type, { it.label }) { e = e.copy(type = it) }
        Field(titleHint(e.type), e.title, { e = e.copy(title = it) })
        DateField(tr("Datum", "Date"), e.day, { if (it != null) e = e.copy(day = it) }, clearable = false)
        if (e.type != HealthType.WEIGHT) Field(tr("Veterinar / ambulanta", "Vet / clinic"), e.vet, { e = e.copy(vet = it) })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(tr("Težina (kg)", "Weight (kg)"), weight, { weight = it }, Modifier.weight(1f), number = true)
            if (e.type != HealthType.WEIGHT) Field(tr("Cena", "Cost") + " (${Money.symbol})", cost, { cost = it }, Modifier.weight(1f), number = true)
        }
        Field(tr("Beleška / nalaz / dijagnoza", "Notes / findings / diagnosis"), e.notes, { e = e.copy(notes = it) }, singleLine = false, minLines = 3)
        if (e.type in listOf(HealthType.VACCINE, HealthType.CHECKUP, HealthType.DEWORM, HealthType.LAB, HealthType.SURGERY)) {
            DateField(tr("Sledeći termin (pravi podsetnik)", "Next due date (creates a reminder)"), e.nextDueDay, { e = e.copy(nextDueDay = it) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(tr("+1 mes.", "+1 mo") to 1L, tr("+3 mes.", "+3 mo") to 3L, tr("+6 mes.", "+6 mo") to 6L, tr("+1 god.", "+1 yr") to 12L).forEach { (label, months) ->
                    SmallButton(label) { e = e.copy(nextDueDay = java.time.LocalDate.ofEpochDay(e.day).plusMonths(months).toEpochDay()) }
                }
            }
        }

        SectionTitle(tr("Prilozi (nalazi, PDF, slike)", "Attachments (results, PDF, images)"))
        e.attachments.forEach { name ->
            val f = MediaFiles.attachment(name)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp))
                    .clickable { if (MediaFiles.isImage(name)) nav.go(Route.Photo(f.absolutePath)) else MediaFiles.open(ctx, f) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (MediaFiles.isImage(name)) AsyncImage(f, null, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                else Icon(Icons.Filled.PictureAsPdf, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(if (MediaFiles.isImage(name)) tr("Slika", "Image") else name.substringAfterLast('.').uppercase() + tr(" dokument", " document"), fontSize = 14.sp)
                    Text(sizeLabel(f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({ e = e.copy(attachments = e.attachments - name) }) { Icon(Icons.Filled.Close, tr("Ukloni prilog", "Remove attachment")) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            SmallButton(tr("Dokument / PDF", "Document / PDF"), Icons.Filled.UploadFile, onClick = pick.document)
            SmallButton(tr("Galerija", "Gallery"), Icons.Filled.AddPhotoAlternate, onClick = pick.gallery)
            SmallButton(tr("Kamera", "Camera"), Icons.Filled.PhotoCamera, onClick = pick.camera)
        }
        if (importing) Hint(tr("Uvozim…", "Importing…"))
    }
    if (confirmDelete && existing != null) Confirm(tr("Obrisati unos?", "Delete entry?"), "${existing.type.label}: ${existing.title}",
        onConfirm = { Store.deleteHealth(existing.id); added.forEach { MediaFiles.attachment(it).delete() }; nav.back() }, onDismiss = { confirmDelete = false })
    if (confirmLeave) Confirm(tr("Odbaciti izmene?", "Discard changes?"), tr("Promene neće biti sačuvane.", "Your changes won't be saved."), confirm = tr("Odbaci", "Discard"), onConfirm = ::discard, onDismiss = { confirmLeave = false })
}

private fun titleHint(t: HealthType) = when (t) {
    HealthType.VACCINE -> tr("Vakcina (npr. Besnilo, DHPPi)", "Vaccine (e.g. Rabies, DHPPi)")
    HealthType.CHECKUP -> tr("Razlog pregleda", "Reason for the visit")
    HealthType.DEWORM -> tr("Preparat (npr. Bravecto, Milbemax)", "Product (e.g. Bravecto, Milbemax)")
    HealthType.LAB -> tr("Analiza (npr. KKS, biohemija)", "Test (e.g. CBC, biochemistry)")
    HealthType.SURGERY -> tr("Intervencija", "Procedure")
    HealthType.WEIGHT -> tr("Naslov (nije obavezno)", "Title (optional)")
    HealthType.SYMPTOM -> tr("Simptom", "Symptom")
    HealthType.NOTE -> tr("Naslov", "Title")
}

private fun sizeLabel(f: File): String {
    val b = f.length()
    return when { b > 1_000_000 -> "%.1f MB".format(b / 1_000_000.0); b > 1000 -> "${b / 1000} KB"; else -> "$b B" }
}

@Composable
fun TreatmentEditScreen(animalId: String, id: String?, pad: PaddingValues) {
    val nav = LocalNav.current
    val existing = remember(id) { id?.let { i -> Store.db.value.treatments.firstOrNull { it.id == i } } }
    var t by rememberKept("t") { existing ?: Treatment(animalId = animalId, name = "", startDay = Dates.today()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val dirty = existing == null && t.name.isNotBlank() || existing != null && t != existing
    BackHandler(enabled = dirty) { confirmLeave = true }

    fun save() {
        Store.saveTreatment(t.copy(name = t.name.trim(), dose = t.dose.trim(), times = t.times.distinct().sorted().ifEmpty { listOf(8 * 60) }))
        nav.back()
    }

    Screen(if (existing == null) tr("Nova terapija", "New treatment") else tr("Izmena terapije", "Edit treatment"), pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = {
            if (existing != null) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši", "Delete")) }
            TextButton(onClick = ::save, enabled = t.name.isNotBlank()) { Text(tr("Sačuvaj", "Save"), fontWeight = FontWeight.Bold) }
        }) {
        Field(tr("Lek / suplement *", "Medicine / supplement *"), t.name, { t = t.copy(name = it) })
        Field(tr("Doza (npr. 1/2 tablete, 5 kapi)", "Dose (e.g. 1/2 tablet, 5 drops)"), t.dose, { t = t.copy(dose = it) })
        Label(tr("Ponavljanje", "Repeat"))
        ChoiceChips(listOf(Repeat.DAILY, Repeat.WEEKLY, Repeat.MONTHLY, Repeat.NONE), t.repeat, { it.label }) { t = t.copy(repeat = it) }
        Label(tr("Vreme davanja", "Dose times"))
        t.times.forEachIndexed { i, m ->
            TimeField(tr("Doza", "Dose") + " ${i + 1}", m, { nm -> t = t.copy(times = t.times.toMutableList().also { it[i] = nm }) },
                onRemove = if (t.times.size > 1) ({ t = t.copy(times = t.times.filterIndexed { j, _ -> j != i }) }) else null)
        }
        SmallButton(tr("Dodaj vreme", "Add time"), Icons.Filled.Add) {
            val last = t.times.maxOrNull() ?: (8 * 60)
            t = t.copy(times = t.times + ((last + 12 * 60) % (24 * 60)))
        }
        DateField(tr("Početak", "Start"), t.startDay, { if (it != null) t = t.copy(startDay = it) }, clearable = false)
        DateField(tr("Kraj (prazno = bez kraja)", "End (empty = no end)"), t.endDay, { t = t.copy(endDay = it) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(5L, 7L, 10L, 14L, 30L).forEach { d -> SmallButton("$d " + tr("dana", "days")) { t = t.copy(endDay = t.startDay + d - 1) } }
        }
        Field(tr("Napomena (uz hranu, pre jela…)", "Notes (with food, before meals…)"), t.notes, { t = t.copy(notes = it) }, singleLine = false, minLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(tr("Aktivna", "Active"))
                Text(tr("Isključi da pauziraš podsetnike", "Turn off to pause reminders"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(t.active, { t = t.copy(active = it) })
        }
        if (existing != null) {
            val history = Store.db.value.reminders.filter { it.sourceId == existing.id && it.done }.sortedByDescending { it.doneAt ?: it.at }
            if (history.isNotEmpty()) {
                SectionTitle(tr("Data doza", "Doses given") + " (${history.size})")
                history.take(10).forEach {
                    Text("✓ ${Dates.fmtDateTime(it.doneAt ?: it.at)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (confirmDelete && existing != null) Confirm(tr("Obrisati terapiju?", "Delete treatment?"), tr("${existing.name} i njeni budući podsetnici.", "${existing.name} and its upcoming reminders."),
        onConfirm = { Store.deleteTreatment(existing.id); nav.back() }, onDismiss = { confirmDelete = false })
    if (confirmLeave) Confirm(tr("Odbaciti izmene?", "Discard changes?"), tr("Promene neće biti sačuvane.", "Your changes won't be saved."), confirm = tr("Odbaci", "Discard"), onConfirm = { nav.back() }, onDismiss = { confirmLeave = false })
}
