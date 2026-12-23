package com.ludwize.animalcare.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow

enum class ThemeMode(private val sr: String, private val en: String) {
    DARK("Tamna", "Dark"), LIGHT("Svetla", "Light"), SYSTEM("Kao sistem", "System");
    val label: String get() = tr(sr, en)
}

object Prefs {
    private lateinit var sp: SharedPreferences
    val theme = MutableStateFlow(ThemeMode.DARK)

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        theme.value = runCatching { ThemeMode.valueOf(sp.getString("theme", "DARK")!!) }.getOrDefault(ThemeMode.DARK)
    }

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
