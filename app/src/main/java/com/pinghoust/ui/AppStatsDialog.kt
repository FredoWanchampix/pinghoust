package com.pinghoust.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pinghoust.R
import com.pinghoust.data.HookStatsReader
import com.pinghoust.hooks.HookStats

/**
 * Полноэкранная статистика одного приложения-цели.
 *
 * По каждой включённой категории хуков: методы из системы (установка) и из
 * приложения (срабатывания), с причиной, временем и счётчиком.
 * Полное имя класса#метода показывается целиком: экран занимает всю ширину.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppStatsScreen(
    target: TargetState,
    rows: List<HookStatsReader.Row>,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val appRows = rows.filter { it.uid == target.uid }
    val systemRows = rows.filter { it.uid == HookStats.GLOBAL_UID }
    val hookIds = (target.enabledHooks + appRows.map { it.hookId } + systemRows.map { it.hookId })
        .sorted()
        .distinct()
    // rememberSaveable: раскрытые категории переживают поворот экрана.
    // listSaver: List<String> не сохраняется rememberSaveable по умолчанию.
    val categoriesSaver = androidx.compose.runtime.saveable.listSaver<List<String>, String>(
        save = { it },
        restore = { it },
    )
    var openCategories by rememberSaveable(rows, stateSaver = categoriesSaver) {
        mutableStateOf(listOf<String>())
    }
    // Статистика могла устареть: при открытии экрана перечитываем её.
    androidx.compose.runtime.LaunchedEffect(target.uid) { onRefresh() }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column {
                        Text(target.label, fontWeight = FontWeight.SemiBold)
                        Text(target.packageName, style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.close))
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.stats_refresh))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.stats_for_app, appRows.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(hookIds, key = { it }) { hookId ->
                val methods = appRows.filter { it.hookId == hookId }
                val installed = systemRows.filter { it.hookId == hookId }
                val open = hookId in openCategories
                val applied = methods.count { it.status.severity == HookStats.Severity.SUCCESS }
                val neutral = methods.count { it.status.severity == HookStats.Severity.NEUTRAL }
                val errors = methods.count { it.status.severity == HookStats.Severity.ERROR }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    hookId,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    summaryLine(installed.size, applied, neutral, errors),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = {
                                openCategories = if (open) openCategories - hookId else openCategories + hookId
                            }) {
                                Text(
                                    if (open) stringResource(R.string.stats_hide)
                                    else stringResource(R.string.stats_show)
                                )
                            }
                        }
                        if (open) {
                            if (installed.isEmpty() && methods.isEmpty()) {
                                Text(
                                    stringResource(R.string.stats_reason_not_triggered),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                                )
                            }
                            for (row in installed) MethodRow(row, isApp = false)
                            for (row in methods) MethodRow(row, isApp = true)
                        }
                    }
                }
            }
        }
    }
}

/** Строка метода на всю ширину: полное имя, причина и статус отдельными строками. */
@Composable
private fun MethodRow(row: HookStatsReader.Row, isApp: Boolean) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        // Полное имя класса#метода - своей строкой; нажатие копирует его целиком.
        Text(
            row.member,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    clipboard.setText(AnnotatedString(row.member))
                    android.widget.Toast.makeText(context, R.string.stats_copied, android.widget.Toast.LENGTH_SHORT).show()
                },
        )
        // Статус - следующей строкой, чтобы не отнимать ширину у имени.
        Text(
            row.status.label,
            style = MaterialTheme.typography.labelMedium,
            color = statusColor(row.status),
        )
        val reason = reasonText(row)
        Text(
            (if (isApp) stringResource(R.string.stats_source_app) else stringResource(R.string.stats_source_system))
                + (if (reason.isEmpty()) "" else " · " + reason)
                + " · " + metaText(row),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Время и число событий: для системы это установка, для приложения вызовы. */
@Composable
private fun metaText(row: HookStatsReader.Row): String {
    if (row.updatedAt <= 0) {
        return stringResource(R.string.stats_meta_no_calls)
    }
    val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
        .format(java.util.Date(row.updatedAt))
    return if (row.uid == HookStats.GLOBAL_UID) {
        stringResource(R.string.stats_meta_install, time)
    } else {
        stringResource(R.string.stats_meta, time, row.count)
    }
}

/** «установлено: N · приложение: X / Y / Z» в заголовке категории. */
@Composable
private fun summaryLine(installed: Int, applied: Int, neutral: Int, errors: Int): String =
    stringResource(R.string.stats_category_summary, installed, applied, neutral, errors)

/** Причина результата для метода. */
/**
 * Причина результата для метода.
 *
 * Для COVERED/NOT_COVERED причина не дублируется: статус уже говорит
 * «покрыт через вызывающий метод» или «не покрыт», а какая именно деталь
 * важна, видно из detail (имя метода) и статуса.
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
    // Покрытие: статус уже самодостаточен, текст не повторяем.
    HookStats.Status.COVERED, HookStats.Status.NOT_COVERED -> ""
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
