package com.example.callguard.data

import com.example.callguard.engine.Action
import com.example.callguard.engine.RuleConfig

sealed class DecodeResult {
    data class Success(val config: RuleConfig) : DecodeResult()
    data class Failure(val error: RuleDecodeError, val detail: String = "") : DecodeResult()
}

/** 规则文件解析失败的原因，界面层负责本地化。 */
enum class RuleDecodeError {
    /** 不是合法的 JSON。 */
    NOT_JSON,

    /** 顶层不是 JSON 对象。 */
    NOT_OBJECT,

    /** 不是 CallGuard 规则文件。 */
    WRONG_FORMAT,

    /** 规则文件版本过高，detail 是文件里的版本号。 */
    VERSION_TOO_HIGH
}

/**
 * 规则配置的 JSON 导入导出。
 *
 * 手写编解码，不引入额外依赖，也不依赖 org.json，便于在 JVM 上做单元测试。
 * 未知字段忽略，缺失字段取默认值，类型不对的字段取默认值。
 */
object RuleJson {

    const val FORMAT = "callguard-rules"
    const val VERSION = 1

    fun encode(config: RuleConfig): String = buildString {
        append("{\n")
        appendString("format", FORMAT).append(",\n")
        appendRaw("version", VERSION.toString()).append(",\n")
        appendRaw("enabled", config.enabled.toString()).append(",\n")
        appendRaw("allowContacts", config.allowContacts.toString()).append(",\n")
        appendArray("whitelistNumbers", config.whitelistNumbers).append(",\n")
        appendArray("blacklistNumbers", config.blacklistNumbers).append(",\n")
        appendArray("blacklistProvinces", config.blacklistProvinces).append(",\n")
        appendArray("blacklistCities", config.blacklistCities).append(",\n")
        appendArray("blacklistUsStates", config.blacklistUsStates).append(",\n")
        appendArray("blacklistUsCities", config.blacklistUsCities).append(",\n")
        appendArray("whitelistAreaCodes", config.whitelistAreaCodes).append(",\n")
        appendArray("whitelistProvinces", config.whitelistProvinces).append(",\n")
        appendArray("whitelistCities", config.whitelistCities).append(",\n")
        appendArray("whitelistUsStates", config.whitelistUsStates).append(",\n")
        appendArray("whitelistUsCities", config.whitelistUsCities).append(",\n")
        appendRaw("blockInternational", config.blockInternational.toString()).append(",\n")
        appendRaw("blockTollFree", config.blockTollFree.toString()).append(",\n")
        appendRaw("blockServiceShort", config.blockServiceShort.toString()).append(",\n")
        appendRaw("blockHidden", config.blockHidden.toString()).append(",\n")
        appendRaw("blockVirtualCarrier", config.blockVirtualCarrier.toString()).append(",\n")
        appendString("defaultAction", config.defaultAction.name).append(",\n")
        appendString("notFoundAction", config.notFoundAction.name).append(",\n")
        appendString("unclassifiedAction", config.unclassifiedAction.name).append("\n")
        append("}\n")
    }

