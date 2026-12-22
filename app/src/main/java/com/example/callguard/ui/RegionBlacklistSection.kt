package com.example.callguard.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.callguard.R
import com.example.callguard.engine.RuleConfig

internal enum class RegionBlacklistDialog { PROVINCE, CITY, US_STATE, US_CITY }

/**
 * 归属地黑名单：命中指定省 / 市或美国州 / 城市的来电直接拦截。
 *
 * 通讯录联系人与号码白名单优先于归属地黑名单；归属地黑名单优先于归属地白名单。
 */
@Composable
internal fun RegionBlacklistCard(
    config: RuleConfig,
    onOpenPicker: (RegionBlacklistDialog) -> Unit
) {
    SectionCard(
        title = stringResource(R.string.region_blacklist_section_title),
        subtitle = stringResource(R.string.region_blacklist_section_hint)
    ) {
        SelectionGroupRow(
            title = stringResource(R.string.region_blacklist_province_title),
            selectedCount = config.blacklistProvinces.size,
            summary = joinLabels(config.blacklistProvinces.sorted()),
            onClick = { onOpenPicker(RegionBlacklistDialog.PROVINCE) }
        )
        SectionDivider()
        SelectionGroupRow(
            title = stringResource(R.string.region_blacklist_city_title),
            selectedCount = config.blacklistCities.size,
            summary = joinLabels(config.blacklistCities.sorted().map { it.replace('|', '·') }),
            onClick = { onOpenPicker(RegionBlacklistDialog.CITY) }
        )
        SectionDivider()
        SelectionGroupRow(
            title = stringResource(R.string.region_blacklist_us_state_title),
            selectedCount = config.blacklistUsStates.size,
            summary = joinLabels(config.blacklistUsStates.sorted().map { usStateLabel(it) }),
            onClick = { onOpenPicker(RegionBlacklistDialog.US_STATE) }
        )
        SectionDivider()
        SelectionGroupRow(
            title = stringResource(R.string.region_blacklist_us_city_title),
            selectedCount = config.blacklistUsCities.size,
            summary = joinLabels(config.blacklistUsCities.sorted().map { usCityLabel(it) }),
            onClick = { onOpenPicker(RegionBlacklistDialog.US_CITY) }
        )
        SectionDivider()
        Text(
            text = stringResource(R.string.region_blacklist_landline_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.region_blacklist_us_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
