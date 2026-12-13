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
 * Иерархия:
 *   группа   - приложение (или «Установка хуков в системе»);
 *   подгруппа - категория хука (например, trust_manager);
 *   записи   - методы: применился, класс/метод не найден, ошибка, нейтрально.
 *
 * Каждый уровень раскрывается отдельно.
 */
@Composable
fun HookStatsDialog(
    rows: List<HookStatsReader.Row>,
    labels: Map<Int, String>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val summary = HookStatsReader.summarize(rows)
    var openApps by remember(rows) { mutableStateOf(emptySet<Int>()) }
    var openCategories by remember(rows) { mutableStateOf(emptySet<String>()) }
    val groups = HookStatsReader.groupByApp(rows)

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
                        items(groups, key = { it.uid }) { app ->
                            val appOpen = app.uid in openApps
                            Card(
                                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                ),
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    // уровень 1: приложение
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { openApps = toggle(openApps, app.uid) }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                appTitle(app.uid, labels),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                counts(app),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(
                                            if (appOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                        )
                                    }
                                    AnimatedVisibility(visible = appOpen) {
                                        Column {
                                            for (category in app.categories) {
                                                val catKey = app.uid.toString() + ":" + category.hookId
                                                val catOpen = catKey in openCategories
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                                // уровень 2: категория
                                                Row(
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .clickable { openCategories = toggle(openCategories, catKey) }
                                                        .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        category.hookId + " (" + category.rows.size + ")",
                                                        Modifier.weight(1f),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                    Text(
                                                        "${category.applied} / ${category.neutral} / ${category.errors}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    Icon(
                                                        if (catOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                        contentDescription = null,
                                                        modifier = Modifier.padding(start = 6.dp),
                                                    )
                                                }
                                                if (catOpen) {
                                                    // уровень 3: методы
                                                    for (row in category.rows) {
                                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                                        Row(
                                                            Modifier.fillMaxWidth()
                                                                .padding(start = 32.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Column(Modifier.weight(1f)) {
                                                                Text(row.member, style = MaterialTheme.typography.bodySmall)
                                                                Text(
                                                                    reasonText(row),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                )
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
        },
    )
}

/** Переключает элемент множества. */
private fun <T> toggle(set: Set<T>, value: T): Set<T> =
    if (value in set) set - value else set + value

/** «успешно / нейтрально / ошибки · методов N» для приложения. */
private fun counts(app: HookStatsReader.AppGroup): String =
    "${app.applied} / ${app.neutral} / ${app.errors} · ${app.methods}"

/** Заголовок группы: приложение или «Установка хуков в системе». */
@Composable
private fun appTitle(uid: Int, labels: Map<Int, String>): String =
    if (uid == HookStats.GLOBAL_UID) {
        stringResource(R.string.stats_group_system)
    } else {
        labels[uid] ?: (stringResource(R.string.stats_app_prefix) + uid)
    }

/**
 * Причина результата для метода.
 *  - APPLIED: перехвачено;
 *  - CLASS_NOT_FOUND / METHOD_NOT_FOUND: не найден в этой системе;
 *  - SKIPPED: вызов был, но приложение не в целях;
 *  - HOOK_ERROR: реальная ошибка.
 */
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

/**
 * Время и число событий.
 * Для глобальных записей это установка (1), для приложений - вызовы.
 */
@Composable
private fun metaLine(row: HookStatsReader.Row): String {
    if (row.updatedAt <= 0) {
        return stringResource(R.string.stats_meta_no_calls)
    }
    val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(row.updatedAt))
    return if (row.uid == HookStats.GLOBAL_UID) {
        stringResource(R.string.stats_meta_install, time)
    } else {
        stringResource(R.string.stats_meta, time, row.count)
    }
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
