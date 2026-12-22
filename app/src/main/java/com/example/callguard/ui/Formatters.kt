package com.example.callguard.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.example.callguard.R
import com.example.callguard.data.RuleDecodeError
import com.example.callguard.engine.DataError
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun actionKey(raw: String): String = raw.trim().uppercase(Locale.ROOT)

@Composable
internal fun actionLabel(raw: String): String = when (actionKey(raw)) {
    "ALLOW" -> stringResource(R.string.action_allow)
    "SILENCE" -> stringResource(R.string.action_silence)
    "BLOCK" -> stringResource(R.string.action_block)
    else -> if (raw.isBlank()) stringResource(R.string.value_unknown) else raw
}

@Composable
internal fun reasonLabel(raw: String): String = when (raw.trim().uppercase(Locale.ROOT)) {
    "DISABLED" -> stringResource(R.string.reason_disabled)
    "BLACKLIST_NUMBER" -> stringResource(R.string.reason_blacklist_number)
    "BLACKLIST_REGION" -> stringResource(R.string.reason_blacklist_region)
    "CONTACT" -> stringResource(R.string.reason_contact)
    "WHITELIST_NUMBER" -> stringResource(R.string.reason_whitelist_number)
    "WHITELIST_AREA_CODE" -> stringResource(R.string.reason_whitelist_area_code)
    "WHITELIST_PROVINCE" -> stringResource(R.string.reason_whitelist_province)
    "WHITELIST_CITY" -> stringResource(R.string.reason_whitelist_city)
    "WHITELIST_US_STATE" -> stringResource(R.string.reason_whitelist_us_state)
    "WHITELIST_US_CITY" -> stringResource(R.string.reason_whitelist_us_city)
    "BLOCK_INTERNATIONAL" -> stringResource(R.string.reason_block_international)
    "BLOCK_TOLL_FREE" -> stringResource(R.string.reason_block_toll_free)
    "BLOCK_SERVICE_SHORT" -> stringResource(R.string.reason_block_service_short)
    "BLOCK_HIDDEN" -> stringResource(R.string.reason_block_hidden)
    "BLOCK_VIRTUAL_CARRIER" -> stringResource(R.string.reason_block_virtual_carrier)
    "NOT_IN_WHITELIST" -> stringResource(R.string.reason_not_in_whitelist)
    "NUMBER_NOT_FOUND" -> stringResource(R.string.reason_number_not_found)
    "UNCLASSIFIED" -> stringResource(R.string.reason_unclassified)
    else -> if (raw.isBlank()) stringResource(R.string.value_unknown) else raw
}

/**
 * 决策明细的本地化显示。
 *
 * 引擎写入的是机器可读的明细（见 Decision 的注释），这里翻译成当前语言的文案；
 * 识别不出的旧记录原样显示。
 */
@Composable
internal fun detailLabel(raw: String): String {
    val detail = raw.trim()
    if (detail.isEmpty()) return ""
    val segments = detail.split(';')
    val head = segments.first()
    val area = segments.drop(1).firstOrNull { it.startsWith("area=") }?.removePrefix("area=")
    val body = when {
        head.startsWith("prefix:") -> stringResource(R.string.detail_prefix, head.removePrefix("prefix:"))

        head.startsWith("cn:") -> {
            val parts = head.removePrefix("cn:").split('|', limit = 2)
            if (parts.size == 2) parts[0] + "·" + parts[1] else parts[0]
        }

        head.startsWith("us:") -> {
            val parts = head.removePrefix("us:").split('|', limit = 2)
            val state = usStateLabel(parts[0])
            if (parts.size == 2) parts[1] + ", " + state else state
        }

        head.startsWith("area:") -> {
            val code = head.removePrefix("area:")
            if (code == "unknown") {
                stringResource(R.string.detail_area_unknown)
            } else {
                stringResource(R.string.detail_area, code)
            }
        }

        head.startsWith("carrier:") -> carrierLabel(head.removePrefix("carrier:"))

        head.startsWith("intl:") -> stringResource(R.string.detail_intl, head.removePrefix("intl:"))

        head.startsWith("allowed:") -> stringResource(
            when (head.removePrefix("allowed:")) {
                "hidden" -> R.string.detail_allowed_hidden
                "international" -> R.string.detail_allowed_international
                "toll_free" -> R.string.detail_allowed_toll_free
                "service_short" -> R.string.detail_allowed_service_short
                else -> R.string.detail_allowed_other
            }
        )

        head == "not-incoming" -> stringResource(R.string.detail_not_incoming)

        head.startsWith("exception:") ->
            stringResource(R.string.detail_exception, head.removePrefix("exception:"))

        else -> return raw
    }
    return if (area != null && head.startsWith("cn:")) {
        body + stringResource(R.string.detail_area_suffix, area)
    } else {
        body
    }
}

