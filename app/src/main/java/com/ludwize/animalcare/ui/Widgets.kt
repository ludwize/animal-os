package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveable
import com.ludwize.animalcare.data.tr
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.AnimalStatus
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.Db
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.MediaFiles
import com.ludwize.animalcare.data.Outcome
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Repeat
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.ui.theme.K

/** Gallery / camera / document pickers that hand back content Uris. */
class MediaPick(val gallery: () -> Unit, val camera: () -> Unit, val document: () -> Unit)

@Composable
fun rememberMediaPick(onUris: (List<Uri>) -> Unit): MediaPick {
    val ctx = LocalContext.current
    val cb by rememberUpdatedState(onUris)
    var camUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { if (it.isNotEmpty()) cb(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> val u = camUri; if (ok && u != null) cb(listOf(u)) }
    val doc = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) cb(it) }
    return remember {
        MediaPick(
            gallery = { runCatching { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
            camera = { runCatching { val u = MediaFiles.cameraUri(ctx); camUri = u; camera.launch(u) } },
            document = { runCatching { doc.launch(arrayOf("application/pdf", "image/*")) } },
        )
    }
}

@Composable
fun SmallButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, fontSize = 14.sp)
    }
}

fun statusColor(s: AnimalStatus): Color = when (s) {
    AnimalStatus.HOME -> K.Green
    AnimalStatus.IN_CARE -> K.Accent
    AnimalStatus.FOSTER -> K.Blue
    AnimalStatus.FOR_ADOPTION -> K.Purple
    AnimalStatus.ARCHIVED -> Color(0xFF8A847C)
}

fun outcomeColor(o: Outcome): Color = when (o) {
    Outcome.OPEN -> K.Accent
    Outcome.RECOVERED, Outcome.RELEASED, Outcome.ADOPTED, Outcome.RETURNED -> K.Green
    Outcome.TRANSFERRED -> K.Blue
    Outcome.DIED, Outcome.EUTHANIZED -> Color(0xFF8A847C)
}

fun healthColor(t: HealthType): Color = when (t) {
    HealthType.VACCINE -> K.Green
    HealthType.CHECKUP -> K.Blue
    HealthType.DEWORM -> K.Purple
    HealthType.LAB -> Color(0xFF4FC1C9)
    HealthType.SURGERY -> K.Red
    HealthType.WEIGHT -> K.Accent
    HealthType.SYMPTOM -> Color(0xFFFF8A4C)
    HealthType.NOTE -> Color(0xFF8A847C)
}

@Composable
fun ColorPill(text: String, color: Color) = Pill(text, color.copy(alpha = 0.18f), color)

@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color))
}

/** One reminder line: tap the circle to complete, tap the row to edit. */
@Composable
fun ReminderRow(r: Reminder, db: Db, showAnimal: Boolean = true) {
    val nav = LocalNav.current
    val animal = db.animals.firstOrNull { it.id == r.animalId }
    val overdue = !r.done && r.at <= System.currentTimeMillis()
    Card(onClick = { nav.go(Route.ReminderEdit(r.animalId, r.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (!r.done) Store.completeReminder(r.id) }, modifier = Modifier.size(36.dp)) {
                if (r.done) Icon(Icons.Filled.CheckCircle, tr("Urađeno", "Done", "Hecho", "Fatto", "Fait"), tint = K.Green)
                else Icon(Icons.Outlined.RadioButtonUnchecked, tr("Označi kao urađeno", "Mark as done", "Marcar como hecho", "Segna come fatto", "Marquer comme fait"), tint = if (overdue) K.Red else MaterialTheme.colorScheme.outline)
            }
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(
                    r.title, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (r.done) TextDecoration.LineThrough else null,
                    color = if (r.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (r.done && r.doneAt != null) tr("Urađeno", "Done", "Hecho", "Fatto", "Fait") + " ${Dates.relative(r.doneAt).replaceFirstChar { it.lowercase() }}" else Dates.relative(r.at),
                        fontSize = 13.sp, color = if (overdue) K.Red else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (r.repeat != Repeat.NONE && !r.done) {
                        Icon(Icons.Filled.Autorenew, null, Modifier.padding(start = 8.dp).size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(r.repeat.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 3.dp))
                    }
                }
            }
            if (showAnimal && animal != null) Avatar(animal, 34.dp)
        }
    }
}

