package com.kartik.cashback.domain.cashback

import com.kartik.cashback.domain.model.Categories as C
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class CapPeriod { CYCLE, CALENDAR_MONTH }

@Serializable
enum class RoundingMode {
    /** Each transaction's cashback is floored to a whole paisa. */
    FLOOR_PER_TXN,
    /** Each transaction's cashback is floored to a whole rupee (7.95 becomes 7). */
    FLOOR_RUPEE_PER_TXN,
    /** Each transaction's cashback is rounded up to a whole rupee (7.05 becomes 8), never past a cap. */
    CEIL_RUPEE_PER_TXN,
    /** Cashback accumulates exactly and is rounded once per cycle. */
    ROUND_PER_CYCLE,
}

@Serializable
data class Match(
    /** Category keys, or "*" for any. */
    val categories: List<String> = emptyList(),
    /** Substrings of the normalized merchant name. A rule matches a category OR a merchant. */
    val merchants: List<String> = emptyList(),
    /** Extra AND filter. Empty means any channel. */
    val channels: List<String> = emptyList(),
    /** Extra AND filter. null means either. */
    val international: Boolean? = null,
)

@Serializable
data class Rule(
    val id: String,
    val priority: Int,
    val match: Match,
    /** Basis points: 500 = 5%, 150 = 1.5%. Integer to keep the math exact. */
    val rateBps: Int,
    val capPerCyclePaise: Long? = null,
    /** Rules sharing a capGroup share one cap. Defaults to the rule id. */
    val capGroup: String? = null,
    val enabled: Boolean = true,
)

@Serializable
data class Exclusions(
    val categories: List<String> = emptyList(),
    val minTxnAmountPaise: Long = 0,
)

@Serializable
data class RuleSet(
    val schemaVersion: Int = 1,
    val cardName: String,
    val currency: String = "INR",
    val capPeriod: CapPeriod = CapPeriod.CYCLE,
    val rules: List<Rule>,
    /** Cap per group key, for groups where the cap is not set on a rule. */
    val capGroups: Map<String, Long> = emptyMap(),
    val exclusions: Exclusions = Exclusions(),
    val overallCapPerCyclePaise: Long? = null,
    val minCycleSpendPaise: Long = 0,
    val rounding: RoundingMode = RoundingMode.FLOOR_PER_TXN,
) {
    fun toJson(): String = JSON.encodeToString(serializer(), this)

    companion object {
        val JSON = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
        const val CURRENT_SCHEMA = 1

        fun fromJson(text: String): RuleSet {
            val rs = JSON.decodeFromString(serializer(), text)
            require(rs.schemaVersion <= CURRENT_SCHEMA) { "Unsupported schemaVersion ${rs.schemaVersion}" }
            return rs
        }
    }
}

/** Starting rule sets from the user's stated card terms. All editable in the app. */
object DefaultRules {

    /**
     * Categories the SMS cannot tell apart by MCC. The HSBC terms exclude these MCC groups
     * (fuel, e-wallets, rent/property, B2B, education/government, insurance, jewellery, gambling,
     * tolls, cash/forex/crypto, brokers, collection agencies, charity, money transfer, wholesale
     * clubs, hospitals, local transit). We approximate them by category.
     */
    val HSBC_EXCLUDED_CATEGORIES = listOf(
        C.FUEL, C.WALLET_LOAD, C.RENT, C.EDUCATION, C.GOVT_TAX, C.INSURANCE, C.JEWELLERY,
        C.GAMBLING, C.TOLLS, C.CASH_AND_FINANCE, C.CHARITY, C.MONEY_TRANSFER, C.HOSPITAL,
        C.LOCAL_TRANSIT,
    )

    val HSBC_LIVE_PLUS = RuleSet(
        cardName = "HSBC Live+",
        rules = listOf(
            Rule(
                id = "hsbc-10-core",
                priority = 1,
                match = Match(
                    categories = listOf(C.DINING, C.FOOD_DELIVERY, C.GROCERY, C.UTILITIES),
                    merchants = listOf("SWIGGY", "ZEPTO", "ZOMATO", "BLINKIT", "INNOVATIVE RETAIL", "BIGBASKET"),
                ),
                rateBps = 1000,
                capPerCyclePaise = 120_000,
                capGroup = "accelerated",
            ),
            // HSBC lists "shopping" at 10% with a footnote we have not seen. Off until verified.
            Rule(
                id = "hsbc-10-shopping",
                priority = 2,
                match = Match(categories = listOf(C.SHOPPING_ONLINE)),
                rateBps = 1000,
                capGroup = "accelerated",
                enabled = false,
            ),
            Rule(id = "hsbc-base", priority = 99, match = Match(categories = listOf("*")), rateBps = 150),
        ),
        capGroups = mapOf("accelerated" to 120_000L),
        exclusions = Exclusions(categories = HSBC_EXCLUDED_CATEGORIES),
    )

    val ICICI_AMAZON_PAY = RuleSet(
        cardName = "ICICI Amazon Pay",
        rules = listOf(
            Rule(id = "amazon-5", priority = 1, match = Match(merchants = listOf("AMAZON")), rateBps = 500),
            Rule(id = "base-1", priority = 99, match = Match(categories = listOf("*")), rateBps = 100),
        ),
        // The Amazon Pay app shows whole-rupee cashback per transaction.
        rounding = RoundingMode.FLOOR_RUPEE_PER_TXN,
    )
}