    fun decode(text: String): DecodeResult {
        val root = Json.parse(text) ?: return DecodeResult.Failure(RuleDecodeError.NOT_JSON)
        val obj = root as? JsonValue.Obj ?: return DecodeResult.Failure(RuleDecodeError.NOT_OBJECT)

        val format = obj.string("format")
        if (format != null && format != FORMAT) return DecodeResult.Failure(RuleDecodeError.WRONG_FORMAT)

        val version = obj.number("version")?.toInt() ?: VERSION
        if (version > VERSION) return DecodeResult.Failure(RuleDecodeError.VERSION_TOO_HIGH, version.toString())

        val defaults = RuleConfig()
        return DecodeResult.Success(
            RuleConfig(
                enabled = obj.bool("enabled") ?: defaults.enabled,
                allowContacts = obj.bool("allowContacts") ?: defaults.allowContacts,
                whitelistNumbers = obj.stringSet("whitelistNumbers") ?: defaults.whitelistNumbers,
                blacklistNumbers = obj.stringSet("blacklistNumbers") ?: defaults.blacklistNumbers,
                blacklistProvinces = obj.stringSet("blacklistProvinces") ?: defaults.blacklistProvinces,
                blacklistCities = obj.stringSet("blacklistCities") ?: defaults.blacklistCities,
                blacklistUsStates = obj.stringSet("blacklistUsStates") ?: defaults.blacklistUsStates,
                blacklistUsCities = obj.stringSet("blacklistUsCities") ?: defaults.blacklistUsCities,
                whitelistAreaCodes = obj.stringSet("whitelistAreaCodes") ?: defaults.whitelistAreaCodes,
                whitelistProvinces = obj.stringSet("whitelistProvinces") ?: defaults.whitelistProvinces,
                whitelistCities = obj.stringSet("whitelistCities") ?: defaults.whitelistCities,
                whitelistUsStates = obj.stringSet("whitelistUsStates") ?: defaults.whitelistUsStates,
                whitelistUsCities = obj.stringSet("whitelistUsCities") ?: defaults.whitelistUsCities,
                blockInternational = obj.bool("blockInternational") ?: defaults.blockInternational,
                blockTollFree = obj.bool("blockTollFree") ?: defaults.blockTollFree,
                blockServiceShort = obj.bool("blockServiceShort") ?: defaults.blockServiceShort,
                blockHidden = obj.bool("blockHidden") ?: defaults.blockHidden,
                blockVirtualCarrier = obj.bool("blockVirtualCarrier") ?: defaults.blockVirtualCarrier,
                defaultAction = obj.action("defaultAction") ?: defaults.defaultAction,
                notFoundAction = obj.action("notFoundAction") ?: defaults.notFoundAction,
                unclassifiedAction = obj.action("unclassifiedAction") ?: defaults.unclassifiedAction
            )
        )
    }

    private fun StringBuilder.appendRaw(name: String, raw: String): StringBuilder =
        append("  \"").append(name).append("\": ").append(raw)

    private fun StringBuilder.appendString(name: String, value: String): StringBuilder =
        appendRaw(name, Json.quote(value))

    private fun StringBuilder.appendArray(name: String, values: Set<String>): StringBuilder {
        append("  \"").append(name).append("\": [")
        values.forEachIndexed { index, value ->
            if (index > 0) append(", ")
            append(Json.quote(value))
        }
        return append("]")
    }
}

internal sealed class JsonValue {
    data class Str(val value: String) : JsonValue()
    data class Num(val value: Double) : JsonValue()
    data class Bool(val value: Boolean) : JsonValue()
    object Null : JsonValue()
    data class Arr(val items: List<JsonValue>) : JsonValue()
    data class Obj(val entries: Map<String, JsonValue>) : JsonValue()
}

private fun JsonValue.Obj.string(key: String): String? =
    (entries[key] as? JsonValue.Str)?.value

private fun JsonValue.Obj.number(key: String): Double? =
    (entries[key] as? JsonValue.Num)?.value

private fun JsonValue.Obj.bool(key: String): Boolean? =
    (entries[key] as? JsonValue.Bool)?.value

private fun JsonValue.Obj.stringSet(key: String): Set<String>? {
    val arr = entries[key] as? JsonValue.Arr ?: return null
    val values = arr.items.mapNotNull { (it as? JsonValue.Str)?.value }
    return values.toSet()
}

private fun JsonValue.Obj.action(key: String): Action? {
    val name = string(key) ?: return null
    return Action.entries.firstOrNull { it.name == name }
}

/** 极简 JSON 编解码，只覆盖规则文件需要的类型。 */
internal object Json {

    private const val BACKSLASH = '\\'

    fun quote(value: String): String = buildString {
        append('"')
        for (c in value) {
            when (c) {
                '"' -> append(BACKSLASH).append('"')
                BACKSLASH -> append(BACKSLASH).append(BACKSLASH)
                '\n' -> append(BACKSLASH).append('n')
                '\r' -> append(BACKSLASH).append('r')
                '\t' -> append(BACKSLASH).append('t')
                else -> if (c < ' ') {
                    append(BACKSLASH).append('u').append(c.code.toString(16).padStart(4, '0'))
                } else {
                    append(c)
                }
            }
        }
        append('"')
    }

