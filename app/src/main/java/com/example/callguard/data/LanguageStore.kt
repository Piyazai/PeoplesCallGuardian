package com.example.callguard.data

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * 界面语言偏好。
 *
 * 偏好只影响本应用：Application 与 Activity 都在 attachBaseContext 里按偏好重建配置，
 * 所以切换语言后 recreate 即可生效，不需要重启进程。
 */
object LanguageStore {

    /** 跟随系统语言。 */
    const val SYSTEM = "system"
    const val ZH_CN = "zh-CN"
    const val EN_US = "en-US"

    val options: List<String> = listOf(SYSTEM, ZH_CN, EN_US)

    private const val PREFS_NAME = "language"
    private const val KEY_LANGUAGE = "language"

    fun load(context: Context): String {
        val value = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, SYSTEM) ?: SYSTEM
        return if (value in options) value else SYSTEM
    }

    fun save(context: Context, value: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANGUAGE, value).apply()
    }

    /** 按语言偏好包装上下文；跟随系统时原样返回。 */
    fun wrap(base: Context): Context {
        val locale = when (load(base)) {
            ZH_CN -> Locale.SIMPLIFIED_CHINESE
            EN_US -> Locale.US
            else -> return base
        }
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
