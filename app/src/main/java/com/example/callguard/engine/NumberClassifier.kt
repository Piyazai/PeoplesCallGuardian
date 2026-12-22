package com.example.callguard.engine

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType
import com.google.i18n.phonenumbers.PhoneNumberUtil

enum class NumberKind {
    /** 隐藏号码或拿不到号码。 */
    HIDDEN,

    /** 境外号码（含港澳台，以及加拿大、加勒比等非美国的 +1 号码）。 */
    INTERNATIONAL,

    /** 中国大陆手机号。 */
    MOBILE,

    /** 中国大陆固话（带区号）。 */
    LANDLINE,

    /** 美国号码（手机与固话，按区号与交换局判断归属地）。 */
    US,

    /** 400 / 800 免费电话（含美国 800 / 888 等免费电话）。 */
    TOLL_FREE,

    /** 95 / 96 等服务短号。 */
    SERVICE_SHORT,

    /** 无法归类的号码，例如不带区号的本地固话。 */
    UNCLASSIFIED
}

data class NumberInfo(
    val raw: String,
    /** 归一化后的数字串：境内号码去掉 +86，境外与美国号码为 E.164 形式。 */
    val normalized: String,
    val kind: NumberKind,
    /** libphonenumber 的有效性判定，仅供参考，不参与拦截决策。 */
    val isValid: Boolean,
    /** libphonenumber 解析出的国家/地区代码，如 CN、US、HK。 */
    val regionCode: String?,
    /** 固话区号，不含前导 0。 */
    val areaCode: String? = null,
    /** 手机号前七位号段。 */
    val mobilePrefix: String? = null,
    /** 美国号码的前六位（区号 + 交换局）。 */
    val usPrefix: String? = null
) {
    /**
     * 名单与通讯录匹配用的候选形式（纯数字）。
     *
     * 美国号码同时给 E.164 数字串（1 + 10 位）和 10 位国内形式，
     * 这样用户写 "+1 415 555 2671" 或 "4155552671" 都能命中。
     */
    val matchForms: List<String>
        get() {
            val digits = normalized.filter { it.isDigit() }
            if (usPrefix != null && digits.length == 11 && digits.startsWith("1")) {
                return listOf(digits, digits.substring(1))
            }
            return listOf(digits)
        }
}

/**
 * 号码分类器。
 *
 * 职责划分：
 *  - libphonenumber 负责解析格式、判定国家/地区（境外识别）与号码有效性；
 *  - 中国大陆号码的具体类型（手机、固话、400/800、95/96）按号码结构前缀判定，
 *    因为 libphonenumber 不提供中国手机号的城市级归属地，也不覆盖 95/96 短号；
 *  - 固话区号用本地区号表做最长前缀匹配；
 *  - 美国号码按 "+1 + 10 位" 识别：libphonenumber 判定为美国的归为美国号码，
 *    加拿大、加勒比等同为 +1 的号码仍按境外处理；不带国家码的 10 位号码、
 *    以及不是中国大陆手机号的 1 + 10 位号码也按美国号码处理。
 */
class NumberClassifier(areaCodes: Collection<String>) {

    private val util: PhoneNumberUtil = PhoneNumberUtil.getInstance()

    private val areaCodesByLength: List<String> = areaCodes.sortedByDescending { it.length }

