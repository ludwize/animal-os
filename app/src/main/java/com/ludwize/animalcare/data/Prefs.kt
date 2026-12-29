package com.ludwize.animalcare.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow

enum class ThemeMode(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    DARK("Tamna", "Dark", "Oscuro", "Scuro", "Sombre"), LIGHT("Svetla", "Light", "Claro", "Chiaro", "Clair"), SYSTEM("Kao sistem", "System", "Sistema", "Sistema", "Système");
    val label: String get() = tr(sr, en, es, it, fr)
}

/** OWNER hides shelter parts (cases tab, care statuses); SHELTER shows everything. Same data either way. */
enum class AppMode(private val sr: String, private val en: String, private val es: String, private val it: String, private val fr: String) {
    OWNER("Vlasnik (moje životinje)", "Owner (my pets)", "Propietario (mis mascotas)", "Proprietario (i miei animali)", "Propriétaire (mes animaux)"), SHELTER("Azil ili centar", "Shelter or rescue centre", "Refugio o centro de rescate", "Rifugio o centro di recupero", "Refuge ou centre de sauvetage");
    val label: String get() = tr(sr, en, es, it, fr)
}

object Prefs {
    private lateinit var sp: SharedPreferences
    val theme = MutableStateFlow(ThemeMode.DARK)
    val mode = MutableStateFlow(AppMode.OWNER)

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        theme.value = runCatching { ThemeMode.valueOf(sp.getString("theme", "DARK")!!) }.getOrDefault(ThemeMode.DARK)
    }

    /** Call after Store.init: with no saved choice, an install that already uses shelter parts starts as SHELTER. */
    fun resolveMode(db: Db) {
        val saved = sp.getString("mode", null)?.let { runCatching { AppMode.valueOf(it) }.getOrNull() }
        mode.value = saved ?: if (db.cases.isNotEmpty() || db.animals.any { it.status in shelterStatuses }) AppMode.SHELTER else AppMode.OWNER
    }
    fun setMode(m: AppMode) { mode.value = m; sp.edit().putString("mode", m.name).apply() }
    val shelterStatuses = setOf(AnimalStatus.IN_CARE, AnimalStatus.FOSTER, AnimalStatus.FOR_ADOPTION)

    fun setTheme(t: ThemeMode) { theme.value = t; sp.edit().putString("theme", t.name).apply() }

    var backupUri: String?
        get() = sp.getString("backupUri", null)
        set(v) = sp.edit().putString("backupUri", v).apply()
    var backupName: String?
        get() = sp.getString("backupName", null)
        set(v) = sp.edit().putString("backupName", v).apply()
    var autoBackup: Boolean
        get() = sp.getBoolean("autoBackup", true)
        set(v) = sp.edit().putBoolean("autoBackup", v).apply()
    var lastBackupAt: Long
        get() = sp.getLong("lastBackupAt", 0)
        set(v) = sp.edit().putLong("lastBackupAt", v).apply()
    var lastBackupError: String?
        get() = sp.getString("lastBackupError", null)
        set(v) = sp.edit().putString("lastBackupError", v).apply()
    /** data.json was unreadable with no previous version: hold automatic backup until restore or a manual backup */
    var dataProblem: Boolean
        get() = sp.getBoolean("dataProblem", false)
        set(v) = sp.edit().putBoolean("dataProblem", v).apply()
    var lastChangeAt: Long
        get() = sp.getLong("lastChangeAt", 0)
        set(v) = sp.edit().putLong("lastChangeAt", v).apply()
    var skippedBuild: Int
        get() = sp.getInt("skippedBuild", 0)
        set(v) = sp.edit().putInt("skippedBuild", v).apply()
    var lang: AppLang
        get() = runCatching { AppLang.valueOf(sp.getString("lang", "SYSTEM")!!) }.getOrDefault(AppLang.SYSTEM)
        set(v) = sp.edit().putString("lang", v.name).apply()
    /** ISO code like RSD / EUR, or null for automatic */
    var currency: String?
        get() = sp.getString("currency", null)
        set(v) = sp.edit().putString("currency", v).apply()
    /** first-run intro page was shown (or skipped) */
    var introDone: Boolean
        get() = sp.getBoolean("introDone", false)
        set(v) = sp.edit().putBoolean("introDone", v).apply()
    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()
}
