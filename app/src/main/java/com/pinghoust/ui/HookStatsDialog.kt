package com.pinghoust.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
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
 * Показывает все исходы: успешные, нейтральные (класс или метод отсутствует,
 * хук не срабатывал, приложение не цель) и ошибки. Источник - строки "STATS"
 * из logcat system_server плюс ответ провайдера.
 */
@Composable
fun HookStatsDialog(
    rows: List<HookStatsReader.Row>,
    labels: Map<Int, String>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val summary = HookStatsReader.summarize(rows)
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryChip(
                        stringResource(R.string.stats_applied) + ": " + summary.applied,
                        MaterialTheme.colorScheme.primary,
                    )
                    SummaryChip(
                        stringResource(R.string.stats_neutral) + ": " + summary.neutral,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SummaryChip(
                        stringResource(R.string.stats_errors) + ": " + summary.errors,
                        MaterialTheme.colorScheme.error,
                    )
                }
                if (rows.isEmpty()) {
                    Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(Modifier.heightIn(max = 460.dp)) {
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
                                        Text(
                                            row.status.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = statusColor(row.status),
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
        },
    )
}

@Composable
private fun SummaryChip(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = color)
}

/** Цвет статуса: успех - primary, нейтрально - onSurfaceVariant, ошибка - error. */
@Composable
fun statusColor(status: HookStats.Status): androidx.compose.ui.graphics.Color = when (status.severity) {
    HookStats.Severity.SUCCESS -> MaterialTheme.colorScheme.primary
    HookStats.Severity.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    HookStats.Severity.ERROR -> MaterialTheme.colorScheme.error
}

/** Подписи для строк статистики: "Приложение (пакет)" или "uid N". */
fun appLabels(targets: List<TargetState>): Map<Int, String> =
    targets.associate { it.uid to (it.label + " (" + it.packageName + ")") }

/** Статус конкретного хука для uid, если есть. */
fun statusOf(rows: List<HookStatsReader.Row>, uid: Int, hookId: String): HookStats.Status? =
    rows.firstOrNull { it.uid == uid && it.hookId == hookId }?.status
