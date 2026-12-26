package com.kartik.cashback.data.repo

import com.kartik.cashback.data.db.AppDatabase
import com.kartik.cashback.data.db.CardEntity
import com.kartik.cashback.data.db.MerchantMappingEntity
import com.kartik.cashback.data.db.TransactionEntity
import com.kartik.cashback.domain.cashback.EngineTxn
import com.kartik.cashback.domain.model.Channel
import com.kartik.cashback.domain.model.TxnType
import java.time.LocalDate

class CashbackRepository(private val db: AppDatabase) {
    val cards = db.cards().observeAll()
    val transactions = db.transactions().observeAll()
    val pendingCards = db.transactions().observePending()
    val unparsed = db.unparsed().observeOpen()

    /** Inserts or updates a card and attaches any transactions that were waiting for it. */
    suspend fun saveCard(card: CardEntity): Long {
        val id = if (card.id == 0L) db.cards().insert(card) else { db.cards().update(card); card.id }
        db.transactions().linkPending(card.bank, card.last4, id)
        return id
    }

    suspend fun getCard(id: Long) = db.cards().get(id)

    /** Transactions of a deleted card become "pending" again instead of disappearing. */
    suspend fun deleteCard(id: Long) {
        db.transactions().unlinkCard(id)
        db.cards().delete(id)
    }

    /** Saves the category on the transaction and remembers it for the merchant. */
    suspend fun changeCategory(txn: TransactionEntity, category: String, applyToAllFromMerchant: Boolean) {
        db.mappings().upsert(MerchantMappingEntity(txn.merchantNorm, category))
        if (applyToAllFromMerchant) db.transactions().setCategoryForMerchant(txn.merchantNorm, category)
        else db.transactions().setCategory(txn.id, category)
    }

    suspend fun setExcluded(id: Long, excluded: Boolean) = db.transactions().setExcluded(id, excluded)

    suspend fun setAnchor(id: Long, day: LocalDate?) = db.transactions().setAnchor(id, day?.toEpochDay())

    suspend fun dismissUnparsed(id: Long) = db.unparsed().resolveById(id)

    suspend fun allTransactions() = db.transactions().getAll()

    suspend fun clearData() {
        db.transactions().deleteAll()
        db.unparsed().deleteAll()
        db.mappings().deleteAll()
    }
}

/** Date used for cycle membership: the manual override if set, else the SMS date. */
fun TransactionEntity.effectiveDay(): LocalDate = LocalDate.ofEpochDay(cycleAnchorEpochDay ?: txnEpochDay)

fun TransactionEntity.toEngine() = EngineTxn(
    id = id,
    date = effectiveDay(),
    amountPaise = amountPaise,
    type = TxnType.valueOf(type),
    merchantNorm = merchantNorm,
    category = category,
    channel = channel?.let { runCatching { Channel.valueOf(it) }.getOrNull() },
    international = international,
    excluded = excluded,
)