    /** 解析失败返回 null。 */
    fun parse(text: String): JsonValue? {
        val parser = Parser(text)
        val value = parser.parseValue() ?: return null
        parser.skipWhitespace()
        return if (parser.atEnd()) value else null
    }

    private class Parser(private val text: String) {

        private var index = 0

        fun atEnd(): Boolean = index >= text.length

        fun skipWhitespace() {
            while (index < text.length && text[index].isWhitespace()) index++
        }

        fun parseValue(): JsonValue? {
            skipWhitespace()
            if (atEnd()) return null
            return when (val c = text[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()?.let { JsonValue.Str(it) }
                't' -> if (literal("true")) JsonValue.Bool(true) else null
                'f' -> if (literal("false")) JsonValue.Bool(false) else null
                'n' -> if (literal("null")) JsonValue.Null else null
                else -> if (c == '-' || c.isDigit()) parseNumber() else null
            }
        }

        private fun literal(word: String): Boolean {
            if (!text.startsWith(word, index)) return false
            index += word.length
            return true
        }

        private fun parseObject(): JsonValue? {
            expect('{') ?: return null
            val entries = LinkedHashMap<String, JsonValue>()
            skipWhitespace()
            if (peek() == '}') {
                index++
                return JsonValue.Obj(entries)
            }
            while (true) {
                skipWhitespace()
                val key = parseString() ?: return null
                skipWhitespace()
                expect(':') ?: return null
                val value = parseValue() ?: return null
                entries[key] = value
                skipWhitespace()
                when (next() ?: return null) {
                    ',' -> continue
                    '}' -> return JsonValue.Obj(entries)
                    else -> return null
                }
            }
        }

        private fun parseArray(): JsonValue? {
            expect('[') ?: return null
            val items = mutableListOf<JsonValue>()
            skipWhitespace()
            if (peek() == ']') {
                index++
                return JsonValue.Arr(items)
            }
            while (true) {
                val value = parseValue() ?: return null
                items.add(value)
                skipWhitespace()
                when (next() ?: return null) {
                    ',' -> continue
                    ']' -> return JsonValue.Arr(items)
                    else -> return null
                }
            }
        }

        private fun parseString(): String? {
            if (peek() != '"') return null
            index++
            val builder = StringBuilder()
            while (true) {
                val c = next() ?: return null
                when (c) {
                    '"' -> return builder.toString()
                    BACKSLASH -> {
                        when (next() ?: return null) {
                            '"' -> builder.append('"')
                            BACKSLASH -> builder.append(BACKSLASH)
                            '/' -> builder.append('/')
                            'b' -> builder.append(8.toChar())
                            'f' -> builder.append(12.toChar())
                            'n' -> builder.append('\n')
                            'r' -> builder.append('\r')
                            't' -> builder.append('\t')
                            'u' -> {
                                if (index + 4 > text.length) return null
                                val hex = text.substring(index, index + 4)
                                val code = hex.toIntOrNull(16) ?: return null
                                builder.append(code.toChar())
                                index += 4
                            }
                            else -> return null
                        }
                    }
                    else -> builder.append(c)
                }
            }
        }

        private fun parseNumber(): JsonValue? {
            val start = index
            if (peek() == '-') index++
            while (index < text.length && (text[index].isDigit() || text[index] == '.' ||
                    text[index] == 'e' || text[index] == 'E' ||
                    ((text[index] == '+' || text[index] == '-') &&
                        (text[index - 1] == 'e' || text[index - 1] == 'E')))
            ) {
                index++
            }
            val value = text.substring(start, index).toDoubleOrNull() ?: return null
            return JsonValue.Num(value)
        }

        private fun peek(): Char? = if (atEnd()) null else text[index]

        private fun next(): Char? = if (atEnd()) null else text[index++]

        private fun expect(c: Char): Char? {
            if (peek() != c) return null
            index++
            return c
        }
    }
}
