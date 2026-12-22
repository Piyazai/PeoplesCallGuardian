package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class NumberClassifierTest {

    private val classifier = NumberClassifier(
        listOf("10", "21", "22", "23", "20", "28", "29", "571", "755", "531", "575", "551", "410")
    )

    @Test
    fun mobile() {
        val info = classifier.classify("13800138000")
        assertEquals(NumberKind.MOBILE, info.kind)
        assertEquals("13800138000", info.normalized)
        assertEquals("1380013", info.mobilePrefix)
    }

    @Test
    fun mobileVariants() {
        assertEquals("13800138000", classifier.classify("+8613800138000").normalized)
        assertEquals("13800138000", classifier.classify("008613800138000").normalized)
        assertEquals("13800138000", classifier.classify("8613800138000").normalized)
        assertEquals("13800138000", classifier.classify("138-0013-8000").normalized)
        assertEquals(NumberKind.MOBILE, classifier.classify("+86 138 0013 8000").kind)
    }

    @Test
    fun landline() {
        val info = classifier.classify("01088886666")
        assertEquals(NumberKind.LANDLINE, info.kind)
        assertEquals("10", info.areaCode)
    }

    @Test
    fun landlineWithThreeDigitAreaCode() {
        val info = classifier.classify("057188886666")
        assertEquals(NumberKind.LANDLINE, info.kind)
        assertEquals("571", info.areaCode)
    }

    @Test
    fun tollFreeAndServiceShort() {
        assertEquals(NumberKind.TOLL_FREE, classifier.classify("4008000000").kind)
        assertEquals(NumberKind.TOLL_FREE, classifier.classify("8008200000").kind)
        assertEquals(NumberKind.SERVICE_SHORT, classifier.classify("95588").kind)
        assertEquals(NumberKind.SERVICE_SHORT, classifier.classify("96110").kind)
    }

    @Test
    fun international() {
        val canada = classifier.classify("+14165552671")
        assertEquals(NumberKind.INTERNATIONAL, canada.kind)
        assertEquals("CA", canada.regionCode)
        assertEquals(NumberKind.INTERNATIONAL, classifier.classify("0085212345678").kind)
        assertEquals(NumberKind.INTERNATIONAL, classifier.classify("+85212345678").kind)
    }

    @Test
    fun usWithCountryCode() {
        val info = classifier.classify("+14155552671")
        assertEquals(NumberKind.US, info.kind)
        assertEquals("+14155552671", info.normalized)
        assertEquals("US", info.regionCode)
        assertEquals("415555", info.usPrefix)
        assertEquals(listOf("14155552671", "4155552671"), info.matchForms)
        assertEquals(NumberKind.US, classifier.classify("+1 415 555 2671").kind)
        assertEquals(NumberKind.US, classifier.classify("0014155552671").kind)
    }

    @Test
    fun usWithoutCountryCode() {
        val info = classifier.classify("4155552671")
        assertEquals(NumberKind.US, info.kind)
        assertEquals("+14155552671", info.normalized)
        assertEquals("415555", info.usPrefix)
        assertEquals(NumberKind.US, classifier.classify("415-555-2671").kind)
        assertEquals(NumberKind.US, classifier.classify("1-415-555-2671").kind)
    }

    @Test
    fun usNumbersRejectedByLibphonenumberStillCountAsUs() {
        // 555-01xx 是虚构号段，libphonenumber 判为无效，但区号是真实的
        val info = classifier.classify("+14155550123")
        assertEquals(NumberKind.US, info.kind)
        assertEquals("415555", info.usPrefix)
        assertEquals(NumberKind.US, classifier.classify("4155550123").kind)
    }

    @Test
    fun usTollFree() {
        val info = classifier.classify("+18005552671")
        assertEquals(NumberKind.TOLL_FREE, info.kind)
        assertEquals("+18005552671", info.normalized)
        assertEquals(listOf("18005552671", "8005552671"), info.matchForms)
        assertEquals(NumberKind.TOLL_FREE, classifier.classify("8885552671").kind)
    }

    @Test
    fun chineseMobileWinsOverUsShape() {
        // 1 + 10 位：既像带国家码的美国号码，也像中国大陆手机号；是有效手机号时按手机号处理
        val info = classifier.classify("13155552671")
        assertEquals(NumberKind.MOBILE, info.kind)
        assertEquals("13155552671", info.normalized)
        assertEquals("1315555", info.mobilePrefix)
    }

    @Test
    fun usAreaCodeWinsOverServiceShortPrefix() {
        // 951 是加州河滨县的区号，不能当成 95 开头的服务短号
        val info = classifier.classify("9515552671")
        assertEquals(NumberKind.US, info.kind)
        assertEquals("951555", info.usPrefix)
    }

    @Test
    fun explicitChinaKeepsDomesticRules() {
        assertEquals(NumberKind.UNCLASSIFIED, classifier.classify("+864155552671").kind)
        assertEquals(NumberKind.MOBILE, classifier.classify("+8613155552671").kind)
    }

    @Test
    fun hiddenAndUnclassified() {
        assertEquals(NumberKind.HIDDEN, classifier.classify(null).kind)
        assertEquals(NumberKind.HIDDEN, classifier.classify("").kind)
        assertEquals(NumberKind.HIDDEN, classifier.classify("  ").kind)
        assertEquals(NumberKind.UNCLASSIFIED, classifier.classify("88886666").kind)
        assertEquals(NumberKind.UNCLASSIFIED, classifier.classify("12345").kind)
    }
}
