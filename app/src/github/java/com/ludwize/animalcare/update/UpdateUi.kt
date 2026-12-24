package com.ludwize.animalcare.update

import com.ludwize.animalcare.data.tr
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ludwize.animalcare.BuildConfig
import com.ludwize.animalcare.ui.Card
import com.ludwize.animalcare.ui.SmallButton
import com.ludwize.animalcare.ui.theme.K
import kotlinx.coroutines.launch
import java.io.File

/**
 * "github" flavor: self-update from GitHub Releases (sideloaded builds only).
 * The "play" flavor has a no-op SelfUpdate with the same API, because Google Play
 * does not allow an app to update itself outside Play.
 */
object SelfUpdate {
    const val ENABLED = true

    fun init(context: Context) = Http.init(context)

    suspend fun checkOnStart() { UpdateState.check() }

    /** Banner on the Animals screen when a newer build exists. */
    @Composable
    fun Banner(onClick: () -> Unit) {
        val update by UpdateState.available.collectAsState()
        update?.let { r ->
            Card(onClick = onClick) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary)
                    Text(tr("Nova verzija (build ${r.build}) — dodirni za instalaciju", "New version (build ${r.build}). Tap to install", "Nueva versión (build ${r.build}). Toca para instalar", "Nuova versione (build ${r.build}). Tocca per installare", "Nouvelle version (build ${r.build}). Touchez pour installer"), Modifier.padding(start = 10.dp), fontSize = 14.sp)
                }
            }
        }
    }

    @Composable
    fun SettingsCard() = UpdateCard()
}

@Composable
internal fun UpdateCard() {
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
                Text(tr("Dostupna nova verzija: build ${r.build}", "New version available: build ${r.build}", "Nueva versión disponible: build ${r.build}", "Nuova versione disponibile: build ${r.build}", "Nouvelle version disponible : build ${r.build}"), fontWeight = FontWeight.SemiBold)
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
                }) { Icon(Icons.Filled.SystemUpdate, null); Spacer(Modifier.width(8.dp)); Text(if (apk != null) tr("Instaliraj", "Install", "Instalar", "Installa", "Installer") else tr("Preuzmi i instaliraj", "Download and install", "Descargar e instalar", "Scarica e installa", "Télécharger et installer")) }
            }
            else -> {
                Text(
                    when {
                        checking -> tr("Proveravam…", "Checking…", "Comprobando…", "Verifica in corso…", "Vérification…")
                        checkedOnce && latest == null -> tr("Provera nije uspela (nema interneta?)", "Check failed (no internet?)", "Error al comprobar (¿sin internet?)", "Verifica non riuscita (niente internet?)", "Échec de la vérification (pas d'internet ?)")
                        else -> tr("Imaš najnoviju verziju (build ${BuildConfig.BUILD_NUMBER})", "You have the latest version (build ${BuildConfig.BUILD_NUMBER})", "Tienes la última versión (build ${BuildConfig.BUILD_NUMBER})", "Hai l'ultima versione (build ${BuildConfig.BUILD_NUMBER})", "Vous avez la dernière version (build ${BuildConfig.BUILD_NUMBER})")
                    },
                    fontSize = 14.sp,
                )
                SmallButton(tr("Proveri sada", "Check now", "Comprobar ahora", "Verifica ora", "Vérifier maintenant"), Icons.Filled.Refresh, Modifier.padding(top = 6.dp)) {
                    checking = true
                    scope.launch { latest = UpdateState.check(force = true); checking = false; checkedOnce = true }
                }
            }
        }
        error?.let { Text(tr("Greška", "Error", "Error", "Errore", "Erreur") + ": $it", color = K.Red, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
    }
}
