package com.kartik.cashback.domain.parser

import com.kartik.cashback.domain.model.Bank
import com.kartik.cashback.domain.model.ParseResult
import com.kartik.cashback.domain.model.ParsedTxn
import com.kartik.cashback.domain.model.TxnType
import java.time.Instant

internal class IciciParser : TemplateParser(Bank.ICICI, "ICICI") {

    /**
     * Real sample:
     * "NR 159.00 spent using ICICI Bank Card XX1111 on 15-Dec-26 on AMAZON PAY IN G. Avl Limit: INR 29,357.48. ..."
     */
    private val spentUsing = Regex(
        """^\s*(INR|NR|RS\.?|₹|[A-Z]{3})\s*([\d,]+(?:\.\d+)?)\s+spent using ICICI Bank Card XX(\d{4}) on (\S+) on (.+?)\.\s*Avl Limit""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    /**
     * Real sample:
     * "Rs 15,450.00 spent on ICICI Bank Card XX1111 on 29-Nov-26 at CULT FIT PVT LT. Avl Lmt: Rs 23,760.28. ..."
     */
    private val spentOnAt = Regex(
        """^\s*(INR|NR|RS\.?|₹|[A-Z]{3})\s*([\d,]+(?:\.\d+)?)\s+spent on ICICI Bank Card XX(\d{4}) on (\S+) at (.+?)\.\s*Avl Lmt""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    /**
     * Real samples:
     * "SPOTIFY refund of Rs 2.00 credited to your ICICI Bank Credit Card XX1111 on 15-OCT-26."
     * "Myntra refund of Rs 1,055.00 credited to ICICI Bank Credit Card XX1111 on 14-OCT-26. Revised total due ..."
     */
    private val refund = Regex(
        """^\s*(.+?) refund of (INR|RS\.?|₹|[A-Z]{3})\s*([\d,]+(?:\.\d+)?) credited to (?:your )?ICICI Bank Credit Card XX(\d{4}) on ([^\s.]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    /**
     * Advance notice for an auto-debit, not a charge. The charge arrives as its own spend SMS.
     * Real sample: "Payment of INR 119.00 towards Merchant Spotify to be debited from ICICI Bank Credit Card 1111,
     * as per Standing Instruction ..., is due by 30/11/2026. ..."
     */
    private val standingInstructionNotice = Regex("""to be debited .*Standing Instruction""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    override fun parse(sender: String, body: String, receivedAt: Instant): ParseResult {
        if (standingInstructionNotice.containsMatchIn(body)) return ParseResult.Ignored("Standing instruction notice")
        return super.parse(sender, body, receivedAt)
    }

    override fun matchTemplates(body: String, receivedAt: Instant): ParseResult.Success? {
        spentUsing.find(body)?.let { m ->
            val (cur, amt, last4, date, merchant) = m.destructured
            return build(cur, amt, last4, date, merchant, TxnType.DEBIT)
        }
        spentOnAt.find(body)?.let { m ->
            val (cur, amt, last4, date, merchant) = m.destructured
            return build(cur, amt, last4, date, merchant, TxnType.DEBIT)
        }
        refund.find(body)?.let { m ->
            val (merchant, cur, amt, last4, date) = m.destructured
            return build(cur, amt, last4, date, merchant, TxnType.REFUND)
        }
        return null
    }

    private fun build(cur: String, amt: String, last4: String, date: String, merchant: String, type: TxnType): ParseResult.Success? {
        val paise = AmountParser.toPaise(amt) ?: return null
        val parsedDate = DateParser.parse(date) ?: return null
        val currency = AmountParser.normalizeCurrency(cur)
        return ParseResult.Success(
            ParsedTxn(
                amountPaise = paise,
                last4 = last4,
                merchantRaw = merchant.trim(),
                date = parsedDate,
                type = type,
                channel = null,
                currency = currency,
                international = currency != "INR",
            ),
        )
    }
}
