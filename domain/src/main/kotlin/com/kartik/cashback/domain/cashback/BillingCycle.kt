package com.kartik.cashback.domain.cashback

import java.time.LocalDate
import java.time.YearMonth

data class CyclePeriod(val start: LocalDate, val end: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)
}

object BillingCycle {

    private fun closeDate(month: YearMonth, statementDay: Int): LocalDate =
        month.atDay(minOf(statementDay, month.lengthOfMonth()))

    /**
     * Statement day d: cycle runs from day d+1 of the previous month through day d of this month.
     * Months shorter than d clamp to their last day.
     */
    fun cycleFor(date: LocalDate, statementDay: Int): CyclePeriod {
        require(statementDay in 1..31) { "statementDay must be 1..31" }
        val month = YearMonth.from(date)
        val closeThisMonth = closeDate(month, statementDay)
        val endMonth = if (date.isAfter(closeThisMonth)) month.plusMonths(1) else month
        val end = closeDate(endMonth, statementDay)
        val start = closeDate(endMonth.minusMonths(1), statementDay).plusDays(1)
        return CyclePeriod(start, end)
    }

    fun calendarMonth(date: LocalDate): CyclePeriod {
        val m = YearMonth.from(date)
        return CyclePeriod(m.atDay(1), m.atEndOfMonth())
    }

    fun windowFor(date: LocalDate, statementDay: Int, period: CapPeriod): CyclePeriod =
        when (period) {
            CapPeriod.CYCLE -> cycleFor(date, statementDay)
            CapPeriod.CALENDAR_MONTH -> calendarMonth(date)
        }

    /** The cycle before [cycle]. */
    fun previous(cycle: CyclePeriod, statementDay: Int, period: CapPeriod): CyclePeriod =
        windowFor(cycle.start.minusDays(1), statementDay, period)

    fun next(cycle: CyclePeriod, statementDay: Int, period: CapPeriod): CyclePeriod =
        windowFor(cycle.end.plusDays(1), statementDay, period)
}
