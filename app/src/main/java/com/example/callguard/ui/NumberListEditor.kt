package com.example.callguard.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.callguard.engine.NumberList

/**
 * 号码名单编辑：输入框 + 已添加条目列表。白名单与黑名单共用。
 *
 * 输入会被 NumberList 归一化（去空格、连字符、国家码），所以回调收到的总是规范条目。
 */
@Composable
internal fun NumberListEditor(
    title: String,
    hint: String,
    inputLabel: String,
    placeholder: String,
    invalidText: String,
    addLabel: String,
    deleteLabel: String,
    emptyLabel: String,
    countLabel: String,
    entries: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }

    val submit: () -> Unit = {
        val normalized = NumberList.normalizeEntry(input)
        if (normalized.isEmpty()) {
            invalid = true
        } else {
            invalid = false
            input = ""
            onAdd(normalized)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { value ->
                    input = value
                    if (invalid) invalid = false
                },
                modifier = Modifier.weight(1f),
                label = { Text(text = inputLabel) },
                placeholder = { Text(text = placeholder) },
                singleLine = true,
                isError = invalid,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = submit,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(text = addLabel)
            }
        }
        if (invalid) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = invalidText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (entries.isEmpty()) {
            Text(
                text = emptyLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            entries.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onRemove(entry) }) {
                        Text(text = deleteLabel)
                    }
                }
            }
        }
    }
}
