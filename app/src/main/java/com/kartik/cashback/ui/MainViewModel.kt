package com.kartik.cashback.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.kartik.cashback.CashbackApp
import com.kartik.cashback.data.db.CardEntity
import com.kartik.cashback.data.db.PendingCard
import com.kartik.cashback.data.db.TransactionEntity
import com.kartik.cashback.data.repo.toEngine
import com.kartik.cashback.domain.cashback.BillingCycle
import com.kartik.cashback.domain.cashback.CapPeriod
import com.kartik.cashback.domain.cashback.CycleResult
import com.kartik.cashback.domain.cashback.CyclePeriod
import com.kartik.cashback.domain.cashback.RuleEngine
import com.kartik.cashback.domain.cashback.RuleSet
import com.kartik.cashback.work.BackfillWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class CardSummary(
    val card: CardEntity,
    val period: CyclePeriod,
    val result: CycleResult?,
    val txns: List<TransactionEntity>,
    val error: String?,
)

data class DashboardState(
    val cycleOffset: Int = 0,
    val summaries: List<CardSummary> = emptyList(),
    val totalCashbackPaise: Long = 0,
    val totalSpendPaise: Long = 0,
    val pending: List<PendingCard> = emptyList(),
)

data class ScanState(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val error: String? = null)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as CashbackApp).container
    val repo = container.repository
    val prefs = container.prefs

    private val offset = MutableStateFlow(0)

    val cards: StateFlow<List<CardEntity>> =
        repo.cards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val transactions: StateFlow<List<TransactionEntity>> =
        repo.transactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val unparsed = repo.unparsed.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Recomputed on demand from transactions and rules, never stored. */
    val dashboard: StateFlow<DashboardState> =
        combine(repo.cards, repo.transactions, repo.pendingCards, offset) { cards, txns, pending, off ->
            val today = LocalDate.now()
            val summaries = cards.filter { it.active }.map { card -> summarize(card, txns, today, off) }
            DashboardState(
                cycleOffset = off,
                summaries = summaries,
                totalCashbackPaise = summaries.sumOf { it.result?.cashbackPaise ?: 0 },
                totalSpendPaise = summaries.sumOf { it.result?.spendPaise ?: 0 },
                pending = pending,
            )
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    private fun summarize(card: CardEntity, txns: List<TransactionEntity>, today: LocalDate, off: Int): CardSummary {
        val ruleSet = runCatching { RuleSet.fromJson(card.rulesJson) }
        val capPeriod = ruleSet.getOrNull()?.capPeriod ?: CapPeriod.CYCLE
        var period = BillingCycle.windowFor(today, card.statementDay, capPeriod)
        repeat(-off) { period = BillingCycle.previous(period, card.statementDay, capPeriod) }
        val own = txns.filter { it.cardId == card.id }
        val inPeriod = own.filter { it.toEngine().date in period }
            .sortedWith(compareByDescending<TransactionEntity> { it.toEngine().date }.thenByDescending { it.id })
        val result = ruleSet.getOrNull()?.let { RuleEngine.evaluate(it, period, inPeriod.map { t -> t.toEngine() }) }
        return CardSummary(card, period, result, inPeriod, ruleSet.exceptionOrNull()?.message)
    }

    fun previousCycle() { offset.value -= 1 }
    fun nextCycle() { if (offset.value < 0) offset.value += 1 }

    fun saveCard(card: CardEntity, onDone: (Long) -> Unit = {}) = viewModelScope.launch { onDone(repo.saveCard(card)) }
    fun deleteCard(id: Long) = viewModelScope.launch { repo.deleteCard(id) }

    fun changeCategory(txn: TransactionEntity, category: String, all: Boolean) =
        viewModelScope.launch { repo.changeCategory(txn, category, all) }

    fun setExcluded(id: Long, excluded: Boolean) = viewModelScope.launch { repo.setExcluded(id, excluded) }
    fun setAnchor(id: Long, day: LocalDate?) = viewModelScope.launch { repo.setAnchor(id, day) }
    fun dismissUnparsed(id: Long) = viewModelScope.launch { repo.dismissUnparsed(id) }
    fun clearData() = viewModelScope.launch { repo.clearData(); prefs.lastSmsId = 0 }

    val scan: StateFlow<ScanState> = WorkManager.getInstance(app)
        .getWorkInfosForUniqueWorkFlow(BackfillWorker.UNIQUE_NAME)
        .map { infos ->
            val running = infos.firstOrNull { it.state == WorkInfo.State.RUNNING }
            val failed = infos.firstOrNull { it.state == WorkInfo.State.FAILED }
            ScanState(
                running = running != null || infos.any { it.state == WorkInfo.State.ENQUEUED },
                done = running?.progress?.getInt(BackfillWorker.KEY_DONE, 0) ?: 0,
                total = running?.progress?.getInt(BackfillWorker.KEY_TOTAL, 0) ?: 0,
                error = failed?.outputData?.getString(BackfillWorker.KEY_ERROR),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScanState())

    fun rescan() = BackfillWorker.enqueueFull(getApplication())
    fun scanNew() = BackfillWorker.enqueueIncremental(getApplication())
}
