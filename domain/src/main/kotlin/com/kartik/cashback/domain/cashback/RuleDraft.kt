package com.kartik.cashback.domain.cashback

import com.kartik.cashback.domain.parser.AmountParser
import java.math.BigDecimal

/** Text-based, editable copy of a [RuleSet] for form UIs. Pure Kotlin so it can be unit tested. */
data class RuleDraft(
    val id: String,
    val priority: String,
    val enabled: Boolean,
    val ratePercent: String,
    val capRupees: String,
    val capGroup: String,
    val categories: Set<String>,
    /** Comma separated. */
    val merchants: String,
    val international: Boolean?,
    /** Not editable in the form (SMS does not reveal the channel yet) but kept so edits do not drop it. */
    val channels: List<String> = emptyList(),
)

data class RuleSetDraft(
    val schemaVersion: Int,
    val cardName: String,
    val currency: String,
    val capPeriod: CapPeriod,
    val rounding: RoundingMode,
    val overallCapRupees: String,
    val minCycleSpendRupees: String,
    val excludedCategories: Set<String>,
    val minTxnRupees: String,
    val rules: List<RuleDraft>,
)

sealed interface DraftResult {
    data class Valid(val ruleSet: RuleSet) : DraftResult
    data class Invalid(val errors: List<String>) : DraftResult
}

object RuleDrafts {

    fun fromRuleSet(rs: RuleSet) = RuleSetDraft(
        schemaVersion = rs.schemaVersion,
        cardName = rs.cardName,
        currency = rs.currency,
        capPeriod = rs.capPeriod,
        rounding = rs.rounding,
        overallCapRupees = rs.overallCapPerCyclePaise?.let(::rupeesText).orEmpty(),
        minCycleSpendRupees = if (rs.minCycleSpendPaise == 0L) "" else rupeesText(rs.minCycleSpendPaise),
        excludedCategories = rs.exclusions.categories.toSet(),
        minTxnRupees = if (rs.exclusions.minTxnAmountPaise == 0L) "" else rupeesText(rs.exclusions.minTxnAmountPaise),
        rules = rs.rules.sortedBy { it.priority }.map { r ->
            val cap = r.capPerCyclePaise ?: r.capGroup?.let { rs.capGroups[it] }
            RuleDraft(
                id = r.id,
                priority = r.priority.toString(),
                enabled = r.enabled,
                ratePercent = percentText(r.rateBps),
                capRupees = cap?.let(::rupeesText).orEmpty(),
                capGroup = r.capGroup.orEmpty(),
                categories = r.match.categories.toSet(),
                merchants = r.match.merchants.joinToString(", "),
                international = r.match.international,
                channels = r.match.channels,
            )
        },
    )

    fun toRuleSet(d: RuleSetDraft): DraftResult {
        val errors = mutableListOf<String>()

        fun paise(text: String, label: String): Long? {
            if (text.isBlank()) return null
            val v = AmountParser.toPaise(text)
            if (v == null || v < 0) errors += "$label must be a number of rupees"
            return v
        }

        val overall = paise(d.overallCapRupees, "Overall cap")
        val minSpend = paise(d.minCycleSpendRupees, "Minimum cycle spend") ?: 0L
        val minTxn = paise(d.minTxnRupees, "Minimum transaction amount") ?: 0L

        if (d.rules.isEmpty()) errors += "Add at least one rule"
        val ids = d.rules.map { it.id.trim() }
        if (ids.any { it.isEmpty() }) errors += "Every rule needs an id"
        if (ids.size != ids.toSet().size) errors += "Rule ids must be unique"

        // Cap per group key. The first rule in a group that sets a cap defines it.
        val groupCaps = linkedMapOf<String, Long>()
        val rules = d.rules.map { r ->
            val label = "Rule '${r.id}'"
            val priority = r.priority.trim().toIntOrNull()
            if (priority == null) errors += "$label: priority must be a whole number"
            val bps = bpsFrom(r.ratePercent)
            if (bps == null) errors += "$label: rate must be between 0 and 100 with at most 2 decimals"
            val cap = paise(r.capRupees, "$label cap")
            val group = r.capGroup.trim().ifEmpty { null }
            if (group != null && cap != null) groupCaps.putIfAbsent(group, cap)
            if (r.categories.isEmpty() && r.merchants.isBlank()) {
                // Allowed (matches everything) but almost always a mistake.
                errors += "$label: pick at least one category or merchant, or choose '*' for everything"
            }
            Rule(
                id = r.id.trim(),
                priority = priority ?: 0,
                match = Match(
                    categories = r.categories.sorted(),
                    merchants = r.merchants.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() },
                    channels = r.channels,
                    international = r.international,
                ),
                rateBps = bps ?: 0,
                capPerCyclePaise = if (group == null) cap else null,
                capGroup = group,
                enabled = r.enabled,
            )
        }
        if (errors.isNotEmpty()) return DraftResult.Invalid(errors)
        return DraftResult.Valid(
            RuleSet(
                schemaVersion = d.schemaVersion,
                cardName = d.cardName,
                currency = d.currency,
                capPeriod = d.capPeriod,
                rules = rules,
                capGroups = groupCaps,
                exclusions = Exclusions(d.excludedCategories.sorted(), minTxn),
                overallCapPerCyclePaise = overall,
                minCycleSpendPaise = minSpend,
                rounding = d.rounding,
            ),
        )
    }

    private fun bpsFrom(text: String): Int? {
        val v = text.trim().toBigDecimalOrNull() ?: return null
        val bps = v.multiply(BigDecimal(100)).stripTrailingZeros()
        if (bps.scale() > 0) return null
        val i = bps.toBigIntegerExact()
        return if (i.signum() < 0 || i > BigDecimal(10_000).toBigInteger()) null else i.toInt()
    }

    private fun percentText(bps: Int): String =
        BigDecimal(bps).movePointLeft(2).stripTrailingZeros().toPlainString()

    private fun rupeesText(paise: Long): String =
        BigDecimal(paise).movePointLeft(2).stripTrailingZeros().toPlainString()
}
