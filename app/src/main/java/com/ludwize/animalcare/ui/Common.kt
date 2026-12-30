package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveable
import com.ludwize.animalcare.data.tr
import com.ludwize.animalcare.data.L
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.MediaFiles
import java.time.Instant
import java.time.ZoneOffset

/** Top bar + scrollable content used by every screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Screen(
    title: String,
    pad: PaddingValues,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val typing = remember { mutableStateOf<Typing?>(null) }
    val short = LocalConfiguration.current.screenHeightDp < SHORT_SCREEN_DP
    val keyboard = WindowInsets.isImeVisible
    val field = typing.value.takeIf { short && keyboard }
    Column(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
        // phone turned sideways, keyboard open: what is typed, where it can't be covered (see TypingLine.kt)
        if (field != null) Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(32.dp).padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val v = field.value()
            Text(field.label.removeSuffix(" *") + ": ", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 200.dp))
            Text(typingLine(v.text, v.selection.end), fontSize = 16.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            actions()
        } else Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (onBack != null) 4.dp else 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Nazad", "Back", "Atrás", "Indietro", "Retour")) }
            Text(title, style = if (onBack == null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp), modifier = Modifier.weight(1f), maxLines = 1)
            actions()
        }
        val m = Modifier.fillMaxSize().imePadding()
        CompositionLocalProvider(LocalTyping provides typing) {
            Column(if (scroll) m.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp) else m.padding(horizontal = 16.dp)) {
                content()
                if (scroll) Spacer(Modifier.height(96.dp))
            }
        }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(18.dp)).let { if (onClick != null) it.clickable(onClick = onClick) else it },
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) { Column(Modifier.padding(14.dp), content = content) }
}

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), letterSpacing = 0.8.sp)
        if (action != null && onAction != null) Text(action, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

@Composable
fun Empty(text: String, hint: String? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🐾", fontSize = 42.sp)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
        if (hint != null) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, start = 24.dp, end = 24.dp))
    }
}

@Composable
fun Pill(text: String, color: Color = MaterialTheme.colorScheme.secondaryContainer, textColor: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = textColor,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 10.dp, vertical = 3.dp))
}

@Composable
fun Avatar(animal: Animal?, size: Dp = 56.dp) {
    val photo = animal?.photos?.firstOrNull()
    Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        if (photo != null) AsyncImage(MediaFiles.photo(photo), animal.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(animal?.species?.emoji ?: "🐾", fontSize = (size.value * 0.45f).sp)
    }
}

@Composable
fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, singleLine: Boolean = true, number: Boolean = false, minLines: Int = 1) {
    // the cursor position is kept here (as OutlinedTextField does for a String), for the typing line
    var state by remember { mutableStateOf(TextFieldValue(value)) }
    val shown = state.copy(text = value)
    SideEffect { if (shown.selection != state.selection || shown.composition != state.composition) state = shown }
    var lastText by remember(value) { mutableStateOf(value) }
    val typing = LocalTyping.current
    val current by rememberUpdatedState(shown)
    val me = remember(label) { Typing(label) { current } }
    DisposableEffect(me) { onDispose { if (typing?.value === me) typing.value = null } }
    OutlinedTextField(
        shown,
        {
            state = it
            val changed = lastText != it.text
            lastText = it.text
            if (changed) onChange(it.text)
        },
        modifier.fillMaxWidth().padding(vertical = 4.dp).onFocusChanged {
            if (it.isFocused) typing?.value = me else if (typing?.value === me) typing.value = null
        },
        label = { Text(label) }, singleLine = singleLine, minLines = minLines,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
        shape = RoundedCornerShape(14.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceChips(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        options.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) }) }
    }
}

@Composable
fun Label(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
}

/** A field that opens a date picker. [day] is an epoch day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, day: Long?, onChange: (Long?) -> Unit, clearable: Boolean = true) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerRow(label, day?.let { Dates.fmtDay(it) } ?: tr("Nije izabrano", "Not set", "Sin fecha", "Nessuna data", "Aucune date"), Icons.Filled.CalendarMonth, { open = true },
        if (clearable && day != null) ({ onChange(null) }) else null)
    if (open) {
        val st = rememberDatePickerState(initialSelectedDateMillis = (day ?: Dates.today()) * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton({ st.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()) }; open = false }) { Text(tr("U redu", "OK", "Aceptar", "OK", "OK")) } },
            dismissButton = { TextButton({ open = false }) { Text(tr("Otkaži", "Cancel", "Cancelar", "Annulla", "Annuler")) } },
        ) { DatePicker(st) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(label: String, minutes: Int, onChange: (Int) -> Unit, onRemove: (() -> Unit)? = null) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerRow(label, Dates.fmtTime(minutes), Icons.Filled.Schedule, { open = true }, onRemove)
    if (open) {
        val st = rememberTimePickerState(minutes / 60, minutes % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton({ onChange(st.hour * 60 + st.minute); open = false }) { Text(tr("U redu", "OK", "Aceptar", "OK", "OK")) } },
            dismissButton = { TextButton({ open = false }) { Text(tr("Otkaži", "Cancel", "Cancelar", "Annulla", "Annuler")) } },
            text = { TimePicker(st) },
        )
    }
}

@Composable
private fun PickerRow(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, onClear: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 16.sp)
        }
        if (onClear != null) IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Close, tr("Obriši", "Delete", "Eliminar", "Elimina", "Supprimer"), Modifier.size(18.dp)) }
    }
}

@Composable
fun Confirm(title: String, text: String, confirm: String = tr("Obriši", "Delete", "Eliminar", "Elimina", "Supprimer"), onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton({ onConfirm(); onDismiss() }) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Otkaži", "Cancel", "Cancelar", "Annulla", "Annuler")) } },
    )
}

@Composable
fun InfoRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.weight(0.42f))
        Text(value, fontSize = 14.sp, modifier = Modifier.weight(0.58f))
    }
}

fun String.toDoubleOrNullLoose(): Double? = trim().replace(',', '.').toDoubleOrNull()
fun Double.fmt(): String = if (this % 1.0 == 0.0) toInt().toString() else "%.2f".format(L.locale, this).trimEnd('0').trimEnd('.', ',')
