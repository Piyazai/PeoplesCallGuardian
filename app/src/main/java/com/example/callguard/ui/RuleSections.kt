package com.example.callguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.callguard.R
import com.example.callguard.engine.Action
import com.example.callguard.engine.RuleConfig

internal typealias ConfigUpdater = ((RuleConfig) -> RuleConfig) -> Unit

@Composable
internal fun StatusCard(
    roleAvailable: Boolean,
    roleHeld: Boolean,
    contactsGranted: Boolean,
    onRequestRole: () -> Unit,
    onRequestContacts: () -> Unit
) {
    SectionCard(title = stringResource(R.string.status_section_title)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.status_role_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = stringResource(
                    if (roleHeld) R.string.status_role_held else R.string.status_role_not_held
                ),
                positive = roleHeld
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        when {
            roleHeld -> Text(
                text = stringResource(R.string.status_role_held_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            !roleAvailable -> Text(
                text = stringResource(R.string.status_role_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            else -> {
                Text(
                    text = stringResource(R.string.status_role_request_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onRequestRole,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = stringResource(R.string.status_role_request_button))
                }
            }
        }
        SectionDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.status_contacts_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = stringResource(
                    if (contactsGranted) R.string.status_contacts_granted else R.string.status_contacts_denied
                ),
                positive = contactsGranted
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.status_contacts_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!contactsGranted) {
            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(
                onClick = onRequestContacts,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = stringResource(R.string.status_contacts_request_button))
            }
        }
    }
}

@Composable
internal fun MasterSwitchCard(
    enabled: Boolean,
    update: ConfigUpdater
) {
    SectionCard(title = stringResource(R.string.rules_master_title)) {
        SwitchRow(
            title = stringResource(R.string.rules_master_label),
            subtitle = stringResource(
                if (enabled) R.string.rules_master_on_hint else R.string.rules_master_off_hint
            ),
            checked = enabled,
            onCheckedChange = { checked -> update { it.copy(enabled = checked) } }
        )
    }
}

@Composable
internal fun TypePolicyCard(
    config: RuleConfig,
    update: ConfigUpdater
) {
    SectionCard(
        title = stringResource(R.string.rules_types_title),
        subtitle = stringResource(R.string.rules_types_subtitle)
    ) {
        SwitchRow(
            title = stringResource(R.string.rules_block_international),
            subtitle = stringResource(R.string.rules_block_international_hint),
            checked = config.blockInternational,
            onCheckedChange = { checked -> update { it.copy(blockInternational = checked) } }
        )
        SwitchRow(
            title = stringResource(R.string.rules_block_toll_free),
            subtitle = stringResource(R.string.rules_block_toll_free_hint),
            checked = config.blockTollFree,
            onCheckedChange = { checked -> update { it.copy(blockTollFree = checked) } }
        )
        SwitchRow(
            title = stringResource(R.string.rules_block_service_short),
            subtitle = stringResource(R.string.rules_block_service_short_hint),
            checked = config.blockServiceShort,
            onCheckedChange = { checked -> update { it.copy(blockServiceShort = checked) } }
        )
        SwitchRow(
            title = stringResource(R.string.rules_block_hidden),
            subtitle = stringResource(R.string.rules_block_hidden_hint),
            checked = config.blockHidden,
            onCheckedChange = { checked -> update { it.copy(blockHidden = checked) } }
        )
        SwitchRow(
            title = stringResource(R.string.rules_block_virtual_carrier),
            subtitle = stringResource(R.string.rules_block_virtual_carrier_hint),
            checked = config.blockVirtualCarrier,
            onCheckedChange = { checked -> update { it.copy(blockVirtualCarrier = checked) } }
        )
        SectionDivider()
        SwitchRow(
            title = stringResource(R.string.rules_allow_contacts),
            subtitle = stringResource(R.string.rules_allow_contacts_hint),
            checked = config.allowContacts,
            onCheckedChange = { checked -> update { it.copy(allowContacts = checked) } }
        )
    }
}

private val DisplayActions = listOf(Action.BLOCK, Action.SILENCE, Action.ALLOW)

@Composable
internal fun FallbackCard(
    config: RuleConfig,
    update: ConfigUpdater
) {
    SectionCard(
        title = stringResource(R.string.fallback_section_title),
        subtitle = stringResource(R.string.fallback_section_subtitle)
    ) {
        FallbackActionGroup(
            title = stringResource(R.string.fallback_default_title),
            selected = config.defaultAction,
            onSelect = { action -> update { it.copy(defaultAction = action) } }
        )
        Spacer(modifier = Modifier.height(12.dp))
        FallbackActionGroup(
            title = stringResource(R.string.fallback_not_found_title),
            selected = config.notFoundAction,
            onSelect = { action -> update { it.copy(notFoundAction = action) } }
        )
        Spacer(modifier = Modifier.height(12.dp))
        FallbackActionGroup(
            title = stringResource(R.string.fallback_unclassified_title),
            selected = config.unclassifiedAction,
            onSelect = { action -> update { it.copy(unclassifiedAction = action) } }
        )
    }
}

@Composable
private fun FallbackActionGroup(
    title: String,
    selected: Action,
    onSelect: (Action) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DisplayActions.forEach { action ->
                FallbackActionButton(
                    action = action,
                    selected = action == selected,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(action) }
                )
            }
        }
    }
}

@Composable
private fun FallbackActionButton(
    action: Action,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val label = actionLabel(action.name)
    val contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier,
            contentPadding = contentPadding
        ) {
            Text(text = label)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            contentPadding = contentPadding
        ) {
            Text(text = label)
        }
    }
}
