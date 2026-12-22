package com.example.callguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.callguard.R
import com.example.callguard.data.LanguageStore

/** 界面语言：跟随系统 / 简体中文 / English (US)。 */
@Composable
internal fun LanguageCard(
    current: String,
    onSelect: (String) -> Unit
) {
    SectionCard(
        title = stringResource(R.string.language_section_title),
        subtitle = stringResource(R.string.language_section_hint)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LanguageStore.options.forEach { option ->
                LanguageButton(
                    label = when (option) {
                        LanguageStore.ZH_CN -> stringResource(R.string.language_zh_cn)
                        LanguageStore.EN_US -> stringResource(R.string.language_en_us)
                        else -> stringResource(R.string.language_system)
                    },
                    selected = option == current,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(option) }
                )
            }
        }
    }
}

@Composable
private fun LanguageButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
    if (selected) {
        Button(onClick = onClick, modifier = modifier, contentPadding = contentPadding) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier, contentPadding = contentPadding) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}
