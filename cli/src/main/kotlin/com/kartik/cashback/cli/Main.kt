package com.kartik.cashback.cli

import com.kartik.cashback.domain.cashback.BillingCycle
import com.kartik.cashback.domain.cashback.EngineTxn
import com.kartik.cashback.domain.cashback.RuleEngine
import com.kartik.cashback.domain.cashback.RuleSet
import com.kartik.cashback.domain.model.Channel
import com.kartik.cashback.domain.model.TxnType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/**
 * Reads cards and transactions as JSON on stdin, prints per-card cycle results as JSON.
 * Used by tools/dashboard.py so the Mac page uses the same engine as the app.
 */
@Serializable
data class CardIn(val id: Long, val bank: String, val nickname: String, val last4: String, val statementDay: Int, val rulesJson: String, val active: Boolean = true)

@Serializable
data class TxnIn(
    val id: Long, val cardId: Long? = null, val amountPaise: Long, val type: String, val merchantRaw: String,
    val merchantNorm: String, val category: String, val txnEpochDay: Long, val cycleAnchorEpochDay: Long? = null,
    val channel: String? = null, val international: Boolean = false, val excluded: Boolean = false,
)

@Serializable
data class Input(val cards: List<CardIn>, val txns: List<TxnIn>, val cycles: Int = 6, val today: String? = null)

@Serializable
data class LineOut(val txnId: Long, val ruleId: String?, val rawPaise: Long, val earnedPaise: Long, val note: String)

@Serializable
data class CapOut(val key: String, val usedPaise: Long, val capPaise: Long)

@Serializable
data class CycleOut(
    val start: String, val end: String, val spendPaise: Long, val cashbackPaise: Long,
    val minSpendMet: Boolean, val caps: List<CapOut>, val lines: List<LineOut>,
)

@Serializable
data class CardOut(val id: Long, val bank: String, val nickname: String, val last4: String, val statementDay: Int, val error: String? = null, val cycles: List<CycleOut>)

@Serializable
data class Output(val today: String, val cards: List<CardOut>)

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun main() {
    val input = json.decodeFromString(Input.serializer(), generateSequence(::readLine).joinToString("\n"))
    val today = input.today?.let(LocalDate::parse) ?: LocalDate.now()
    val out = input.cards.filter { it.active }.map { card -> evaluate(card, input.txns.filter { it.cardId == card.id }, today, input.cycles) }
    println(json.encodeToString(Output.serializer(), Output(today.toString(), out)))
}

private fun evaluate(card: CardIn, txns: List<TxnIn>, today: LocalDate, cycles: Int): CardOut {
    val rs = runCatching { RuleSet.fromJson(card.rulesJson) }.getOrElse {
        return CardOut(card.id, card.bank, card.nickname, card.last4, card.statementDay, "Rules error: ${it.message}", emptyList())
    }
    val engineTxns = txns.map {
        EngineTxn(
            id = it.id,
            date = LocalDate.ofEpochDay(it.cycleAnchorEpochDay ?: it.txnEpochDay),
            amountPaise = it.amountPaise,
            type = TxnType.valueOf(it.type),
            merchantNorm = it.merchantNorm,
            category = it.category,
            channel = it.channel?.let { c -> runCatching { Channel.valueOf(c) }.getOrNull() },
            international = it.international,
            excluded = it.excluded,
        )
    }
    var period = BillingCycle.windowFor(today, card.statementDay, rs.capPeriod)
    val results = mutableListOf<CycleOut>()
    repeat(cycles) {
        val r = RuleEngine.evaluate(rs, period, engineTxns)
        results += CycleOut(
            start = period.start.toString(), end = period.end.toString(),
            spendPaise = r.spendPaise, cashbackPaise = r.cashbackPaise, minSpendMet = r.minSpendMet,
            caps = r.capUsage.map { CapOut(it.key, it.usedPaise, it.capPaise) },
            lines = r.lines.map { LineOut(it.txnId, it.ruleId, it.rawPaise, it.earnedPaise, it.note) },
        )
        period = BillingCycle.previous(period, card.statementDay, rs.capPeriod)
    }
    return CardOut(card.id, card.bank, card.nickname, card.last4, card.statementDay, null, results)
}
