package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveable
import com.ludwize.animalcare.data.Prefs
import com.ludwize.animalcare.data.tr
import com.ludwize.animalcare.data.Words
import com.ludwize.animalcare.data.Money
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.Notes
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.AnimalStatus
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.MediaFiles
import com.ludwize.animalcare.data.Origin
import com.ludwize.animalcare.data.Sex
import com.ludwize.animalcare.data.Species
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.ui.theme.K
import com.ludwize.animalcare.update.SelfUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun AnimalsScreen(pad: PaddingValues) {
    val nav = LocalNav.current
    val db by Store.db.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var archived by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Screen("Sharo", pad) {
            SelfUpdate.Banner { nav.tab(Tab.SETTINGS) }
            if (db.animals.isEmpty()) {
                Empty(tr("Još nema životinja", "No animals yet", "Aún no hay animales", "Ancora nessun animale", "Aucun animal pour l'instant"), tr("Dodaj prvu: profil sa slikama, zdravstveni karton, terapije i podsetnici.", "Add the first one: a profile with photos, health record, treatments and reminders.", "Añade el primero: un perfil con fotos, historial clínico, tratamientos y recordatorios.", "Aggiungi il primo: un profilo con foto, libretto sanitario, terapie e promemoria.", "Ajoutez le premier : un profil avec photos, carnet de santé, traitements et rappels."))
                return@Screen
            }
            val now = System.currentTimeMillis()
            val endToday = Dates.millisOf(Dates.today(), 24 * 60 - 1)
            val dueToday = db.reminders.filter { !it.done && it.at <= endToday }
            if (dueToday.isNotEmpty()) {
                val late = dueToday.count { it.at <= now }
                Card(onClick = { nav.tab(Tab.REMINDERS) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Alarm, null, tint = if (late > 0) K.Red else MaterialTheme.colorScheme.primary)
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Text(tr("Danas", "Today", "Hoy", "Oggi", "Aujourd'hui") + ": ${dueToday.size} ${Words.reminder.of(dueToday.size)}", fontWeight = FontWeight.SemiBold)
                            if (late > 0) Text("$late ${Words.overdue.of(late)}", color = K.Red, fontSize = 13.sp)
                            else Text(dueToday.minBy { it.at }.let { tr("Sledeći", "Next", "Próximo", "Prossimo", "Prochain") + ": ${it.title}, ${Dates.fmtTime(Dates.minutesOf(it.at))}" },
                                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Filled.ChevronRight, null)
                    }
                }
            }
            if (Prefs.backupUri == null) Card(onClick = { nav.tab(Tab.SETTINGS) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CloudOff, null, tint = K.Accent)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(tr("Nema rezervne kopije", "No backup yet", "Sin copia de seguridad", "Nessun backup", "Pas encore de sauvegarde"), fontWeight = FontWeight.SemiBold)
                        Text(tr("Podaci su samo na ovom telefonu. Dodirni da izabereš mesto za kopiju.", "Your data is only on this phone. Tap to choose a backup place.", "Tus datos solo están en este teléfono. Toca para elegir dónde guardar la copia.", "I tuoi dati sono solo su questo telefono. Tocca per scegliere dove salvare il backup.", "Vos données sont uniquement sur ce téléphone. Touchez pour choisir où les sauvegarder."),
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, null)
                }
            }
            if (db.animals.size > 5) Field(tr("Pretraga", "Search", "Buscar", "Cerca", "Rechercher"), query, { query = it })
            val archivedCount = db.animals.count { it.status == AnimalStatus.ARCHIVED }
            if (archivedCount > 0) ChoiceChips(listOf(false, true), archived, { if (it) tr("Arhiva", "Archive", "Archivo", "Archivio", "Archives") + " ($archivedCount)" else tr("Aktivne", "Active", "Activos", "Attivi", "Actifs") }) { archived = it }
            val list = db.animals
                .filter { (it.status == AnimalStatus.ARCHIVED) == archived }
                .filter { query.isBlank() || it.name.contains(query.trim(), true) || it.breed.contains(query.trim(), true) || it.chip.contains(query.trim()) }
                .sortedBy { it.name.lowercase() }
            if (list.isEmpty()) Empty(if (archived) tr("Arhiva je prazna", "The archive is empty", "El archivo está vacío", "L'archivio è vuoto", "Les archives sont vides") else tr("Nema rezultata", "No results", "Sin resultados", "Nessun risultato", "Aucun résultat"))
            list.forEach { a -> AnimalRow(a) }
            if (!archived) SheltersLink()
        }
        ExtendedFloatingActionButton(
            onClick = { nav.go(Route.AnimalEdit(null)) },
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text(tr("Dodaj životinju", "Add animal", "Añadir animal", "Aggiungi animale", "Ajouter un animal")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = pad.calculateBottomPadding() + 16.dp),
        )
    }
}


