package com.example.callguard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * 导入校验：只有结构完整、规模合理的 phone.dat 才能落盘。
 */
class PhoneDatValidateTest {

    companion object {
        private lateinit var bytes: ByteArray

        @JvmStatic
        @BeforeClass
        fun load() {
            val file = File("src/main/assets/phone.dat")
            assertTrue("找不到 phone.dat：" + file.absolutePath, file.exists())
            bytes = file.readBytes()
        }
    }

    private val firstIndexOffset: Int
        get() = PhoneDat.readIntAt(bytes, 4)

    private fun writeInt(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xFF).toByte()
        target[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        target[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        target[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun withVersion(version: String): ByteArray {
        val copy = bytes.copyOf()
        version.forEachIndexed { index, c -> copy[index] = c.code.toByte() }
        return copy
    }

    @Test
    fun bundledAssetPasses() {
        assertNull(PhoneDat.validate(bytes))
    }

    @Test
    fun otherVersionsPass() {
        assertNull(PhoneDat.validate(withVersion("2401")))
    }

    @Test
    fun rejectsEmptyAndGarbage() {
        assertEquals(DataError.FILE_TOO_SMALL, PhoneDat.validate(ByteArray(0)))
        assertEquals(DataError.BAD_VERSION, PhoneDat.validate("not a phone.dat".toByteArray()))
        assertEquals(DataError.BAD_VERSION, PhoneDat.validate("<html>404 Not Found</html>".toByteArray()))
    }

    @Test
    fun rejectsBadVersion() {
        assertEquals(DataError.BAD_VERSION, PhoneDat.validate(withVersion("x302")))
    }

    @Test
    fun rejectsTruncatedFiles() {
        assertEquals(DataError.BAD_INDEX_OFFSET, PhoneDat.validate(bytes.copyOf(1000)))
        assertEquals(DataError.BAD_INDEX_LENGTH, PhoneDat.validate(bytes.copyOf(bytes.size - 1)))
        assertEquals(
            DataError.TOO_FEW_RECORDS,
            PhoneDat.validate(bytes.copyOf(firstIndexOffset + PhoneDat.INDEX_LENGTH * 10))
        )
    }

    @Test
    fun rejectsUnsortedIndex() {
        val copy = bytes.copyOf()
        writeInt(copy, firstIndexOffset, 9_999_999)
        assertEquals(DataError.INDEX_NOT_SORTED, PhoneDat.validate(copy))
    }

    @Test
    fun rejectsPrefixThatIsNotSevenDigits() {
        val copy = bytes.copyOf()
        writeInt(copy, firstIndexOffset, 12345)
        assertEquals(DataError.BAD_PREFIX, PhoneDat.validate(copy))
    }

    @Test
    fun rejectsRecordOffsetOutOfRange() {
        val tooLarge = bytes.copyOf()
        writeInt(tooLarge, firstIndexOffset + 4, bytes.size)
        assertEquals(DataError.BAD_RECORD_OFFSET, PhoneDat.validate(tooLarge))

        val tooSmall = bytes.copyOf()
        writeInt(tooSmall, firstIndexOffset + 4, 0)
        assertEquals(DataError.BAD_RECORD_OFFSET, PhoneDat.validate(tooSmall))
    }

    @Test
    fun rejectsIncompleteRecord() {
        val copy = bytes.copyOf()
        writeInt(copy, firstIndexOffset + 4, firstIndexOffset - 1)
        assertEquals(DataError.BAD_RECORD, PhoneDat.validate(copy))
    }
}
