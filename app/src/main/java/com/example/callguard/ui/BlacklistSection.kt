package com.example.callguard.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.example.callguard.R
import com.example.callguard.engine.RuleConfig

/**
 * 号码黑名单：命中即拦截，优先于通讯录与白名单。
 */
@Composable
internal fun BlacklistCard(
    config: RuleConfig,
    update: ConfigUpdater
) {
    val entries = remember(config.blacklistNumbers) { config.blacklistNumbers.sorted() }

    SectionCard(
        title = stringResource(R.string.blacklist_section_title),
        subtitle = stringResource(R.string.blacklist_section_hint)
    ) {
        NumberListEditor(
            title = stringResource(R.string.blacklist_numbers_title),
            hint = stringResource(R.string.blacklist_numbers_hint),
            inputLabel = stringResource(R.string.list_input_label),
            placeholder = stringResource(R.string.list_input_placeholder),
            invalidText = stringResource(R.string.list_input_invalid),
            addLabel = stringResource(R.string.list_add_button),
            deleteLabel = stringResource(R.string.list_delete_button),
            emptyLabel = stringResource(R.string.list_empty),
            countLabel = stringResource(R.string.list_selected_count, entries.size),
            entries = entries,
            onAdd = { entry ->
                update { current -> current.copy(blacklistNumbers = current.blacklistNumbers + entry) }
            },
            onRemove = { entry ->
                update { current -> current.copy(blacklistNumbers = current.blacklistNumbers - entry) }
            }
        )
    }
}
