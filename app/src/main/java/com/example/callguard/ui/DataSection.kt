package com.example.callguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.callguard.R
import com.example.callguard.data.DataInfo
import com.example.callguard.data.DataSource

/** 界面上的操作结果提示。 */
internal data class UiMessage(val text: String, val isError: Boolean)

/**
 * 号段数据管理：查看当前数据、导入新数据、回滚、恢复内置。
 */
@Composable
internal fun DataCard(
    info: DataInfo?,
    busy: Boolean,
    message: UiMessage?,
    onImport: () -> Unit,
    onRollback: () -> Unit,
    onReset: () -> Unit
) {
    val canUndo = info != null && (info.source == DataSource.IMPORTED || info.hasBackup)

    SectionCard(
        title = stringResource(R.string.data_section_title),
        subtitle = stringResource(R.string.data_section_hint)
    ) {
        if (info == null) {
            Text(
                text = stringResource(R.string.data_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            DataRow(
                label = stringResource(R.string.data_version_label),
                value = dataVersionLabel(info.version)
            )
            DataRow(
                label = stringResource(R.string.data_source_label),
                value = stringResource(
                    if (info.source == DataSource.IMPORTED) {
                        R.string.data_source_imported
                    } else {
                        R.string.data_source_asset
                    }
                )
            )
            if (info.source == DataSource.IMPORTED && info.importedAtMillis > 0L) {
                DataRow(
                    label = stringResource(R.string.data_imported_at_label),
                    value = formatTime(info.importedAtMillis)
                )
            }
            DataRow(
                label = stringResource(R.string.data_records_label),
                value = formatCount(info.indexCount)
            )
            DataRow(
                label = stringResource(R.string.data_area_codes_label),
                value = formatCount(info.areaCodeCount)
            )
            DataRow(
                label = stringResource(R.string.data_backup_label),
                value = stringResource(
                    if (info.hasBackup) R.string.data_backup_yes else R.string.data_backup_no
                )
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onImport,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(R.string.data_import_button))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRollback,
                enabled = !busy && canUndo,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(R.string.data_rollback_button))
            }
            OutlinedButton(
                onClick = onReset,
                enabled = !busy && canUndo,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(R.string.data_reset_button))
            }
        }
        if (busy) {
            Spacer(modifier = Modifier.height(8.dp))
            BusyRow(text = stringResource(R.string.data_busy))
        }
        if (message != null) {
            Spacer(modifier = Modifier.height(8.dp))
            MessageText(message)
        }
    }
}

/**
 * 规则备份：导出为 JSON 文件，或从文件导入。
 */
@Composable
internal fun RulesFileCard(
    busy: Boolean,
    message: UiMessage?,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    SectionCard(
        title = stringResource(R.string.rules_file_section_title),
        subtitle = stringResource(R.string.rules_file_section_hint)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExport,
                enabled = !busy,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(R.string.rules_export_button))
            }
            Button(
                onClick = onImport,
                enabled = !busy,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(R.string.rules_import_button))
            }
        }
        if (busy) {
            Spacer(modifier = Modifier.height(8.dp))
            BusyRow(text = stringResource(R.string.rules_busy))
        }
        if (message != null) {
            Spacer(modifier = Modifier.height(8.dp))
            MessageText(message)
        }
    }
}

/** 二次确认对话框，用于会覆盖或删除数据的操作。 */
@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = { Text(text = message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(text = confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = dismissLabel) }
        }
    )
}

@Composable
private fun DataRow(label: String, value: String) {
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

@Composable
private fun BusyRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MessageText(message: UiMessage) {
    Text(
        text = message.text,
        style = MaterialTheme.typography.bodySmall,
        color = if (message.isError) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.primary
        }
    )
}
