package com.example.callguard.data

import android.content.Context
import com.example.callguard.engine.Action
import com.example.callguard.engine.Reason

data class DiagnosticsSnapshot(
    val screened: Int,
    val blocked: Int,
    val lastTimeMillis: Long,
    val lastNumber: String,
    val lastDecision: String,
    val lastElapsedMs: Long
)

/**
 * 诊断计数：用来确认"系统到底有没有把来电交给本应用"。
 * 某些定制 ROM 上通话筛选角色可能失效，这里能第一时间看出来。
 */
object Diagnostics {

    fun record(context: Context, rawNumber: String, action: Action, reason: Reason, elapsedMs: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        editor.putInt(KEY_SCREENED, prefs.getInt(KEY_SCREENED, 0) + 1)
        if (action == Action.BLOCK) {
            editor.putInt(KEY_BLOCKED, prefs.getInt(KEY_BLOCKED, 0) + 1)
        }
        editor.putLong(KEY_LAST_TIME, System.currentTimeMillis())
        editor.putString(KEY_LAST_NUMBER, rawNumber)
        editor.putString(KEY_LAST_DECISION, action.name + " / " + reason.name)
        editor.putLong(KEY_LAST_ELAPSED, elapsedMs)
        editor.apply()
    }

    fun snapshot(context: Context): DiagnosticsSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return DiagnosticsSnapshot(
            screened = prefs.getInt(KEY_SCREENED, 0),
            blocked = prefs.getInt(KEY_BLOCKED, 0),
            lastTimeMillis = prefs.getLong(KEY_LAST_TIME, 0L),
            lastNumber = prefs.getString(KEY_LAST_NUMBER, "").orEmpty(),
            lastDecision = prefs.getString(KEY_LAST_DECISION, "").orEmpty(),
            lastElapsedMs = prefs.getLong(KEY_LAST_ELAPSED, 0L)
        )
    }

    fun reset(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    private const val PREFS_NAME = "diagnostics"
    private const val KEY_SCREENED = "screened"
    private const val KEY_BLOCKED = "blocked"
    private const val KEY_LAST_TIME = "last_time"
    private const val KEY_LAST_NUMBER = "last_number"
    private const val KEY_LAST_DECISION = "last_decision"
    private const val KEY_LAST_ELAPSED = "last_elapsed"
}
