package com.kartik.cashback.domain.cashback

import com.kartik.cashback.domain.model.Channel
import com.kartik.cashback.domain.model.TxnType
import java.time.LocalDate

data class EngineTxn(
    val id: Long,
    val date: LocalDate,
    val amountPaise: Long,
    val type: TxnType,
    val merchantNorm: String,
    val category: String,
    val channel: Channel? = null,
    val international: Boolean = false,
    val excluded: Boolean = false,
)

data class TxnLine(
    val txnId: Long,
    val ruleId: String?,
    /** Cashback before caps, in paise (floored). */
    val rawPaise: Long,
    /** Cashback after caps. Negative for refunds and reversals. */
    val earnedPaise: Long,
    val note: String,
)

data class CapUsage(val key: String, val usedPaise: Long, val capPaise: Long)

data class CycleResult(
    val period: CyclePeriod,
    val spendPaise: Long,
    val cashbackPaise: Long,
    val lines: List<TxnLine>,
    val capUsage: List<CapUsage>,
    val minSpendMet: Boolean,
)

/**
 * Pure and deterministic. All money is integer paise.
 * Internally amounts are scaled by 10_000 (amount * rateBps) so no precision is lost before rounding.
 */
object RuleEngine {
    private const val SCALE = 10_000L

    fun evaluate(ruleSet: RuleSet, period: CyclePeriod, txns: List<EngineTxn>): CycleResult {
        val rules = ruleSet.rules.filter { it.enabled }.sortedBy { it.priority }
        val ordered = txns.filter { !it.excluded && it.date in period }
            .sortedWith(compareBy({ it.date }, { it.id }))

        val groupUsed = mutableMapOf<String, Long>()
        var overallUsed = 0L
        val lines = mutableListOf<TxnLine>()
        val earnedScaled = mutableMapOf<Long, Long>()   // debit id -> scaled earned
        val groupOf = mutableMapOf<Long, String?>()

        fun capFor(rule: Rule): Pair<String, Long?> {
            val key = rule.capGroup ?: rule.id
            return key to (rule.capPerCyclePaise ?: ruleSet.capGroups[key])
        }

        fun ineligible(t: EngineTxn): String? = when {
            t.category in ruleSet.exclusions.categories -> "Excluded category ${t.category}"
            t.amountPaise < ruleSet.exclusions.minTxnAmountPaise -> "Below minimum transaction amount"
            else -> null
        }

        fun firstRule(t: EngineTxn): Rule? = rules.firstOrNull { matches(it.match, t) }

        fun ceilTo(v: Long, unit: Long) = (v + unit - 1) / unit * unit

        /** Applies the per-transaction rounding mode to a scaled amount. */
        fun floorIfNeeded(v: Long) = when (ruleSet.rounding) {
            RoundingMode.FLOOR_PER_TXN -> v / SCALE * SCALE
            RoundingMode.FLOOR_RUPEE_PER_TXN -> v / (SCALE * 100) * (SCALE * 100)
            RoundingMode.CEIL_RUPEE_PER_TXN -> ceilTo(v, SCALE * 100)
            RoundingMode.ROUND_PER_CYCLE -> v
        }

        // 1. Debits in date order, so caps are consumed chronologically.
        for (t in ordered.filter { it.type == TxnType.DEBIT }) {
            val skip = ineligible(t)
            if (skip != null) {
                lines += TxnLine(t.id, null, 0, 0, skip); earnedScaled[t.id] = 0; continue
            }
            val rule = firstRule(t)
            if (rule == null) {
                lines += TxnLine(t.id, null, 0, 0, "No matching rule"); earnedScaled[t.id] = 0; continue
            }
            val raw = t.amountPaise * rule.rateBps
            val (key, cap) = capFor(rule)
            val limits = listOfNotNull(
                cap?.let { maxOf(0, it * SCALE - (groupUsed[key] ?: 0)) },
                ruleSet.overallCapPerCyclePaise?.let { maxOf(0, it * SCALE - overallUsed) },
            )
            val limit = limits.minOrNull()
            var allowed = if (limit != null) minOf(raw, limit) else raw
            allowed = floorIfNeeded(allowed)
            // Rounding up must never push earnings past a cap.
            if (limit != null) allowed = minOf(allowed, limit)
            if (cap != null) groupUsed[key] = (groupUsed[key] ?: 0) + allowed
            overallUsed += allowed
            earnedScaled[t.id] = allowed
            groupOf[t.id] = if (cap != null) key else null
            val note = if (allowed < floorIfNeeded(raw)) "Capped" else "Rule ${rule.id}"
            lines += TxnLine(t.id, rule.id, raw / SCALE, allowed / SCALE, note)
        }

        // 2. Refunds and reversals, after all debits.
        val reversedOriginals = mutableSetOf<Long>()
        var refundScaled = 0L
        for (t in ordered.filter { it.type != TxnType.DEBIT }) {
            val original = ordered.lastOrNull {
                it.type == TxnType.DEBIT && it.id !in reversedOriginals &&
                    it.merchantNorm == t.merchantNorm && it.amountPaise == t.amountPaise && !it.date.isAfter(t.date)
            }
            if (original != null) {
                reversedOriginals += original.id
                val back = earnedScaled[original.id] ?: 0
                refundScaled += back
                groupOf[original.id]?.let { groupUsed[it] = (groupUsed[it] ?: 0) - back }
                overallUsed -= back
                lines += TxnLine(t.id, null, 0, -back / SCALE, "Reverses cashback of txn ${original.id}")
            } else {
                val rule = if (ineligible(t) == null) firstRule(t) else null
                val back = if (rule == null) 0L else floorIfNeeded(t.amountPaise * rule.rateBps)
                refundScaled += back
                lines += TxnLine(t.id, rule?.id, 0, -back / SCALE, "Refund without matching purchase, deducted at rule rate")
            }
        }

        val spend = ordered.sumOf { if (it.type == TxnType.DEBIT) it.amountPaise else -it.amountPaise }
        val grossScaled = earnedScaled.values.sum() - refundScaled
        val minMet = spend >= ruleSet.minCycleSpendPaise
        var totalScaled = if (minMet) maxOf(0, grossScaled) else 0
        val total = when (ruleSet.rounding) {
            RoundingMode.FLOOR_PER_TXN, RoundingMode.FLOOR_RUPEE_PER_TXN, RoundingMode.CEIL_RUPEE_PER_TXN -> totalScaled / SCALE
            RoundingMode.ROUND_PER_CYCLE -> (totalScaled + SCALE / 2) / SCALE
        }

        val usage = buildList {
            groupUsed.forEach { (k, used) ->
                val cap = ruleSet.rules.firstNotNullOfOrNull { r ->
                    if ((r.capGroup ?: r.id) == k) capFor(r).second else null
                } ?: return@forEach
                add(CapUsage(k, maxOf(0, used) / SCALE, cap))
            }
            ruleSet.overallCapPerCyclePaise?.let { add(CapUsage("overall", maxOf(0, overallUsed) / SCALE, it)) }
        }

        return CycleResult(period, spend, total, lines, usage, minMet)
    }

    internal fun matches(m: Match, t: EngineTxn): Boolean {
        if (m.channels.isNotEmpty() && (t.channel == null || t.channel.name !in m.channels)) return false
        if (m.international != null && m.international != t.international) return false
        if (m.categories.isEmpty() && m.merchants.isEmpty()) return true
        val byCategory = m.categories.any { it == "*" || it == t.category }
        val byMerchant = m.merchants.any { t.merchantNorm.contains(it, ignoreCase = true) }
        return byCategory || byMerchant
    }
}
