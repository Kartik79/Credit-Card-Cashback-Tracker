package com.kartik.cashback.domain.parser

import com.kartik.cashback.domain.model.Bank
import com.kartik.cashback.domain.model.ParseResult
import java.time.Instant

class ParserRegistry(
    private val allowlist: SenderAllowlist = SenderAllowlist(),
    private val parsers: List<BankSmsParser> = listOf(HsbcParser(), IciciParser()),
) {
    fun isBankSender(sender: String): Boolean = allowlist.matches(sender)

    fun bankFor(sender: String, body: String): Bank? =
        parsers.firstOrNull { it.canHandle(sender, body) }?.bank

    /** Returns null when the sender is not allowlisted or no parser claims it. */
    fun parse(sender: String, body: String, receivedAt: Instant): Pair<Bank, ParseResult>? {
        if (!allowlist.matches(sender)) return null
        val parser = parsers.firstOrNull { it.canHandle(sender, body) } ?: return null
        return parser.bank to parser.parse(sender, body, receivedAt)
    }
}
