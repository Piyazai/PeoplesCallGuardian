package com.example.callguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.callguard.R
import com.example.callguard.data.DiagnosticsSnapshot
import com.example.callguard.data.LogEntry

@Composable
internal fun CallLogCard(
    entries: List<LogEntry>,
    onClear: () -> Unit
) {
    val countText = if (entries.isEmpty()) null else stringResource(R.string.log_count, entries.size)
    SectionCard(
        title = stringResource(R.string.log_section_title),
        subtitle = countText,
        trailing = {
            TextButton(onClick = onClear, enabled = entries.isNotEmpty()) {
                Text(text = stringResource(R.string.log_clear_button))
            }
        }
    ) {
        if (entries.isEmpty()) {
            Text(
                text = stringResource(R.string.log_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.log_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            entries.forEachIndexed { index, entry ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                LogEntryRow(entry = entry)
            }
        }
    }
}

@Composable
private fun LogEntryRow(entry: LogEntry) {
    val unknownNumber = stringResource(R.string.value_unknown_number)
    val numberText = entry.rawNumber.ifBlank { unknownNumber }
    val reason = reasonLabel(entry.reason)
    val detail = detailLabel(entry.detail)
    val reasonText = if (detail.isEmpty()) {
        stringResource(R.string.log_reason_prefix, reason)
    } else {
        stringResource(R.string.log_reason_with_detail, reason, detail)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = numberText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = reasonText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = formatTime(entry.timeMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            ActionBadge(action = entry.action)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.log_elapsed_format, entry.elapsedMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun DiagnosticsCard(
    snapshot: DiagnosticsSnapshot,
    onReset: () -> Unit
) {
    SectionCard(
        title = stringResource(R.string.diag_section_title),
        trailing = {
            TextButton(onClick = onReset) {
                Text(text = stringResource(R.string.diag_reset_button))
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = stringResource(R.string.diag_screened),
                value = snapshot.screened.toString(),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = stringResource(R.string.diag_blocked),
                value = snapshot.blocked.toString(),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.diag_last_call_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        val hasRecord = snapshot.lastTimeMillis > 0L ||
            snapshot.lastNumber.isNotBlank() ||
            snapshot.lastDecision.isNotBlank()
        if (!hasRecord) {
            Text(
                text = stringResource(R.string.diag_no_last_call),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val unknownNumber = stringResource(R.string.value_unknown_number)
            val lastNumber = snapshot.lastNumber.ifBlank { unknownNumber }
            InfoRow(
                label = stringResource(R.string.diag_last_number),
                value = lastNumber
            )
            InfoRow(
                label = stringResource(R.string.diag_last_decision),
                value = decisionLabel(snapshot.lastDecision)
            )
            InfoRow(
                label = stringResource(R.string.diag_last_elapsed),
                value = stringResource(R.string.diag_elapsed_value, snapshot.lastElapsedMs)
            )
            if (snapshot.lastTimeMillis > 0L) {
                InfoRow(
                    label = stringResource(R.string.diag_last_time),
                    value = formatTime(snapshot.lastTimeMillis)
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
