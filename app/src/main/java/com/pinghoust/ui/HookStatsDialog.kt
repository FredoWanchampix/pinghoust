package com.pinghoust.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pinghoust.R
import com.pinghoust.data.HookStatsReader
import com.pinghoust.hooks.HookStats
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Экран статистики хуков.
 *
 * Показывает категории, которые реально установились: например
 * "trust_manager (6 методов)", "apache_http (4 метода)". Каждая категория
 * раскрывается и показывает по каждому методу, применился он или нет,
 * с временем и числом вызовов. Глобальные записи (uid -1) это установка хуков
 * в системе, записи с uid приложения - перехват вызовов от его имени.
 */
@Composable
fun HookStatsDialog(
    rows: List<HookStatsReader.Row>,
    labels: Map<Int, String>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val summary = HookStatsReader.summarize(rows)
    var expanded by remember(rows) { mutableStateOf(emptySet<String>()) }
    val groups = HookStatsReader.groupCategories(rows)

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
                    SummaryText(stringResource(R.string.stats_applied) + ": " + summary.applied,
                        MaterialTheme.colorScheme.primary)
                    SummaryText(stringResource(R.string.stats_neutral) + ": " + summary.neutral,
                        MaterialTheme.colorScheme.onSurfaceVariant)
                    SummaryText(stringResource(R.string.stats_errors) + ": " + summary.errors,
                        MaterialTheme.colorScheme.error)
                }
                if (groups.isEmpty()) {
                    Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(Modifier.heightIn(max = 470.dp)) {
                        for (group in groups) {
                            item(key = "g-" + group.uid + "-" + group.hookId) {
                                val key = group.uid.toString() + ":" + group.hookId
                                val isOpen = key in expanded
                                Card(
                                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    ),
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .clickable { expanded = if (isOpen) expanded - key else expanded + key }
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    group.hookId + " (" + group.rows.size + " метода)",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    appTitle(group.uid, labels),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Text(
                                                "${group.applied} / ${group.neutral} / ${group.errors}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Icon(
                                                if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.padding(start = 8.dp),
                                            )
                                        }
                                        AnimatedVisibility(visible = isOpen) {
                                            Column {
                                                for (row in group.rows) {
                                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                                    Row(
                                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Column(Modifier.weight(1f)) {
                                                            Text(row.member, style = MaterialTheme.typography.bodySmall)
                                                            if (row.detail.isNotBlank()) {
                                                                Text(
                                                                    row.detail,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                )
                                                            }
                                                            Text(
                                                                metaLine(row),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                        Text(
                                                            row.status.label,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = statusColor(row.status),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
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

/** Заголовок источника: приложение или «Установка хуков в системе». */
@Composable
private fun appTitle(uid: Int, labels: Map<Int, String>): String =
    if (uid == HookStats.GLOBAL_UID) {
        stringResource(R.string.stats_group_system)
    } else {
        labels[uid] ?: (stringResource(R.string.stats_app_prefix) + uid)
    }

/** Время и число срабатываний; для записей без вызова - «вызовов не было». */
@Composable
private fun metaLine(row: HookStatsReader.Row): String {
    if (row.updatedAt <= 0) {
        return stringResource(R.string.stats_meta_no_calls)
    }
    val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(row.updatedAt))
    return stringResource(R.string.stats_meta, time, row.count)
}

@Composable
private fun SummaryText(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = color)
}

/** Цвет статуса: успех - primary, нейтрально - onSurfaceVariant, ошибка - error. */
@Composable
fun statusColor(status: HookStats.Status): androidx.compose.ui.graphics.Color = when (status.severity) {
    HookStats.Severity.SUCCESS -> MaterialTheme.colorScheme.primary
    HookStats.Severity.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    HookStats.Severity.ERROR -> MaterialTheme.colorScheme.error
}

/** Подписи приложений-целей для строк статистики. */
fun appLabels(targets: List<TargetState>): Map<Int, String> =
    targets.associate { it.uid to (it.label + " (" + it.packageName + ")") }