/** Minimal line chart for weight over time. */
@Composable
fun WeightChart(points: List<Pair<Long, Double>>) {
    if (points.size < 2) return
    val accent = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val minV = points.minOf { it.second }
    val maxV = points.maxOf { it.second }
    val minD = points.first().first
    val maxD = points.last().first
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text("${maxV.fmt()} kg", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            val diff = points.last().second - points.first().second
            Text(
                (if (diff > 0) "+" else "") + diff.fmt() + " kg ${tr("od", "since", "desde", "dal", "depuis le")} ${Dates.fmtDay(minD)}",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Canvas(Modifier.fillMaxWidth().height(90.dp).padding(vertical = 6.dp)) {
            val span = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
            val dSpan = (maxD - minD).takeIf { it > 0 }?.toFloat() ?: 1f
            fun pt(p: Pair<Long, Double>) = Offset(
                ((p.first - minD) / dSpan) * size.width,
                size.height - (((p.second - minV) / span).toFloat() * size.height * 0.85f + size.height * 0.075f),
            )
            listOf(0f, 0.5f, 1f).forEach { f -> drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1f) }
            val path = Path()
            points.forEachIndexed { i, p -> val o = pt(p); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
            drawPath(path, accent, style = Stroke(width = 5f))
            points.forEach { drawCircle(accent, 7f, pt(it)) }
        }
        Text("${minV.fmt()} kg", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun animalSubtitle(a: Animal): String = listOf(a.species.label, a.breed, Dates.age(a.birthDay)).filter { it.isNotBlank() }.joinToString(" · ")

fun nextReminder(db: Db, animalId: String): Reminder? =
    db.reminders.filter { it.animalId == animalId && !it.done }.minByOrNull { it.at }

/** Plain-text summary of an animal's record, for sharing with a vet (Viber, mail...). */
fun shareRecord(ctx: Context, db: Db, a: Animal) {
    val sb = StringBuilder()
    sb.appendLine("${a.species.emoji} ${a.name}")
    sb.appendLine(animalSubtitle(a))
    if (a.sex != com.ludwize.animalcare.data.Sex.UNKNOWN) sb.appendLine(tr("Pol", "Sex", "Sexo", "Sesso", "Sexe") + ": ${a.sex.label}" + if (a.neutered) tr(", sterilisan/a", ", neutered", ", esterilizado/a", ", sterilizzato/a", ", stérilisé(e)") else "")
    a.birthDay?.let { sb.appendLine(tr("Rođen/a", "Born", "Nacimiento", "Nascita", "Naissance") + ": ${Dates.fmtDay(it)}") }
    if (a.chip.isNotBlank()) sb.appendLine(tr("Čip", "Microchip", "Microchip", "Microchip", "Puce électronique") + ": ${a.chip}")
    if (a.color.isNotBlank()) sb.appendLine(tr("Boja", "Colour", "Color", "Colore", "Couleur") + ": ${a.color}")
    if (a.notes.isNotBlank()) sb.appendLine(tr("Napomena", "Notes", "Notas", "Note", "Remarques") + ": ${a.notes}")
    val health = db.health.filter { it.animalId == a.id }.sortedByDescending { it.day }
    val lastWeight = health.firstOrNull { it.weightKg != null }
    lastWeight?.let { sb.appendLine(tr("Težina", "Weight", "Peso", "Peso", "Poids") + ": ${it.weightKg!!.fmt()} kg (${Dates.fmtDay(it.day)})") }
    val treatments = db.treatments.filter { it.animalId == a.id && it.active }
    if (treatments.isNotEmpty()) {
        sb.appendLine().appendLine(tr("TERAPIJE", "TREATMENTS", "TRATAMIENTOS", "TERAPIE", "TRAITEMENTS"))
        treatments.forEach { t ->
            sb.appendLine("• ${t.name}${if (t.dose.isNotBlank()) " — ${t.dose}" else ""} (${t.times.sorted().joinToString { Dates.fmtTime(it) }}, ${t.repeat.label.lowercase()}" +
                (t.endDay?.let { ", ${tr("do", "until", "hasta el", "fino al", "jusqu'au")} ${Dates.fmtDay(it)}" } ?: "") + ")")
        }
    }
    val records = health.filter { it.type != HealthType.WEIGHT }
    if (records.isNotEmpty()) {
        sb.appendLine().appendLine(tr("ZDRAVSTVENI KARTON", "HEALTH RECORD", "HISTORIAL CLÍNICO", "LIBRETTO SANITARIO", "CARNET DE SANTÉ"))
        records.forEach { h ->
            sb.append("• ${Dates.fmtDay(h.day)} — ${h.type.label}: ${h.title}")
            if (h.vet.isNotBlank()) sb.append(" (${h.vet})")
            sb.appendLine()
            if (h.notes.isNotBlank()) sb.appendLine("   ${h.notes}")
            h.nextDueDay?.let { sb.appendLine("   " + tr("Sledeći termin", "Next due", "Próxima cita", "Prossima scadenza", "Prochaine échéance") + ": ${Dates.fmtDay(it)}") }
        }
    }
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, tr("Karton", "Record", "Historial", "Libretto", "Carnet") + " — ${a.name}")
        .putExtra(Intent.EXTRA_TEXT, sb.toString().trim())
    runCatching { ctx.startActivity(Intent.createChooser(send, tr("Podeli karton", "Share record", "Compartir historial", "Condividi libretto", "Partager le carnet")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun Clickable(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}
