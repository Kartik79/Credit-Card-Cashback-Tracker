package com.kartik.cashback.domain.parser

import com.kartik.cashback.domain.model.Bank
import com.kartik.cashback.domain.model.ParseResult
import com.kartik.cashback.domain.model.ParsedTxn
import com.kartik.cashback.domain.model.TxnType
import java.time.Instant

internal class HsbcParser : TemplateParser(Bank.HSBC, "HSBC") {

    /**
     * Real sample:
     * "HSBC Credit Card xx2222 used at SWIGGY GROCERY for INR 231.00 on 15/12/26. Avl limit INR 175451.55; due INR 16548.45. ..."
     */
    private val usedAt = Regex(
        """HSBC Credit Card xx(\d{4}) used at (.+?) for (INR|RS\.?|₹|[A-Z]{3})\s*([\d,]+(?:\.\d+)?) on (\S+?)\.""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    override fun matchTemplates(body: String, receivedAt: Instant): ParseResult.Success? {
        val m = usedAt.find(body) ?: return null
        val (last4, merchant, cur, amt, date) = m.destructured
        val paise = AmountParser.toPaise(amt) ?: return null
        val parsedDate = DateParser.parse(date) ?: return null
        val currency = AmountParser.normalizeCurrency(cur)
        return ParseResult.Success(
            ParsedTxn(
                amountPaise = paise,
                last4 = last4,
                merchantRaw = merchant.trim(),
                date = parsedDate,
                type = TxnType.DEBIT,
                channel = null,
                currency = currency,
                international = currency != "INR",
            ),
        )
    }
}
