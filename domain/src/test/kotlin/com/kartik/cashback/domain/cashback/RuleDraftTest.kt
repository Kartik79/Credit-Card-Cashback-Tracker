package com.kartik.cashback.domain.cashback

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class RuleDraftTest {
    @Test fun `default rule sets survive a trip through the form`() {
        listOf(DefaultRules.HSBC_LIVE_PLUS, DefaultRules.ICICI_AMAZON_PAY).forEach { rs ->
            val back = (RuleDrafts.toRuleSet(RuleDrafts.fromRuleSet(rs)) as DraftResult.Valid).ruleSet
            assertEquals(rs.rules.map { it.id to it.rateBps }, back.rules.map { it.id to it.rateBps })
            assertEquals(rs.capGroups, back.capGroups)
            assertEquals(rs.exclusions.categories.toSet(), back.exclusions.categories.toSet())
            assertEquals(rs.rules.map { it.enabled }, back.rules.map { it.enabled })
        }
    }

    @Test fun `form edits change the engine result`() {
        val draft = RuleDrafts.fromRuleSet(DefaultRules.ICICI_AMAZON_PAY)
        val edited = draft.copy(rules = draft.rules.map { if (it.id == "amazon-5") it.copy(ratePercent = "7.5", capRupees = "100") else it })
        val rs = (RuleDrafts.toRuleSet(edited) as DraftResult.Valid).ruleSet
        val r = rs.rules.first { it.id == "amazon-5" }
        assertEquals(750, r.rateBps)
        assertEquals(10_000L, r.capPerCyclePaise)
    }

    @Test fun `grouped cap is stored once in capGroups`() {
        val draft = RuleDrafts.fromRuleSet(DefaultRules.HSBC_LIVE_PLUS)
        val rs = (RuleDrafts.toRuleSet(draft) as DraftResult.Valid).ruleSet
        assertEquals(mapOf("accelerated" to 120_000L), rs.capGroups)
        assertTrue(rs.rules.filter { it.capGroup == "accelerated" }.all { it.capPerCyclePaise == null })
    }

    @Test fun `invalid input reports errors`() {
        val d = RuleDrafts.fromRuleSet(DefaultRules.ICICI_AMAZON_PAY)
        val bad = d.copy(rules = d.rules.map { it.copy(ratePercent = "abc", priority = "x") })
        val res = RuleDrafts.toRuleSet(bad)
        assertTrue(res is DraftResult.Invalid)
        assertTrue((res as DraftResult.Invalid).errors.any { "rate" in it })
        assertTrue(RuleDrafts.toRuleSet(d.copy(rules = d.rules.map { it.copy(ratePercent = "1.555") })) is DraftResult.Invalid)
        assertTrue(RuleDrafts.toRuleSet(d.copy(rules = d.rules.map { it.copy(ratePercent = "150") })) is DraftResult.Invalid)
    }

    @Test fun `percent text formatting`() {
        val d = RuleDrafts.fromRuleSet(DefaultRules.HSBC_LIVE_PLUS)
        assertEquals(listOf("10", "10", "1.5"), d.rules.map { it.ratePercent })
        assertEquals("1200", d.rules.first().capRupees)
    }
}
