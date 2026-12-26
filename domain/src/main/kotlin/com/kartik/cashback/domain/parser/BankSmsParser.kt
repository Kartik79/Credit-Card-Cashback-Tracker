package com.kartik.cashback.domain.parser

import com.kartik.cashback.domain.model.Bank
import com.kartik.cashback.domain.model.ParseResult
import java.time.Instant

interface BankSmsParser {
    val bank: Bank
    fun canHandle(sender: String, body: String): Boolean
    fun parse(sender: String, body: String, receivedAt: Instant): ParseResult
}

internal val OTP_REGEX = Regex("""\bOTP\b""", RegexOption.IGNORE_CASE)

/** Words that mark non-transaction messages we deliberately drop. */
internal val NON_TXN_REGEX = Regex(
    """payment (of .+ )?(has been )?received|thank you for (the )?payment|statement|minimum amount due|""" +
        """total amount due|offer|apply now|\bkyc\b""",
    RegexOption.IGNORE_CASE,
)

internal val REFUND_REGEX = Regex("""refund|revers(ed|al)|credited back""", RegexOption.IGNORE_CASE)

internal val SPEND_HINT_REGEX = Regex("""\b(spent|used at|debited|purchase)\b""", RegexOption.IGNORE_CASE)

/**
 * Shared flow: OTP -> Ignored, then bank templates, then classify leftovers.
 * Banks send an OTP SMS (with amount and merchant) before the transaction SMS.
 * Skipping every OTP message prevents counting the same purchase twice.
 */
internal abstract class TemplateParser(override val bank: Bank, private val senderToken: String) : BankSmsParser {

    abstract fun matchTemplates(body: String, receivedAt: Instant): ParseResult.Success?

    override fun canHandle(sender: String, body: String): Boolean =
        sender.contains(senderToken, ignoreCase = true)

    override fun parse(sender: String, body: String, receivedAt: Instant): ParseResult {
        if (OTP_REGEX.containsMatchIn(body)) return ParseResult.Ignored("OTP message")
        matchTemplates(body, receivedAt)?.let { return it }
        if (REFUND_REGEX.containsMatchIn(body)) {
            return ParseResult.Failed("Refund/reversal template not known yet")
        }
        if (NON_TXN_REGEX.containsMatchIn(body)) return ParseResult.Ignored("Not a transaction")
        if (SPEND_HINT_REGEX.containsMatchIn(body)) return ParseResult.Failed("Looks like a spend but no template matched")
        return ParseResult.Ignored("Not a transaction")
    }
}
