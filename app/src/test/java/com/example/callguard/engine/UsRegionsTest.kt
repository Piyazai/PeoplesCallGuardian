package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UsRegionsTest {

    private val sample = """
        # 注释行
        A|201|NJ
        A|202|DC
        A|212|NY
        A|220|OH
        A|310|CA
        C|201200|Jersey City
        C|20124|Fort Lee
        C|202|Washington
        C|212|New York
        C|212555|Manhattan
        C|3102|Santa Monica
        C|310555|Los Angeles
    """.trimIndent()

    private fun sampleRegions() = UsRegions.parse(sample, minAreaCodes = 1, minPrefixes = 1)

    @Test
    fun parsesAreaCodesAndCities() {
        val regions = sampleRegions()
        assertEquals(5, regions.areaCodeCount)
        assertEquals(7, regions.prefixCount)
        assertEquals(3, regions.exchangeCount)
        assertEquals("NJ", regions.stateOf("201"))
        assertEquals("NY", regions.stateOf("212"))
        assertNull(regions.stateOf("999"))
        assertEquals(UsRegion("NJ", "Jersey City"), regions.find("201200"))
    }

    @Test
    fun fallsBackToCoarserPrefixes() {
        val regions = sampleRegions()
        // 交换局没有记录时，依次回退到前两位、前一位、整个区号
        assertEquals(UsRegion("NJ", "Fort Lee"), regions.find("201249"))
        assertEquals(UsRegion("CA", "Santa Monica"), regions.find("310299"))
        assertEquals(UsRegion("NY", "New York"), regions.find("212999"))
        assertEquals(UsRegion("DC", "Washington"), regions.find("202555"))
        // 更具体的层级优先
        assertEquals(UsRegion("NY", "Manhattan"), regions.find("212555"))
        // 任何层级都没有城市时只返回州
        assertEquals(UsRegion("OH", null), regions.find("220555"))
    }

    @Test
    fun unknownOrMalformedInputReturnsNull() {
        val regions = sampleRegions()
        assertNull(regions.find("999123"))
        assertNull(regions.find("20120"))
        assertNull(regions.find("2012000"))
    }

    @Test
    fun ignoresMalformedLines() {
        val regions = UsRegions.parse(
            sample + "\nX|201|NJ\nA|20|NJ\nC|2012000|X\nC|201210|\nnonsense",
            1,
            1
        )
        assertEquals(5, regions.areaCodeCount)
        assertEquals(7, regions.prefixCount)
    }

    @Test
    fun rejectsIncompleteData() {
        val failed = runCatching { UsRegions.parse(sample) }.isFailure
        assertTrue("数据明显不完整时应当拒绝", failed)
    }

    @Test
    fun catalogsAreSortedAndDistinct() {
        val regions = sampleRegions()
        assertEquals(listOf("CA", "DC", "NJ", "NY", "OH"), regions.states)
        assertEquals(
            listOf(
                UsCity("CA", "Los Angeles"),
                UsCity("CA", "Santa Monica"),
                UsCity("DC", "Washington"),
                UsCity("NJ", "Fort Lee"),
                UsCity("NJ", "Jersey City"),
                UsCity("NY", "Manhattan"),
                UsCity("NY", "New York")
            ),
            regions.cities
        )
        assertEquals("CA|Los Angeles", regions.cities.first().key)
    }

    @Test
    fun realAssetIsUsable() {
        val file = File("src/main/assets/us_regions.txt")
        assertTrue("找不到 us_regions.txt：" + file.absolutePath, file.exists())
        val regions = UsRegions.parse(file.readText())

        assertTrue("区号过少：" + regions.areaCodeCount, regions.areaCodeCount >= 300)
        assertTrue("州数量过少：" + regions.states.size, regions.states.size >= 51)

        // 抽查几个众所周知的区号
        assertEquals("NJ", regions.stateOf("201"))
        assertEquals("NY", regions.stateOf("212"))
        assertEquals("CA", regions.stateOf("310"))
        assertEquals("FL", regions.stateOf("305"))
        assertEquals("WA", regions.stateOf("206"))
        assertEquals("MA", regions.stateOf("617"))
        assertEquals("DC", regions.stateOf("202"))

        // 交换局级
        assertEquals("Jersey City", regions.find("201200")?.city)
        assertEquals("NJ", regions.find("201200")?.state)
        assertEquals("Seattle", regions.find("206215")?.city)
        assertEquals("Mercer Island", regions.find("206230")?.city)
        // 区号级兜底
        assertEquals("New York", regions.find("212555")?.city)
        assertEquals("Washington", regions.find("202555")?.city)
        // 交换局前两位兜底
        assertEquals("Stamford", regions.find("203320")?.city)
        assertEquals("Houston", regions.find("713624")?.city)
        assertEquals("Brooklyn", regions.find("718233")?.city)
        // 没有城市数据的区号只能判断到州
        assertEquals(UsRegion("OH", null), regions.find("220555"))
        assertEquals(UsRegion("NY", null), regions.find("917555"))
        // 不在数据里的区号
        assertNull(regions.find("999123"))

        // 每条城市记录都必须能落到州上
        assertTrue(regions.cities.all { it.state.length == 2 && it.city.isNotBlank() })
        assertEquals(regions.cities.size, regions.cities.distinct().size)
    }
}
