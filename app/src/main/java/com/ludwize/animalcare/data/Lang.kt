package com.ludwize.animalcare.data

import java.util.Currency
import java.util.Locale

/**
 * Two UI languages: Serbian (Latin) and English. Strings live next to each other in the code as
 * tr("srpski", "English"), so a missing translation can't happen and templates stay readable.
 * SYSTEM picks Serbian for sr / hr / bs / sh / cnr phones and English for everything else.
 */
enum class AppLang { SYSTEM, SR, EN }

object L {
    private val serbianLike = setOf("sr", "hr", "bs", "sh", "cnr")
    val isSr: Boolean
        get() = when (Prefs.lang) {
            AppLang.SR -> true
            AppLang.EN -> false
            AppLang.SYSTEM -> Locale.getDefault().language in serbianLike
        }
}

fun tr(sr: String, en: String): String = if (L.isSr) sr else en

/** Serbian has one / few / many; English one / other. */
fun plural(n: Int, one: String, few: String, many: String, enOne: String, enMany: String): String {
    if (!L.isSr) return if (n == 1) enOne else enMany
    val m10 = n % 10; val m100 = n % 100
    return when { m10 == 1 && m100 != 11 -> one; m10 in 2..4 && m100 !in 12..14 -> few; else -> many }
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
