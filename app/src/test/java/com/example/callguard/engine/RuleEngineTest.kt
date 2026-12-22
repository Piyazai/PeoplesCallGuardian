package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class RuleEngineTest {

    private val classifier = NumberClassifier(listOf("10", "571", "575", "531"))

    private val zhejiangShaoxing = PhoneRecord("浙江", "绍兴", "312000", "575", Carrier.CTCC)
    private val shandongJinan = PhoneRecord("山东", "济南", "250000", "531", Carrier.CUCC)
    private val virtualRecord = PhoneRecord("广东", "深圳", "518000", "755", Carrier.CMCC_VIRTUAL)

    private fun engine(
        config: RuleConfig = RuleConfig(),
        lookup: (String) -> PhoneRecord? = { null }
    ) = RuleEngine(config, MobileLookup { lookup(it) })

    @Test
    fun contactAlwaysAllowed() {
        val decision = engine().decide(classifier.classify("13800138000"), isContact = true)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.CONTACT, decision.reason)
    }

    @Test
    fun disabledRuleAllowsEverything() {
        val decision = engine(RuleConfig(enabled = false)).decide(classifier.classify("+14155552671"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.DISABLED, decision.reason)
    }

    @Test
    fun whitelistNumberWins() {
        val config = RuleConfig(whitelistNumbers = setOf("13800138000"))
        val decision = engine(config).decide(classifier.classify("13800138000"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.WHITELIST_NUMBER, decision.reason)
    }

    @Test
    fun mobileProvinceWhitelist() {
        val config = RuleConfig(whitelistProvinces = setOf("浙江"), defaultAction = Action.BLOCK)
        val engine = engine(config) { if (it == "1895750") zhejiangShaoxing else shandongJinan }
        val allowed = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.ALLOW, allowed.action)
        assertEquals(Reason.WHITELIST_PROVINCE, allowed.reason)
        assertEquals("cn:浙江", allowed.detail)
        val blocked = engine.decide(classifier.classify("13953101234"), false)
        assertEquals(Action.BLOCK, blocked.action)
        assertEquals(Reason.NOT_IN_WHITELIST, blocked.reason)
    }

    @Test
    fun mobileCityWhitelist() {
        val config = RuleConfig(whitelistCities = setOf("浙江|绍兴"))
        val engine = engine(config) { zhejiangShaoxing }
        val decision = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.WHITELIST_CITY, decision.reason)
        assertEquals("cn:浙江|绍兴", decision.detail)
    }

    @Test
    fun virtualCarrierCanBeBlocked() {
        val config = RuleConfig(blockVirtualCarrier = true, whitelistProvinces = setOf("广东"))
        val engine = engine(config) { virtualRecord }
        val decision = engine.decide(classifier.classify("13800138000"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLOCK_VIRTUAL_CARRIER, decision.reason)
    }

    @Test
    fun numberNotFoundUsesFallback() {
        val config = RuleConfig(notFoundAction = Action.ALLOW)
        val decision = engine(config).decide(classifier.classify("13800138000"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.NUMBER_NOT_FOUND, decision.reason)
        assertEquals("", decision.detail)
    }

    @Test
    fun landlineAreaCodeWhitelist() {
        val config = RuleConfig(whitelistAreaCodes = setOf("571"), defaultAction = Action.BLOCK)
        val engine = engine(config)
        assertEquals(Action.ALLOW, engine.decide(classifier.classify("057188886666"), false).action)
        val blocked = engine.decide(classifier.classify("01088886666"), false)
        assertEquals(Action.BLOCK, blocked.action)
        assertEquals(Reason.NOT_IN_WHITELIST, blocked.reason)
        assertEquals("area:010", blocked.detail)
    }

    @Test
    fun typePolicies() {
        val strict = RuleConfig(
            blockInternational = true,
            blockTollFree = true,
            blockServiceShort = true,
            blockHidden = true
        )
        val engine = engine(strict)
        assertEquals(Reason.BLOCK_INTERNATIONAL, engine.decide(classifier.classify("+14165552671"), false).reason)
        assertEquals(Reason.BLOCK_TOLL_FREE, engine.decide(classifier.classify("4008000000"), false).reason)
        assertEquals(Reason.BLOCK_SERVICE_SHORT, engine.decide(classifier.classify("95588"), false).reason)
        assertEquals(Reason.BLOCK_HIDDEN, engine.decide(classifier.classify(null), false).reason)

        val loose = RuleConfig(
            blockInternational = false,
            blockTollFree = false,
            blockServiceShort = false,
            blockHidden = false
        )
        val looseEngine = engine(loose)
        assertEquals(Action.ALLOW, looseEngine.decide(classifier.classify("+14165552671"), false).action)
        assertEquals(Action.ALLOW, looseEngine.decide(classifier.classify("4008000000"), false).action)
        assertEquals(Action.ALLOW, looseEngine.decide(classifier.classify("95588"), false).action)
        assertEquals(Action.ALLOW, looseEngine.decide(classifier.classify(null), false).action)
    }

    @Test
    fun allowedTypePoliciesRecordWhy() {
        val loose = RuleConfig(
            blockInternational = false,
            blockTollFree = false,
            blockServiceShort = false,
            blockHidden = false
        )
        val engine = engine(loose)
        assertEquals("allowed:international", engine.decide(classifier.classify("+85212345678"), false).detail)
        assertEquals("allowed:toll_free", engine.decide(classifier.classify("4008000000"), false).detail)
        assertEquals("allowed:service_short", engine.decide(classifier.classify("95588"), false).detail)
        assertEquals("allowed:hidden", engine.decide(classifier.classify(null), false).detail)
        assertEquals("intl:HK", engine(RuleConfig()).decide(classifier.classify("+85212345678"), false).detail)
    }

    @Test
    fun unclassifiedUsesFallback() {
        val config = RuleConfig(unclassifiedAction = Action.SILENCE)
        val decision = engine(config).decide(classifier.classify("88886666"), false)
        assertEquals(Action.SILENCE, decision.action)
        assertEquals(Reason.UNCLASSIFIED, decision.reason)
    }
}
