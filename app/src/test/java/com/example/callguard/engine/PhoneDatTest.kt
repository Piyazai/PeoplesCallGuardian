package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class PhoneDatTest {

    companion object {
        private lateinit var dat: PhoneDat

        @JvmStatic
        @BeforeClass
        fun load() {
            val file = File("src/main/assets/phone.dat")
            assertTrue("找不到 phone.dat：" + file.absolutePath, file.exists())
            dat = PhoneDat(file.readBytes())
        }
    }

    @Test
    fun header() {
        // 版本号与条数随数据更新变化，这里只校验格式与规模；具体归属地见下面各测试
        assertTrue("版本号应为 4 位数字：" + dat.version, dat.version.matches(Regex("\\d{4}")))
        assertTrue("号段记录过少：" + dat.indexCount, dat.indexCount >= PhoneDat.MIN_INDEX_COUNT)
    }

    @Test
    fun readmeExample() {
        val record = dat.findByMobile("18957509123")!!
        assertEquals("浙江", record.province)
        assertEquals("绍兴", record.city)
        assertEquals("312000", record.zipCode)
        assertEquals("575", record.areaCode)
        assertEquals(Carrier.CTCC, record.carrier)
    }

    @Test
    fun firstAndLastIndex() {
        val first = dat.find("1300000")!!
        assertEquals("山东", first.province)
        assertEquals("济南", first.city)
        val last = dat.find("1999979")!!
        assertEquals("新疆", last.province)
        assertEquals("石河子", last.city)
    }

    @Test
    fun outOfRange() {
        assertNull(dat.find("1000000"))
        assertNull(dat.find("9999999"))
    }

    @Test
    fun invalidInput() {
        assertNull(dat.find("12345"))
        assertNull(dat.find("abcdefg"))
        assertNull(dat.findByMobile("1380013800"))
        assertNull(dat.findByMobile("1380013800a"))
    }

    @Test
    fun areaCodeIndexCoversMajorCities() {
        val index = dat.areaCodeIndex()
        val expected = listOf("10", "21", "22", "23", "20", "28", "29", "571", "755", "531", "575")
        for (code in expected) {
            assertTrue("缺少区号 0" + code, index.containsKey(code))
        }
        val hefei = index["551"]!!
        assertTrue(hefei.any { it.city == "合肥" })
    }

    @Test
    fun dirtyAreaCodeIsNormalised() {
        // 上游数据里锡林郭勒的区号写成了 "00479"，解析后应与正常的 0479 合并
        val index = dat.areaCodeIndex()
        assertTrue(index.containsKey("479"))
        assertFalse(index.keys.any { it.startsWith("0") })
        assertTrue(index["479"]!!.any { it.city == "锡林郭勒" })
    }

    @Test
    fun carrierMapping() {
        assertEquals(Carrier.CMCC, Carrier.fromCode(1))
        assertEquals(Carrier.CUCC, Carrier.fromCode(2))
        assertEquals(Carrier.CTCC, Carrier.fromCode(3))
        assertTrue(Carrier.fromCode(4).isVirtual)
        assertEquals(Carrier.UNKNOWN, Carrier.fromCode(99))
    }
}
