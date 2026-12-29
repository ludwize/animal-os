package com.ludwize.animalcare.ui

import com.ludwize.animalcare.data.JsonFmt
import com.ludwize.animalcare.data.newId
import com.ludwize.animalcare.data.tr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.serializer

enum class Tab(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    ANIMALS("Životinje", "Animals", "Animales", "Animali", "Animaux"), REMINDERS("Podsetnici", "Reminders", "Recordatorios", "Promemoria", "Rappels"), CASES("Slučajevi", "Cases", "Casos", "Casi", "Dossiers"), SETTINGS("Podešavanja", "Settings", "Ajustes", "Impostazioni", "Paramètres");
    val label: String get() = com.ludwize.animalcare.data.tr(sr, en, es, it, fr)
}

@Serializable
sealed class Route {
    @Serializable data class AnimalDetail(val id: String) : Route()
    @Serializable data class AnimalEdit(val id: String?) : Route()
    @Serializable data class HealthEdit(val animalId: String, val id: String?) : Route()
    @Serializable data class TreatmentEdit(val animalId: String, val id: String?) : Route()
    @Serializable data class ReminderEdit(val animalId: String?, val id: String?) : Route()
    @Serializable data class CaseDetail(val id: String) : Route()
    @Serializable data class CaseEdit(val animalId: String, val id: String?) : Route()
    @Serializable data class Photo(val file: String) : Route()
}

/**
 * Tab + back stack. It is written into the activity's saved state, so the open screen comes back after the
 * activity is recreated (rotation, theme or font change, process killed in the background).
 * What is typed on a screen is kept under the screen's [Entry.key] (SaveableStateHolder + rememberSaveable).
 */
class Navigator {
    @Serializable class Entry(val route: Route, val key: String = newId())

    @Serializable private class Saved(val tab: String, val stack: List<Entry>)

    val stack = mutableStateListOf<Entry>()
    val tab = mutableStateOf(Tab.ANIMALS)
    val top: Route? get() = stack.lastOrNull()?.route

    /** Called with the key of a screen that is gone for good, so its saved input can be thrown away. */
    var onDrop: (String) -> Unit = {}

    fun go(r: Route) { stack.add(Entry(r)) }
    fun back(): Boolean = if (stack.isNotEmpty()) { onDrop(stack.removeAt(stack.lastIndex).key); true } else false
    fun tab(t: Tab) {
        stack.forEach { onDrop(it.key) }
        stack.clear()
        if (tab.value != t) onDrop(tabKey(tab.value))
        tab.value = t
    }
    /** replace the top route (e.g. after creating something, open its detail instead of the form) */
    fun replace(r: Route) {
        if (stack.isEmpty()) { stack.add(Entry(r)); return }
        onDrop(stack[stack.lastIndex].key)
        stack[stack.lastIndex] = Entry(r)
    }

    /** key of what is on screen now: the top of the stack, or the tab itself */
    fun screenKey(): String = stack.lastOrNull()?.key ?: tabKey(tab.value)
    private fun tabKey(t: Tab) = "tab-${t.name}"

    fun save(): String = JsonFmt.encodeToString(Saved(tab.value.name, stack.toList()))

    fun restore(saved: String) {
        val s = runCatching { JsonFmt.decodeFromString<Saved>(saved) }.getOrNull() ?: return
        tab.value = Tab.entries.firstOrNull { it.name == s.tab } ?: Tab.ANIMALS
        stack.clear()
        stack.addAll(s.stack)
    }
}

val LocalNav = staticCompositionLocalOf { Navigator() }

/** Stores a value in saved state as JSON (for the data classes a form edits). */
inline fun <reified T> jsonSaver(): Saver<T, String> = Saver(
    save = { JsonFmt.encodeToString(serializer<T>(), it) },
    restore = { JsonFmt.decodeFromString(serializer<T>(), it) },
)

/** A form field or draft: survives other screens being pushed on top, rotation and the activity being recreated. */
@Composable
inline fun <reified T> rememberKept(noinline init: () -> T): MutableState<T> =
    rememberSaveable(stateSaver = jsonSaver<T>()) { mutableStateOf(init()) }
