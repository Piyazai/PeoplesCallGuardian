package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * 用真实号段库串起"分类 -> 查库 -> 规则"整条链路，
 * 覆盖单元测试里用假数据覆盖不到的真实数据边界。
 */
class IntegrationTest {

    companion object {
        private lateinit var dat: PhoneDat
        private lateinit var classifier: NumberClassifier
        private lateinit var usRegions: UsRegions

        @JvmStatic
        @BeforeClass
        fun load() {
            val file = File("src/main/assets/phone.dat")
            assertTrue("找不到 phone.dat：" + file.absolutePath, file.exists())
            dat = PhoneDat(file.readBytes())
            classifier = NumberClassifier(dat.areaCodeIndex().keys)

            val usFile = File("src/main/assets/us_regions.txt")
            assertTrue("找不到 us_regions.txt：" + usFile.absolutePath, usFile.exists())
            usRegions = UsRegions.parse(usFile.readText())
        }
    }

    private fun engine(config: RuleConfig) = RuleEngine.withPhoneDat(config, dat, usRegions)

    @Test
    fun provinceWhitelistWithRealData() {
        val engine = engine(RuleConfig(whitelistProvinces = setOf("浙江"), defaultAction = Action.BLOCK))

        val allowed = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.ALLOW, allowed.action)
        assertEquals(Reason.WHITELIST_PROVINCE, allowed.reason)

        val blocked = engine.decide(classifier.classify("13800138000"), false)
        assertEquals(Action.BLOCK, blocked.action)
        assertEquals(Reason.NOT_IN_WHITELIST, blocked.reason)
    }

    @Test
    fun cityWhitelistWithRealData() {
        val engine = engine(RuleConfig(whitelistCities = setOf("浙江|绍兴"), defaultAction = Action.BLOCK))
        val decision = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.WHITELIST_CITY, decision.reason)
    }

    @Test
    fun landlineAreaCodeWithRealData() {
        val engine = engine(RuleConfig(whitelistAreaCodes = setOf("571"), defaultAction = Action.BLOCK))
        assertEquals(Action.ALLOW, engine.decide(classifier.classify("057188886666"), false).action)
        assertEquals(Action.BLOCK, engine.decide(classifier.classify("01088886666"), false).action)
    }

    @Test
    fun everyAreaCodeFromDataIsRecognised() {
        val codes = dat.areaCodeIndex().keys
        assertTrue("区号表为空", codes.isNotEmpty())
        for (code in codes) {
            val info = classifier.classify("0" + code + "88886666")
            assertEquals("区号 0" + code + " 未被识别为固话", NumberKind.LANDLINE, info.kind)
            assertEquals(code, info.areaCode)
        }
    }

    @Test
    fun knownPrefixesResolve() {
        for (prefix in listOf("1300000", "1895750", "1999979")) {
            assertNotNull("号段 " + prefix + " 查不到", dat.find(prefix))
        }
    }

    @Test
    fun contactBeatsWhitelistRules() {
        val engine = engine(RuleConfig(defaultAction = Action.BLOCK))
        val decision = engine.decide(classifier.classify("13800138000"), isContact = true)
        assertEquals(Action.ALLOW, decision.action)
        assertEquals(Reason.CONTACT, decision.reason)
    }

    @Test
    fun regionBlacklistWithRealData() {
        val mobileRecord = dat.find("1895750")
        assertNotNull("号段 1895750 查不到", mobileRecord)
        val landlineCities = dat.areaCodeIndex()["571"].orEmpty()
        assertTrue("区号 571 没有归属城市", landlineCities.isNotEmpty())
        val blocked = setOf(mobileRecord!!.province, landlineCities.first().province)

        val engine = engine(
            RuleConfig(
                blacklistProvinces = blocked,
                whitelistProvinces = blocked,
                defaultAction = Action.BLOCK
            )
        )

        val mobile = engine.decide(classifier.classify("18957509123"), false)
        assertEquals(Action.BLOCK, mobile.action)
        assertEquals(Reason.BLACKLIST_REGION, mobile.reason)

        val landline = engine.decide(classifier.classify("057188886666"), false)
        assertEquals(Action.BLOCK, landline.action)
        assertEquals(Reason.BLACKLIST_REGION, landline.reason)

        val contact = engine.decide(classifier.classify("18957509123"), isContact = true)
        assertEquals(Action.ALLOW, contact.action)
        assertEquals(Reason.CONTACT, contact.reason)
    }

    @Test
    fun usRulesWithRealData() {
        val engine = engine(
            RuleConfig(
                blacklistUsStates = setOf("NY"),
                whitelistUsStates = setOf("CT"),
                whitelistUsCities = setOf("WA|Seattle"),
                defaultAction = Action.BLOCK
            )
        )

        // 212 整个区号都是纽约市：区号级兜底，州在黑名单里
        val newYork = engine.decide(classifier.classify("+12125552671"), false)
        assertEquals(Action.BLOCK, newYork.action)
        assertEquals(Reason.BLACKLIST_REGION, newYork.reason)
        assertEquals("us:NY", newYork.detail)

        // 206-215：西雅图，在城市白名单里
        val seattle = engine.decide(classifier.classify("2062151234"), false)
        assertEquals(Action.ALLOW, seattle.action)
        assertEquals(Reason.WHITELIST_US_CITY, seattle.reason)
        assertEquals("us:WA|Seattle", seattle.detail)

        // 203-320：交换局前两位兜底到斯坦福，州在白名单里
        val stamford = engine.decide(classifier.classify("+12033201234"), false)
        assertEquals(Action.ALLOW, stamford.action)
        assertEquals(Reason.WHITELIST_US_STATE, stamford.reason)
        assertEquals("us:CT", stamford.detail)

        // 206-230：同州的其他城市不在白名单里
        val mercer = engine.decide(classifier.classify("2062301234"), false)
        assertEquals(Action.BLOCK, mercer.action)
        assertEquals(Reason.NOT_IN_WHITELIST, mercer.reason)
        assertEquals("us:WA|Mercer Island", mercer.detail)

        // 加拿大号码仍然按境外处理
        val canada = engine.decide(classifier.classify("+14165552671"), false)
        assertEquals(Reason.BLOCK_INTERNATIONAL, canada.reason)
    }

    @Test
    fun usNumberListsMatchBothForms() {
        val national = engine(RuleConfig(blacklistNumbers = setOf("2062151234")))
        assertEquals(
            Reason.BLACKLIST_NUMBER,
            national.decide(classifier.classify("+12062151234"), false).reason
        )
        val e164 = engine(RuleConfig(blacklistNumbers = setOf("+1 206 215 1234")))
        assertEquals(
            Reason.BLACKLIST_NUMBER,
            e164.decide(classifier.classify("2062151234"), false).reason
        )
    }

    @Test
    fun usNumberWithoutAreaCodeDataUsesFallback() {
        // 999 不是已分配的区号
        val engine = engine(RuleConfig(notFoundAction = Action.SILENCE, defaultAction = Action.BLOCK))
        val decision = engine.decide(classifier.classify("+19995552671"), false)
        assertEquals(Action.SILENCE, decision.action)
        assertEquals(Reason.NUMBER_NOT_FOUND, decision.reason)
    }
}
