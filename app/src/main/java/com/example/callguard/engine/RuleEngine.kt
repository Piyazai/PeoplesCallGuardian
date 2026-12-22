package com.example.callguard.engine

enum class Action { ALLOW, SILENCE, BLOCK }

enum class Reason {
    DISABLED,
    BLACKLIST_NUMBER,
    BLACKLIST_REGION,
    CONTACT,
    WHITELIST_NUMBER,
    WHITELIST_AREA_CODE,
    WHITELIST_PROVINCE,
    WHITELIST_CITY,
    WHITELIST_US_STATE,
    WHITELIST_US_CITY,
    BLOCK_INTERNATIONAL,
    BLOCK_TOLL_FREE,
    BLOCK_SERVICE_SHORT,
    BLOCK_HIDDEN,
    BLOCK_VIRTUAL_CARRIER,
    NOT_IN_WHITELIST,
    NUMBER_NOT_FOUND,
    UNCLASSIFIED
}

/**
 * 决策明细。机器可读，界面层负责本地化：
 *  - ""：没有附加信息
 *  - prefix:<条目>：命中名单的前缀规则
 *  - cn:<省> 或 cn:<省>|<市>：中国大陆归属地（固话追加 ;area=<区号>）
 *  - us:<州> 或 us:<州>|<城市>：美国归属地
 *  - area:<区号> / area:unknown：固话区号
 *  - carrier:<枚举名>：运营商
 *  - intl:<地区码>：境外号码
 *  - allowed:hidden|international|toll_free|service_short：按类型策略放行
 *  - not-incoming / exception:<类名>：筛选服务自身的兜底
 */
data class Decision(val action: Action, val reason: Reason, val detail: String)

/**
 * 规则配置。集合里的区号都不含前导 0；中国城市用 "省|市" 形式，美国城市用 "州代码|城市" 形式。
 */
data class RuleConfig(
    val enabled: Boolean = true,
    /** 通讯录联系人始终放行。 */
    val allowContacts: Boolean = true,
    /** 号码白名单，条目可以是完整号码或以 * 结尾的前缀。 */
    val whitelistNumbers: Set<String> = emptySet(),
    /** 号码黑名单，优先于通讯录与白名单，命中即拦截。 */
    val blacklistNumbers: Set<String> = emptySet(),
    /** 归属地黑名单：省份，命中即拦截。 */
    val blacklistProvinces: Set<String> = emptySet(),
    /** 归属地黑名单：城市，形式 "省|市"，命中即拦截。 */
    val blacklistCities: Set<String> = emptySet(),
    /** 归属地黑名单：美国州代码，命中即拦截。 */
    val blacklistUsStates: Set<String> = emptySet(),
    /** 归属地黑名单：美国城市，形式 "州代码|城市"，命中即拦截。 */
    val blacklistUsCities: Set<String> = emptySet(),
    val whitelistAreaCodes: Set<String> = emptySet(),
    val whitelistProvinces: Set<String> = emptySet(),
    val whitelistCities: Set<String> = emptySet(),
    val whitelistUsStates: Set<String> = emptySet(),
    val whitelistUsCities: Set<String> = emptySet(),
    val blockInternational: Boolean = true,
    val blockTollFree: Boolean = false,
    val blockServiceShort: Boolean = false,
    val blockHidden: Boolean = false,
    val blockVirtualCarrier: Boolean = false,
    /** 不在白名单时的动作。 */
    val defaultAction: Action = Action.BLOCK,
    /** 号段库查不到时的动作。 */
    val notFoundAction: Action = Action.ALLOW,
    /** 无法归类时的动作。 */
    val unclassifiedAction: Action = Action.ALLOW
)

fun interface MobileLookup {
    fun find(sevenDigits: String): PhoneRecord?
}

/** 固话区号（不含前导 0） -> 归属城市列表。 */
fun interface AreaCodeLookup {
    fun citiesOf(areaCode: String): List<CityRef>
}

/** 美国号码前六位（区号 + 交换局） -> 归属地。 */
fun interface UsRegionLookup {
    fun find(npaNxx: String): UsRegion?
}

/**
 * 分层规则引擎，优先级从高到低：
 *  1. 规则总开关
 *  2. 号码黑名单（命中即拦截，优先于通讯录）
 *  3. 通讯录联系人
 *  4. 号码白名单
 *  5. 号码类型策略（隐藏号码、境外、400/800、95/96）
 *  6. 归属地黑名单（中国省 / 市；美国州 / 城市）
 *  7. 固话按区号白名单
 *  8. 手机按号段归属地（省 / 市）白名单，虚拟运营商可单独拦截
 *  9. 美国号码按州 / 城市白名单
 * 10. 兜底动作
 */
