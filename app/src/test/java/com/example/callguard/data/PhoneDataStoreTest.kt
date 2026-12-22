package com.example.callguard.data

import com.example.callguard.engine.PhoneDat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PhoneDataStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun assetBytes(): ByteArray = File("src/main/assets/phone.dat").readBytes()

    /** 内置数据的版本号，随数据更新变化，避免在断言里写死。 */
    private val assetVersion: String by lazy { PhoneDat(assetBytes()).version }

    private fun withVersion(bytes: ByteArray, version: String): ByteArray {
        val copy = bytes.copyOf()
        version.forEachIndexed { index, c -> copy[index] = c.code.toByte() }
        return copy
    }

    @Test
    fun usesAssetByDefault() {
        val store = PhoneDataStore(folder.root) { assetBytes() }
        assertEquals(assetVersion, store.load().version)
        val state = store.filesState()
        assertEquals(DataSource.ASSET, state.source)
        assertFalse(state.hasBackup)
    }

    @Test
    fun importThenBackupRollbackAndReset() {
        val store = PhoneDataStore(folder.root) { assetBytes() }

        val first = store.import(withVersion(assetBytes(), "2401"), 1_000L)
        assertTrue(first is DataResult.Success)
        assertEquals("2401", store.load().version)
        assertEquals(DataSource.IMPORTED, store.filesState().source)
        assertFalse(store.filesState().hasBackup)

        val second = store.import(withVersion(assetBytes(), "2402"), 2_000L)
        assertTrue(second is DataResult.Success)
        assertTrue(store.filesState().hasBackup)
        assertEquals(2_000L, store.filesState().importedAtMillis)

        assertTrue(store.rollback(3_000L))
        assertEquals("2401", store.load().version)
        assertFalse(store.filesState().hasBackup)

        assertTrue(store.reset())
        assertEquals(assetVersion, store.load().version)
        assertEquals(DataSource.ASSET, store.filesState().source)
    }

    @Test
    fun rollbackWithoutBackupFallsBackToAsset() {
        val store = PhoneDataStore(folder.root) { assetBytes() }
        store.import(withVersion(assetBytes(), "2401"), 1_000L)
        assertTrue(store.rollback(2_000L))
        assertEquals(assetVersion, store.load().version)
        assertEquals(DataSource.ASSET, store.filesState().source)
    }

    @Test
    fun nothingToRollbackOrReset() {
        val store = PhoneDataStore(folder.root) { assetBytes() }
        assertFalse(store.rollback(1_000L))
        assertFalse(store.reset())
    }

    @Test
    fun rejectsInvalidFilesWithoutSideEffects() {
        val store = PhoneDataStore(folder.root) { assetBytes() }
        val bytes = assetBytes()

        assertTrue(store.import(ByteArray(0), 1L) is DataResult.Failure)
        assertTrue(store.import("not a phone.dat".toByteArray(), 1L) is DataResult.Failure)
        assertTrue(store.import(bytes.copyOf(1000), 1L) is DataResult.Failure)
        assertTrue(store.import(bytes.copyOf(bytes.size - 1), 1L) is DataResult.Failure)
        assertTrue(store.import(withVersion(bytes, "x302"), 1L) is DataResult.Failure)

        assertEquals(DataSource.ASSET, store.filesState().source)
        assertEquals(assetVersion, store.load().version)
    }

    @Test
    fun corruptedImportedFileFallsBackToAsset() {
        val store = PhoneDataStore(folder.root) { assetBytes() }
        store.import(withVersion(assetBytes(), "2401"), 1_000L)
        File(folder.root, "phone.dat").writeBytes("garbage".toByteArray())
        assertEquals(assetVersion, store.load().version)
    }

    @Test
    fun infoReflectsImportedData() {
        val store = PhoneDataStore(folder.root) { assetBytes() }
        val dat = store.load()
        val info = store.info(dat)
        assertEquals(dat.version, info.version)
        assertEquals(dat.indexCount, info.indexCount)
        assertEquals(DataSource.ASSET, info.source)
        assertTrue(info.areaCodeCount >= PhoneDat.MIN_AREA_CODES)
    }
}
