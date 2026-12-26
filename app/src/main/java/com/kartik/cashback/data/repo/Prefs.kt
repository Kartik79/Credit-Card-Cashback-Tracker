package com.kartik.cashback.data.repo

import android.content.Context
import com.kartik.cashback.domain.parser.SenderAllowlist

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var lastSmsId: Long
        get() = sp.getLong("lastSmsId", 0L)
        set(v) = sp.edit().putLong("lastSmsId", v).apply()

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    /** Regex patterns matched against the sender ID after the operator prefix. */
    var senderPatterns: List<String>
        get() = sp.getString("senderPatterns", null)?.split("\n")?.filter { it.isNotBlank() }
            ?: SenderAllowlist.DEFAULT_PATTERNS
        set(v) = sp.edit().putString("senderPatterns", v.joinToString("\n")).apply()
}
