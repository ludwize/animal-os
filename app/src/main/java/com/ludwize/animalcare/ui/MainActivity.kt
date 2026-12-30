package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.DisposableEffect
import com.ludwize.animalcare.data.AppMode
import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.ludwize.animalcare.data.Prefs
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    private val nav = Navigator()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(EXTRA_DEMO, false) == true && Demo.isEmulator()) Demo.seedIfEmpty()
        // A recreated activity gets its screen back; the intent that first opened it must not override that.
        val saved = savedInstanceState?.getString(STATE_NAV)
        if (saved != null) nav.restore(saved) else handleIntent(intent)
        setContent {
            val theme by Prefs.theme.collectAsState()
            AppTheme(theme) {
                CompositionLocalProvider(LocalNav provides nav) {
                    // also covers text fields that are not ours, e.g. typing a date in the date picker
                    ShortScreenKeyboard { Root(nav) }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_NAV, nav.save())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // reminders may have been completed from a notification while we were in background
        com.ludwize.animalcare.remind.Scheduler.reschedule(this)
    }

    private fun handleIntent(i: Intent?) {
        when (i?.getStringExtra(EXTRA_TAB)) {
            "reminders" -> nav.tab(Tab.REMINDERS)
            "cases" -> if (Prefs.mode.value == AppMode.SHELTER) nav.tab(Tab.CASES)
        }
    }

    companion object {
        const val EXTRA_TAB = "tab"
        const val EXTRA_DEMO = "demo"
        private const val STATE_NAV = "nav"
    }
}

@Composable
private fun Root(nav: Navigator) {
    val screens = rememberSaveableStateHolder()
    DisposableEffect(screens) {
        nav.onDrop = screens::removeState
        onDispose { nav.onDrop = {} }
    }
    // Existing installs that already have animals skip the intro (they set things up before it existed).
    var intro by remember { mutableStateOf(!Prefs.introDone && Store.db.value.animals.isEmpty()) }
    if (!intro && !Prefs.introDone) Prefs.introDone = true
    if (intro) {
        IntroScreen { Prefs.introDone = true; Prefs.onboarded = true; intro = false }
        return
    }
    LaunchedEffect(Unit) { com.ludwize.animalcare.update.SelfUpdate.checkOnStart() }
    BackHandler(enabled = nav.stack.isNotEmpty() || nav.tab.value != Tab.ANIMALS) {
        if (!nav.back()) nav.tab(Tab.ANIMALS)
    }
    val db by Store.db.collectAsState()
    val overdue = remember(db) {
        val now = System.currentTimeMillis()
        db.reminders.count { !it.done && it.at <= now }
    }
    val entry = nav.stack.lastOrNull()
    val top = entry?.route
    val mode by Prefs.mode.collectAsState()
    val tabs = Tab.entries.filter { it != Tab.CASES || mode == AppMode.SHELTER }
    LaunchedEffect(mode) { if (nav.tab.value !in tabs) nav.tab(Tab.ANIMALS) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (top == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = nav.tab.value == t,
                        onClick = { nav.tab(t) },
                        icon = {
                            val icon = when (t) {
                                Tab.ANIMALS -> Icons.Filled.Pets
                                Tab.REMINDERS -> Icons.Filled.Alarm
                                Tab.CASES -> Icons.Filled.FolderOpen
                                Tab.SETTINGS -> Icons.Filled.Settings
                            }
                            if (t == Tab.REMINDERS && overdue > 0) BadgedBox(badge = { Badge { Text("$overdue") } }) { Icon(icon, t.label) }
                            else Icon(icon, t.label)
                        },
                        label = { Text(t.label, maxLines = 1, softWrap = false, fontSize = 11.sp) },
                    )
                }
            }
        },
    ) { pad ->
        val p = if (top == null) pad else PaddingValues()
        Box(Modifier.fillMaxSize()) { screens.SaveableStateProvider(nav.screenKey()) {
            when (top) {
                null -> when (nav.tab.value) {
                    Tab.ANIMALS -> AnimalsScreen(p)
                    Tab.REMINDERS -> RemindersScreen(p)
                    Tab.CASES -> CasesScreen(p)
                    Tab.SETTINGS -> SettingsScreen(p)
                }
                is Route.AnimalDetail -> AnimalDetailScreen(top.id, p)
                is Route.AnimalEdit -> AnimalEditScreen(top.id, p)
                is Route.HealthEdit -> HealthEditScreen(top.animalId, top.id, p)
                is Route.TreatmentEdit -> TreatmentEditScreen(top.animalId, top.id, p)
                is Route.ReminderEdit -> ReminderEditScreen(top.animalId, top.id, p)
                is Route.CaseDetail -> CaseDetailScreen(top.id, p)
                is Route.CaseEdit -> CaseEditScreen(top.animalId, top.id, p)
                is Route.Photo -> PhotoScreen(top.file)
            }
        } }
    }
}
