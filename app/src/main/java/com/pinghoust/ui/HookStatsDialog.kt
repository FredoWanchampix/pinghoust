package com.pinghoust.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pinghoust.R
import com.pinghoust.data.HookStatsReader
import com.pinghoust.hooks.HookStats

/**
 * Экран статистики хуков: что применилось к каждому приложению, что нет и почему.
 *
 * Источник - строки "STATS" из logcat system_server плюс ответ провайдера.
 */
@Composable
fun HookStatsDialog(
    rows: List<HookStatsReader.Row>,
    labels: Map<Int, String>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.stats_title), Modifier.weight(1f))
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.stats_refresh))
                }
            }
        },
        text = {
            if (rows.isEmpty()) {
                Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(Modifier.heightIn(max = 480.dp)) {
                    items(rows, key = { it.uid.toString() + ":" + it.hookId }) { row ->
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            ),
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        labels[row.uid] ?: (stringResource(R.string.stats_app_prefix) + row.uid),
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    AssistChip(
                                        onClick = {},
                                        label = { Text(row.status.label) },
                                        enabled = false,
                                    )
                                }
                                Text(row.hookId, style = MaterialTheme.typography.bodySmall)
                                if (row.detail.isNotBlank()) {
                                    Text(
                                        row.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
        },
    )
}

/** Группировка записей по uid для подписи приложений. */
fun appLabels(targets: List<TargetState>): Map<Int, String> =
    targets.associate { it.uid to (it.label + " (" + it.packageName + ")") }

/** Вспомогательная проверка каталога: хук есть в списке всех хуков. */
fun allHookIds(): List<String> = com.pinghoust.HookCatalog.allIds().toList()

/** Статус для индикации в списке (используется редактором хуков). */
fun statusOf(rows: List<HookStatsReader.Row>, uid: Int, hookId: String): HookStats.Status? =
    rows.firstOrNull { it.uid == uid && it.hookId == hookId }?.status
