package com.kartik.cashback.domain.model

import java.time.LocalDate

enum class Bank { HSBC, ICICI }

enum class TxnType { DEBIT, REFUND, REVERSAL }

enum class Channel { ONLINE, POS, UPI, UNKNOWN }

/** Spend categories. Stored as strings in the DB so the list can grow. */
object Categories {
    const val SHOPPING_ONLINE = "SHOPPING_ONLINE"
    const val GROCERY = "GROCERY"
    const val DINING = "DINING"
    const val FOOD_DELIVERY = "FOOD_DELIVERY"
    const val TRAVEL = "TRAVEL"
    const val FLIGHTS = "FLIGHTS"
    const val HOTELS = "HOTELS"
    const val CAB = "CAB"
    const val FUEL = "FUEL"
    const val UTILITIES = "UTILITIES"
    const val TELECOM = "TELECOM"
    const val INSURANCE = "INSURANCE"
    const val RENT = "RENT"
    const val EDUCATION = "EDUCATION"
    const val WALLET_LOAD = "WALLET_LOAD"
    const val GOVT_TAX = "GOVT_TAX"
    const val ENTERTAINMENT = "ENTERTAINMENT"
    const val EMI = "EMI"
    const val INTERNATIONAL = "INTERNATIONAL"
    const val JEWELLERY = "JEWELLERY"
    const val GAMBLING = "GAMBLING"
    const val TOLLS = "TOLLS"
    const val CHARITY = "CHARITY"
    const val HOSPITAL = "HOSPITAL"
    const val LOCAL_TRANSIT = "LOCAL_TRANSIT"
    const val MONEY_TRANSFER = "MONEY_TRANSFER"
    const val CASH_AND_FINANCE = "CASH_AND_FINANCE"
    const val OTHER = "OTHER"

    val ALL: List<String> = listOf(
        SHOPPING_ONLINE, GROCERY, DINING, FOOD_DELIVERY, TRAVEL, FLIGHTS, HOTELS, CAB, FUEL,
        UTILITIES, TELECOM, INSURANCE, RENT, EDUCATION, WALLET_LOAD, GOVT_TAX, ENTERTAINMENT,
        EMI, INTERNATIONAL, JEWELLERY, GAMBLING, TOLLS, CHARITY, HOSPITAL, LOCAL_TRANSIT,
        MONEY_TRANSFER, CASH_AND_FINANCE, OTHER,
    )
}

data class ParsedTxn(
    val amountPaise: Long,
    val last4: String,
    val merchantRaw: String,
    val date: LocalDate,
    val type: TxnType,
    val channel: Channel?,
    /** ISO-like currency code as printed in the SMS, normalized to INR for rupee prefixes. */
    val currency: String = "INR",
    /** True when the SMS currency is not INR. [amountPaise] is then in the foreign currency's minor unit. */
    val international: Boolean = false,
)

sealed interface ParseResult {
    data class Success(val txn: ParsedTxn) : ParseResult
    /** OTP, promo, payment received, statement. Not a transaction. */
    data class Ignored(val reason: String) : ParseResult
    /** Looks like a transaction but no template matched. */
    data class Failed(val reason: String) : ParseResult
}
