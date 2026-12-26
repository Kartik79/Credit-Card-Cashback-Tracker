package com.kartik.cashback.domain.parser

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.Month

object AmountParser {
    /** "1,250.00" or "175451.55" -> paise. Uses BigDecimal, never floating point. */
    fun toPaise(text: String): Long? {
        val cleaned = text.replace(",", "").trim()
        val value = cleaned.toBigDecimalOrNull() ?: return null
        return value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
    }

    private val INR_TOKENS = setOf("INR", "NR", "RS", "RS.", "₹")

    /** Rupee prefixes (including the "NR" seen in real ICICI SMS) map to INR. */
    fun normalizeCurrency(token: String): String {
        val up = token.trim().uppercase()
        return if (up in INR_TOKENS) "INR" else up
    }
}

object DateParser {
    private val DATE = Regex("""(\d{1,2})[-/ ]([A-Za-z]{3}|\d{1,2})[-/ ](\d{4}|\d{2})""")

    private val MONTHS: Map<String, Month> =
        Month.entries.associateBy { it.name.take(3) }

    /** Accepts dd-MM-yy, dd/MM/yy, dd-MMM-yy, dd-MMM-yyyy, dd/MM/yyyy. Two-digit years are 20xx. */
    fun parse(text: String): LocalDate? {
        val m = DATE.find(text.trim()) ?: return null
        val (d, mo, y) = m.destructured
        val month = mo.toIntOrNull()?.let { runCatching { Month.of(it) }.getOrNull() }
            ?: MONTHS[mo.uppercase()]
            ?: return null
        val year = if (y.length == 2) 2000 + y.toInt() else y.toInt()
        return runCatching { LocalDate.of(year, month, d.toInt()) }.getOrNull()
    }
}

/** Matches sender IDs such as AX-ICICI-S, JM-HSBC-S, AX-HSBCIN, JD-ICICIB. */
class SenderAllowlist(patterns: List<String> = DEFAULT_PATTERNS) {
    private val regexes = patterns.map { Regex(it, RegexOption.IGNORE_CASE) }

    fun matches(sender: String): Boolean {
        val core = sender.trim().replace(Regex("""^[A-Za-z0-9]{2}-"""), "")
        return regexes.any { it.containsMatchIn(core) }
    }

    companion object {
        val DEFAULT_PATTERNS = listOf("HSBC", "ICICI")
    }
}
