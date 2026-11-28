package com.ludwize.animalcare.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

enum class Tab(val label: String) { ANIMALS("Životinje"), REMINDERS("Podsetnici"), CASES("Slučajevi"), SETTINGS("Podešavanja") }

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

class Navigator {
    val stack = mutableStateListOf<Route>()
    val tab = mutableStateOf(Tab.ANIMALS)
    fun go(r: Route) { stack.add(r) }
    fun back(): Boolean = if (stack.isNotEmpty()) { stack.removeAt(stack.lastIndex); true } else false
    fun tab(t: Tab) { stack.clear(); tab.value = t }
    /** replace the top route (e.g. after creating something, open its detail instead of the form) */
    fun replace(r: Route) { if (stack.isNotEmpty()) stack[stack.lastIndex] = r else stack.add(r) }
}

val LocalNav = staticCompositionLocalOf { Navigator() }
