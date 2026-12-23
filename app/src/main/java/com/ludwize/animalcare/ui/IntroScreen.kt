package com.ludwize.animalcare.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ludwize.animalcare.data.Backup
import com.ludwize.animalcare.data.Prefs
import com.ludwize.animalcare.data.tr
import com.ludwize.animalcare.remind.Scheduler
import kotlinx.coroutines.launch

/** True when Android won't put Sharo's reminders to sleep to save battery. */
fun ignoresBatteryLimits(ctx: android.content.Context): Boolean =
    ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == true

/** Opens the system list of apps and their battery limits (no special permission needed). */
fun openBatterySettings(ctx: android.content.Context) {
    runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

/**
 * First run: one page that walks through what reminders need (notifications, exact times, battery)
 * and offers to pick a backup place. Every step can be skipped; all of it is also in Settings.
 */
@Composable
fun IntroScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var canNotify by remember { mutableStateOf(Scheduler.canNotify(ctx)) }
    var exact by remember { mutableStateOf(Scheduler.canExact(ctx)) }
    var battery by remember { mutableStateOf(ignoresBatteryLimits(ctx)) }
    var backupName by remember { mutableStateOf(Prefs.backupName) }
    fun refresh() {
        canNotify = Scheduler.canNotify(ctx); exact = Scheduler.canExact(ctx)
        battery = ignoresBatteryLimits(ctx); backupName = Prefs.backupName
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh()
        if (!granted) openNotificationSettings(ctx)
    }
    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            Backup.takePermission(ctx, uri)
            Backup.schedule(ctx)
            scope.launch { Backup.backupNow(ctx); refresh() }
            refresh()
        }
    }

    Screen(tr("Dobro došli u Sharo", "Welcome to Sharo"), PaddingValues()) {
        Text(
            tr(
                "Karton, terapije i podsetnici za tvoje životinje. Podaci ostaju na ovom telefonu. Podesi tri stvari da podsetnici stižu na vreme, i mesto za rezervnu kopiju.",
                "Health record, treatments and reminders for your animals. Your data stays on this phone. Set up three things so reminders arrive on time, and a place for backups.",
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp),
        )

        IntroStep(
            Icons.Filled.Notifications, canNotify,
            tr("Obaveštenja", "Notifications"),
            tr("Bez njih podsetnik za lek ili vakcinu ne može da se pojavi.", "Without them a medicine or vaccine reminder can't show up."),
            tr("Uključi", "Turn on"),
        ) {
            if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings(ctx)
        }
        IntroStep(
            Icons.Filled.Alarm, exact,
            tr("Tačna vremena", "Exact times"),
            tr("Da podsetnik za 8:00 stigne u 8:00, a ne par minuta kasnije. Uključi Sharo u listi \"Alarmi i podsetnici\".", "So an 8:00 reminder arrives at 8:00, not a few minutes later. Turn on Sharo in the \"Alarms & reminders\" list."),
            tr("Dozvoli", "Allow"),
        ) { Scheduler.openExactAlarmSettings(ctx) }
        IntroStep(
            Icons.Filled.BatteryChargingFull, battery,
            tr("Baterija", "Battery"),
            tr("Neki telefoni (Xiaomi, Samsung, Huawei…) gase aplikacije da štede bateriju, pa podsetnik kasni. Za Sharo izaberi \"Bez ograničenja\" ili \"Ne optimizuj\".", "Some phones (Xiaomi, Samsung, Huawei…) stop apps to save battery, so reminders come late. For Sharo choose \"Unrestricted\" or \"Don't optimise\"."),
            tr("Otvori", "Open"),
        ) { openBatterySettings(ctx) }
        IntroStep(
            Icons.Filled.CloudUpload, backupName != null,
            tr("Rezervna kopija", "Backup"),
            if (backupName != null) tr("Kopija se čuva u: $backupName", "Backups go to: $backupName")
            else tr("Izaberi mesto, npr. Google Drive, da ne izgubiš podatke ako promeniš ili izgubiš telefon. Kopija se pravi sama na 12 h.", "Pick a place, e.g. Google Drive, so you don't lose your data if you change or lose your phone. A backup is made every 12 h."),
            tr("Izaberi mesto", "Choose place"),
        ) { runCatching { createDoc.launch(Backup.FILE_NAME) } }

        Spacer(Modifier.height(12.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(tr("Počni", "Get started"), fontWeight = FontWeight.Bold) }
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Preskoči, podesiću kasnije u Podešavanjima", "Skip, I'll do it later in Settings"), fontSize = 13.sp)
        }
    }
}

@Composable
private fun IntroStep(icon: ImageVector, done: Boolean, title: String, text: String, action: String, onClick: () -> Unit) {
    Card {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                StatusLine(done, title)
                Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!done) SmallButton(action, modifier = Modifier.padding(top = 8.dp), onClick = onClick)
            }
        }
    }
}