@Composable
private fun AnimalRow(a: Animal) {
    val nav = LocalNav.current
    val db by Store.db.collectAsState()
    val next = nextReminder(db, a.id)
    val openCase = db.cases.firstOrNull { it.animalId == a.id && !it.outcome.closed }
    Card(onClick = { nav.go(Route.AnimalDetail(a.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(a, 60.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (a.status != AnimalStatus.HOME) { Spacer(Modifier.width(8.dp)); ColorPill(a.status.label, statusColor(a.status)) }
                }
                Text(animalSubtitle(a), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (next != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    val late = next.at <= System.currentTimeMillis()
                    Icon(Icons.Filled.Alarm, null, Modifier.size(14.dp), tint = if (late) K.Red else MaterialTheme.colorScheme.primary)
                    Text("${Dates.relative(next.at)} · ${next.title}", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (late) K.Red else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                }
                if (openCase != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(Icons.Filled.FolderOpen, null, Modifier.size(14.dp), tint = K.Accent)
                    Text(openCase.title, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

@Composable
fun AnimalDetailScreen(id: String, pad: PaddingValues) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val db by Store.db.collectAsState()
    val a = db.animals.firstOrNull { it.id == id }
    if (a == null) { LaunchedEffect(Unit) { nav.back() }; return }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showShare by rememberSaveable { mutableStateOf(false) }
    var showAllHealth by rememberSaveable { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val pick = rememberMediaPick { uris ->
        importing = true
        scope.launch(Dispatchers.IO) {
            val names = uris.mapNotNull { MediaFiles.importPhoto(ctx, it) }
            Store.animal(id)?.let { cur -> Store.saveAnimal(cur.copy(photos = cur.photos + names)) }
            importing = false
        }
    }

    Screen(a.name, pad, onBack = { nav.back() }, actions = {
        IconButton({ showShare = true }) { Icon(Icons.Filled.Share, tr("Podeli karton", "Share record", "Compartir historial", "Condividi libretto", "Partager le carnet")) }
        IconButton({ nav.go(Route.AnimalEdit(a.id)) }) { Icon(Icons.Filled.Edit, tr("Izmeni", "Edit", "Editar", "Modifica", "Modifier")) }
        IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši", "Delete", "Eliminar", "Elimina", "Supprimer")) }
    }) {
        // ---- header
        val cover = a.photos.firstOrNull()
        if (cover != null) {
            AsyncImage(
                MediaFiles.photo(cover), a.name,
                Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(22.dp))
                    .clickable { nav.go(Route.Photo(MediaFiles.photo(cover).absolutePath)) },
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(12.dp))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                Avatar(a, 84.dp)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(animalSubtitle(a), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(tr("Dodaj sliku ispod", "Add a photo below", "Añade una foto abajo", "Aggiungi una foto qui sotto", "Ajoutez une photo ci-dessous"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ColorPill(a.status.label, statusColor(a.status))
            Pill("${a.species.emoji} ${a.species.label}")
            if (a.sex != Sex.UNKNOWN) Pill(a.sex.label + if (a.neutered) tr(" · sterilisan/a", " · neutered", " · esterilizado/a", " · sterilizzato/a", " · stérilisé(e)") else "")
            if (a.birthDay != null) Pill(Dates.age(a.birthDay))
        }

        // ---- photos
        SectionTitle(tr("Slike", "Photos", "Fotos", "Foto", "Photos") + if (a.photos.isNotEmpty()) " (${a.photos.size})" else "")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            a.photos.forEach { p ->
                AsyncImage(MediaFiles.photo(p), null, Modifier.size(88.dp).clip(RoundedCornerShape(14.dp))
                    .clickable { nav.go(Route.Photo(MediaFiles.photo(p).absolutePath)) }, contentScale = ContentScale.Crop)
            }
            AddTile(Icons.Filled.AddPhotoAlternate, tr("Galerija", "Gallery", "Galería", "Galleria", "Galerie"), pick.gallery)
            AddTile(Icons.Filled.PhotoCamera, tr("Kamera", "Camera", "Cámara", "Fotocamera", "Appareil photo"), pick.camera)
        }
        if (importing) Text(tr("Uvozim slike…", "Importing photos…", "Importando fotos…", "Importazione foto…", "Importation des photos…"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        // ---- reminders
        val rems = db.reminders.filter { it.animalId == a.id && !it.done }.sortedBy { it.at }
        SectionTitle(tr("Podsetnici", "Reminders", "Recordatorios", "Promemoria", "Rappels"), tr("Dodaj", "Add", "Añadir", "Aggiungi", "Ajouter")) { nav.go(Route.ReminderEdit(a.id, null)) }
        if (rems.isEmpty()) Hint(tr("Nema zakazanih podsetnika.", "No reminders scheduled.", "No hay recordatorios programados.", "Nessun promemoria programmato.", "Aucun rappel prévu."))
        rems.take(5).forEach { ReminderRow(it, db, showAnimal = false) }
        if (rems.size > 5) Hint(tr("+ još ${rems.size - 5} u tabu Podsetnici", "+ ${rems.size - 5} more in Reminders", "+ ${rems.size - 5} más en Recordatorios", "+ altri ${rems.size - 5} in Promemoria", "+ ${rems.size - 5} autres dans Rappels"))

        // ---- health
        val health = db.health.filter { it.animalId == a.id }.sortedWith(compareByDescending<com.ludwize.animalcare.data.HealthEntry> { it.day }.thenByDescending { it.updatedAt })
        SectionTitle(tr("Zdravstveni karton", "Health record", "Historial clínico", "Libretto sanitario", "Carnet de santé"), tr("Dodaj", "Add", "Añadir", "Aggiungi", "Ajouter")) { nav.go(Route.HealthEdit(a.id, null)) }
        val weights = health.filter { it.weightKg != null }.map { it.day to it.weightKg!! }.sortedBy { it.first }
        if (weights.isNotEmpty()) Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.MonitorWeight, null, tint = MaterialTheme.colorScheme.primary)
                Text(tr("Težina", "Weight", "Peso", "Peso", "Poids") + ": ${weights.last().second.fmt()} kg", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp).weight(1f))
                Text(Dates.fmtDay(weights.last().first), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (weights.size >= 2) { Spacer(Modifier.height(8.dp)); WeightChart(weights) }
        }
        val records = health.filter { it.type != HealthType.WEIGHT || it.notes.isNotBlank() || it.attachments.isNotEmpty() }
        if (records.isEmpty()) Hint(tr("Vakcine, pregledi, nalazi, intervencije…", "Vaccines, checkups, test results, procedures…", "Vacunas, consultas, análisis, intervenciones…", "Vaccini, visite, analisi, interventi…", "Vaccins, consultations, analyses, interventions…"))
        (if (showAllHealth) records else records.take(6)).forEach { h ->
            Card(onClick = { nav.go(Route.HealthEdit(a.id, h.id)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorPill(h.type.label, healthColor(h.type))
                    Spacer(Modifier.weight(1f))
                    if (h.attachments.isNotEmpty()) {
                        Icon(Icons.Filled.AttachFile, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${h.attachments.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(Dates.fmtDay(h.day), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(h.title, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
                val meta = listOfNotNull(h.vet.takeIf { it.isNotBlank() }, h.weightKg?.let { "${it.fmt()} kg" }, h.cost?.let { "${it.fmt()} ${Money.symbol}" }).joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (h.notes.isNotBlank()) Text(h.notes, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                h.nextDueDay?.let {
                    Text(tr("Sledeći termin", "Next due", "Próxima cita", "Prossima scadenza", "Prochaine échéance") + ": ${Dates.fmtDay(it)}", fontSize = 13.sp, color = if (it < Dates.today()) K.Red else MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        if (records.size > 6) TextButton({ showAllHealth = !showAllHealth }) { Text(if (showAllHealth) tr("Prikaži manje", "Show less", "Ver menos", "Mostra meno", "Afficher moins") else tr("Prikaži sve", "Show all", "Ver todo", "Mostra tutto", "Tout afficher") + " (${records.size})") }

        // ---- treatments
        val treatments = db.treatments.filter { it.animalId == a.id }.sortedWith(compareByDescending<com.ludwize.animalcare.data.Treatment> { it.active }.thenByDescending { it.startDay })
        SectionTitle(tr("Terapije", "Treatments", "Tratamientos", "Terapie", "Traitements"), tr("Dodaj", "Add", "Añadir", "Aggiungi", "Ajouter")) { nav.go(Route.TreatmentEdit(a.id, null)) }
        if (treatments.isEmpty()) Hint(tr("Lekovi i suplementi sa vremenom davanja — podsetnici se prave sami.", "Medicines and supplements with dose times. Reminders are created for you.", "Medicamentos y suplementos con horario de toma. Los recordatorios se crean solos.", "Farmaci e integratori con gli orari di somministrazione. I promemoria si creano da soli.", "Médicaments et compléments avec les heures de prise. Les rappels sont créés automatiquement."))
        treatments.forEach { t ->
            val ended = t.endDay != null && t.endDay < Dates.today()
            Card(onClick = { nav.go(Route.TreatmentEdit(a.id, t.id)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Medication, null, tint = if (t.active && !ended) K.Green else MaterialTheme.colorScheme.outline)
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        Text(t.name + if (t.dose.isNotBlank()) " — ${t.dose}" else "", fontWeight = FontWeight.Medium)
                        Text(
                            "${t.repeat.label} ${tr("u", "at", "a las", "alle", "à")} ${t.times.sorted().joinToString { Dates.fmtTime(it) }}" + (t.endDay?.let { " · ${tr("do", "until", "hasta el", "fino al", "jusqu'au")} ${Dates.fmtDay(it)}" } ?: ""),
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!t.active || ended) Pill(if (ended) tr("Završena", "Finished", "Finalizado", "Terminata", "Terminé") else tr("Pauzirana", "Paused", "En pausa", "In pausa", "En pause"))
                }
            }
        }

        // ---- cases (shelter mode, or an owner who already has cases for this animal)
        val cases = db.cases.filter { it.animalId == a.id }.sortedByDescending { it.openedDay }
        val mode by Prefs.mode.collectAsState()
        if (mode == com.ludwize.animalcare.data.AppMode.SHELTER || cases.isNotEmpty()) {
            SectionTitle(tr("Slučajevi", "Cases", "Casos", "Casi", "Dossiers"), tr("Novi", "New", "Nuevo", "Nuovo", "Nouveau")) { nav.go(Route.CaseEdit(a.id, null)) }
            if (cases.isEmpty()) Hint(tr("Epizode zbrinjavanja: prijem → tok → ishod.", "Episodes of care: intake → progress → outcome.", "Episodios de atención: ingreso → evolución → resultado.", "Episodi di cura: ingresso → decorso → esito.", "Épisodes de soins : admission → évolution → issue."))
            cases.forEach { CaseRow(it, db, showAnimal = false) }
        }

        // ---- info
        SectionTitle(tr("Podaci", "Details", "Datos", "Dati", "Informations"))
        Card {
            InfoRow(tr("Vrsta", "Species", "Especie", "Specie", "Espèce"), a.species.label)
            InfoRow(tr("Rasa", "Breed", "Raza", "Razza", "Race"), a.breed)
            InfoRow(tr("Pol", "Sex", "Sexo", "Sesso", "Sexe"), a.sex.label + if (a.neutered) tr(", sterilisan/a", ", neutered", ", esterilizado/a", ", sterilizzato/a", ", stérilisé(e)") else "")
            InfoRow(tr("Datum rođenja", "Date of birth", "Fecha de nacimiento", "Data di nascita", "Date de naissance"), a.birthDay?.let { "${Dates.fmtDay(it)} (${Dates.age(it)})" } ?: "")
            InfoRow(tr("Boja / oznake", "Colour / markings", "Color / marcas", "Colore / segni particolari", "Couleur / signes distinctifs"), a.color)
            InfoRow(tr("Mikročip", "Microchip", "Microchip", "Microchip", "Puce électronique"), a.chip)
            InfoRow(tr("Poreklo", "Origin", "Procedencia", "Provenienza", "Provenance"), if (a.origin == Origin.UNKNOWN) "" else a.origin.label)
            InfoRow(tr("Od kada", "Since", "Desde", "Dal", "Depuis"), a.originDay?.let { Dates.fmtDay(it) } ?: "")
            InfoRow(tr("Mesto", "Place", "Lugar", "Luogo", "Lieu"), a.originPlace)
            InfoRow(tr("Napomena", "Notes", "Notas", "Note", "Remarques"), a.notes)
        }
    }
    if (showShare) androidx.compose.material3.AlertDialog(
        onDismissRequest = { showShare = false },
        title = { Text(tr("Podeli karton", "Share record", "Compartir historial", "Condividi libretto", "Partager le carnet")) },
        text = {
            Column {
                Text(tr("Za veterinara: PDF sa slikom, terapijama i kartonom, ili kratak tekst za poruku.",
                    "For the vet: a PDF with photo, treatments and health record, or a short text for a message.", "Para el veterinario: un PDF con foto, tratamientos e historial, o un texto corto para un mensaje.", "Per il veterinario: un PDF con foto, terapie e libretto, oppure un breve testo per un messaggio.", "Pour le vétérinaire : un PDF avec photo, traitements et carnet de santé, ou un court texte pour un message."), fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                SmallButton(tr("PDF dokument", "PDF document", "Documento PDF", "Documento PDF", "Document PDF"), Icons.Filled.PictureAsPdf, Modifier.fillMaxWidth()) {
                    showShare = false
                    scope.launch(Dispatchers.IO) { RecordPdf.share(ctx, db, a) }
                }
                Spacer(Modifier.height(6.dp))
                SmallButton(tr("Tekst", "Text", "Texto", "Testo", "Texte"), Icons.AutoMirrored.Filled.Notes, Modifier.fillMaxWidth()) { showShare = false; shareRecord(ctx, db, a) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton({ showShare = false }) { Text(tr("Otkaži", "Cancel", "Cancelar", "Annulla", "Annuler")) } },
    )
    if (confirmDelete) Confirm(
        tr("Obrisati ${a.name}?", "Delete ${a.name}?", "¿Eliminar a ${a.name}?", "Eliminare ${a.name}?", "Supprimer ${a.name} ?"), tr("Briše se profil, slike, karton, terapije, podsetnici i slučajevi. Ovo se ne može vratiti (osim iz rezervne kopije).", "This deletes the profile, photos, health record, treatments, reminders and cases. It can't be undone (except from a backup).", "Se eliminarán el perfil, las fotos, el historial, los tratamientos, los recordatorios y los casos. No se puede deshacer (salvo desde una copia de seguridad).", "Verranno eliminati profilo, foto, libretto, terapie, promemoria e casi. Non si può annullare (se non da un backup).", "Le profil, les photos, le carnet, les traitements, les rappels et les dossiers seront supprimés. C'est irréversible (sauf depuis une sauvegarde)."),
        onConfirm = { Store.deleteAnimal(a.id); nav.back() }, onDismiss = { confirmDelete = false },
    )
}

@Composable
fun Hint(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
}

@Composable
fun AddTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.size(88.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(label, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun AnimalEditScreen(id: String?, pad: PaddingValues) {
    val nav = LocalNav.current
    val existing = remember(id) { id?.let { Store.animal(it) } }
    var a by rememberKept { existing ?: Animal(name = "") }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val dirty = a != (existing ?: Animal(id = a.id, name = "", createdAt = a.createdAt, updatedAt = a.updatedAt))
    androidx.activity.compose.BackHandler(enabled = dirty) { confirmLeave = true }

    fun save() {
        val clean = a.copy(name = a.name.trim(), breed = a.breed.trim(), chip = a.chip.trim())
        Store.saveAnimal(clean)
        if (existing == null) nav.replace(Route.AnimalDetail(clean.id)) else nav.back()
    }

    Screen(if (existing == null) tr("Nova životinja", "New animal", "Nuevo animal", "Nuovo animale", "Nouvel animal") else tr("Izmena", "Edit", "Editar", "Modifica", "Modifier") + " — ${existing.name}", pad,
        onBack = { if (dirty) confirmLeave = true else nav.back() },
        actions = { TextButton(onClick = ::save, enabled = a.name.isNotBlank()) { Text(tr("Sačuvaj", "Save", "Guardar", "Salva", "Enregistrer"), fontWeight = FontWeight.Bold) } }) {
        Field(tr("Ime *", "Name *", "Nombre *", "Nome *", "Nom *"), a.name, { a = a.copy(name = it) })
        Label(tr("Vrsta", "Species", "Especie", "Specie", "Espèce"))
        ChoiceChips(Species.entries, a.species, { "${it.emoji} ${it.label}" }) { a = a.copy(species = it) }
        Field(tr("Rasa", "Breed", "Raza", "Razza", "Race"), a.breed, { a = a.copy(breed = it) })
        Label(tr("Pol", "Sex", "Sexo", "Sesso", "Sexe"))
        ChoiceChips(Sex.entries, a.sex, { it.label }) { a = a.copy(sex = it) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(tr("Sterilisan / kastriran", "Spayed / neutered", "Esterilizado / castrado", "Sterilizzato / castrato", "Stérilisé / castré"), modifier = Modifier.weight(1f))
            Switch(a.neutered, { a = a.copy(neutered = it) })
        }
        DateField(tr("Datum rođenja (može i približno)", "Date of birth (approximate is fine)", "Fecha de nacimiento (aproximada vale)", "Data di nascita (anche approssimativa)", "Date de naissance (approximative possible)"), a.birthDay, { a = a.copy(birthDay = it) })
        Field(tr("Boja / oznake", "Colour / markings", "Color / marcas", "Colore / segni particolari", "Couleur / signes distinctifs"), a.color, { a = a.copy(color = it) })
        Field(tr("Broj mikročipa", "Microchip number", "Número de microchip", "Numero di microchip", "Numéro de puce"), a.chip, { a = a.copy(chip = it) })
        Label(tr("Status", "Status", "Estado", "Stato", "Statut"))
        val mode by Prefs.mode.collectAsState()
        // owners only need "at home" / "archive"; a status set earlier stays visible so it can be changed
        val statuses = if (mode == com.ludwize.animalcare.data.AppMode.SHELTER) AnimalStatus.entries
            else AnimalStatus.entries.filter { it !in Prefs.shelterStatuses || it == a.status }
        ChoiceChips(statuses, a.status, { it.label }) { a = a.copy(status = it) }
        Label(tr("Poreklo", "Origin", "Procedencia", "Provenienza", "Provenance"))
        ChoiceChips(Origin.entries, a.origin, { it.label }) { a = a.copy(origin = it) }
        if (a.origin != Origin.UNKNOWN) {
            DateField(tr("Od kada je kod nas", "With us since", "Con nosotros desde", "Con noi dal", "Chez nous depuis"), a.originDay, { a = a.copy(originDay = it) })
            Field(tr("Mesto (gde je pronađen / odakle je)", "Place (where found / where from)", "Lugar (dónde se encontró / de dónde viene)", "Luogo (dove è stato trovato / da dove viene)", "Lieu (où il a été trouvé / d'où il vient)"), a.originPlace, { a = a.copy(originPlace = it) })
        }
        Field(tr("Napomena (karakter, alergije, navike…)", "Notes (temperament, allergies, habits…)", "Notas (carácter, alergias, costumbres…)", "Note (carattere, allergie, abitudini…)", "Remarques (caractère, allergies, habitudes…)"), a.notes, { a = a.copy(notes = it) }, singleLine = false, minLines = 3)
        if (existing == null) Hint(tr("Slike dodaješ na profilu, posle čuvanja.", "You can add photos on the profile after saving.", "Puedes añadir fotos en el perfil después de guardar.", "Puoi aggiungere le foto nel profilo dopo aver salvato.", "Vous pourrez ajouter des photos sur le profil après l'enregistrement."))
    }
    if (confirmLeave) Confirm(tr("Odbaciti izmene?", "Discard changes?", "¿Descartar los cambios?", "Annullare le modifiche?", "Abandonner les modifications ?"), tr("Promene neće biti sačuvane.", "Your changes won't be saved.", "Los cambios no se guardarán.", "Le modifiche non verranno salvate.", "Vos modifications ne seront pas enregistrées."), confirm = tr("Odbaci", "Discard", "Descartar", "Scarta", "Abandonner"),
        onConfirm = { nav.back() }, onDismiss = { confirmLeave = false })
}
