package com.ludwize.animalcare.update

import android.content.Context
import androidx.compose.runtime.Composable

/**
 * "play" flavor: no self-update. Google Play delivers updates, and the app makes no
 * network calls at all (no INTERNET permission in this flavor).
 */
object SelfUpdate {
    const val ENABLED = false

    @Suppress("UNUSED_PARAMETER")
    fun init(context: Context) {}

    suspend fun checkOnStart() {}

    @Suppress("UNUSED_PARAMETER")
    @Composable
    fun Banner(onClick: () -> Unit) {}

    @Composable
    fun SettingsCard() {}
}
