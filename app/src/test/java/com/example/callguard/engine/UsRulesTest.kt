package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Test

/** 美国号码的规则层：归属地黑名单 / 白名单、名单双形式匹配、与号码类型策略的关系。 */
class UsRulesTest {

    private val classifier = NumberClassifier(listOf("10", "571"))

    private val sanFrancisco = UsRegion("CA", "San Francisco")
    private val newYork = UsRegion("NY", "New York")
    private val boston = UsRegion("MA", null)

    private fun engine(
        config: RuleConfig = RuleConfig(),
        lookup: (String) -> UsRegion? = { null }
    ) = RuleEngine(
        config,
        MobileLookup { null },
        AreaCodeLookup { emptyList() },
        UsRegionLookup { lookup(it) }
    )

    @Test
    fun usStateBlocked() {
        val engine = engine(RuleConfig(blacklistUsStates = setOf("CA"))) { sanFrancisco }
        val decision = engine.decide(classifier.classify("+14155552671"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_REGION, decision.reason)
        assertEquals("us:CA", decision.detail)
    }

    @Test
    fun usCityBlocked() {
        val engine = engine(RuleConfig(blacklistUsCities = setOf("CA|San Francisco"))) { sanFrancisco }
        val decision = engine.decide(classifier.classify("4155552671"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_REGION, decision.reason)
        assertEquals("us:CA|San Francisco", decision.detail)
    }

    @Test
    fun stateOnlyRegionStillMatchesStateBlacklist() {
        val engine = engine(RuleConfig(blacklistUsStates = setOf("MA"))) { boston }
        val decision = engine.decide(classifier.classify("6175552671"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals("us:MA", decision.detail)
    }

    @Test
    fun cityBlacklistNeedsCityData() {
        // 只有州、没有城市数据的号码，匹配不了城市黑名单
        val engine = engine(
            RuleConfig(blacklistUsCities = setOf("MA|Boston"), defaultAction = Action.SILENCE)
        ) { boston }
        val decision = engine.decide(classifier.classify("6175552671"), false)
        assertEquals(Action.SILENCE, decision.action)
        assertEquals(Reason.NOT_IN_WHITELIST, decision.reason)
        assertEquals("us:MA", decision.detail)
    }

    @Test
    fun usStateWhitelist() {
        val config = RuleConfig(whitelistUsStates = setOf("CA"), defaultAction = Action.BLOCK)
        val engine = engine(config) { if (it == "415555") sanFrancisco else newYork }
        val allowed = engine.decide(classifier.classify("4155552671"), false)
        assertEquals(Action.ALLOW, allowed.action)
        assertEquals(Reason.WHITELIST_US_STATE, allowed.reason)
        assertEquals("us:CA", allowed.detail)
        val blocked = engine.decide(classifier.classify("3105552671"), false)
        assertEquals(Action.BLOCK, blocked.action)
        assertEquals(Reason.NOT_IN_WHITELIST, blocked.reason)
        assertEquals("us:NY|New York", blocked.detail)
    }

    @Test
    fun usCityWhitelist() {
        val engine = engine(RuleConfig(whitelistUsCities = setOf("CA|San Francisco"))) { sanFrancisco }
        val decision = engine.decide(classifier.classify("4155552671"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.WHITELIST_US_CITY, decision.reason)
        assertEquals("us:CA|San Francisco", decision.detail)
    }

    @Test
    fun blacklistBeatsWhitelist() {
        val config = RuleConfig(
            blacklistUsStates = setOf("CA"),
            whitelistUsStates = setOf("CA"),
            whitelistUsCities = setOf("CA|San Francisco")
        )
        val engine = engine(config) { sanFrancisco }
        assertEquals(Reason.BLACKLIST_REGION, engine.decide(classifier.classify("4155552671"), false).reason)
    }

    @Test
    fun unknownAreaCodeUsesFallback() {
        val engine = engine(RuleConfig(notFoundAction = Action.SILENCE, defaultAction = Action.BLOCK))
        val decision = engine.decide(classifier.classify("4155552671"), false)
        assertEquals(Action.SILENCE, decision.action)
        assertEquals(Reason.NUMBER_NOT_FOUND, decision.reason)
        assertEquals("", decision.detail)
    }

    @Test
    fun contactWinsOverLocationBlacklist() {
        val engine = engine(RuleConfig(blacklistUsStates = setOf("CA"))) { sanFrancisco }
        val decision = engine.decide(classifier.classify("4155552671"), isContact = true)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.CONTACT, decision.reason)
    }

    @Test
    fun numberListsWinOverLocationRules() {
        val blocked = engine(
            RuleConfig(blacklistNumbers = setOf("4155552671"), blacklistUsStates = setOf("CA"))
        ) { sanFrancisco }
        assertEquals(Reason.BLACKLIST_NUMBER, blocked.decide(classifier.classify("4155552671"), false).reason)

        val allowed = engine(
            RuleConfig(whitelistNumbers = setOf("+1 415 555 2671"), blacklistUsStates = setOf("CA"))
        ) { sanFrancisco }
        assertEquals(Reason.WHITELIST_NUMBER, allowed.decide(classifier.classify("4155552671"), false).reason)
    }

    @Test
    fun numberListsMatchBothForms() {
        val national = engine(RuleConfig(blacklistNumbers = setOf("4155552671")))
        assertEquals(
            Reason.BLACKLIST_NUMBER,
            national.decide(classifier.classify("+14155552671"), false).reason
        )
        val e164 = engine(RuleConfig(blacklistNumbers = setOf("14155552671")))
        assertEquals(
            Reason.BLACKLIST_NUMBER,
            e164.decide(classifier.classify("4155552671"), false).reason
        )
        val prefix = engine(RuleConfig(blacklistNumbers = setOf("415*")))
        assertEquals(
            Reason.BLACKLIST_NUMBER,
            prefix.decide(classifier.classify("+14155552671"), false).reason
        )
    }

    @Test
    fun usTollFreeFollowsTypePolicy() {
        val blocked = engine(RuleConfig(blockTollFree = true))
        assertEquals(Reason.BLOCK_TOLL_FREE, blocked.decide(classifier.classify("+18005552671"), false).reason)
        val allowed = engine(RuleConfig(blockTollFree = false))
        assertEquals(Action.ALLOW, allowed.decide(classifier.classify("+18005552671"), false).action)
        assertEquals("allowed:toll_free", allowed.decide(classifier.classify("+18005552671"), false).detail)
    }

    @Test
    fun canadianNumbersStayInternational() {
        val engine = engine(RuleConfig())
        val decision = engine.decide(classifier.classify("+14165552671"), false)
        assertEquals(Reason.BLOCK_INTERNATIONAL, decision.reason)
        assertEquals("intl:CA", decision.detail)
    }

    @Test
    fun chineseNumbersUnaffected() {
        val engine = engine(RuleConfig(blacklistUsStates = setOf("CA")))
        assertEquals(
            Reason.NUMBER_NOT_FOUND,
            engine.decide(classifier.classify("13800138000"), false).reason
        )
    }

    @Test
    fun disabledRuleIgnoresUsRules() {
        val engine = engine(RuleConfig(enabled = false, blacklistUsStates = setOf("CA"))) { sanFrancisco }
        val decision = engine.decide(classifier.classify("4155552671"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.DISABLED, decision.reason)
    }
}
