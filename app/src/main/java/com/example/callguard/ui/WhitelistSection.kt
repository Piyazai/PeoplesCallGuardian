package com.example.callguard.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.callguard.R
import com.example.callguard.engine.CityRef
import com.example.callguard.engine.RuleConfig
import com.example.callguard.engine.UsCity

internal enum class WhitelistDialog { PROVINCE, CITY, AREA_CODE, US_STATE, US_CITY }

internal fun cityKey(city: CityRef): String = city.province + "|" + city.city

@Composable
internal fun WhitelistCard(
    config: RuleConfig,
    onOpenPicker: (WhitelistDialog) -> Unit,
    update: ConfigUpdater
) {
    val numbers = remember(config.whitelistNumbers) { config.whitelistNumbers.sorted() }

    SectionCard(
        title = stringResource(R.string.whitelist_section_title),
        subtitle = stringResource(R.string.whitelist_section_hint)
    ) {
        SelectionGroupRow(
            title = stringResource(R.string.whitelist_province_title),
            selectedCount = config.whitelistProvinces.size,
            summary = joinLabels(config.whitelistProvinces.sorted()),
            onClick = { onOpenPicker(WhitelistDialog.PROVINCE) }
        )
        SectionDivider()
        SelectionGroupRow(
            title = stringResource(R.string.whitelist_city_title),
            selectedCount = config.whitelistCities.size,
            summary = joinLabels(config.whitelistCities.sorted().map { it.replace('|', '·') }),
            onClick = { onOpenPicker(WhitelistDialog.CITY) }
        )
        SectionDivider()
        SelectionGroupRow(
            title = stringResource(R.string.whitelist_area_code_title),
            selectedCount = config.whitelistAreaCodes.size,
            summary = joinLabels(config.whitelistAreaCodes.sorted().map { "0" + it }),
            onClick = { onOpenPicker(WhitelistDialog.AREA_CODE) }
        )
        SectionDivider()
        SelectionGroupRow(
            title = stringResource(R.string.whitelist_us_state_title),
            selectedCount = config.whitelistUsStates.size,
            summary = joinLabels(config.whitelistUsStates.sorted().map { usStateLabel(it) }),
            onClick = { onOpenPicker(WhitelistDialog.US_STATE) }
        )
        SectionDivider()
        SelectionGroupRow(
            title = stringResource(R.string.whitelist_us_city_title),
            selectedCount = config.whitelistUsCities.size,
            summary = joinLabels(config.whitelistUsCities.sorted().map { usCityLabel(it) }),
            onClick = { onOpenPicker(WhitelistDialog.US_CITY) }
        )
        SectionDivider()
        NumberListEditor(
            title = stringResource(R.string.whitelist_numbers_title),
            hint = stringResource(R.string.whitelist_numbers_hint),
            inputLabel = stringResource(R.string.list_input_label),
            placeholder = stringResource(R.string.list_input_placeholder),
            invalidText = stringResource(R.string.list_input_invalid),
            addLabel = stringResource(R.string.list_add_button),
            deleteLabel = stringResource(R.string.list_delete_button),
            emptyLabel = stringResource(R.string.list_empty),
            countLabel = stringResource(R.string.list_selected_count, numbers.size),
            entries = numbers,
            onAdd = { entry ->
                update { current -> current.copy(whitelistNumbers = current.whitelistNumbers + entry) }
            },
            onRemove = { entry ->
                update { current -> current.copy(whitelistNumbers = current.whitelistNumbers - entry) }
            }
        )
    }
}

