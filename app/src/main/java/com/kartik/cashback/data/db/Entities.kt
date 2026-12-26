package com.kartik.cashback.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "cards", indices = [Index(value = ["bank", "last4"], unique = true)])
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bank: String,
    val nickname: String,
    val last4: String,
    val statementDay: Int,
    val rulesJson: String,
    val active: Boolean = true,
)

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["smsHash"], unique = true), Index("cardId"), Index("merchantNorm")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val smsId: Long?,
    val smsHash: String,
    /** Null while no card matches (bank, last4). The UI prompts the user to add the card. */
    val cardId: Long?,
    val bank: String,
    val last4: String,
    val amountPaise: Long,
    val type: String,
    val merchantRaw: String,
    val merchantNorm: String,
    val category: String,
    val categorySource: String,
    val txnEpochDay: Long,
    val channel: String?,
    val international: Boolean,
    val excluded: Boolean = false,
    /** Manual "move to cycle": cycle membership uses this day instead of txnEpochDay. */
    val cycleAnchorEpochDay: Long? = null,
    val rawBody: String,
)

@Entity(tableName = "merchant_mappings")
data class MerchantMappingEntity(
    @PrimaryKey val merchantNorm: String,
    val category: String,
)

@Entity(tableName = "unparsed_sms", indices = [Index(value = ["sender", "body", "receivedAt"], unique = true)])
data class UnparsedSmsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val receivedAt: Long,
    val reason: String,
    val resolved: Boolean = false,
)

data class PendingCard(val bank: String, val last4: String)
