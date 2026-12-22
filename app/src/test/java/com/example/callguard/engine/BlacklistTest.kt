package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class BlacklistTest {

    private val classifier = NumberClassifier(listOf("10", "571", "575"))

    private fun engine(config: RuleConfig) = RuleEngine(config, MobileLookup { null })

    @Test
    fun blacklistBeatsContactAndWhitelist() {
        val config = RuleConfig(
            whitelistNumbers = setOf("13800138000"),
            blacklistNumbers = setOf("13800138000")
        )
        val decision = engine(config).decide(classifier.classify("13800138000"), isContact = true)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_NUMBER, decision.reason)
        assertEquals("", decision.detail)
    }

    @Test
    fun blacklistPrefixBlocksTollFree() {
        val config = RuleConfig(blacklistNumbers = setOf("400*"))
        val decision = engine(config).decide(classifier.classify("4008000000"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_NUMBER, decision.reason)
        assertEquals("prefix:400*", decision.detail)
    }

    @Test
    fun blacklistAcceptsFormattedAndInternationalEntries() {
        val engine = engine(
            RuleConfig(blacklistNumbers = setOf("+86 138 0013-8000", "+14155552671"))
        )
        assertEquals(Action.BLOCK, engine.decide(classifier.classify("13800138000"), false).action)
        assertEquals(Action.BLOCK, engine.decide(classifier.classify("+14155552671"), false).action)
    }

    @Test
    fun blacklistIgnoredWhenRulesDisabled() {
        val config = RuleConfig(enabled = false, blacklistNumbers = setOf("13800138000"))
        val decision = engine(config).decide(classifier.classify("13800138000"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.DISABLED, decision.reason)
    }

    @Test
    fun hiddenNumberNeverHitsBlacklist() {
        val config = RuleConfig(blacklistNumbers = setOf("*", "000"))
        val decision = engine(config).decide(classifier.classify(null), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.UNCLASSIFIED, decision.reason)
    }

    @Test
    fun otherNumbersKeepTheirDecision() {
        val config = RuleConfig(
            blacklistNumbers = setOf("13800138000"),
            whitelistAreaCodes = setOf("571"),
            defaultAction = Action.BLOCK
        )
        val engine = engine(config)
        assertEquals(Action.BLOCK, engine.decide(classifier.classify("01088886666"), false).action)
        assertEquals(
            Reason.NOT_IN_WHITELIST,
            engine.decide(classifier.classify("01088886666"), false).reason
        )
    }

    @Test
    fun whitelistPrefixAllowsWholeRange() {
        val config = RuleConfig(whitelistNumbers = setOf("0571*"), defaultAction = Action.BLOCK)
        val decision = engine(config).decide(classifier.classify("057188886666"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.WHITELIST_NUMBER, decision.reason)
        assertEquals("prefix:0571*", decision.detail)
    }
}
