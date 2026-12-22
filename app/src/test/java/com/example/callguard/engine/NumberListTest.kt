package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberListTest {

    @Test
    fun keepsPlainNumbers() {
        assertEquals("13800138000", NumberList.normalizeEntry("13800138000"))
        assertEquals("057188888888", NumberList.normalizeEntry("057188888888"))
        assertEquals("95588", NumberList.normalizeEntry("95588"))
    }

    @Test
    fun stripsFormattingAndCountryCode() {
        assertEquals("13800138000", NumberList.normalizeEntry("+86 138 0013-8000"))
        assertEquals("13800138000", NumberList.normalizeEntry("008613800138000"))
        assertEquals("13800138000", NumberList.normalizeEntry("86-13800138000"))
        assertEquals("057188888888", NumberList.normalizeEntry("(0571) 8888-8888"))
        assertEquals("14155552671", NumberList.normalizeEntry("+1 415 555 2671"))
    }

    @Test
    fun rejectsTooShortOrEmpty() {
        assertEquals("", NumberList.normalizeEntry(""))
        assertEquals("", NumberList.normalizeEntry("12"))
        assertEquals("", NumberList.normalizeEntry("*"))
        assertEquals("", NumberList.normalizeEntry("1*"))
        assertEquals("", NumberList.normalizeEntry("abc"))
        assertFalse(NumberList.isValidEntry("--"))
    }

    @Test
    fun prefixEntriesKeepStar() {
        assertEquals("400*", NumberList.normalizeEntry("400*"))
        assertEquals("0571*", NumberList.normalizeEntry("0571 *"))
        assertEquals("400*", NumberList.normalizeEntry(" 400 * "))
    }

    @Test
    fun matchesExactEntries() {
        val list = NumberList.compile(setOf("13800138000"))
        assertEquals("13800138000", list.match("13800138000"))
        assertNull(list.match("13800138001"))
        assertNull(list.match(""))
    }

    @Test
    fun matchesPrefixEntries() {
        val list = NumberList.compile(setOf("400*", "0571*"))
        assertEquals("400*", list.match("4001234567"))
        assertEquals("0571*", list.match("057188888888"))
        // 与前缀完全等长的号码不算命中，避免把规则本身当成来电
        assertNull(list.match("400"))
        assertNull(list.match("01088886666"))
    }

    @Test
    fun matchesInternationalNumbersByDigits() {
        val list = NumberList.compile(setOf("+14155552671", "852*"))
        assertEquals("14155552671", list.match("+14155552671"))
        assertEquals("852*", list.match("+85221234567"))
    }

    @Test
    fun matchesAnyForm() {
        val list = NumberList.compile(setOf("4155552671", "800*"))
        assertEquals("4155552671", list.matchAny(listOf("14155552671", "4155552671")))
        assertEquals("800*", list.matchAny(listOf("18005552671", "8005552671")))
        assertNull(list.matchAny(listOf("2125552671")))
        assertNull(list.matchAny(emptyList()))
    }

    @Test
    fun dropsUnusableEntries() {
        val list = NumberList.compile(setOf("13800138000", "12", "abc", ""))
        assertEquals("13800138000", list.match("13800138000"))
        assertFalse(list.isEmpty)
        assertTrue(NumberList.compile(emptySet()).isEmpty)
        assertTrue(NumberList.compile(setOf("x", "1")).isEmpty)
    }
}