@Composable
internal fun carrierLabel(name: String): String = when (name) {
    "CMCC" -> stringResource(R.string.carrier_cmcc)
    "CUCC" -> stringResource(R.string.carrier_cucc)
    "CTCC" -> stringResource(R.string.carrier_ctcc)
    "CTCC_VIRTUAL" -> stringResource(R.string.carrier_ctcc_virtual)
    "CUCC_VIRTUAL" -> stringResource(R.string.carrier_cucc_virtual)
    "CMCC_VIRTUAL" -> stringResource(R.string.carrier_cmcc_virtual)
    "CBCC" -> stringResource(R.string.carrier_cbcc)
    "CBCC_VIRTUAL" -> stringResource(R.string.carrier_cbcc_virtual)
    "UNKNOWN" -> stringResource(R.string.carrier_unknown)
    else -> name
}

/** 数据导入 / 回滚失败的提示文案。 */
internal fun dataErrorLabel(context: Context, error: DataError, detail: String): String = when (error) {
    DataError.FILE_TOO_SMALL -> context.getString(R.string.data_error_file_too_small)
    DataError.BAD_VERSION -> context.getString(R.string.data_error_bad_version)
    DataError.BAD_INDEX_OFFSET -> context.getString(R.string.data_error_bad_index_offset)
    DataError.BAD_INDEX_LENGTH -> context.getString(R.string.data_error_bad_index_length)
    DataError.TOO_FEW_RECORDS -> context.getString(R.string.data_error_too_few_records)
    DataError.INDEX_NOT_SORTED -> context.getString(R.string.data_error_index_not_sorted)
    DataError.BAD_PREFIX -> context.getString(R.string.data_error_bad_prefix)
    DataError.BAD_RECORD_OFFSET -> context.getString(R.string.data_error_bad_record_offset)
    DataError.BAD_RECORD -> context.getString(R.string.data_error_bad_record)
    DataError.BAD_STRUCTURE -> context.getString(R.string.data_error_bad_structure)
    DataError.TOO_FEW_AREA_CODES -> context.getString(R.string.data_error_too_few_area_codes)
    DataError.OPEN_FAILED -> context.getString(R.string.data_open_failed)
    DataError.READ_FAILED -> context.getString(R.string.data_error_read_failed, detail)
    DataError.FILE_TOO_LARGE -> context.getString(R.string.data_error_file_too_large, detail)
    DataError.FILE_EMPTY -> context.getString(R.string.data_error_file_empty)
    DataError.WRITE_FAILED -> context.getString(R.string.data_error_write_failed, detail)
    DataError.NOTHING_TO_ROLLBACK -> context.getString(R.string.data_error_nothing_to_rollback)
    DataError.ALREADY_BUILT_IN -> context.getString(R.string.data_error_already_built_in)
}

/** 规则文件解析失败的提示文案。 */
internal fun ruleErrorLabel(context: Context, error: RuleDecodeError, detail: String): String =
    when (error) {
        RuleDecodeError.NOT_JSON -> context.getString(R.string.rules_error_not_json)
        RuleDecodeError.NOT_OBJECT -> context.getString(R.string.rules_error_not_object)
        RuleDecodeError.WRONG_FORMAT -> context.getString(R.string.rules_error_wrong_format)
        RuleDecodeError.VERSION_TOO_HIGH -> context.getString(R.string.rules_error_version_too_high, detail)
    }

@Composable
internal fun decisionLabel(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return stringResource(R.string.value_unknown)
    val parts = trimmed.split(" / ", limit = 2)
    val action = actionLabel(parts[0])
    return if (parts.size == 2) {
        stringResource(R.string.diag_decision_format, action, reasonLabel(parts[1]))
    } else {
        action
    }
}

@Composable
internal fun actionColor(raw: String): Color {
    val colors = MaterialTheme.colorScheme
    return when (actionKey(raw)) {
        "BLOCK" -> colors.error
        "SILENCE" -> colors.tertiary
        "ALLOW" -> colors.primary
        else -> colors.onSurfaceVariant
    }
}

internal fun formatTime(timeMillis: Long): String {
    if (timeMillis <= 0L) return "—"
    return SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timeMillis))
}

internal fun formatCount(value: Int): String =
    String.format(Locale.getDefault(), "%,d", value)

/** 数据版本号形如 2302（2023 年 02 月），不是这个格式就原样显示。 */
@Composable
internal fun dataVersionLabel(version: String): String {
    if (version.length != 4 || !version.all { it.isDigit() }) return version
    return stringResource(
        R.string.data_version_value,
        version,
        version.substring(0, 2),
        version.substring(2, 4)
    )
}

/** 把一组名称用当前语言的分隔符连起来（中文用顿号，英文用逗号加空格）。 */
@Composable
internal fun joinLabels(values: List<String>): String =
    values.joinToString(stringResource(R.string.list_separator))

internal fun Set<String>.toggled(value: String): Set<String> =
    if (value in this) this - value else this + value
