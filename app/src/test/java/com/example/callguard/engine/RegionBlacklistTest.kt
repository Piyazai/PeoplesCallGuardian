package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class RegionBlacklistTest {

    private val classifier = NumberClassifier(listOf("10", "571", "575", "551"))

    private val zhejiangShaoxing = PhoneRecord("浙江", "绍兴", "312000", "575", Carrier.CTCC)
    private val shandongJinan = PhoneRecord("山东", "济南", "250000", "531", Carrier.CUCC)

    /** 0551 同时属于合肥与巢湖，用来验证"任一城市命中即拦截"。 */
    private val hefei = CityRef("安徽", "合肥")
    private val chaohu = CityRef("安徽", "巢湖")

    private fun engine(
        config: RuleConfig,
        areaCities: Map<String, List<CityRef>> = emptyMap(),
        lookup: (String) -> PhoneRecord? = { null }
    ) = RuleEngine(config, MobileLookup { lookup(it) }, AreaCodeLookup { areaCities[it].orEmpty() })

    @Test
    fun mobileProvinceBlocked() {
        val engine = engine(RuleConfig(blacklistProvinces = setOf("浙江"))) { zhejiangShaoxing }
        val decision = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_REGION, decision.reason)
        assertEquals("cn:浙江", decision.detail)
    }

    @Test
    fun mobileCityBlocked() {
        val engine = engine(RuleConfig(blacklistCities = setOf("浙江|绍兴"))) { zhejiangShaoxing }
        val decision = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_REGION, decision.reason)
        assertEquals("cn:浙江|绍兴", decision.detail)
    }

    @Test
    fun otherProvinceKeepsDecision() {
        val config = RuleConfig(blacklistProvinces = setOf("浙江"), defaultAction = Action.BLOCK)
        val engine = engine(config) { shandongJinan }
        val decision = engine.decide(classifier.classify("13953101234"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.NOT_IN_WHITELIST, decision.reason)
        assertEquals("cn:山东|济南", decision.detail)
    }

    @Test
    fun landlineBlockedByProvince() {
        val engine = engine(
            RuleConfig(blacklistProvinces = setOf("浙江")),
            areaCities = mapOf("571" to listOf(CityRef("浙江", "杭州")))
        )
        val decision = engine.decide(classifier.classify("057188886666"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_REGION, decision.reason)
        assertEquals("cn:浙江;area=0571", decision.detail)
    }

    @Test
    fun landlineBlockedWhenAnyCityOfAreaCodeMatches() {
        val engine = engine(
            RuleConfig(blacklistCities = setOf("安徽|巢湖")),
            areaCities = mapOf("551" to listOf(hefei, chaohu))
        )
        val decision = engine.decide(classifier.classify("055188886666"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_REGION, decision.reason)
        assertEquals("cn:安徽|巢湖;area=0551", decision.detail)
    }

    @Test
    fun landlineWithoutAreaCodeMappingNotAffected() {
        val config = RuleConfig(blacklistProvinces = setOf("浙江"), whitelistAreaCodes = setOf("571"))
        val decision = engine(config).decide(classifier.classify("057188886666"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.WHITELIST_AREA_CODE, decision.reason)
        assertEquals("area:0571", decision.detail)
    }

    @Test
    fun contactWinsOverRegionBlacklist() {
        val engine = engine(RuleConfig(blacklistProvinces = setOf("浙江"))) { zhejiangShaoxing }
        val decision = engine.decide(classifier.classify("18957509123"), isContact = true)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.CONTACT, decision.reason)
    }

    @Test
    fun numberWhitelistWinsOverRegionBlacklist() {
        val config = RuleConfig(
            blacklistProvinces = setOf("浙江"),
            whitelistNumbers = setOf("18957509123")
        )
        val engine = engine(config) { zhejiangShaoxing }
        val decision = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.WHITELIST_NUMBER, decision.reason)
    }

    @Test
    fun regionBlacklistBeatsRegionWhitelist() {
        val config = RuleConfig(
            blacklistProvinces = setOf("浙江"),
            whitelistProvinces = setOf("浙江"),
            whitelistCities = setOf("浙江|绍兴")
        )
        val engine = engine(config) { zhejiangShaoxing }
        val decision = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.BLOCK, decision.action)
        assertEquals(Reason.BLACKLIST_REGION, decision.reason)
    }

    @Test
    fun numberBlacklistReasonWinsOverRegion() {
        val config = RuleConfig(
            blacklistNumbers = setOf("18957509123"),
            blacklistProvinces = setOf("浙江")
        )
        val engine = engine(config) { zhejiangShaoxing }
        val decision = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Reason.BLACKLIST_NUMBER, decision.reason)
    }

    @Test
    fun unknownPrefixNotAffected() {
        val config = RuleConfig(blacklistProvinces = setOf("浙江"), notFoundAction = Action.ALLOW)
        val decision = engine(config).decide(classifier.classify("13800138000"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.NUMBER_NOT_FOUND, decision.reason)
    }

    @Test
    fun otherKindsNotAffected() {
        val config = RuleConfig(blacklistProvinces = setOf("浙江"), blockInternational = true)
        val engine = engine(config)
        assertEquals(
            Reason.BLOCK_INTERNATIONAL,
            engine.decide(classifier.classify("+14165552671"), false).reason
        )
        assertEquals(Action.ALLOW, engine.decide(classifier.classify("4008000000"), false).action)
        assertEquals(Action.ALLOW, engine.decide(classifier.classify(null), false).action)
    }

    @Test
    fun disabledRuleIgnoresRegionBlacklist() {
        val config = RuleConfig(enabled = false, blacklistProvinces = setOf("浙江"))
        val engine = engine(config) { zhejiangShaoxing }
        val decision = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.DISABLED, decision.reason)
    }

    @Test
    fun virtualCarrierStillBlockedAfterRegionCheck() {
        val virtual = PhoneRecord("广东", "深圳", "518000", "755", Carrier.CMCC_VIRTUAL)
        val config = RuleConfig(blockVirtualCarrier = true, whitelistProvinces = setOf("广东"))
        val engine = engine(config) { virtual }
        val decision = engine.decide(classifier.classify("13800138000"), false)
        assertEquals(Reason.BLOCK_VIRTUAL_CARRIER, decision.reason)
        assertEquals("carrier:CMCC_VIRTUAL", decision.detail)
    }
}
