package com.pinghoust.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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

/**
 * Статистика одного приложения-цели.
 *
 * Показывает по каждой включённой категории хуков: статус и раскрываемые
 * методы с причиной (применён, класс/метод не найден, ошибка, нейтрально).
 */
@Composable
fun AppStatsDialog(
    target: TargetState,
    rows: List<HookStatsReader.Row>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Записи именно этого приложения.
    val appRows = rows.filter { it.uid == target.uid }
    // Категории: включённые хуки плюс те, по которым есть записи.
    val hookIds = (target.enabledHooks + appRows.map { it.hookId }).sorted()
    var openCategories by remember(rows) { mutableStateOf(emptySet<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(target.label, fontWeight = FontWeight.SemiBold)
                Text(target.packageName, style = MaterialTheme.typography.bodySmall)
            }
        },
        text = {
            LazyColumn(Modifier.heightIn(max = 470.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        Text(
                            stringResource(R.string.stats_for_app, appRows.size),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onRefresh) { Text(stringResource(R.string.stats_refresh)) }
                    }
                }
                items(hookIds, key = { it }) { hookId ->
                    val methods = appRows.filter { it.hookId == hookId }
                    val open = hookId in openCategories
                    val applied = methods.count { it.status.severity == HookStats.Severity.SUCCESS }
                    val neutral = methods.count { it.status.severity == HookStats.Severity.NEUTRAL }
                    val errors = methods.count { it.status.severity == HookStats.Severity.ERROR }
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(hookId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (methods.isEmpty()) stringResource(R.string.stats_reason_not_triggered)
                                    else "$applied / $neutral / $errors",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = {
                                openCategories = if (open) openCategories - hookId else openCategories + hookId
                            }) {
                                Text(if (open) stringResource(R.string.stats_hide) else stringResource(R.string.stats_show))
                            }
                        }
                        if (open) {
                            if (methods.isEmpty()) {
                                Text(
                                    stringResource(R.string.stats_reason_not_triggered),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                                )
                            }
                            for (row in methods) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Column(Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(row.member, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            row.status.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = statusColor(row.status),
                                        )
                                    }
                                    Text(
                                        reasonText(row),
                                        style = MaterialTheme.typography.labelSmall,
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

/** Причина результата для метода. */
@Composable
private fun reasonText(row: HookStatsReader.Row): String = when (row.status) {
    HookStats.Status.APPLIED ->
        if (row.uid == HookStats.GLOBAL_UID) stringResource(R.string.stats_reason_installed)
        else stringResource(R.string.stats_reason_caught)
    HookStats.Status.CLASS_NOT_FOUND -> stringResource(R.string.stats_reason_class)
    HookStats.Status.METHOD_NOT_FOUND -> stringResource(R.string.stats_reason_method)
    HookStats.Status.NOT_TRIGGERED -> stringResource(R.string.stats_reason_not_triggered)
    HookStats.Status.SKIPPED -> stringResource(R.string.stats_reason_skipped)
    HookStats.Status.HOOK_ERROR -> stringResource(R.string.stats_reason_error)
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