    fun classify(raw: String?): NumberInfo {
        val original = raw?.trim().orEmpty()
        if (original.isEmpty()) return hidden(original)

        val compact = original.filter { it.isDigit() || it == '+' }
        if (compact.isEmpty()) return hidden(original)

        val candidate = when {
            compact.startsWith("+") -> compact
            compact.startsWith("00") -> "+" + compact.substring(2)
            compact.length == 13 && compact.startsWith("86") -> "+" + compact
            else -> compact
        }
        val explicit = candidate.startsWith("+")

        val parsed = try {
            util.parse(candidate, if (explicit) null else "CN")
        } catch (e: NumberParseException) {
            null
        }
        val region = parsed?.let { util.getRegionCodeForNumber(it) }
        val isValid = parsed?.let { util.isValidNumber(it) } ?: false

        if (explicit && !candidate.startsWith("+86")) {
            // 带国家码的境外号码：美国号码单独归类，其余（含加拿大、加勒比、港澳台）按境外处理。
            if (candidate.startsWith("+1")) {
                val usNational = candidate.substring(2)
                if (region == "US" || (region == null && isNanpShape(usNational))) {
                    return usInfo(original, usNational)
                }
            }
            return NumberInfo(original, candidate, NumberKind.INTERNATIONAL, isValid, region)
        }

        val national = when {
            candidate.startsWith("+86") -> candidate.substring(3)
            candidate.startsWith("86") && candidate.length == 13 -> candidate.substring(2)
            else -> candidate
        }
        val domesticRegion = region ?: "CN"
        // 不带国家码时，10 位号码、以及不是中国大陆手机号的 1 + 10 位号码按美国号码处理。
        val usNational = if (explicit) null else usNationalNumber(national, isValid && region == "CN")

        return when {
            national.length == 11 && national[0] == '1' && usNational == null -> NumberInfo(
                original, national, NumberKind.MOBILE, isValid, domesticRegion,
                mobilePrefix = national.substring(0, 7)
            )

            national.startsWith("400") || national.startsWith("800") ->
                NumberInfo(original, national, NumberKind.TOLL_FREE, isValid, domesticRegion)

            usNational != null -> usInfo(original, usNational)

            national.startsWith("95") || national.startsWith("96") ->
                NumberInfo(original, national, NumberKind.SERVICE_SHORT, isValid, domesticRegion)

            national.startsWith("0") && national.length >= 9 -> {
                val withoutTrunk = national.substring(1)
                val area = areaCodesByLength.firstOrNull {
                    withoutTrunk.startsWith(it) && (withoutTrunk.length - it.length) in 7..8
                }
                if (area != null) {
                    NumberInfo(original, national, NumberKind.LANDLINE, isValid, domesticRegion, areaCode = area)
                } else {
                    NumberInfo(original, national, NumberKind.UNCLASSIFIED, isValid, domesticRegion)
                }
            }

            else -> NumberInfo(original, national, NumberKind.UNCLASSIFIED, isValid, domesticRegion)
        }
    }

    /**
     * 美国号码：归一化成 E.164，前六位（区号 + 交换局）用来查归属地。
     * libphonenumber 判定为免费电话的，走 400 / 800 那一层策略。
     */
    private fun usInfo(original: String, national: String): NumberInfo {
        val e164 = "+1" + national
        val parsed = runCatching { util.parse(e164, null) }.getOrNull()
        val isValid = parsed != null && util.isValidNumber(parsed)
        val type = parsed?.let { util.getNumberType(it) } ?: PhoneNumberType.UNKNOWN
        val kind = if (type == PhoneNumberType.TOLL_FREE) NumberKind.TOLL_FREE else NumberKind.US
        return NumberInfo(original, e164, kind, isValid, "US", usPrefix = national.substring(0, 6))
    }

    /** 10 位、区号首位为 2~9 的北美编号格式。 */
    private fun isNanpShape(national: String): Boolean =
        national.length == 10 && national.all { it.isDigit() } && national[0] in '2'..'9'

    /** 不带国家码的号码按美国号码处理时，返回它的 10 位国内形式；不是美国号码返回 null。 */
    private fun usNationalNumber(national: String, isChineseMobile: Boolean): String? = when {
        !national.all { it.isDigit() } -> null
        national.length == 10 && national[0] in '2'..'9' -> national
        national.length == 11 && national[0] == '1' && national[1] in '2'..'9' && !isChineseMobile ->
            national.substring(1)
        else -> null
    }

    private fun hidden(raw: String) = NumberInfo(raw, "", NumberKind.HIDDEN, false, null)
}
