package com.example.callguard.data

import com.example.callguard.engine.Action
import com.example.callguard.engine.RuleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleJsonTest {

    private val sample = RuleConfig(
        enabled = false,
        allowContacts = false,
        whitelistNumbers = setOf("13800138000", "057188888888"),
        blacklistNumbers = setOf("01088886666"),
        blacklistProvinces = setOf("河南"),
        blacklistCities = setOf("山东|济南"),
        blacklistUsStates = setOf("CA"),
        blacklistUsCities = setOf("NY|New York"),
        whitelistAreaCodes = setOf("571", "10"),
        whitelistProvinces = setOf("浙江"),
        whitelistCities = setOf("浙江|绍兴"),
        whitelistUsStates = setOf("WA"),
        whitelistUsCities = setOf("WA|Seattle"),
        blockInternational = false,
        blockTollFree = true,
        blockServiceShort = true,
        blockHidden = true,
        blockVirtualCarrier = true,
        defaultAction = Action.SILENCE,
        notFoundAction = Action.BLOCK,
        unclassifiedAction = Action.SILENCE
    )

    @Test
    fun roundTrip() {
        val decoded = RuleJson.decode(RuleJson.encode(sample))
        assertTrue(decoded is DecodeResult.Success)
        assertEquals(sample, (decoded as DecodeResult.Success).config)
    }

    @Test
    fun emptyObjectUsesDefaults() {
        val decoded = RuleJson.decode("{}")
        assertTrue(decoded is DecodeResult.Success)
        assertEquals(RuleConfig(), (decoded as DecodeResult.Success).config)
    }

    @Test
    fun rejectsMalformedInput() {
        assertTrue(RuleJson.decode("not json") is DecodeResult.Failure)
        assertTrue(RuleJson.decode("[1,2]") is DecodeResult.Failure)
        assertTrue(RuleJson.decode("{\"a\": }") is DecodeResult.Failure)
        assertTrue(RuleJson.decode("{\"a\": 1} trailing") is DecodeResult.Failure)
    }

    @Test
    fun rejectsForeignOrNewerFiles() {
        assertTrue(RuleJson.decode("{\"format\": \"something-else\"}") is DecodeResult.Failure)
        assertTrue(RuleJson.decode("{\"version\": 99}") is DecodeResult.Failure)
    }

    @Test
    fun reportsWhyDecodingFailed() {
        assertEquals(RuleDecodeError.NOT_JSON, (RuleJson.decode("not json") as DecodeResult.Failure).error)
        assertEquals(RuleDecodeError.NOT_OBJECT, (RuleJson.decode("[1,2]") as DecodeResult.Failure).error)
        assertEquals(
            RuleDecodeError.WRONG_FORMAT,
            (RuleJson.decode("{\"format\": \"something-else\"}") as DecodeResult.Failure).error
        )
        val newer = RuleJson.decode("{\"version\": 99}") as DecodeResult.Failure
        assertEquals(RuleDecodeError.VERSION_TOO_HIGH, newer.error)
        assertEquals("99", newer.detail)
    }

    @Test
    fun ignoresUnknownFieldsAndWrongTypes() {
        val text = """
            {
              "format": "callguard-rules",
              "version": 1,
              "unknown": {"nested": [1, 2, 3]},
              "enabled": "yes",
              "whitelistProvinces": ["浙江", 42, null],
              "defaultAction": "NOPE"
            }
        """.trimIndent()
        val decoded = RuleJson.decode(text)
        assertTrue(decoded is DecodeResult.Success)
        val config = (decoded as DecodeResult.Success).config
        assertEquals(RuleConfig().enabled, config.enabled)
        assertEquals(setOf("浙江"), config.whitelistProvinces)
        assertEquals(RuleConfig().defaultAction, config.defaultAction)
    }

    @Test
    fun escapesSpecialCharacters() {
        val tricky = sample.copy(
            whitelistNumbers = setOf("a\"b", "c\\d", "line1\nline2", "tab\there")
        )
        val decoded = RuleJson.decode(RuleJson.encode(tricky))
        assertTrue(decoded is DecodeResult.Success)
        assertEquals(tricky, (decoded as DecodeResult.Success).config)
    }

    @Test
    fun parsesUnicodeEscapes() {
        val decoded = RuleJson.decode("{\"whitelistProvinces\": [\"\\u6d59\\u6c5f\"]}")
        assertTrue(decoded is DecodeResult.Success)
        assertEquals(setOf("浙江"), (decoded as DecodeResult.Success).config.whitelistProvinces)
    }
}
