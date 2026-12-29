package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import com.ludwize.animalcare.data.AppLang
import com.ludwize.animalcare.data.Money
import com.ludwize.animalcare.data.tr
import com.ludwize.animalcare.data.L
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ludwize.animalcare.BuildConfig
import com.ludwize.animalcare.data.Backup
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.Prefs
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.data.ThemeMode
import com.ludwize.animalcare.remind.Scheduler
import com.ludwize.animalcare.ui.theme.K
import com.ludwize.animalcare.update.SelfUpdate
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(pad: PaddingValues) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by Prefs.theme.collectAsState()
    val db by Store.db.collectAsState()

    // backup state (Prefs is not observable, so mirror into compose state and refresh on resume)
    var backupName by remember { mutableStateOf(Prefs.backupName) }
    var lastBackup by remember { mutableStateOf(Prefs.lastBackupAt) }
    var backupError by remember { mutableStateOf(Prefs.lastBackupError) }
    var auto by remember { mutableStateOf(Prefs.autoBackup) }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var restoreUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var canNotify by remember { mutableStateOf(Scheduler.canNotify(ctx)) }
    var exact by remember { mutableStateOf(Scheduler.canExact(ctx)) }
    var lang by remember { mutableStateOf(Prefs.lang) }
    var currency by remember { mutableStateOf(Prefs.currency) }
    fun refresh() {
        backupName = Prefs.backupName; lastBackup = Prefs.lastBackupAt; backupError = Prefs.lastBackupError
        canNotify = Scheduler.canNotify(ctx)
        exact = Scheduler.canExact(ctx)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }

    fun runBackup() {
        busy = tr("Pravim rezervnu kopiju…", "Making a backup…", "Creando copia de seguridad…", "Backup in corso…", "Sauvegarde en cours…")
        scope.launch {
            val r = Backup.backupNow(ctx)
            busy = null; refresh()
            message = r.fold({ tr("Rezervna kopija sačuvana", "Backup saved", "Copia de seguridad guardada", "Backup salvato", "Sauvegarde enregistrée") + " (${it / 1024} KB)." }, { tr("Greška", "Error", "Error", "Errore", "Erreur") + ": ${it.message}" })
        }
    }

    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            Backup.takePermission(ctx, uri)
            Backup.schedule(ctx)
            refresh()
            runBackup()
        }
    }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) restoreUri = uri }

    Screen(tr("Podešavanja", "Settings", "Ajustes", "Impostazioni", "Paramètres"), pad) {
        SectionTitle(tr("Izgled", "Appearance", "Apariencia", "Aspetto", "Apparence"))
        ChoiceChips(ThemeMode.entries, theme, { it.label }) { Prefs.setTheme(it) }

        SectionTitle(tr("Način rada", "Mode", "Modo de uso", "Modalità", "Mode d'utilisation"))
        val mode by Prefs.mode.collectAsState()
        ChoiceChips(com.ludwize.animalcare.data.AppMode.entries, mode, { it.label }) { Prefs.setMode(it) }
        Text(
            if (mode == com.ludwize.animalcare.data.AppMode.OWNER) tr("Skriveni su slučajevi i statusi za azil. Podaci se ne brišu.", "Cases and shelter statuses are hidden. No data is deleted.", "Los casos y los estados de refugio están ocultos. No se borra ningún dato.", "Casi e stati per rifugi sono nascosti. Nessun dato viene eliminato.", "Les dossiers et les statuts de refuge sont masqués. Aucune donnée n'est supprimée.")
            else tr("Vidljivo je sve: slučajevi (prijem → tok → ishod) i statusi za azil.", "Everything is shown: cases (intake → progress → outcome) and shelter statuses.", "Se muestra todo: casos (ingreso → evolución → resultado) y estados de refugio.", "È visibile tutto: casi (ingresso → decorso → esito) e stati per rifugi.", "Tout est affiché : dossiers (admission → évolution → issue) et statuts de refuge."),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionTitle(tr("Jezik", "Language", "Idioma", "Lingua", "Langue"))
        ChoiceChips(AppLang.entries, lang, {
            if (it == AppLang.SYSTEM) tr("Kao sistem", "System", "Sistema", "Sistema", "Système") else it.nativeName
        }) {
            if (it != lang) {
                lang = it; Prefs.lang = it
                Scheduler.createChannel(ctx) // notification channel name follows the language
                (ctx as? Activity)?.recreate()
            }
        }

        SectionTitle(tr("Valuta za troškove", "Currency for costs", "Moneda de los gastos", "Valuta per le spese", "Devise des frais"))
        ChoiceChips(listOf<String?>(null) + Money.choices, currency, { c ->
            if (c == null) tr("Automatski", "Automatic", "Automática", "Automatica", "Automatique") + " (${Money.symbolOf(Money.autoCode())})" else Money.symbolOf(c).let { s -> if (s == c) c else "$s ($c)" }
        }) { currency = it; Prefs.currency = it }

        SectionTitle(tr("Rezervna kopija", "Backup", "Copia de seguridad", "Backup", "Sauvegarde"))
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CloudUpload, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(backupName ?: tr("Mesto nije izabrano", "No location chosen", "No se ha elegido ubicación", "Nessuna posizione scelta", "Aucun emplacement choisi"), fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            backupName == null -> tr("Izaberi Google Drive (ili drugo mesto) u sistemskom prozoru za čuvanje.", "Pick Google Drive (or another place) in the system save window.", "Elige Google Drive (u otro lugar) en la ventana de guardado del sistema.", "Scegli Google Drive (o un altro posto) nella finestra di salvataggio del sistema.", "Choisissez Google Drive (ou un autre emplacement) dans la fenêtre d'enregistrement du système.")
                            lastBackup > 0 -> tr("Poslednja kopija", "Last backup", "Última copia", "Ultimo backup", "Dernière sauvegarde") + ": ${Dates.fmtDateTime(lastBackup)}"
                            else -> tr("Još nije napravljena", "Not made yet", "Aún no se ha hecho", "Non ancora eseguito", "Pas encore faite")
                        },
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (backupError != null) Text(tr("Poslednja greška", "Last error", "Último error", "Ultimo errore", "Dernière erreur") + ": $backupError", fontSize = 13.sp, color = K.Red)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (backupName != null) Button(onClick = ::runBackup, enabled = busy == null) { Text(tr("Napravi kopiju sada", "Back up now", "Hacer copia ahora", "Esegui backup ora", "Sauvegarder maintenant")) }
                SmallButton(if (backupName == null) tr("Izaberi mesto", "Choose location", "Elegir ubicación", "Scegli posizione", "Choisir l'emplacement") else tr("Promeni mesto", "Change location", "Cambiar ubicación", "Cambia posizione", "Changer d'emplacement")) { runCatching { createDoc.launch(Backup.FILE_NAME) } }
            }
            if (backupName != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Automatska kopija", "Automatic backup", "Copia automática", "Backup automatico", "Sauvegarde automatique"))
                    Text(tr("Na svakih 12 h, ako ima izmena", "Every 12 h, if something changed", "Cada 12 h, si hay cambios", "Ogni 12 h, se ci sono modifiche", "Toutes les 12 h, s'il y a des changements"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(auto, { auto = it; Prefs.autoBackup = it; Backup.schedule(ctx) })
            }
        }
        SmallButton(tr("Vrati podatke iz kopije…", "Restore from backup…", "Restaurar desde una copia…", "Ripristina da backup…", "Restaurer une sauvegarde…"), Icons.Filled.Restore, Modifier.padding(top = 4.dp)) {
            runCatching { openDoc.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
        }
        busy?.let { Column(Modifier.padding(vertical = 8.dp)) { Text(it, fontSize = 13.sp); LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp)) } }
        message?.let { Text(it, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.primary) }

        SectionTitle(tr("Obaveštenja", "Notifications", "Notificaciones", "Notifiche", "Notifications"))
        Card {
            StatusLine(canNotify, if (canNotify) tr("Obaveštenja su uključena", "Notifications are on", "Las notificaciones están activadas", "Le notifiche sono attive", "Les notifications sont activées") else tr("Obaveštenja su isključena", "Notifications are off", "Las notificaciones están desactivadas", "Le notifiche sono disattivate", "Les notifications sont désactivées"))
            StatusLine(exact, if (exact) tr("Tačna vremena podsetnika", "Reminders at the exact time", "Recordatorios a la hora exacta", "Promemoria all'ora esatta", "Rappels à l'heure exacte") else tr("Podsetnici mogu kasniti nekoliko minuta", "Reminders may be a few minutes late", "Los recordatorios pueden llegar unos minutos tarde", "I promemoria possono arrivare con qualche minuto di ritardo", "Les rappels peuvent avoir quelques minutes de retard"))
            if (!canNotify) SmallButton(tr("Uključi obaveštenja", "Turn on notifications", "Activar notificaciones", "Attiva notifiche", "Activer les notifications"), Icons.Filled.Notifications, Modifier.padding(top = 6.dp)) { openNotificationSettings(ctx) }
            if (!exact) SmallButton(tr("Dozvoli tačna vremena", "Allow exact times", "Permitir horas exactas", "Consenti orari esatti", "Autoriser l'heure exacte"), Icons.Filled.Alarm, Modifier.padding(top = 6.dp)) { Scheduler.openExactAlarmSettings(ctx) }
            val open = db.reminders.count { !it.done }
            Text(tr("Aktivnih podsetnika", "Active reminders", "Recordatorios activos", "Promemoria attivi", "Rappels actifs") + ": $open", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }

        if (SelfUpdate.ENABLED) {
            SectionTitle(tr("Ažuriranje", "Updates", "Actualizaciones", "Aggiornamenti", "Mises à jour"))
            SelfUpdate.SettingsCard()
        }

        SectionTitle(tr("Azili", "Shelters", "Refugios", "Rifugi", "Refuges"))
        SheltersCard()

        SectionTitle(tr("O aplikaciji", "About", "Acerca de", "Informazioni", "À propos"))
        Card {
            InfoRow(tr("Verzija", "Version", "Versión", "Versione", "Version"), "${BuildConfig.VERSION_NAME} (build ${BuildConfig.BUILD_NUMBER})")
            InfoRow(tr("Životinje", "Animals", "Animales", "Animali", "Animaux"), "${db.animals.size}")
            InfoRow(tr("Unosi u kartonu", "Health record entries", "Entradas del historial", "Voci del libretto", "Entrées du carnet"), "${db.health.size}")
            InfoRow(tr("Terapije", "Treatments", "Tratamientos", "Terapie", "Traitements"), "${db.treatments.size}")
            if (db.cases.isNotEmpty()) InfoRow(tr("Slučajevi", "Cases", "Casos", "Casi", "Dossiers"), "${db.cases.size}")
            val bytes = (Store.photosDir.listFiles().orEmpty().toList() + Store.filesDir.listFiles().orEmpty().toList()).sumOf { it.length() }
            InfoRow(tr("Slike i prilozi", "Photos and attachments", "Fotos y adjuntos", "Foto e allegati", "Photos et pièces jointes"), "%.1f MB".format(L.locale, bytes / 1_000_000.0))
            Text(tr("Podaci su samo na ovom telefonu i u rezervnoj kopiji koju ti izabereš.", "Your data stays on this phone and in the backup you choose.", "Tus datos solo están en este teléfono y en la copia de seguridad que elijas.", "I tuoi dati restano su questo telefono e nel backup che scegli.", "Vos données restent sur ce téléphone et dans la sauvegarde que vous choisissez."), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(tr("Vratiti podatke iz kopije?", "Restore from backup?", "¿Restaurar desde la copia?", "Ripristinare dal backup?", "Restaurer la sauvegarde ?")) },
            text = { Text(tr("Svi trenutni podaci u aplikaciji biće zamenjeni sadržajem izabrane kopije.", "All current data in the app will be replaced with the chosen backup.", "Todos los datos actuales de la app se sustituirán por los de la copia elegida.", "Tutti i dati attuali dell'app verranno sostituiti con quelli del backup scelto.", "Toutes les données actuelles de l'appli seront remplacées par celles de la sauvegarde choisie.")) },
            confirmButton = {
                TextButton({
                    restoreUri = null
                    busy = tr("Vraćam podatke…", "Restoring…", "Restaurando…", "Ripristino in corso…", "Restauration…")
                    scope.launch {
                        val r = Backup.restore(ctx, uri)
                        busy = null
                        message = r.fold({ tr("Vraćeno: ${it.animals.size} životinja, ${it.health.size} unosa.", "Restored: ${it.animals.size} animals, ${it.health.size} entries.", "Restaurado: ${it.animals.size} animales, ${it.health.size} entradas.", "Ripristinati: ${it.animals.size} animali, ${it.health.size} voci.", "Restauré : ${it.animals.size} animaux, ${it.health.size} entrées.") }, { tr("Greška", "Error", "Error", "Errore", "Erreur") + ": ${it.message}" })
                    }
                }) { Text(tr("Vrati", "Restore", "Restaurar", "Ripristina", "Restaurer"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ restoreUri = null }) { Text(tr("Otkaži", "Cancel", "Cancelar", "Annulla", "Annuler")) } },
        )
    }
}

@Composable
fun StatusLine(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Icon(if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning, null, Modifier.size(18.dp), tint = if (ok) K.Green else K.Accent)
        Text(text, Modifier.padding(start = 8.dp), fontSize = 14.sp)
    }
}
