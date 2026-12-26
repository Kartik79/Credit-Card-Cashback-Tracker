package com.kartik.cashback.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val HEADER = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

fun LocalDate.pretty(): String = format(DAY)
fun LocalDate.short(): String = format(SHORT)
fun LocalDate.header(): String = format(HEADER)

/** Indian digit grouping: 11452400 paise -> "₹1,14,524.00". */
fun rupees(paise: Long, decimals: Boolean = true): String {
    val neg = paise < 0
    val abs = Math.abs(paise)
    val whole = (abs / 100).toString()
    val grouped = if (whole.length <= 3) whole else {
        val head = whole.dropLast(3)
        head.reversed().chunked(2).joinToString(",").reversed() + "," + whole.takeLast(3)
    }
    val frac = if (decimals) "." + (abs % 100).toString().padStart(2, '0') else ""
    return (if (neg) "-" else "") + "₹" + grouped + frac
}
