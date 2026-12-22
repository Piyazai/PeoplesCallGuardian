package com.example.callguard.data

import android.content.Context
import android.content.SharedPreferences
import com.example.callguard.engine.Action
import com.example.callguard.engine.RuleConfig

/**
 * 规则配置存储。
 *
 * 用 SharedPreferences 而不是异步方案：来电筛选必须在几秒内同步返回，
 * 配置读取得越简单越稳。
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): RuleConfig = RuleConfig(
        enabled = prefs.getBoolean(KEY_ENABLED, true),
        allowContacts = prefs.getBoolean(KEY_ALLOW_CONTACTS, true),
        whitelistNumbers = prefs.stringSet(KEY_WL_NUMBERS),
        blacklistNumbers = prefs.stringSet(KEY_BL_NUMBERS),
        blacklistProvinces = prefs.stringSet(KEY_BL_PROVINCES),
        blacklistCities = prefs.stringSet(KEY_BL_CITIES),
        blacklistUsStates = prefs.stringSet(KEY_BL_US_STATES),
        blacklistUsCities = prefs.stringSet(KEY_BL_US_CITIES),
        whitelistAreaCodes = prefs.stringSet(KEY_WL_AREA_CODES),
        whitelistProvinces = prefs.stringSet(KEY_WL_PROVINCES),
        whitelistCities = prefs.stringSet(KEY_WL_CITIES),
        whitelistUsStates = prefs.stringSet(KEY_WL_US_STATES),
        whitelistUsCities = prefs.stringSet(KEY_WL_US_CITIES),
        blockInternational = prefs.getBoolean(KEY_BLOCK_INTERNATIONAL, true),
        blockTollFree = prefs.getBoolean(KEY_BLOCK_TOLL_FREE, false),
        blockServiceShort = prefs.getBoolean(KEY_BLOCK_SERVICE_SHORT, false),
        blockHidden = prefs.getBoolean(KEY_BLOCK_HIDDEN, false),
        blockVirtualCarrier = prefs.getBoolean(KEY_BLOCK_VIRTUAL_CARRIER, false),
        defaultAction = prefs.action(KEY_DEFAULT_ACTION, Action.BLOCK),
        notFoundAction = prefs.action(KEY_NOT_FOUND_ACTION, Action.ALLOW),
        unclassifiedAction = prefs.action(KEY_UNCLASSIFIED_ACTION, Action.ALLOW)
    )

    fun save(config: RuleConfig) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putBoolean(KEY_ALLOW_CONTACTS, config.allowContacts)
            .putStringSet(KEY_WL_NUMBERS, config.whitelistNumbers)
            .putStringSet(KEY_BL_NUMBERS, config.blacklistNumbers)
            .putStringSet(KEY_BL_PROVINCES, config.blacklistProvinces)
            .putStringSet(KEY_BL_CITIES, config.blacklistCities)
            .putStringSet(KEY_BL_US_STATES, config.blacklistUsStates)
            .putStringSet(KEY_BL_US_CITIES, config.blacklistUsCities)
            .putStringSet(KEY_WL_AREA_CODES, config.whitelistAreaCodes)
            .putStringSet(KEY_WL_PROVINCES, config.whitelistProvinces)
            .putStringSet(KEY_WL_CITIES, config.whitelistCities)
            .putStringSet(KEY_WL_US_STATES, config.whitelistUsStates)
            .putStringSet(KEY_WL_US_CITIES, config.whitelistUsCities)
            .putBoolean(KEY_BLOCK_INTERNATIONAL, config.blockInternational)
            .putBoolean(KEY_BLOCK_TOLL_FREE, config.blockTollFree)
            .putBoolean(KEY_BLOCK_SERVICE_SHORT, config.blockServiceShort)
            .putBoolean(KEY_BLOCK_HIDDEN, config.blockHidden)
            .putBoolean(KEY_BLOCK_VIRTUAL_CARRIER, config.blockVirtualCarrier)
            .putString(KEY_DEFAULT_ACTION, config.defaultAction.name)
            .putString(KEY_NOT_FOUND_ACTION, config.notFoundAction.name)
            .putString(KEY_UNCLASSIFIED_ACTION, config.unclassifiedAction.name)
            .apply()
    }

    private fun SharedPreferences.stringSet(key: String): Set<String> =
        getStringSet(key, emptySet())?.toSet() ?: emptySet()

    private fun SharedPreferences.action(key: String, fallback: Action): Action =
        getString(key, null)?.let { name ->
            Action.entries.firstOrNull { it.name == name }
        } ?: fallback

    private companion object {
        const val PREFS_NAME = "rules"
        const val KEY_ENABLED = "enabled"
        const val KEY_ALLOW_CONTACTS = "allow_contacts"
        const val KEY_WL_NUMBERS = "wl_numbers"
        const val KEY_BL_NUMBERS = "bl_numbers"
        const val KEY_BL_PROVINCES = "bl_provinces"
        const val KEY_BL_CITIES = "bl_cities"
        const val KEY_BL_US_STATES = "bl_us_states"
        const val KEY_BL_US_CITIES = "bl_us_cities"
        const val KEY_WL_AREA_CODES = "wl_area_codes"
        const val KEY_WL_PROVINCES = "wl_provinces"
        const val KEY_WL_CITIES = "wl_cities"
        const val KEY_WL_US_STATES = "wl_us_states"
        const val KEY_WL_US_CITIES = "wl_us_cities"
        const val KEY_BLOCK_INTERNATIONAL = "block_international"
        const val KEY_BLOCK_TOLL_FREE = "block_toll_free"
        const val KEY_BLOCK_SERVICE_SHORT = "block_service_short"
        const val KEY_BLOCK_HIDDEN = "block_hidden"
        const val KEY_BLOCK_VIRTUAL_CARRIER = "block_virtual_carrier"
        const val KEY_DEFAULT_ACTION = "default_action"
        const val KEY_NOT_FOUND_ACTION = "not_found_action"
        const val KEY_UNCLASSIFIED_ACTION = "unclassified_action"
    }
}
