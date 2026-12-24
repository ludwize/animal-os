package com.ludwize.animalcare.data

import java.util.Currency
import java.util.Locale

/**
 * Five UI languages: Serbian (Latin), English, Spanish, Italian, French. Strings live next to each
 * other in the code as tr("srpski", "English", "español", "italiano", "français"); tr has no shorter
 * form, so a missing translation is a compile error and templates stay readable.
 * SYSTEM picks the phone's language when it is one of these (sr / hr / bs / sh / cnr count as Serbian),
 * otherwise English.
 */
enum class AppLang(val tag: String?, val nativeName: String) {
    SYSTEM(null, ""), SR("sr-Latn", "Srpski"), EN("en", "English"), ES("es", "Español"), IT("it", "Italiano"), FR("fr", "Français");
}

object L {
    private val serbianLike = setOf("sr", "hr", "bs", "sh", "cnr")
    /** The language the UI is shown in right now (never SYSTEM). */
    val current: AppLang
        get() = when (val p = Prefs.lang) {
            AppLang.SYSTEM -> fromSystem()
            else -> p
        }
    val isSr: Boolean get() = current == AppLang.SR

    fun fromSystem(): AppLang = when (Locale.getDefault().language) {
        in serbianLike -> AppLang.SR
        "es" -> AppLang.ES
        "it" -> AppLang.IT
        "fr" -> AppLang.FR
        else -> AppLang.EN
    }

    /** Locale for dates and numbers: the UI language, with the phone's region when the languages match. */
    val locale: Locale
        get() {
            val sys = Locale.getDefault()
            return when (val c = current) {
                AppLang.SR -> Locale.forLanguageTag("sr-Latn-RS")
                else -> if (sys.language == c.tag) sys else Locale.forLanguageTag(c.tag!!)
            }
        }
}

fun tr(sr: String, en: String, es: String, it: String, fr: String): String = when (L.current) {
    AppLang.SR -> sr; AppLang.ES -> es; AppLang.IT -> it; AppLang.FR -> fr; else -> en
}

/** Word forms by count. Serbian has one / few / many; English, Spanish and Italian one / other; French counts 0 and 1 as one. */
class Plural(
    val srOne: String, val srFew: String, val srMany: String,
    val enOne: String, val enMany: String,
    val esOne: String, val esMany: String,
    val itOne: String, val itMany: String,
    val frOne: String, val frMany: String,
) {
    fun of(n: Int): String = when (L.current) {
        AppLang.SR -> {
            val m10 = n % 10; val m100 = n % 100
            when { m10 == 1 && m100 != 11 -> srOne; m10 in 2..4 && m100 !in 12..14 -> srFew; else -> srMany }
        }
        AppLang.ES -> if (n == 1) esOne else esMany
        AppLang.IT -> if (n == 1) itOne else itMany
        AppLang.FR -> if (n == 0 || n == 1) frOne else frMany
        else -> if (n == 1) enOne else enMany
    }
}

object Words {
    val reminder = Plural("podsetnik", "podsetnika", "podsetnika", "reminder", "reminders", "recordatorio", "recordatorios", "promemoria", "promemoria", "rappel", "rappels")
    val overdue = Plural("kasni", "kasne", "kasni", "overdue", "overdue", "atrasado", "atrasados", "in ritardo", "in ritardo", "en retard", "en retard")
    val day = Plural("dan", "dana", "dana", "day", "days", "día", "días", "giorno", "giorni", "jour", "jours")
    val month = Plural("mesec", "meseca", "meseci", "month", "months", "mes", "meses", "mese", "mesi", "mois", "mois")
    val year = Plural("godina", "godine", "godina", "year", "years", "año", "años", "anno", "anni", "an", "ans")
}

/** Currency shown next to costs. null in Prefs = automatic (din for Serbian, else the phone's region). */
object Money {
    val choices = listOf("RSD", "EUR", "USD", "GBP", "CHF", "BAM")
    fun symbolOf(code: String): String = when (code) {
        "RSD" -> "din"; "EUR" -> "€"; "USD" -> "$"; "GBP" -> "£"; "BAM" -> "KM"; else -> code
    }
    fun autoCode(): String =
        if (L.isSr) "RSD" else runCatching { Currency.getInstance(Locale.getDefault()).currencyCode }.getOrNull() ?: "EUR"
    val code: String get() = Prefs.currency ?: autoCode()
    val symbol: String get() = symbolOf(code)
}
