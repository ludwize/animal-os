package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import com.ludwize.animalcare.data.tr
import com.ludwize.animalcare.data.L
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
import java.io.File

@Composable
fun HealthEditScreen(animalId: String, id: String?, pad: PaddingValues) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val existing = remember(id) { id?.let { i -> Store.db.value.health.firstOrNull { it.id == i } } }
    val animal = remember(animalId) { Store.animal(animalId) }
    var e by rememberKept { existing ?: HealthEntry(animalId = animalId, type = HealthType.CHECKUP, day = Dates.today(), title = "") }
    var weight by rememberSaveable { mutableStateOf(existing?.weightKg?.fmt() ?: "") }
    var cost by rememberSaveable { mutableStateOf(existing?.cost?.fmt() ?: "") }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    // attachments imported during this edit; deleted again if the edit is discarded
    val added = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf<String>() }

    // Copying runs outside the screen, so turning the phone while a file is imported does not lose it.
    val importing = attachmentImports.busy(e.id)
    val app = ctx.applicationContext
    val pick = rememberMediaPick { uris -> attachmentImports.add(e.id, uris) { MediaFiles.importAttachment(app, it) } }
    fun takeImports() {
        val names = attachmentImports.take(e.id)
        if (names.isEmpty()) return
        added.addAll(names)
        e = e.copy(attachments = e.attachments + names)
    }
    LaunchedEffect(e.id) { snapshotFlow { attachmentImports.ready(e.id) }.collect { takeImports() } }
    val dirty = importing || existing == null || e != existing || weight != (existing.weightKg?.fmt() ?: "") || cost != (existing.cost?.fmt() ?: "")
    fun discard() { attachmentImports.drop(e.id); added.forEach { MediaFiles.attachment(it).delete() }; nav.back() }
    BackHandler(enabled = dirty) { confirmLeave = true }

    fun save() {
        // the attachment is not in the entry yet, so saving now would leave it out
        if (attachmentImports.busy(e.id)) return
        takeImports()
        val w = weight.toDoubleOrNullLoose()
        val title = e.title.trim().ifBlank { if (e.type == HealthType.WEIGHT && w != null) tr("Merenje", "Weighing", "Pesaje", "Pesata", "Pesée") else e.type.label }
        val removed = (existing?.attachments ?: emptyList()) - e.attachments.toSet()
        removed.forEach { MediaFiles.attachment(it).delete() }
        Store.saveHealth(e.copy(title = title, weightKg = w, cost = cost.toDoubleOrNullLoose(), vet = e.vet.trim()))
        nav.back()
    }

    Screen(if (existing == null) tr("Novi unos", "New entry", "Nueva entrada", "Nuova voce", "Nouvelle entrée") + (animal?.let { " — ${it.name}" } ?: "") else tr("Izmena unosa", "Edit entry", "Editar entrada", "Modifica voce", "Modifier l'entrée"), pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = {
            if (existing != null) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši", "Delete", "Eliminar", "Elimina", "Supprimer")) }
            TextButton(onClick = ::save, enabled = !importing) { Text(tr("Sačuvaj", "Save", "Guardar", "Salva", "Enregistrer"), fontWeight = FontWeight.Bold) }
        }) {
        Label(tr("Vrsta unosa", "Entry type", "Tipo de entrada", "Tipo di voce", "Type d'entrée"))
        ChoiceChips(HealthType.entries, e.type, { it.label }) { e = e.copy(type = it) }
        Field(titleHint(e.type), e.title, { e = e.copy(title = it) })
        DateField(tr("Datum", "Date", "Fecha", "Data", "Date"), e.day, { if (it != null) e = e.copy(day = it) }, clearable = false)
        if (e.type != HealthType.WEIGHT) Field(tr("Veterinar / ambulanta", "Vet / clinic", "Veterinario / clínica", "Veterinario / ambulatorio", "Vétérinaire / clinique"), e.vet, { e = e.copy(vet = it) })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(tr("Težina (kg)", "Weight (kg)", "Peso (kg)", "Peso (kg)", "Poids (kg)"), weight, { weight = it }, Modifier.weight(1f), number = true)
            if (e.type != HealthType.WEIGHT) Field(tr("Cena", "Cost", "Precio", "Prezzo", "Prix") + " (${Money.symbol})", cost, { cost = it }, Modifier.weight(1f), number = true)
        }
        Field(tr("Beleška / nalaz / dijagnoza", "Notes / findings / diagnosis", "Notas / resultados / diagnóstico", "Note / referto / diagnosi", "Remarques / résultats / diagnostic"), e.notes, { e = e.copy(notes = it) }, singleLine = false, minLines = 3)
        if (e.type in listOf(HealthType.VACCINE, HealthType.CHECKUP, HealthType.DEWORM, HealthType.LAB, HealthType.SURGERY)) {
            DateField(tr("Sledeći termin (pravi podsetnik)", "Next due date (creates a reminder)", "Próxima fecha (crea un recordatorio)", "Prossima scadenza (crea un promemoria)", "Prochaine échéance (crée un rappel)"), e.nextDueDay, { e = e.copy(nextDueDay = it) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(tr("+1 mes.", "+1 mo", "+1 mes", "+1 mese", "+1 mois") to 1L, tr("+3 mes.", "+3 mo", "+3 meses", "+3 mesi", "+3 mois") to 3L, tr("+6 mes.", "+6 mo", "+6 meses", "+6 mesi", "+6 mois") to 6L, tr("+1 god.", "+1 yr", "+1 año", "+1 anno", "+1 an") to 12L).forEach { (label, months) ->
                    SmallButton(label) { e = e.copy(nextDueDay = java.time.LocalDate.ofEpochDay(e.day).plusMonths(months).toEpochDay()) }
                }
            }
        }

        SectionTitle(tr("Prilozi (nalazi, PDF, slike)", "Attachments (results, PDF, images)", "Adjuntos (resultados, PDF, imágenes)", "Allegati (referti, PDF, immagini)", "Pièces jointes (résultats, PDF, images)"))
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
                    Text(if (MediaFiles.isImage(name)) tr("Slika", "Image", "Imagen", "Immagine", "Image") else name.substringAfterLast('.').uppercase().let { ext -> tr("$ext dokument", "$ext document", "Documento $ext", "Documento $ext", "Document $ext") }, fontSize = 14.sp)
                    Text(sizeLabel(f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({ e = e.copy(attachments = e.attachments - name) }) { Icon(Icons.Filled.Close, tr("Ukloni prilog", "Remove attachment", "Quitar adjunto", "Rimuovi allegato", "Retirer la pièce jointe")) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            SmallButton(tr("Dokument / PDF", "Document / PDF", "Documento / PDF", "Documento / PDF", "Document / PDF"), Icons.Filled.UploadFile, onClick = pick.document)
            SmallButton(tr("Galerija", "Gallery", "Galería", "Galleria", "Galerie"), Icons.Filled.AddPhotoAlternate, onClick = pick.gallery)
            SmallButton(tr("Kamera", "Camera", "Cámara", "Fotocamera", "Appareil photo"), Icons.Filled.PhotoCamera, onClick = pick.camera)
        }
        if (importing) Hint(tr("Uvozim…", "Importing…", "Importando…", "Importazione…", "Importation…"))
    }
    if (confirmDelete && existing != null) Confirm(tr("Obrisati unos?", "Delete entry?", "¿Eliminar la anotación?", "Eliminare l'annotazione?", "Supprimer l'entrée ?"), "${existing.type.label}: ${existing.title}",
        onConfirm = { Store.deleteHealth(existing.id); attachmentImports.drop(e.id); added.forEach { MediaFiles.attachment(it).delete() }; nav.back() }, onDismiss = { confirmDelete = false })
    if (confirmLeave) Confirm(tr("Odbaciti izmene?", "Discard changes?", "¿Descartar los cambios?", "Annullare le modifiche?", "Abandonner les modifications ?"), tr("Promene neće biti sačuvane.", "Your changes won't be saved.", "Los cambios no se guardarán.", "Le modifiche non verranno salvate.", "Vos modifications ne seront pas enregistrées."), confirm = tr("Odbaci", "Discard", "Descartar", "Scarta", "Abandonner"), onConfirm = ::discard, onDismiss = { confirmLeave = false })
}

private fun titleHint(t: HealthType) = when (t) {
    HealthType.VACCINE -> tr("Vakcina (npr. Besnilo, DHPPi)", "Vaccine (e.g. Rabies, DHPPi)", "Vacuna (p. ej., Rabia, DHPPi)", "Vaccino (es. Antirabbica, DHPPi)", "Vaccin (ex. Rage, CHPPiL)")
    HealthType.CHECKUP -> tr("Razlog pregleda", "Reason for the visit", "Motivo de la consulta", "Motivo della visita", "Motif de la consultation")
    HealthType.DEWORM -> tr("Preparat (npr. Bravecto, Milbemax)", "Product (e.g. Bravecto, Milbemax)", "Producto (p. ej., Bravecto, Milbemax)", "Prodotto (es. Bravecto, Milbemax)", "Produit (ex. Bravecto, Milbemax)")
    HealthType.LAB -> tr("Analiza (npr. KKS, biohemija)", "Test (e.g. CBC, biochemistry)", "Análisis (p. ej., hemograma, bioquímica)", "Analisi (es. emocromo, biochimica)", "Analyse (ex. NFS, biochimie)")
    HealthType.SURGERY -> tr("Intervencija", "Procedure", "Intervención", "Intervento", "Intervention")
    HealthType.WEIGHT -> tr("Naslov (nije obavezno)", "Title (optional)", "Título (opcional)", "Titolo (facoltativo)", "Titre (facultatif)")
    HealthType.SYMPTOM -> tr("Simptom", "Symptom", "Síntoma", "Sintomo", "Symptôme")
    HealthType.NOTE -> tr("Naslov", "Title", "Título", "Titolo", "Titre")
}

private fun sizeLabel(f: File): String {
    val b = f.length()
    return when { b > 1_000_000 -> "%.1f MB".format(L.locale, b / 1_000_000.0); b > 1000 -> "${b / 1000} KB"; else -> "$b B" }
}

@Composable
fun TreatmentEditScreen(animalId: String, id: String?, pad: PaddingValues) {
    val nav = LocalNav.current
    val existing = remember(id) { id?.let { i -> Store.db.value.treatments.firstOrNull { it.id == i } } }
    var t by rememberKept { existing ?: Treatment(animalId = animalId, name = "", startDay = Dates.today()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val dirty = existing == null && t.name.isNotBlank() || existing != null && t != existing
    BackHandler(enabled = dirty) { confirmLeave = true }

    fun save() {
        Store.saveTreatment(t.copy(name = t.name.trim(), dose = t.dose.trim(), times = t.times.distinct().sorted().ifEmpty { listOf(8 * 60) }))
        nav.back()
    }

    Screen(if (existing == null) tr("Nova terapija", "New treatment", "Nuevo tratamiento", "Nuova terapia", "Nouveau traitement") else tr("Izmena terapije", "Edit treatment", "Editar tratamiento", "Modifica terapia", "Modifier le traitement"), pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = {
            if (existing != null) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši", "Delete", "Eliminar", "Elimina", "Supprimer")) }
            TextButton(onClick = ::save, enabled = t.name.isNotBlank()) { Text(tr("Sačuvaj", "Save", "Guardar", "Salva", "Enregistrer"), fontWeight = FontWeight.Bold) }
        }) {
        Field(tr("Lek / suplement *", "Medicine / supplement *", "Medicamento / suplemento *", "Farmaco / integratore *", "Médicament / complément *"), t.name, { t = t.copy(name = it) })
        Field(tr("Doza (npr. 1/2 tablete, 5 kapi)", "Dose (e.g. 1/2 tablet, 5 drops)", "Dosis (p. ej., 1/2 comprimido, 5 gotas)", "Dose (es. 1/2 compressa, 5 gocce)", "Dose (ex. 1/2 comprimé, 5 gouttes)"), t.dose, { t = t.copy(dose = it) })
        Label(tr("Ponavljanje", "Repeat", "Repetir", "Ripeti", "Répétition"))
        ChoiceChips(listOf(Repeat.DAILY, Repeat.WEEKLY, Repeat.MONTHLY, Repeat.NONE), t.repeat, { it.label }) { t = t.copy(repeat = it) }
        Label(tr("Vreme davanja", "Dose times", "Horario de tomas", "Orari di somministrazione", "Heures de prise"))
        t.times.forEachIndexed { i, m ->
            TimeField(tr("Doza", "Dose", "Dosis", "Dose", "Dose") + " ${i + 1}", m, { nm -> t = t.copy(times = t.times.toMutableList().also { it[i] = nm }) },
                onRemove = if (t.times.size > 1) ({ t = t.copy(times = t.times.filterIndexed { j, _ -> j != i }) }) else null)
        }
        SmallButton(tr("Dodaj vreme", "Add time", "Añadir hora", "Aggiungi orario", "Ajouter une heure"), Icons.Filled.Add) {
            val last = t.times.maxOrNull() ?: (8 * 60)
            t = t.copy(times = t.times + ((last + 12 * 60) % (24 * 60)))
        }
        DateField(tr("Početak", "Start", "Inicio", "Inizio", "Début"), t.startDay, { if (it != null) t = t.copy(startDay = it) }, clearable = false)
        DateField(tr("Kraj (prazno = bez kraja)", "End (empty = no end)", "Fin (vacío = sin fin)", "Fine (vuoto = nessuna fine)", "Fin (vide = sans fin)"), t.endDay, { t = t.copy(endDay = it) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(5L, 7L, 10L, 14L, 30L).forEach { d -> SmallButton("$d " + tr("dana", "days", "días", "giorni", "jours")) { t = t.copy(endDay = t.startDay + d - 1) } }
        }
        Field(tr("Napomena (uz hranu, pre jela…)", "Notes (with food, before meals…)", "Notas (con comida, antes de comer…)", "Note (con il cibo, prima dei pasti…)", "Remarques (avec la nourriture, avant le repas…)"), t.notes, { t = t.copy(notes = it) }, singleLine = false, minLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(tr("Aktivna", "Active", "Activos", "Attivi", "Actifs"))
                Text(tr("Isključi da pauziraš podsetnike", "Turn off to pause reminders", "Desactiva para pausar los recordatorios", "Disattiva per mettere in pausa i promemoria", "Désactivez pour mettre les rappels en pause"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(t.active, { t = t.copy(active = it) })
        }
        if (existing != null) {
            val history = Store.db.value.reminders.filter { it.sourceId == existing.id && it.done }.sortedByDescending { it.doneAt ?: it.at }
            if (history.isNotEmpty()) {
                SectionTitle(tr("Data doza", "Doses given", "Dosis administradas", "Dosi somministrate", "Doses données") + " (${history.size})")
                history.take(10).forEach {
                    Text("✓ ${Dates.fmtDateTime(it.doneAt ?: it.at)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (confirmDelete && existing != null) Confirm(tr("Obrisati terapiju?", "Delete treatment?", "¿Eliminar el tratamiento?", "Eliminare la terapia?", "Supprimer le traitement ?"), tr("${existing.name} i njeni budući podsetnici.", "${existing.name} and its upcoming reminders.", "${existing.name} y sus próximos recordatorios.", "${existing.name} e i suoi promemoria futuri.", "${existing.name} et ses prochains rappels."),
        onConfirm = { Store.deleteTreatment(existing.id); nav.back() }, onDismiss = { confirmDelete = false })
    if (confirmLeave) Confirm(tr("Odbaciti izmene?", "Discard changes?", "¿Descartar los cambios?", "Annullare le modifiche?", "Abandonner les modifications ?"), tr("Promene neće biti sačuvane.", "Your changes won't be saved.", "Los cambios no se guardarán.", "Le modifiche non verranno salvate.", "Vos modifications ne seront pas enregistrées."), confirm = tr("Odbaci", "Discard", "Descartar", "Scarta", "Abandonner"), onConfirm = { nav.back() }, onDismiss = { confirmLeave = false })
}
