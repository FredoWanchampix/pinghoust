package com.pinghoust.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Выбор приложения из установленных. Поиск по названию и пакету,
 * переключатель показа системных приложений.
 */
@Composable
fun AppPickerDialog(
    apps: List<AppEntry>,
    query: String,
    includeSystem: Boolean,
    onQueryChange: (String) -> Unit,
    onToggleSystem: () -> Unit,
    onPick: (AppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val filtered = if (query.isBlank()) apps else apps.filter {
        it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Выберите приложение") },
        text = {
            Column {
                SearchField(query, onQueryChange)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Системные приложения", Modifier.weight(1f))
                    Switch(checked = includeSystem, onCheckedChange = { onToggleSystem() })
                }
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(filtered, key = { it.packageName + ":" + it.uid }) { app ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(app) }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}
