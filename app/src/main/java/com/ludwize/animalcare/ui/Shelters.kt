package com.ludwize.animalcare.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ludwize.animalcare.data.AppLang
import com.ludwize.animalcare.data.L
import com.ludwize.animalcare.data.tr

/**
 * "Shelters and adoption": a list of associations on sharo.kravos.net, opened in the phone's browser.
 * The app itself has no network access (play flavor has no INTERNET permission); ACTION_VIEW needs none.
 * No donate button, no amounts, no payment in the app: the page links to each association's own page.
 */
object Shelters {
    private const val BASE = "https://sharo.kravos.net/azili/"

    /** Page in the app's language: Serbian at /azili/, the others at /azili/<code>/ (en, es, it, fr). */
    fun url(): String = when (L.current) {
        AppLang.SR -> BASE
        AppLang.ES -> BASE + "es/"
        AppLang.IT -> BASE + "it/"
        AppLang.FR -> BASE + "fr/"
        else -> BASE + "en/"
    }

    fun open(ctx: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url())).addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            ctx.startActivity(intent)
            Log.i("AnimalOS", "shelters open: ${url()}")
        } catch (_: ActivityNotFoundException) {
            Log.i("AnimalOS", "shelters open: no browser")
            Toast.makeText(ctx, tr("Nema pregledača na telefonu. Adresa: ", "No browser on this phone. Address: ", "No hay navegador en este teléfono. Dirección: ", "Nessun browser su questo telefono. Indirizzo: ", "Aucun navigateur sur ce téléphone. Adresse : ") + url(), Toast.LENGTH_LONG).show()
        }
    }
}

/** Card in Settings. */
@Composable
fun SheltersCard() {
    val ctx = LocalContext.current
    Card(onClick = { Shelters.open(ctx) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.VolunteerActivism, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(tr("Azili i udomljavanje", "Shelters and adoption", "Refugios y adopción", "Rifugi e adozioni", "Refuges et adoption"), fontWeight = FontWeight.SemiBold)
                Text(
                    tr("Udruženja u Srbiji koja spasavaju i udomljavaju pse i mačke. Otvara se u pregledaču.",
                        "Associations in Serbia that rescue and rehome dogs and cats. Opens in your browser.",
                        "Asociaciones en Serbia que rescatan perros y gatos y les buscan hogar. Se abre en el navegador.",
                        "Associazioni in Serbia che salvano cani e gatti e trovano loro una casa. Si apre nel browser.",
                        "Associations en Serbie qui sauvent des chiens et des chats et leur trouvent un foyer. S'ouvre dans le navigateur."),
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(20.dp))
        }
    }
}

/** Quiet one-line link under the animal list. */
@Composable
fun SheltersLink(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        androidx.compose.material3.TextButton(onClick = { Shelters.open(ctx) }) {
            Icon(Icons.Filled.VolunteerActivism, null, Modifier.size(18.dp))
            Text(tr("Azili i udomljavanje", "Shelters and adoption", "Refugios y adopción", "Rifugi e adozioni", "Refuges et adoption"), Modifier.padding(start = 8.dp))
        }
    }
}
