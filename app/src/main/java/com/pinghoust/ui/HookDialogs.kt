package com.pinghoust.ui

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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pinghoust.HookCatalog
import com.pinghoust.R

/**
 * Редактор хуков для одного приложения: переключатель на каждый хук,
 * кнопка «?» открывает подробное описание.
 */
@Composable
fun HookEditorDialog(
    target: TargetState,
    onInfo: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    // rememberSaveable: раскрытые категории и включённые хуки переживают поворот экрана.
    // rememberSaveable: выбранные хуки переживают поворот экрана.
    // List<String> сохраняется через listSaver (Set и List не сериализуются по умолчанию).
    val hooksSaver = androidx.compose.runtime.saveable.listSaver<List<String>, String>(
        save = { it },
        restore = { it },
    )
    var enabled by rememberSaveable(target.uid, stateSaver = hooksSaver) {
        mutableStateOf(target.enabledHooks.toList())
    }
    // Только хуки, применимые к этому приложению (например, обход Mixium - лишь для com.mixagent.ai).
    val all = HookCatalog.forPackage(target.packageName)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(target.label, fontWeight = FontWeight.SemiBold)
                Text(target.packageName, style = MaterialTheme.typography.bodySmall)
            }
        },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        TextButton(onClick = { enabled = all.map { it.id } }) {
                            Text(stringResource(R.string.enable_all))
                        }
                        TextButton(onClick = { enabled = emptyList<String>() }) {
                            Text(stringResource(R.string.disable_all))
                        }
                    }
                    HorizontalDivider()
                }
                for (category in HookCatalog.Category.entries) {
                    val hooks = all.filter { it.category == category }
                    if (hooks.isEmpty()) continue
                    item(key = "cat-" + category.name) {
                        Text(
                            category.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                        )
                    }
                    items(hooks, key = { it.id }) { hook ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(hook.title, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    hook.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onInfo(hook.id) }) { Text("?") }
                            Switch(
                                checked = hook.id in enabled,
                                onCheckedChange = { on ->
                                    enabled = if (on) enabled + hook.id else enabled - hook.id
                                },
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(enabled.toSet()) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Подробное описание одного хука. */
@Composable
fun HookInfoDialog(hook: HookCatalog.Hook?, onDismiss: () -> Unit) {
    if (hook == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(hook.title) },
        text = {
            Column {
                Text(hook.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(hook.detail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
        },
    )
}
