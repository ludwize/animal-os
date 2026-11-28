package com.ludwize.animalcare.update

import kotlinx.coroutines.flow.MutableStateFlow

/** Result of the update check done once per app start (shown as a banner + in Settings). */
object UpdateState {
    val available = MutableStateFlow<Release?>(null)
    @Volatile var checked = false

    suspend fun check(force: Boolean = false): Release? {
        if (checked && !force) return available.value
        checked = true
        val r = Updater.latest()
        available.value = r?.takeIf { Updater.isNewer(it) }
        return r
    }
}
