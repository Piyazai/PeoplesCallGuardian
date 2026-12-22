package com.example.callguard.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.concurrent.Executors

data class LogEntry(
    val id: Long,
    val timeMillis: Long,
    val rawNumber: String,
    val normalized: String,
    val kind: String,
    val action: String,
    val reason: String,
    val detail: String,
    val isContact: Boolean,
    val elapsedMs: Long
)

/**
 * 拦截记录，只存本机 SQLite。
 * 写入放到单线程后台执行，不占用来电筛选的响应时间。
 */
class BlockLog(context: Context) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                time INTEGER NOT NULL,
                raw TEXT NOT NULL,
                normalized TEXT NOT NULL,
                kind TEXT NOT NULL,
                action TEXT NOT NULL,
                reason TEXT NOT NULL,
                detail TEXT NOT NULL,
                contact INTEGER NOT NULL,
                elapsed INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_time ON " + TABLE + "(time DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE)
        onCreate(db)
    }

    fun appendAsync(
        timeMillis: Long,
        rawNumber: String,
        normalized: String,
        kind: String,
        action: String,
        reason: String,
        detail: String,
        isContact: Boolean,
        elapsedMs: Long
    ) {
        writer.execute {
            runCatching {
                val values = ContentValues().apply {
                    put("time", timeMillis)
                    put("raw", rawNumber)
                    put("normalized", normalized)
                    put("kind", kind)
                    put("action", action)
                    put("reason", reason)
                    put("detail", detail)
                    put("contact", if (isContact) 1 else 0)
                    put("elapsed", elapsedMs)
                }
                writableDatabase.insert(TABLE, null, values)
            }
        }
    }

    fun recent(limit: Int = 200): List<LogEntry> {
        val result = mutableListOf<LogEntry>()
        readableDatabase.query(
            TABLE, null, null, null, null, null, "time DESC", limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    LogEntry(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                        timeMillis = cursor.getLong(cursor.getColumnIndexOrThrow("time")),
                        rawNumber = cursor.getString(cursor.getColumnIndexOrThrow("raw")),
                        normalized = cursor.getString(cursor.getColumnIndexOrThrow("normalized")),
                        kind = cursor.getString(cursor.getColumnIndexOrThrow("kind")),
                        action = cursor.getString(cursor.getColumnIndexOrThrow("action")),
                        reason = cursor.getString(cursor.getColumnIndexOrThrow("reason")),
                        detail = cursor.getString(cursor.getColumnIndexOrThrow("detail")),
                        isContact = cursor.getInt(cursor.getColumnIndexOrThrow("contact")) == 1,
                        elapsedMs = cursor.getLong(cursor.getColumnIndexOrThrow("elapsed"))
                    )
                )
            }
        }
        return result
    }

    fun clear() {
        writableDatabase.delete(TABLE, null, null)
    }

    private companion object {
        const val DB_NAME = "blocklog.db"
        const val DB_VERSION = 1
        const val TABLE = "screening_log"

        val writer = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "callguard-log").apply { isDaemon = true }
        }
    }
}