class RuleEngine(
    private val config: RuleConfig,
    private val mobileLookup: MobileLookup,
    private val areaCodeLookup: AreaCodeLookup = AreaCodeLookup { emptyList() },
    private val usRegionLookup: UsRegionLookup = UsRegionLookup { null }
) {

    private val blacklist = NumberList.compile(config.blacklistNumbers)
    private val whitelist = NumberList.compile(config.whitelistNumbers)

    fun decide(info: NumberInfo, isContact: Boolean): Decision {
        if (!config.enabled) return Decision(Action.ALLOW, Reason.DISABLED, "")

        blacklist.matchAny(info.matchForms)?.let { entry ->
            return Decision(Action.BLOCK, Reason.BLACKLIST_NUMBER, listDetail(entry))
        }

        if (isContact && config.allowContacts) return Decision(Action.ALLOW, Reason.CONTACT, "")

        whitelist.matchAny(info.matchForms)?.let { entry ->
            return Decision(Action.ALLOW, Reason.WHITELIST_NUMBER, listDetail(entry))
        }

        return when (info.kind) {
            NumberKind.HIDDEN ->
                if (config.blockHidden) Decision(Action.BLOCK, Reason.BLOCK_HIDDEN, "")
                else Decision(Action.ALLOW, Reason.UNCLASSIFIED, "allowed:hidden")

            NumberKind.INTERNATIONAL ->
                if (config.blockInternational) {
                    Decision(Action.BLOCK, Reason.BLOCK_INTERNATIONAL, info.regionCode?.let { "intl:" + it } ?: "")
                } else {
                    Decision(Action.ALLOW, Reason.UNCLASSIFIED, "allowed:international")
                }

            NumberKind.TOLL_FREE ->
                if (config.blockTollFree) Decision(Action.BLOCK, Reason.BLOCK_TOLL_FREE, "")
                else Decision(Action.ALLOW, Reason.UNCLASSIFIED, "allowed:toll_free")

            NumberKind.SERVICE_SHORT ->
                if (config.blockServiceShort) Decision(Action.BLOCK, Reason.BLOCK_SERVICE_SHORT, "")
                else Decision(Action.ALLOW, Reason.UNCLASSIFIED, "allowed:service_short")

            NumberKind.LANDLINE -> decideLandline(info.areaCode)

            NumberKind.MOBILE -> decideMobile(info.mobilePrefix)

            NumberKind.US -> decideUs(info.usPrefix)

            NumberKind.UNCLASSIFIED ->
                Decision(config.unclassifiedAction, Reason.UNCLASSIFIED, "")
        }
    }

    private fun decideLandline(area: String?): Decision {
        // 同一个区号可能对应多个城市，只要其中一个在黑名单里就拦截。
        val blocked = area?.let { code ->
            areaCodeLookup.citiesOf(code)
                .firstNotNullOfOrNull { ref -> regionBlock(ref.province, ref.city) }
        }
        return when {
            blocked != null -> Decision(
                Action.BLOCK,
                Reason.BLACKLIST_REGION,
                blocked + ";area=0" + area
            )

            area != null && config.whitelistAreaCodes.contains(area) ->
                Decision(Action.ALLOW, Reason.WHITELIST_AREA_CODE, "area:0" + area)

            else ->
                Decision(
                    config.defaultAction,
                    Reason.NOT_IN_WHITELIST,
                    if (area != null) "area:0" + area else "area:unknown"
                )
        }
    }

    private fun decideMobile(prefix: String?): Decision {
        val record = prefix?.let { mobileLookup.find(it) }
            ?: return Decision(config.notFoundAction, Reason.NUMBER_NOT_FOUND, "")
        val blocked = regionBlock(record.province, record.city)
        return when {
            blocked != null -> Decision(Action.BLOCK, Reason.BLACKLIST_REGION, blocked)

            record.carrier.isVirtual && config.blockVirtualCarrier ->
                Decision(Action.BLOCK, Reason.BLOCK_VIRTUAL_CARRIER, "carrier:" + record.carrier.name)

            config.whitelistCities.contains(record.province + "|" + record.city) ->
                Decision(Action.ALLOW, Reason.WHITELIST_CITY, cnDetail(record.province, record.city))

            config.whitelistProvinces.contains(record.province) ->
                Decision(Action.ALLOW, Reason.WHITELIST_PROVINCE, "cn:" + record.province)

            else ->
                Decision(config.defaultAction, Reason.NOT_IN_WHITELIST, cnDetail(record.province, record.city))
        }
    }

    private fun decideUs(prefix: String?): Decision {
        val region = prefix?.let { usRegionLookup.find(it) }
            ?: return Decision(config.notFoundAction, Reason.NUMBER_NOT_FOUND, "")
        val cityKey = region.city?.let { region.state + "|" + it }
        return when {
            cityKey != null && config.blacklistUsCities.contains(cityKey) ->
                Decision(Action.BLOCK, Reason.BLACKLIST_REGION, "us:" + cityKey)

            config.blacklistUsStates.contains(region.state) ->
                Decision(Action.BLOCK, Reason.BLACKLIST_REGION, "us:" + region.state)

            cityKey != null && config.whitelistUsCities.contains(cityKey) ->
                Decision(Action.ALLOW, Reason.WHITELIST_US_CITY, "us:" + cityKey)

            config.whitelistUsStates.contains(region.state) ->
                Decision(Action.ALLOW, Reason.WHITELIST_US_STATE, "us:" + region.state)

            else ->
                Decision(config.defaultAction, Reason.NOT_IN_WHITELIST, usDetail(region))
        }
    }

    /** 中国归属地黑名单命中的地区（cn:省 或 cn:省|市），没命中返回 null。 */
    private fun regionBlock(province: String, city: String): String? = when {
        config.blacklistCities.contains(province + "|" + city) -> cnDetail(province, city)
        config.blacklistProvinces.contains(province) -> "cn:" + province
        else -> null
    }

    private fun cnDetail(province: String, city: String): String = "cn:" + province + "|" + city

    private fun usDetail(region: UsRegion): String =
        "us:" + region.state + (region.city?.let { "|" + it } ?: "")

    private fun listDetail(entry: String): String = if (entry.endsWith("*")) "prefix:" + entry else ""

    companion object {
        fun withPhoneDat(config: RuleConfig, phoneDat: PhoneDat, usRegions: UsRegions? = null): RuleEngine {
            val areaIndex = phoneDat.areaCodeIndex()
            return RuleEngine(
                config,
                { sevenDigits -> phoneDat.find(sevenDigits) },
                { areaCode -> areaIndex[areaCode].orEmpty() },
                { npaNxx -> usRegions?.find(npaNxx) }
            )
        }
    }
}
