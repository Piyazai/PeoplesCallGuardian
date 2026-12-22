package com.example.callguard.ui

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.callguard.R
import java.util.Locale

/**
 * 美国州代码 -> 州名资源。
 *
 * 州名在中文与英文文案里各有一份，这里只负责把代码映射到资源 id。
 */
internal object UsStates {

    private val resIds: Map<String, Int> = mapOf(
        "AK" to R.string.us_state_AK,
        "AL" to R.string.us_state_AL,
        "AR" to R.string.us_state_AR,
        "AZ" to R.string.us_state_AZ,
        "CA" to R.string.us_state_CA,
        "CO" to R.string.us_state_CO,
        "CT" to R.string.us_state_CT,
        "DC" to R.string.us_state_DC,
        "DE" to R.string.us_state_DE,
        "FL" to R.string.us_state_FL,
        "GA" to R.string.us_state_GA,
        "HI" to R.string.us_state_HI,
        "IA" to R.string.us_state_IA,
        "ID" to R.string.us_state_ID,
        "IL" to R.string.us_state_IL,
        "IN" to R.string.us_state_IN,
        "KS" to R.string.us_state_KS,
        "KY" to R.string.us_state_KY,
        "LA" to R.string.us_state_LA,
        "MA" to R.string.us_state_MA,
        "MD" to R.string.us_state_MD,
        "ME" to R.string.us_state_ME,
        "MI" to R.string.us_state_MI,
        "MN" to R.string.us_state_MN,
        "MO" to R.string.us_state_MO,
        "MS" to R.string.us_state_MS,
        "MT" to R.string.us_state_MT,
        "NC" to R.string.us_state_NC,
        "ND" to R.string.us_state_ND,
        "NE" to R.string.us_state_NE,
        "NH" to R.string.us_state_NH,
        "NJ" to R.string.us_state_NJ,
        "NM" to R.string.us_state_NM,
        "NV" to R.string.us_state_NV,
        "NY" to R.string.us_state_NY,
        "OH" to R.string.us_state_OH,
        "OK" to R.string.us_state_OK,
        "OR" to R.string.us_state_OR,
        "PA" to R.string.us_state_PA,
        "RI" to R.string.us_state_RI,
        "SC" to R.string.us_state_SC,
        "SD" to R.string.us_state_SD,
        "TN" to R.string.us_state_TN,
        "TX" to R.string.us_state_TX,
        "UT" to R.string.us_state_UT,
        "VA" to R.string.us_state_VA,
        "VT" to R.string.us_state_VT,
        "WA" to R.string.us_state_WA,
        "WI" to R.string.us_state_WI,
        "WV" to R.string.us_state_WV,
        "WY" to R.string.us_state_WY
    )

    val codes: List<String> = resIds.keys.sorted()

    fun nameRes(code: String): Int? = resIds[code]
}

/** 州代码对应的本地化州名；没有对应资源时原样返回代码。 */
@Composable
internal fun usStateLabel(code: String): String {
    val resId = UsStates.nameRes(code) ?: return code
    return stringResource(resId)
}

/** "州代码|城市" -> "城市, 州代码"，例如 "CA|Los Angeles" -> "Los Angeles, CA"。 */
internal fun usCityLabel(key: String): String {
    val separator = key.indexOf('|')
    if (separator < 0) return key
    return key.substring(separator + 1) + ", " + key.substring(0, separator)
}

/** 英文州名表：让搜索框在任何界面语言下都能用英文州名搜到。 */
internal fun englishStateNames(context: Context): Map<String, String> {
    val config = Configuration(context.resources.configuration)
    config.setLocales(LocaleList(Locale.US))
    val english = context.createConfigurationContext(config)
    return UsStates.codes.associateWith { code ->
        UsStates.nameRes(code)?.let { english.getString(it) } ?: code
    }
}
