package com.example.callguard.engine

/**
 * 手机号段归属地库（phone.dat）解析器。
 *
 * 数据来源：https://github.com/xluohome/phonedata （GPL-3.0，数据版本 2302）
 *
 * 文件布局：
 *  - 头部 8 字节：4 字节 ASCII 版本号 + 4 字节小端 firstIndexOffset
 *  - 记录区：UTF-8 字符串 "省份|城市|邮编|长途区号"，以 \0 结尾
 *  - 索引区：每条 9 字节 = 4 字节小端号段（前七位）+ 4 字节小端记录绝对偏移 + 1 字节运营商类型
 *
 * 整个文件常驻内存（约 4.5 MB），查询为二分查找，无 IO、无锁，
 * 可以直接在来电拦截路径上同步调用。
 */
class PhoneDat(private val bytes: ByteArray) {

    /** 数据版本，如 "2302" 表示 2023 年 02 月。 */
    val version: String

    /** 索引条数，即号段记录数。 */
    val indexCount: Int

    private val firstIndexOffset: Int

    init {
        require(bytes.size > HEADER_LENGTH) { "phone.dat 太小：" + bytes.size + " 字节" }
        version = String(bytes, 0, 4, Charsets.US_ASCII)
        firstIndexOffset = readInt(4)
        require(firstIndexOffset in HEADER_LENGTH..bytes.size) {
            "firstIndexOffset 非法：" + firstIndexOffset
        }
        require((bytes.size - firstIndexOffset) % INDEX_LENGTH == 0) {
            "索引区长度不是 " + INDEX_LENGTH + " 的整数倍"
        }
        indexCount = (bytes.size - firstIndexOffset) / INDEX_LENGTH
    }

    /** 按前七位号段查询，查不到返回 null。 */
    fun find(sevenDigits: String): PhoneRecord? {
        if (sevenDigits.length != 7 || !sevenDigits.all { it in '0'..'9' }) return null
        val target = sevenDigits.toInt()
        var left = 0
        var right = indexCount - 1
        while (left <= right) {
            val mid = (left + right) ushr 1
            val offset = firstIndexOffset + mid * INDEX_LENGTH
            val prefix = readInt(offset)
            when {
                prefix < target -> left = mid + 1
                prefix > target -> right = mid - 1
                else -> return readRecord(readInt(offset + 4), bytes[offset + 8].toInt() and 0xFF)
            }
        }
        return null
    }

    /** 便捷方法：传入 11 位手机号。 */
    fun findByMobile(mobile: String): PhoneRecord? =
        if (mobile.length == 11 && mobile.all { it in '0'..'9' }) find(mobile.substring(0, 7)) else null

    /**
     * 解析记录区，返回 区号（不含前导 0） -> 归属城市列表。
     * 同一个区号可能对应多个城市，例如 0551 同时属于合肥与巢湖。
     */
    fun areaCodeIndex(): Map<String, List<CityRef>> {
        val result = LinkedHashMap<String, MutableList<CityRef>>()
        var offset = HEADER_LENGTH
        while (offset < firstIndexOffset) {
            var end = offset
            while (end < firstIndexOffset && bytes[end].toInt() != 0) end++
            if (end > offset) {
                val parts = String(bytes, offset, end - offset, Charsets.UTF_8).split('|')
                // 上游数据存在个别脏值（例如区号写成 "00479"），统一去掉全部前导 0。
                val areaCode = parts.getOrNull(3)?.trimStart('0').orEmpty()
                if (parts.size >= 4 && areaCode.isNotEmpty()) {
                    result.getOrPut(areaCode) { mutableListOf() }
                        .add(CityRef(parts[0], parts[1]))
                }
            }
            offset = end + 1
        }
        return result
    }

    /** 记录区里的全部城市（去重）。 */
    fun allCities(): List<CityRef> =
        areaCodeIndex().values.flatten().distinct()

    private fun readRecord(offset: Int, carrierCode: Int): PhoneRecord? {
        if (offset < HEADER_LENGTH || offset >= firstIndexOffset) return null
        var end = offset
        while (end < bytes.size && bytes[end].toInt() != 0) end++
        val parts = String(bytes, offset, end - offset, Charsets.UTF_8).split('|')
        if (parts.size < 4) return null
        return PhoneRecord(
            province = parts[0],
            city = parts[1],
            zipCode = parts[2],
            areaCode = parts[3].trimStart('0'),
            carrier = Carrier.fromCode(carrierCode)
        )
    }

