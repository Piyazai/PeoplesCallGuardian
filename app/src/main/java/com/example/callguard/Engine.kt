package com.example.callguard

import android.content.Context
import android.util.Log
import com.example.callguard.data.DataInfo
import com.example.callguard.data.DataResult
import com.example.callguard.data.PhoneDataStore
import com.example.callguard.engine.CityRef
import com.example.callguard.engine.DataError
import com.example.callguard.engine.NumberClassifier
import com.example.callguard.engine.PhoneDat
import com.example.callguard.engine.RuleConfig
import com.example.callguard.engine.RuleEngine
import com.example.callguard.engine.UsCity
import com.example.callguard.engine.UsRegions
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * 进程内单例：号段库、号码分类器、美国归属数据与规则引擎。
 *
 * 号段库首次使用时整体载入内存（约 4.5 MB），之后查询无 IO、无锁。
 * 来电筛选路径通过双检锁保证只初始化一次。
 */
object Engine {

    @Volatile private var dat: PhoneDat? = null
    @Volatile private var classifier: NumberClassifier? = null
    @Volatile private var areaIndex: Map<String, List<CityRef>>? = null
    @Volatile private var store: PhoneDataStore? = null
    @Volatile private var usData: UsRegions? = null
    @Volatile private var usDataLoaded = false

    /** 预热全部数据；任何一步失败都只记日志，不让预热线程把进程带崩。 */
    fun warmUp(context: Context) {
        val app = context.applicationContext
        runCatching { ensure(app) }
        runCatching { usRegions(app) }
    }

    fun phoneDat(context: Context): PhoneDat = ensure(context.applicationContext).first

    fun classifier(context: Context): NumberClassifier = ensure(context.applicationContext).second

    fun ruleEngine(context: Context, config: RuleConfig): RuleEngine {
        val app = context.applicationContext
        val dat = phoneDat(app)
        val index = areaCodeIndex(app)
        val us = usRegions(app)
        return RuleEngine(
            config,
            { sevenDigits -> dat.find(sevenDigits) },
            { areaCode -> index[areaCode].orEmpty() },
            { npaNxx -> us?.find(npaNxx) }
        )
    }

    /** 区号 -> 城市列表，区号不含前导 0。 */
    fun areaCodeIndex(context: Context): Map<String, List<CityRef>> {
        ensure(context.applicationContext)
        return areaIndex!!
    }

    /** 全部区号（不含前导 0），升序。 */
    fun areaCodes(context: Context): List<String> = areaCodeIndex(context).keys.sorted()

    /** 全部省份，升序。 */
    fun provinces(context: Context): List<String> =
        areaCodeIndex(context).values.flatten().map { it.province }.distinct().sorted()

    /** 全部城市，按省市排序。 */
    fun cities(context: Context): List<CityRef> =
        areaCodeIndex(context).values.flatten().distinct()
            .sortedWith(compareBy({ it.province }, { it.city }))

    /**
     * 美国号码归属数据；资产缺失或损坏时返回 null，
     * 此时美国号码按"号段库查不到"处理，不影响其他规则。
     */
    fun usRegions(context: Context): UsRegions? {
        if (usDataLoaded) return usData
        synchronized(this) {
            if (!usDataLoaded) {
                usData = runCatching {
                    context.applicationContext.assets.open(US_ASSET_NAME).use { input ->
                        UsRegions.parse(String(input.readBytes(), Charsets.UTF_8))
                    }
                }.onFailure { error -> Log.w(TAG, "美国归属数据加载失败", error) }.getOrNull()
                usDataLoaded = true
            }
        }
        return usData
    }

    /** 全部美国州代码（含华盛顿特区），升序。 */
    fun usStates(context: Context): List<String> = usRegions(context)?.states.orEmpty()

    /** 全部美国城市，按州代码、城市名排序。 */
    fun usCities(context: Context): List<UsCity> = usRegions(context)?.cities.orEmpty()

    /** 当前生效的号段数据信息。 */
    fun dataInfo(context: Context): DataInfo {
        val app = context.applicationContext
        return store(app).info(phoneDat(app))
    }

    /** 从输入流导入新的号段数据；校验失败时不影响现有数据。 */
    fun importData(context: Context, input: InputStream): DataResult {
        val app = context.applicationContext
        val bytes = try {
            readAtMost(input, MAX_IMPORT_BYTES)
        } catch (e: Exception) {
            return DataResult.Failure(DataError.READ_FAILED, e.message.orEmpty())
        } ?: return DataResult.Failure(DataError.FILE_TOO_LARGE, (MAX_IMPORT_BYTES / 1024 / 1024).toString())
        if (bytes.isEmpty()) return DataResult.Failure(DataError.FILE_EMPTY)

        val result = store(app).import(bytes, System.currentTimeMillis())
        if (result is DataResult.Success) reload(app)
        return result
    }

    /** 回滚到上一版数据；没有可回滚的内容时返回失败。 */
    fun rollbackData(context: Context): DataResult {
        val app = context.applicationContext
        return if (store(app).rollback(System.currentTimeMillis())) {
            reload(app)
            DataResult.Success(dataInfo(app))
        } else {
            DataResult.Failure(DataError.NOTHING_TO_ROLLBACK)
        }
    }

    /** 恢复内置数据。 */
    fun resetData(context: Context): DataResult {
        val app = context.applicationContext
        return if (store(app).reset()) {
            reload(app)
            DataResult.Success(dataInfo(app))
        } else {
            DataResult.Failure(DataError.ALREADY_BUILT_IN)
        }
    }

    private fun reload(context: Context) {
        synchronized(this) {
            val loaded = store(context).load()
            val index = loaded.areaCodeIndex()
            dat = loaded
            areaIndex = index
            classifier = NumberClassifier(index.keys)
        }
    }

    private fun ensure(context: Context): Pair<PhoneDat, NumberClassifier> {
        val d = dat
        val c = classifier
        if (d != null && c != null) return d to c
        reload(context)
        return dat!! to classifier!!
    }

    private fun store(context: Context): PhoneDataStore = store ?: synchronized(this) {
        store ?: PhoneDataStore(context.filesDir) {
            context.assets.open(ASSET_NAME).use { it.readBytes() }
        }.also { store = it }
    }

    /** 读取输入流，超过上限返回 null，避免大文件撑爆内存。 */
    private fun readAtMost(input: InputStream, limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private const val TAG = "CallGuard"
    private const val ASSET_NAME = "phone.dat"
    private const val US_ASSET_NAME = "us_regions.txt"
    private const val MAX_IMPORT_BYTES = 32 * 1024 * 1024
}
