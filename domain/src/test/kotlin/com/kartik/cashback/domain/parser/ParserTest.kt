package com.kartik.cashback.domain.parser

import com.kartik.cashback.domain.model.Bank
import com.kartik.cashback.domain.model.ParseResult
import com.kartik.cashback.domain.model.TxnType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class ParserTest {
    private val registry = ParserRegistry()
    private val now = Instant.parse("2026-12-15T09:00:00Z")

    private val icici = "NR 159.00 spent using ICICI Bank Card XX1111 on 15-Dec-26 on AMAZON PAY IN G. " +
        "Avl Limit: INR 29,357.48. If not you, call 1800 2662/SMS BLOCK 1111 to 9215676766."
    private val hsbc = "HSBC Credit Card xx2222 used at SWIGGY GROCERY for INR 231.00 on 15/12/26. " +
        "Avl limit INR 175451.55; due INR 16548.45. Call +914065118002 to report fraud."

    @Test fun `icici purchase`() {
        val (bank, r) = registry.parse("AX-ICICI-S", icici, now)!!
        assertEquals(Bank.ICICI, bank)
        val t = (r as ParseResult.Success).txn
        assertEquals(15_900L, t.amountPaise)
        assertEquals("1111", t.last4)
        assertEquals("AMAZON PAY IN G", t.merchantRaw)
        assertEquals(LocalDate.of(2026, 12, 15), t.date)
        assertEquals(TxnType.DEBIT, t.type)
        assertFalse(t.international)
    }

    @Test fun `hsbc purchase with plain decimal amounts`() {
        val (bank, r) = registry.parse("JM-HSBC-S", hsbc, now)!!
        assertEquals(Bank.HSBC, bank)
        val t = (r as ParseResult.Success).txn
        assertEquals(23_100L, t.amountPaise)
        assertEquals("2222", t.last4)
        assertEquals("SWIGGY GROCERY", t.merchantRaw)
        assertEquals(LocalDate.of(2026, 12, 15), t.date)
    }

    @Test fun `otp messages are ignored for both banks`() {
        val iciciOtp = "OTP is 123456 for transaction of INR 159.00 at AMAZON PAY IN G on ICICI Bank Card XX1111. Do not share."
        val hsbcOtp = "Use OTP 654321 to authorise INR 231.00 at SWIGGY GROCERY on HSBC Credit Card xx2222."
        assertTrue(registry.parse("AX-ICICI-S", iciciOtp, now)!!.second is ParseResult.Ignored)
        assertTrue(registry.parse("JM-HSBC-S", hsbcOtp, now)!!.second is ParseResult.Ignored)
    }

    @Test fun `otp wins even when the body also looks like a spend`() {
        val body = "$icici Your OTP is 998877."
        assertTrue(registry.parse("AX-ICICI-S", body, now)!!.second is ParseResult.Ignored)
    }

    @Test fun `non allowlisted sender is dropped`() {
        assertNull(registry.parse("AX-HDFCBK", icici, now))
    }

    @Test fun `foreign currency is flagged`() {
        val body = icici.replace("NR 159.00", "USD 10.00")
        val t = ((registry.parse("AX-ICICI-S", body, now)!!.second) as ParseResult.Success).txn
        assertTrue(t.international)
        assertEquals("USD", t.currency)
        assertEquals(1_000L, t.amountPaise)
    }

    @Test fun `unknown spend format goes to Failed`() {
        val body = "Rs 500 spent on your ICICI card somewhere new"
        assertTrue(registry.parse("AX-ICICI-S", body, now)!!.second is ParseResult.Failed)
    }

    @Test fun `refund without known template goes to Failed so it is visible`() {
        val body = "Refund of INR 100.00 credited to your HSBC Credit Card xx2222"
        assertTrue(registry.parse("JM-HSBC-S", body, now)!!.second is ParseResult.Failed)
    }

    @Test fun `payment received is ignored`() {
        val body = "Payment of INR 5,000.00 received on your HSBC Credit Card xx2222. Thank you."
        assertTrue(registry.parse("JM-HSBC-S", body, now)!!.second is ParseResult.Ignored)
    }

    @Test fun `sender allowlist handles operator prefixes and suffixes`() {
        val a = SenderAllowlist()
        listOf("AX-ICICI-S", "JM-HSBC-S", "AX-HSBCIN", "VM-HSBCIN", "JD-ICICIB", "AD-ICICIT").forEach { assertTrue(a.matches(it), it) }
        assertFalse(a.matches("AX-HDFCBK"))
    }

    @Test fun `amount and date parsing`() {
        assertEquals(125_000L, AmountParser.toPaise("1,250.00"))
        assertEquals(17_545_155L, AmountParser.toPaise("175451.55"))
        assertEquals(10_000L, AmountParser.toPaise("100"))
        assertEquals(LocalDate.of(2025, 3, 12), DateParser.parse("12-03-25"))
        assertEquals(LocalDate.of(2025, 3, 12), DateParser.parse("12-Mar-2025"))
        assertEquals(LocalDate.of(2025, 3, 12), DateParser.parse("12/03/2025"))
        assertNull(DateParser.parse("31-02-25"))
    }

    // ---- Real ICICI samples pulled from the phone ----

    private fun ok(sender: String, body: String) = (registry.parse(sender, body, now)!!.second as ParseResult.Success).txn

    @Test fun `icici spent on at format`() {
        val t = ok(
            "BP-ICICIT-S",
            "Rs 15,450.00 spent on ICICI Bank Card XX1111 on 29-Nov-26 at CULT FIT PVT LT. Avl Lmt: Rs 23,760.28. " +
                "To dispute, call 18002662/SMS BLOCK 1111 to 9215676766. To convert this txn to EMI give a missed call on 9924667667. " +
                "Know more about EMI conversion at https://icici.co/ICICIT/a/XXXXXXXX",
        )
        assertEquals(1_545_000L, t.amountPaise)
        assertEquals("1111", t.last4)
        assertEquals("CULT FIT PVT LT", t.merchantRaw)
        assertEquals(LocalDate.of(2026, 11, 29), t.date)
        assertEquals(TxnType.DEBIT, t.type)
    }

    @Test fun `icici spent on at with lakh grouping in limit`() {
        val t = ok(
            "JD-ICICIT-S",
            "Rs 13,604.00 spent on ICICI Bank Card XX1111 on 07-Sep-26 at AMAZON PAY IN E. Avl Lmt: Rs 1,14,524.00. To dispute, call 18002662",
        )
        assertEquals(1_360_400L, t.amountPaise)
        assertEquals("AMAZON PAY IN E", t.merchantRaw)
        assertEquals(LocalDate.of(2026, 9, 7), t.date)
    }

    @Test fun `icici refunds`() {
        val a = ok("JD-ICICIT-S", "SPOTIFY refund of Rs 2.00 credited to your ICICI Bank Credit Card XX1111 on 15-OCT-26.")
        assertEquals(TxnType.REFUND, a.type)
        assertEquals(200L, a.amountPaise)
        assertEquals("SPOTIFY", a.merchantRaw)
        assertEquals(LocalDate.of(2026, 10, 15), a.date)

        val b = ok("JD-ICICIT-S", "Myntra refund of Rs 1,055.00 credited to ICICI Bank Credit Card XX1111 on 14-OCT-26. Revised total due Rs 0, minimum due Rs .00")
        assertEquals(TxnType.REFUND, b.type)
        assertEquals(105_500L, b.amountPaise)
        assertEquals("Myntra", b.merchantRaw)
        assertEquals(LocalDate.of(2026, 10, 14), b.date)
    }

    @Test fun `icici standing instruction notice is ignored`() {
        val body = "Payment of INR 119.00 towards Merchant Spotify to be debited from ICICI Bank Credit Card 1111, as per Standing Instruction " +
            "XXXXXXXXXX, is due by 30/11/2026. To cancel this debit or your Standing Instructions, visit www.icici.bank.in - Personal - " +
            "Cards - Manage Standing Instructions. Call 1800 1080 for queries."
        assertTrue(registry.parse("BP-ICICIT-T", body, now)!!.second is ParseResult.Ignored)
    }
}
