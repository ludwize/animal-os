package com.ludwize.animalcare.ui

import android.app.AlarmManager
import android.net.Uri
import android.os.Build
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
import com.ludwize.animalcare.update.Release
import com.ludwize.animalcare.update.UpdateState
import com.ludwize.animalcare.update.Updater
import kotlinx.coroutines.launch
import java.io.File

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
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var canNotify by remember { mutableStateOf(Scheduler.canNotify(ctx)) }
    fun refresh() {
        backupName = Prefs.backupName; lastBackup = Prefs.lastBackupAt; backupError = Prefs.lastBackupError
        canNotify = Scheduler.canNotify(ctx)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }

    fun runBackup() {
        busy = "Pravim rezervnu kopiju…"
        scope.launch {
            val r = Backup.backupNow(ctx)
            busy = null; refresh()
            message = r.fold({ "Rezervna kopija sačuvana (${it / 1024} KB)." }, { "Greška: ${it.message}" })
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

    Screen("Podešavanja", pad) {
        SectionTitle("Izgled")
        ChoiceChips(ThemeMode.entries, theme, { it.label }) { Prefs.setTheme(it) }

        SectionTitle("Rezervna kopija")
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CloudUpload, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(backupName ?: "Mesto nije izabrano", fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            backupName == null -> "Izaberi Google Drive (ili drugo mesto) u sistemskom prozoru za čuvanje."
                            lastBackup > 0 -> "Poslednja kopija: ${Dates.fmtDateTime(lastBackup)}"
                            else -> "Još nije napravljena"
                        },
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (backupError != null) Text("Poslednja greška: $backupError", fontSize = 13.sp, color = K.Red)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (backupName != null) Button(onClick = ::runBackup, enabled = busy == null) { Text("Napravi kopiju sada") }
                SmallButton(if (backupName == null) "Izaberi mesto" else "Promeni mesto") { runCatching { createDoc.launch(Backup.FILE_NAME) } }
            }
            if (backupName != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Automatska kopija")
                    Text("Na svakih 12 h, ako ima izmena", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(auto, { auto = it; Prefs.autoBackup = it; Backup.schedule(ctx) })
            }
        }
        SmallButton("Vrati podatke iz kopije…", Icons.Filled.Restore, Modifier.padding(top = 4.dp)) {
            runCatching { openDoc.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
        }
        busy?.let { Column(Modifier.padding(vertical = 8.dp)) { Text(it, fontSize = 13.sp); LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp)) } }
        message?.let { Text(it, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.primary) }

        SectionTitle("Obaveštenja")
        Card {
            val am = ctx.getSystemService(AlarmManager::class.java)
            val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            StatusLine(canNotify, if (canNotify) "Obaveštenja su uključena" else "Obaveštenja su isključena")
            StatusLine(exact, if (exact) "Tačna vremena podsetnika" else "Podsetnici mogu kasniti nekoliko minuta")
            if (!canNotify) SmallButton("Uključi obaveštenja", Icons.Filled.Notifications, Modifier.padding(top = 6.dp)) { openNotificationSettings(ctx) }
            val open = db.reminders.count { !it.done }
            Text("Aktivnih podsetnika: $open", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }

        SectionTitle("Ažuriranje")
        UpdateCard()

        SectionTitle("O aplikaciji")
        Card {
            InfoRow("Verzija", "${BuildConfig.VERSION_NAME} (build ${BuildConfig.BUILD_NUMBER})")
            InfoRow("Životinje", "${db.animals.size}")
            InfoRow("Unosi u kartonu", "${db.health.size}")
            InfoRow("Terapije", "${db.treatments.size}")
            InfoRow("Slučajevi", "${db.cases.size}")
            val bytes = (Store.photosDir.listFiles().orEmpty().toList() + Store.filesDir.listFiles().orEmpty().toList()).sumOf { it.length() }
            InfoRow("Slike i prilozi", "%.1f MB".format(bytes / 1_000_000.0))
            Text("Podaci su samo na ovom telefonu i u rezervnoj kopiji koju ti izabereš.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Vratiti podatke iz kopije?") },
            text = { Text("Svi trenutni podaci u aplikaciji biće zamenjeni sadržajem izabrane kopije.") },
            confirmButton = {
                TextButton({
                    restoreUri = null
                    busy = "Vraćam podatke…"
                    scope.launch {
                        val r = Backup.restore(ctx, uri)
                        busy = null
                        message = r.fold({ "Vraćeno: ${it.animals.size} životinja, ${it.health.size} unosa." }, { "Greška: ${it.message}" })
                    }
                }) { Text("Vrati", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ restoreUri = null }) { Text("Otkaži") } },
        )
    }
}

@Composable
private fun StatusLine(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Icon(if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning, null, Modifier.size(18.dp), tint = if (ok) K.Green else K.Accent)
        Text(text, Modifier.padding(start = 8.dp), fontSize = 14.sp)
    }
}

@Composable
private fun UpdateCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val available by UpdateState.available.collectAsState()
    var checking by remember { mutableStateOf(false) }
    var latest by remember { mutableStateOf<Release?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var checkedOnce by remember { mutableStateOf(false) }

    Card {
        val r = available
        when {
            r != null -> {
                Text("Dostupna nova verzija: build ${r.build}", fontWeight = FontWeight.SemiBold)
                if (r.sizeBytes > 0) Text("%.1f MB".format(r.sizeBytes / 1_000_000.0), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                val p = progress
                if (p != null) LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                else Button(onClick = {
                    val ready = apk
                    if (ready != null) Updater.install(ctx, ready)
                    else {
                        error = null; progress = 0f
                        scope.launch {
                            runCatching { Updater.download(ctx, r) { progress = it } }
                                .onSuccess { apk = it; progress = null; Updater.install(ctx, it) }
                                .onFailure { error = it.message; progress = null }
                        }
                    }
                }) { Icon(Icons.Filled.SystemUpdate, null); Spacer(Modifier.width(8.dp)); Text(if (apk != null) "Instaliraj" else "Preuzmi i instaliraj") }
            }
            else -> {
                Text(
                    when {
                        checking -> "Proveravam…"
                        checkedOnce && latest == null -> "Provera nije uspela (nema interneta?)"
                        else -> "Imaš najnoviju verziju (build ${BuildConfig.BUILD_NUMBER})"
                    },
                    fontSize = 14.sp,
                )
                SmallButton("Proveri sada", Icons.Filled.Refresh, Modifier.padding(top = 6.dp)) {
                    checking = true
                    scope.launch { latest = UpdateState.check(force = true); checking = false; checkedOnce = true }
                }
            }
        }
        error?.let { Text("Greška: $it", color = K.Red, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
    }
}