    private fun readInt(off: Int): Int = readIntAt(bytes, off)

    companion object {
        const val HEADER_LENGTH = 8
        const val INDEX_LENGTH = 9

        /** 合法号段库至少应有的索引条数，用来挡住空壳或被截断的文件。 */
        const val MIN_INDEX_COUNT = 100_000

        /** 合法号段库至少应有的区号数量。 */
        const val MIN_AREA_CODES = 100

        /** 读小端 32 位整数。 */
        fun readIntAt(bytes: ByteArray, offset: Int): Int =
            (bytes[offset].toInt() and 0xFF) or
                ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 3].toInt() and 0xFF) shl 24)

        /**
         * 校验一份 phone.dat 能否安全导入：通过返回 null，否则返回错误码。
         *
         * 导入新数据前调用，校验不通过就不落盘。检查项：
         * 头部格式、索引区长度、号段是否升序且为 7 位、记录偏移是否落在记录区内、
         * 记录是否完整（省|市|邮编|区号，以 NUL 结尾），以及区号数量是否合理。
         */
        fun validate(bytes: ByteArray): DataError? {
            if (bytes.size <= HEADER_LENGTH) return DataError.FILE_TOO_SMALL
            val version = String(bytes, 0, 4, Charsets.US_ASCII)
            if (!version.all { it in '0'..'9' }) return DataError.BAD_VERSION

            val firstIndexOffset = readIntAt(bytes, 4)
            if (firstIndexOffset < HEADER_LENGTH || firstIndexOffset > bytes.size) {
                return DataError.BAD_INDEX_OFFSET
            }
            val indexBytes = bytes.size - firstIndexOffset
            if (indexBytes % INDEX_LENGTH != 0) return DataError.BAD_INDEX_LENGTH
            val indexCount = indexBytes / INDEX_LENGTH
            if (indexCount < MIN_INDEX_COUNT) return DataError.TOO_FEW_RECORDS

            var previous = -1
            var offset = firstIndexOffset
            for (i in 0 until indexCount) {
                val prefix = readIntAt(bytes, offset)
                if (prefix < previous) return DataError.INDEX_NOT_SORTED
                if (prefix < 1_000_000 || prefix > 9_999_999) return DataError.BAD_PREFIX
                val recordOffset = readIntAt(bytes, offset + 4)
                if (recordOffset < HEADER_LENGTH || recordOffset >= firstIndexOffset) {
                    return DataError.BAD_RECORD_OFFSET
                }
                if (!recordWellFormed(bytes, recordOffset, firstIndexOffset)) {
                    return DataError.BAD_RECORD
                }
                previous = prefix
                offset += INDEX_LENGTH
            }

            val dat = try {
                PhoneDat(bytes)
            } catch (e: IllegalArgumentException) {
                return DataError.BAD_STRUCTURE
            }
            if (dat.areaCodeIndex().size < MIN_AREA_CODES) return DataError.TOO_FEW_AREA_CODES
            return null
        }

        /** 记录必须落在记录区内、以 NUL 结尾，并且至少含 3 个分隔符（省|市|邮编|区号）。 */
        private fun recordWellFormed(bytes: ByteArray, offset: Int, limit: Int): Boolean {
            var i = offset
            var separators = 0
            while (i < limit) {
                val b = bytes[i].toInt()
                if (b == 0) return separators >= 3
                if (b == '|'.code) separators++
                i++
            }
            return false
        }
    }
}

data class PhoneRecord(
    val province: String,
    val city: String,
    val zipCode: String,
    /** 长途区号，不含前导 0，例如 "571" 表示 0571。 */
    val areaCode: String,
    val carrier: Carrier
)

data class CityRef(val province: String, val city: String)

/** 运营商类型，编码来自 phone.dat 索引区；显示名称由界面层按语言给出。 */
enum class Carrier(val code: Int) {
    CMCC(1),
    CUCC(2),
    CTCC(3),
    CTCC_VIRTUAL(4),
    CUCC_VIRTUAL(5),
    CMCC_VIRTUAL(6),
    CBCC(7),
    CBCC_VIRTUAL(8),
    UNKNOWN(0);

    val isVirtual: Boolean
        get() = this == CTCC_VIRTUAL || this == CUCC_VIRTUAL ||
            this == CMCC_VIRTUAL || this == CBCC_VIRTUAL

    companion object {
        private val byCode = entries.associateBy { it.code }
        fun fromCode(code: Int): Carrier = byCode[code] ?: UNKNOWN
    }
}
