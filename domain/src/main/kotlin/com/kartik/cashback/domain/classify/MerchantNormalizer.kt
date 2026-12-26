package com.kartik.cashback.domain.classify

object MerchantNormalizer {

    /** Gateway prefixes. The text after the star is usually the real merchant. */
    private val GATEWAY_PREFIX = Regex("""^(PAYU|RAZORPAY|BILLDESK|PAYTM|CCAVENUE|CASHFREE|PHONEPE)\s*\*\s*""")

    /** Alias table: any normalized name matching the pattern becomes the canonical name. */
    private val ALIASES: List<Pair<Regex, String>> = listOf(
        Regex("""\b(AMAZON|AMZN)\b""") to "AMAZON",
        Regex("""\bFLIPKART\b""") to "FLIPKART",
        Regex("""\bZOMATO\b""") to "ZOMATO",
        Regex("""\b(BLINKIT|BLINK COMMERCE)\b""") to "BLINKIT",
        Regex("""\bZEPTO\b""") to "ZEPTO",
    )

    fun normalize(raw: String, extraAliases: List<Pair<Regex, String>> = emptyList()): String {
        var s = raw.uppercase().trim()
        s = GATEWAY_PREFIX.replace(s, "")
        s = s.replace(Regex("""[^A-Z0-9 ]"""), " ")
        s = s.replace(Regex("""\s+"""), " ").trim()
        for ((pattern, canonical) in extraAliases + ALIASES) {
            if (pattern.containsMatchIn(s)) return canonical
        }
        return s
    }
}
