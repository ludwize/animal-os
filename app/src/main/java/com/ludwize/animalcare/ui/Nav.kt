package com.ludwize.animalcare.ui

import com.ludwize.animalcare.data.tr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

enum class Tab(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    ANIMALS("Životinje", "Animals", "Animales", "Animali", "Animaux"), REMINDERS("Podsetnici", "Reminders", "Recordatorios", "Promemoria", "Rappels"), CASES("Slučajevi", "Cases", "Casos", "Casi", "Dossiers"), SETTINGS("Podešavanja", "Settings", "Ajustes", "Impostazioni", "Paramètres");
    val label: String get() = com.ludwize.animalcare.data.tr(sr, en, es, it, fr)
}

sealed class Route {
    data class AnimalDetail(val id: String) : Route()
    data class AnimalEdit(val id: String?) : Route()
    data class HealthEdit(val animalId: String, val id: String?) : Route()
    data class TreatmentEdit(val animalId: String, val id: String?) : Route()
    data class ReminderEdit(val animalId: String?, val id: String?) : Route()
    data class CaseDetail(val id: String) : Route()
    data class CaseEdit(val animalId: String, val id: String?) : Route()
    data class Photo(val file: String) : Route()
}

/** Tab + back stack. Each stack entry has a state bag so a form keeps its draft while a screen is pushed on top of it. */
class Navigator {
    class Entry(val route: Route) { val bag = HashMap<String, MutableState<*>>() }

    val stack = mutableStateListOf<Entry>()
    val tab = mutableStateOf(Tab.ANIMALS)
    val top: Route? get() = stack.lastOrNull()?.route

    fun go(r: Route) { stack.add(Entry(r)) }
    fun back(): Boolean = if (stack.isNotEmpty()) { stack.removeAt(stack.lastIndex); true } else false
    fun tab(t: Tab) { stack.clear(); tab.value = t }
    /** replace the top route (e.g. after creating something, open its detail instead of the form) */
    fun replace(r: Route) { if (stack.isNotEmpty()) stack[stack.lastIndex] = Entry(r) else stack.add(Entry(r)) }
}

val LocalNav = staticCompositionLocalOf { Navigator() }
val LocalEntry = compositionLocalOf<Navigator.Entry?> { null }

/** Like remember { mutableStateOf(init()) }, but survives other screens being pushed on top of this one. */
@Suppress("UNCHECKED_CAST")
@Composable
fun <T> rememberKept(key: String, init: () -> T): MutableState<T> {
    val entry = LocalEntry.current
    return remember(entry, key) {
        if (entry == null) mutableStateOf(init())
        else entry.bag.getOrPut(key) { mutableStateOf(init()) } as MutableState<T>
    }
}
