package com.kartik.cashback.domain.cashback

import com.kartik.cashback.domain.model.Categories as C
import com.kartik.cashback.domain.model.TxnType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.LocalDate

class CashbackTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
    private val period = CyclePeriod(d(2026, 11, 27), d(2026, 12, 26))

    private fun txn(
        id: Long, day: Int, rupees: Long, merchant: String, cat: String,
        type: TxnType = TxnType.DEBIT, month: Int = 12,
    ) = EngineTxn(id, d(2026, month, day), rupees * 100, type, merchant, cat)

    // ---- billing cycle ----
    @Test fun `cycle with statement day 26`() {
        assertEquals(CyclePeriod(d(2026, 11, 27), d(2026, 12, 26)), BillingCycle.cycleFor(d(2026, 12, 15), 26))
        assertEquals(CyclePeriod(d(2026, 12, 27), d(2027, 1, 26)), BillingCycle.cycleFor(d(2026, 12, 27), 26))
        assertEquals(CyclePeriod(d(2026, 11, 27), d(2026, 12, 26)), BillingCycle.cycleFor(d(2026, 12, 26), 26))
        assertEquals(CyclePeriod(d(2026, 11, 27), d(2026, 12, 26)), BillingCycle.cycleFor(d(2026, 11, 27), 26))
    }

    @Test fun `statement day 31 clamps in february and leap year`() {
        assertEquals(CyclePeriod(d(2026, 2, 1), d(2026, 2, 28)), BillingCycle.cycleFor(d(2026, 2, 10), 31))
        assertEquals(CyclePeriod(d(2028, 2, 1), d(2028, 2, 29)), BillingCycle.cycleFor(d(2028, 2, 10), 31))
        assertEquals(CyclePeriod(d(2026, 3, 1), d(2026, 3, 31)), BillingCycle.cycleFor(d(2026, 3, 1), 31))
        assertEquals(CyclePeriod(d(2026, 1, 1), d(2026, 1, 29)), BillingCycle.cycleFor(d(2026, 1, 1), 29).let {
            // day 29: Jan 1 falls in Dec 30 .. Jan 29
            CyclePeriod(d(2026, 1, 1), it.end)
        })
        assertEquals(d(2026, 2, 28), BillingCycle.cycleFor(d(2026, 2, 20), 29).end)
    }

    @Test fun `previous and next cycles are contiguous`() {
        val c = BillingCycle.cycleFor(d(2026, 12, 15), 26)
        assertEquals(c.start.minusDays(1), BillingCycle.previous(c, 26, CapPeriod.CYCLE).end)
        assertEquals(c.end.plusDays(1), BillingCycle.next(c, 26, CapPeriod.CYCLE).start)
    }

    // ---- ICICI Amazon Pay ----
    @Test fun `amazon 5 percent and other 1 percent, no cap`() {
        val r = RuleEngine.evaluate(
            DefaultRules.ICICI_AMAZON_PAY, period,
            listOf(
                txn(1, 15, 159, "AMAZON", C.SHOPPING_ONLINE),
                txn(2, 16, 1000, "RANDOM", C.OTHER),
                txn(3, 17, 100_000, "AMAZON", C.SHOPPING_ONLINE),
            ),
        )
        // 159*5% = 7.95 -> 7 (whole rupee floor), 1000*1% = 10, 100000*5% = 5000
        assertEquals(700L + 1_000L + 500_000L, r.cashbackPaise)
        assertTrue(r.capUsage.isEmpty())
    }

    // ---- HSBC ----
    private val hsbc = DefaultRules.HSBC_LIVE_PLUS

    @Test fun `swiggy grocery earns 10 percent`() {
        val r = RuleEngine.evaluate(hsbc, period, listOf(txn(1, 15, 231, "SWIGGY GROCERY", C.GROCERY)))
        assertEquals(2_310L, r.cashbackPaise)
    }

    @Test fun `listed merchant earns 10 percent even if categorised OTHER`() {
        val r = RuleEngine.evaluate(hsbc, period, listOf(txn(1, 15, 1000, "ZEPTO MARKETPLACE", C.OTHER)))
        assertEquals(10_000L, r.cashbackPaise)
    }

    @Test fun `other spend earns 1 point 5 percent`() {
        val r = RuleEngine.evaluate(hsbc, period, listOf(txn(1, 15, 1000, "SOME SHOP", C.OTHER)))
        assertEquals(1_500L, r.cashbackPaise)
    }

    @Test fun `accelerated cap of 1200 is hit mid cycle`() {
        val r = RuleEngine.evaluate(
            hsbc, period,
            listOf(
                txn(1, 10, 10_000, "ZOMATO", C.FOOD_DELIVERY),  // 1000 earned
                txn(2, 12, 5_000, "SWIGGY", C.FOOD_DELIVERY),   // 500 raw, only 200 left
                txn(3, 14, 5_000, "BLINKIT", C.GROCERY),        // 0 left
            ),
        )
        assertEquals(120_000L, r.cashbackPaise)
        assertEquals(CapUsage("accelerated", 120_000, 120_000), r.capUsage.single())
        assertEquals(20_000L, r.lines.first { it.txnId == 2L }.earnedPaise)
        assertEquals(0L, r.lines.first { it.txnId == 3L }.earnedPaise)
    }

    @Test fun `cap is consumed in date order not id order`() {
        val r = RuleEngine.evaluate(
            hsbc, period,
            listOf(
                txn(1, 20, 12_000, "ZOMATO", C.FOOD_DELIVERY),
                txn(2, 5, 12_000, "SWIGGY", C.FOOD_DELIVERY),
            ),
        )
        assertEquals(120_000L, r.lines.first { it.txnId == 2L }.earnedPaise)
        assertEquals(0L, r.lines.first { it.txnId == 1L }.earnedPaise)
    }

    @Test fun `excluded categories earn nothing`() {
        val r = RuleEngine.evaluate(hsbc, period, listOf(txn(1, 15, 5000, "HPCL", C.FUEL), txn(2, 15, 5000, "X", C.INSURANCE)))
        assertEquals(0L, r.cashbackPaise)
    }

    @Test fun `disabled shopping rule falls to base rate`() {
        val r = RuleEngine.evaluate(hsbc, period, listOf(txn(1, 15, 1000, "FLIPKART", C.SHOPPING_ONLINE)))
        assertEquals(1_500L, r.cashbackPaise)
    }

    @Test fun `enabling shopping rule shares the accelerated cap`() {
        val rs = hsbc.copy(rules = hsbc.rules.map { if (it.id == "hsbc-10-shopping") it.copy(enabled = true) else it })
        val r = RuleEngine.evaluate(
            rs, period,
            listOf(txn(1, 10, 11_000, "ZOMATO", C.FOOD_DELIVERY), txn(2, 11, 2_000, "FLIPKART", C.SHOPPING_ONLINE)),
        )
        assertEquals(110_000L + 10_000L, r.cashbackPaise)
    }

    // ---- refunds, gates, caps, rounding ----
    @Test fun `refund of a known purchase reverses its cashback and frees the cap`() {
        val r = RuleEngine.evaluate(
            hsbc, period,
            listOf(
                txn(1, 10, 1000, "ZOMATO", C.FOOD_DELIVERY),
                txn(2, 12, 1000, "ZOMATO", C.FOOD_DELIVERY, TxnType.REFUND),
            ),
        )
        assertEquals(0L, r.cashbackPaise)
        assertEquals(0L, r.spendPaise)
        assertEquals(0L, r.capUsage.single().usedPaise)
    }

    @Test fun `refund without original deducts at rule rate and never goes below zero`() {
        val r = RuleEngine.evaluate(
            hsbc, period,
            listOf(txn(1, 12, 1000, "SOME SHOP", C.OTHER, TxnType.REFUND)),
        )
        assertEquals(0L, r.cashbackPaise)
        assertEquals(-1_500L, r.lines.single().earnedPaise)
    }

    @Test fun `min cycle spend gate`() {
        val rs = DefaultRules.ICICI_AMAZON_PAY.copy(minCycleSpendPaise = 500_000)
        val r = RuleEngine.evaluate(rs, period, listOf(txn(1, 15, 1000, "AMAZON", C.SHOPPING_ONLINE)))
        assertEquals(0L, r.cashbackPaise)
        assertFalse(r.minSpendMet)
    }

    @Test fun `overall cap applies across rules`() {
        val rs = DefaultRules.ICICI_AMAZON_PAY.copy(overallCapPerCyclePaise = 10_000)
        val r = RuleEngine.evaluate(rs, period, listOf(txn(1, 15, 10_000, "AMAZON", C.SHOPPING_ONLINE)))
        assertEquals(10_000L, r.cashbackPaise)
    }

    @Test fun `rounding modes differ on fractional paise`() {
        // 1.99 * 1% = 1.99 paise. Three of them: floor each = 3, round per cycle = 6 (5.97 -> 6)
        val t = (1L..3L).map { EngineTxn(it, d(2026, 12, 15), 199, TxnType.DEBIT, "X", C.OTHER) }
        val base = DefaultRules.ICICI_AMAZON_PAY
        val floor = RuleEngine.evaluate(base.copy(rounding = RoundingMode.FLOOR_PER_TXN), period, t)
        val round = RuleEngine.evaluate(base.copy(rounding = RoundingMode.ROUND_PER_CYCLE), period, t)
        assertEquals(3L, floor.cashbackPaise)
        assertEquals(6L, round.cashbackPaise)
    }

    @Test fun `excluded transactions and out of cycle transactions are ignored`() {
        val r = RuleEngine.evaluate(
            hsbc, period,
            listOf(
                txn(1, 15, 1000, "ZOMATO", C.FOOD_DELIVERY).copy(excluded = true),
                txn(2, 28, 1000, "ZOMATO", C.FOOD_DELIVERY, month = 11).copy(date = d(2026, 11, 20)),
            ),
        )
        assertEquals(0L, r.cashbackPaise)
    }

    @Test fun `rule set json round trips and rejects newer schema`() {
        val json = hsbc.toJson()
        assertEquals(hsbc, RuleSet.fromJson(json))
        assertThrows(IllegalArgumentException::class.java) {
            RuleSet.fromJson(json.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99"))
        }
    }

    @Test fun `amazon pay floors each transaction to a whole rupee`() {
        val r = RuleEngine.evaluate(
            DefaultRules.ICICI_AMAZON_PAY, period,
            listOf(
                txn(1, 15, 159, "AMAZON", C.SHOPPING_ONLINE),   // 7.95 -> 7
                txn(2, 16, 199, "SOME SHOP", C.OTHER),          // 1.99 -> 1
                txn(3, 17, 99, "SOME SHOP", C.OTHER),           // 0.99 -> 0
            ),
        )
        assertEquals(listOf(700L, 100L, 0L), r.lines.sortedBy { it.txnId }.map { it.earnedPaise })
        assertEquals(800L, r.cashbackPaise)
    }

    @Test fun `refund of a floored purchase reverses exactly what was earned`() {
        val r = RuleEngine.evaluate(
            DefaultRules.ICICI_AMAZON_PAY, period,
            listOf(
                txn(1, 15, 159, "AMAZON", C.SHOPPING_ONLINE),
                txn(2, 18, 159, "AMAZON", C.SHOPPING_ONLINE, TxnType.REFUND),
            ),
        )
        assertEquals(0L, r.cashbackPaise)
    }

    @Test fun `ceil mode rounds each transaction up to a whole rupee`() {
        val rs = DefaultRules.ICICI_AMAZON_PAY.copy(rounding = RoundingMode.CEIL_RUPEE_PER_TXN)
        val r = RuleEngine.evaluate(
            rs, period,
            listOf(
                txn(1, 15, 159, "AMAZON", C.SHOPPING_ONLINE),   // 7.95 -> 8
                txn(2, 16, 201, "SOME SHOP", C.OTHER),          // 2.01 -> 3
                txn(3, 17, 100, "SOME SHOP", C.OTHER),          // 1.00 -> 1 exactly
            ),
        )
        assertEquals(listOf(800L, 300L, 100L), r.lines.sortedBy { it.txnId }.map { it.earnedPaise })
    }

    @Test fun `ceil never exceeds a cap`() {
        val rs = DefaultRules.ICICI_AMAZON_PAY.copy(rounding = RoundingMode.CEIL_RUPEE_PER_TXN, overallCapPerCyclePaise = 750)
        val r = RuleEngine.evaluate(rs, period, listOf(txn(1, 15, 159, "AMAZON", C.SHOPPING_ONLINE)))
        assertEquals(750L, r.cashbackPaise)
    }

    @Test fun `exact mode keeps paise`() {
        val rs = DefaultRules.ICICI_AMAZON_PAY.copy(rounding = RoundingMode.FLOOR_PER_TXN)
        val r = RuleEngine.evaluate(rs, period, listOf(txn(1, 15, 159, "AMAZON", C.SHOPPING_ONLINE)))
        assertEquals(795L, r.cashbackPaise)
    }
}
