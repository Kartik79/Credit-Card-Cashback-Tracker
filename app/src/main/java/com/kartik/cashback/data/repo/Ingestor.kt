package com.kartik.cashback.data.repo

import com.kartik.cashback.data.db.AppDatabase
import com.kartik.cashback.data.db.TransactionEntity
import com.kartik.cashback.data.db.UnparsedSmsEntity
import com.kartik.cashback.data.sms.RawSms
import com.kartik.cashback.domain.classify.CategoryClassifier
import com.kartik.cashback.domain.classify.MerchantNormalizer
import com.kartik.cashback.domain.model.Categories
import com.kartik.cashback.domain.model.ParseResult
import com.kartik.cashback.domain.parser.ParserRegistry
import com.kartik.cashback.domain.parser.SenderAllowlist
import java.security.MessageDigest
import java.time.Instant

/** SMS -> parse -> card -> category -> transaction. Safe to run repeatedly on the same messages. */
class Ingestor(private val db: AppDatabase, private val prefs: Prefs) {
    private val classifier = CategoryClassifier()

    suspend fun process(messages: List<RawSms>): Int {
        if (messages.isEmpty()) return 0
        val registry = ParserRegistry(SenderAllowlist(prefs.senderPatterns))
        val overrides = db.mappings().getAll().associate { it.merchantNorm to it.category }
        var inserted = 0
        for (sms in messages) {
            val parsed = registry.parse(sms.sender, sms.body, Instant.ofEpochMilli(sms.dateMillis)) ?: continue
            val (bank, result) = parsed
            when (result) {
                is ParseResult.Ignored -> db.unparsed().resolve(sms.sender, sms.body)
                is ParseResult.Failed -> db.unparsed().insert(
                    UnparsedSmsEntity(sender = sms.sender, body = sms.body, receivedAt = sms.dateMillis, reason = result.reason),
                )
                is ParseResult.Success -> {
                    val t = result.txn
                    val norm = MerchantNormalizer.normalize(t.merchantRaw)
                    val category = if (t.international && norm !in overrides) {
                        classifier.classify(norm, overrides).takeIf { it != Categories.OTHER } ?: Categories.INTERNATIONAL
                    } else classifier.classify(norm, overrides)
                    val card = db.cards().find(bank.name, t.last4)
                    val rowId = db.transactions().insert(
                        TransactionEntity(
                            smsId = sms.id,
                            smsHash = hash(sms),
                            cardId = card?.id,
                            bank = bank.name,
                            last4 = t.last4,
                            amountPaise = t.amountPaise,
                            type = t.type.name,
                            merchantRaw = t.merchantRaw,
                            merchantNorm = norm,
                            category = category,
                            categorySource = "AUTO",
                            txnEpochDay = t.date.toEpochDay(),
                            channel = t.channel?.name,
                            international = t.international,
                            rawBody = sms.body,
                        ),
                    )
                    if (rowId != -1L) inserted++
                    db.unparsed().resolve(sms.sender, sms.body)
                }
            }
        }
        return inserted
    }

    private fun hash(sms: RawSms): String =
        MessageDigest.getInstance("SHA-256")
            .digest("${sms.sender}|${sms.body}|${sms.dateMillis}".toByteArray())
            .joinToString("") { "%02x".format(it) }
}