@Composable
internal fun SelectionGroupRow(
    title: String,
    selectedCount: Int,
    summary: String,
    onClick: () -> Unit
) {
    val emptySummary = stringResource(R.string.whitelist_none_selected)
    val buttonLabel = stringResource(
        if (selectedCount > 0) R.string.whitelist_edit_button else R.string.whitelist_choose_button
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.whitelist_selected_count, selectedCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onClick,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(text = buttonLabel)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (summary.isBlank()) emptySummary else summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ProvincePickerDialog(
    items: List<String>,
    selected: Set<String>,
    loaded: Boolean,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    SearchableMultiSelectDialog<String>(
        title = stringResource(R.string.dialog_province_title),
        options = items,
        selected = selected,
        loaded = loaded,
        keyOf = { it },
        labelOf = { it },
        searchTextOf = { it },
        searchLabel = stringResource(R.string.dialog_search_province),
        loadingText = stringResource(R.string.dialog_loading_provinces),
        emptyText = stringResource(R.string.dialog_no_match),
        onToggle = onToggle,
        onClear = onClear,
        onDismiss = onDismiss
    )
}

@Composable
internal fun CityPickerDialog(
    items: List<CityRef>,
    selected: Set<String>,
    loaded: Boolean,
    onToggle: (CityRef) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    SearchableMultiSelectDialog<CityRef>(
        title = stringResource(R.string.dialog_city_title),
        options = items,
        selected = selected,
        loaded = loaded,
        keyOf = { cityKey(it) },
        labelOf = { it.province + "·" + it.city },
        searchTextOf = {
            it.province + it.city + " " + it.province + " " + it.city + " " + it.province + "·" + it.city
        },
        searchLabel = stringResource(R.string.dialog_search_city),
        loadingText = stringResource(R.string.dialog_loading_cities),
        emptyText = stringResource(R.string.dialog_no_match),
        onToggle = onToggle,
        onClear = onClear,
        onDismiss = onDismiss
    )
}

@Composable
internal fun AreaCodePickerDialog(
    items: List<String>,
    selected: Set<String>,
    loaded: Boolean,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    SearchableMultiSelectDialog<String>(
        title = stringResource(R.string.dialog_area_code_title),
        options = items,
        selected = selected,
        loaded = loaded,
        keyOf = { it },
        labelOf = { "0" + it },
        searchTextOf = { "0" + it + " " + it },
        searchLabel = stringResource(R.string.dialog_search_area_code),
        loadingText = stringResource(R.string.dialog_loading_area_codes),
        emptyText = stringResource(R.string.dialog_no_match),
        onToggle = onToggle,
        onClear = onClear,
        onDismiss = onDismiss
    )
}

@Composable
internal fun UsStatePickerDialog(
    items: List<String>,
    selected: Set<String>,
    loaded: Boolean,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val englishNames = remember(context) { englishStateNames(context) }
    val labels = items.associateWith { usStateLabel(it) }
    SearchableMultiSelectDialog<String>(
        title = stringResource(R.string.dialog_us_state_title),
        options = items,
        selected = selected,
        loaded = loaded,
        keyOf = { it },
        labelOf = { labels[it] ?: it },
        searchTextOf = { code -> code + " " + englishNames[code].orEmpty() + " " + labels[code].orEmpty() },
        searchLabel = stringResource(R.string.dialog_search_us_state),
        loadingText = stringResource(R.string.dialog_loading_us_states),
        emptyText = stringResource(R.string.dialog_no_match),
        onToggle = onToggle,
        onClear = onClear,
        onDismiss = onDismiss
    )
}

@Composable
internal fun UsCityPickerDialog(
    items: List<UsCity>,
    selected: Set<String>,
    loaded: Boolean,
    onToggle: (UsCity) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val englishNames = remember(context) { englishStateNames(context) }
    val stateLabels = items.map { it.state }.distinct().associateWith { usStateLabel(it) }
    SearchableMultiSelectDialog<UsCity>(
        title = stringResource(R.string.dialog_us_city_title),
        options = items,
        selected = selected,
        loaded = loaded,
        keyOf = { it.key },
        labelOf = { it.city + ", " + it.state },
        searchTextOf = { city ->
            city.city + " " + city.state + " " + city.city + ", " + city.state + " " +
                englishNames[city.state].orEmpty() + " " + stateLabels[city.state].orEmpty()
        },
        searchLabel = stringResource(R.string.dialog_search_us_city),
        loadingText = stringResource(R.string.dialog_loading_us_cities),
        emptyText = stringResource(R.string.dialog_no_match),
        onToggle = onToggle,
        onClear = onClear,
        onDismiss = onDismiss
    )
}

@Composable
private fun <T> SearchableMultiSelectDialog(
    title: String,
    options: List<T>,
    selected: Set<String>,
    loaded: Boolean,
    keyOf: (T) -> String,
    labelOf: (T) -> String,
    searchTextOf: (T) -> String,
    searchLabel: String,
    loadingText: String,
    emptyText: String,
    onToggle: (T) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val keyword = query.trim()
    val filtered = if (keyword.isEmpty()) {
        options
    } else {
        options.filter { searchTextOf(it).contains(keyword, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(text = searchLabel) }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.whitelist_selected_count, selected.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClear, enabled = selected.isNotEmpty()) {
                        Text(text = stringResource(R.string.dialog_clear_selection))
                    }
                }
                when {
                    !loaded -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = loadingText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    filtered.isEmpty() -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = emptyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        items(filtered, key = { keyOf(it) }) { item ->
                            val key = keyOf(item)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggle(item) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = key in selected,
                                    onCheckedChange = { onToggle(item) }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = labelOf(item),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.dialog_done))
            }
        }
    )
}
