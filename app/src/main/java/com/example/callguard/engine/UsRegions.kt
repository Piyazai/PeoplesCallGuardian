package com.example.callguard.engine

/** 美国号码归属地：州代码 + 城市（城市可能没有数据）。 */
data class UsRegion(val state: String, val city: String?)

/** 美国城市，state 是两位州代码。 */
data class UsCity(val state: String, val city: String) {
    val key: String get() = state + "|" + city
}

/**
 * 美国号码归属地数据。
 *
 * 数据来自 tools/update-us-data.ps1 生成的 assets/us_regions.txt：
 *  - 区号（NPA） -> 州 / 华盛顿特区，来源 NANPA；
 *  - 3~6 位前缀 -> 城市，来源 libphonenumber geocoding。键越长越具体：
 *    整个区号、区号 + 交换局前一位、前两位、整个交换局（NPA-NXX）。
 *
 * 查城市时从最具体的层级开始逐级回退，都没有数据就只返回州。
 * 整个文件常驻内存（约 3 万条），查询是几次哈希查找，可以直接在拦截路径上同步调用。
 */
class UsRegions private constructor(
    private val areaStates: Map<String, String>,
    private val prefixCities: Map<String, String>
) {

    val areaCodeCount: Int get() = areaStates.size

    /** 城市前缀记录数（所有层级）。 */
    val prefixCount: Int get() = prefixCities.size

    /** 交换局级（完整 NPA-NXX）的城市记录数。 */
    val exchangeCount: Int get() = prefixCities.keys.count { it.length == 6 }

    /** 6 位 NPA-NXX -> 归属地；区号不在数据里返回 null。 */
    fun find(npaNxx: String): UsRegion? {
        if (npaNxx.length != 6) return null
        val state = areaStates[npaNxx.substring(0, 3)] ?: return null
        return UsRegion(state, cityOf(npaNxx))
    }

    /** 3 位区号 -> 州代码。 */
    fun stateOf(areaCode: String): String? = areaStates[areaCode]

    /** 全部州代码（含华盛顿特区），升序。 */
    val states: List<String> by lazy { areaStates.values.distinct().sorted() }

    /** 全部城市，按州代码、城市名的字母序。 */
    val cities: List<UsCity> by lazy {
        prefixCities.entries
            .mapNotNull { (key, city) ->
                val state = areaStates[key.substring(0, 3)] ?: return@mapNotNull null
                UsCity(state, city)
            }
            .distinct()
            .sortedWith(compareBy({ it.state }, { it.city }))
    }

    /** 从最具体的层级开始找城市：交换局 > 交换局前两位 > 前一位 > 整个区号。 */
    private fun cityOf(npaNxx: String): String? =
        prefixCities[npaNxx]
            ?: prefixCities[npaNxx.substring(0, 5)]
            ?: prefixCities[npaNxx.substring(0, 4)]
            ?: prefixCities[npaNxx.substring(0, 3)]

    companion object {
        /** 合法数据至少应有的区号数量，用来挡住被截断的文件。 */
        const val MIN_AREA_CODES = 300

        /** 合法数据至少应有的城市前缀数量。 */
        const val MIN_PREFIXES = 10_000

        /**
         * 解析 us_regions.txt。格式：
         *   A|<区号>|<州代码>
         *   C|<区号>[<交换局前 1~3 位>]|<城市>
         *   # 开头的行是注释，其余无法识别的行会被忽略。
         */
        fun parse(
            text: String,
            minAreaCodes: Int = MIN_AREA_CODES,
            minPrefixes: Int = MIN_PREFIXES
        ): UsRegions {
            val areaStates = HashMap<String, String>()
            val prefixCities = HashMap<String, String>()
            for (line in text.lineSequence()) {
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split('|', limit = 3)
                if (parts.size != 3) continue
                when (parts[0]) {
                    "A" -> if (parts[1].length == 3) areaStates[parts[1]] = parts[2]
                    "C" -> if (parts[1].length in 3..6 && parts[2].isNotEmpty()) {
                        prefixCities[parts[1]] = parts[2]
                    }
                }
            }
            require(areaStates.size >= minAreaCodes) { "美国区号数据不完整：" + areaStates.size }
            require(prefixCities.size >= minPrefixes) { "美国城市数据不完整：" + prefixCities.size }
            return UsRegions(areaStates, prefixCities)
        }
    }
}
