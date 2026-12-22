package com.example.callguard.data

import com.example.callguard.engine.DataError
import com.example.callguard.engine.PhoneDat
import java.io.File

enum class DataSource { ASSET, IMPORTED }

data class DataFilesState(
    val source: DataSource,
    val importedAtMillis: Long,
    val hasBackup: Boolean
)

data class DataInfo(
    val version: String,
    val indexCount: Int,
    val areaCodeCount: Int,
    val source: DataSource,
    val importedAtMillis: Long,
    val hasBackup: Boolean
)

sealed class DataResult {
    data class Success(val info: DataInfo) : DataResult()

    /** 失败原因用错误码表示，文案由界面层按语言给出；detail 是可选的补充信息。 */
    data class Failure(val error: DataError, val detail: String = "") : DataResult()
}

/**
 * 号段数据文件管理：内置资产 + 用户导入文件，支持校验、备份与回滚。
 *
 * 纯 Kotlin 实现，不依赖 Android，便于单元测试。
 * 导入的文件放在 filesDir 下，优先于内置资产；每次导入都会把上一版留作备份。
 */
class PhoneDataStore(
    private val filesDir: File,
    private val assetLoader: () -> ByteArray
) {

    private val importedFile = File(filesDir, FILE_NAME)
    private val backupFile = File(filesDir, FILE_NAME + ".bak")
    private val stampFile = File(filesDir, FILE_NAME + ".stamp")

    /** 载入当前生效的数据：优先用户导入文件，损坏时回退到内置资产。 */
    fun load(): PhoneDat {
        if (importedFile.exists()) {
            runCatching { PhoneDat(importedFile.readBytes()) }
                .onSuccess { return it }
        }
        return PhoneDat(assetLoader())
    }

    fun filesState(): DataFilesState = DataFilesState(
        source = if (importedFile.exists()) DataSource.IMPORTED else DataSource.ASSET,
        importedAtMillis = stampFile.takeIf { it.exists() }
            ?.let { runCatching { it.readText().trim().toLong() }.getOrDefault(0L) } ?: 0L,
        hasBackup = backupFile.exists()
    )

    /** 校验并导入新数据；校验失败时不落盘、不影响现有数据。 */
    fun import(bytes: ByteArray, nowMillis: Long): DataResult {
        val error = PhoneDat.validate(bytes)
        if (error != null) return DataResult.Failure(error)
        return try {
            if (importedFile.exists()) {
                importedFile.copyTo(backupFile, overwrite = true)
            }
            val tmp = File(filesDir, FILE_NAME + ".tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(importedFile)) {
                tmp.copyTo(importedFile, overwrite = true)
                tmp.delete()
            }
            stampFile.writeText(nowMillis.toString())
            DataResult.Success(info(PhoneDat(bytes)))
        } catch (e: Exception) {
            DataResult.Failure(DataError.WRITE_FAILED, e.message.orEmpty())
        }
    }

    /**
     * 回滚到上一版：有备份就恢复备份，没有备份但有导入文件就退回内置数据。
     * 没有可回滚的内容时返回 false。
     */
    fun rollback(nowMillis: Long): Boolean = when {
        backupFile.exists() -> {
            backupFile.copyTo(importedFile, overwrite = true)
            backupFile.delete()
            stampFile.writeText(nowMillis.toString())
            true
        }
        importedFile.exists() -> {
            importedFile.delete()
            stampFile.delete()
            true
        }
        else -> false
    }

    /** 恢复内置数据。 */
    fun reset(): Boolean {
        val existed = importedFile.exists() || backupFile.exists()
        importedFile.delete()
        backupFile.delete()
        stampFile.delete()
        return existed
    }

    fun info(dat: PhoneDat): DataInfo {
        val state = filesState()
        return DataInfo(
            version = dat.version,
            indexCount = dat.indexCount,
            areaCodeCount = dat.areaCodeIndex().size,
            source = state.source,
            importedAtMillis = state.importedAtMillis,
            hasBackup = state.hasBackup
        )
    }

    private companion object {
        const val FILE_NAME = "phone.dat"
    }
}
