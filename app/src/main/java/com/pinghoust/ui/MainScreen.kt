package com.pinghoust.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pinghoust.HookCatalog
/**
 * Главный экран: вкладки «Цели» и «Настройки».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    var tab by remember { mutableStateOf(0) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(title = { Text("PinGhost") })
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Shield, contentDescription = null) },
                    label = { Text("Цели") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Настройки") },
                )
            }
        },
        floatingActionButton = {
            if (tab == 0) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::openPicker,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Добавить") },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                0 -> TargetsScreen(viewModel, state)
                else -> SettingsScreen(state)
            }
        }
    }

    val editing = state.editing
    if (editing != null) {
        HookEditorDialog(
            target = editing,
            onInfo = viewModel::showHookInfo,
            onDismiss = viewModel::closeEditor,
            onSave = viewModel::saveEditing,
        )
    }

    if (state.showPicker) {
        AppPickerDialog(
            apps = state.apps,
            query = state.query,
            includeSystem = state.includeSystem,
            onQueryChange = viewModel::setQuery,
            onToggleSystem = viewModel::toggleSystemApps,
            onPick = viewModel::editApp,
            onDismiss = viewModel::closePicker,
        )
    }

    val hookId = state.hookDialog
    if (hookId != null) {
        HookInfoDialog(hook = HookCatalog.get(hookId), onDismiss = viewModel::hideHookInfo)
    }
}

@Composable
private fun TargetsScreen(viewModel: MainViewModel, state: MainUiState) {
    if (state.targets.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "Пока нет приложений.\nНажмите «Добавить».",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.targets, key = { it.uid }) { target ->
            Card(onClick = { viewModel.editTarget(target) }) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(target.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(target.packageName, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Хуков включено: ${target.enabledHooks.size} из ${HookCatalog.all().size}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = { viewModel.removeTarget(target.uid) }) {
                        Icon(Icons.Default.Close, contentDescription = "Убрать")
                    }
                    IconButton(onClick = { viewModel.restartApp(target.packageName) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Перезапустить")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun SettingsScreen(state: MainUiState) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text("О модуле", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "PinGhost отключает проверку SSL-сертификатов для выбранных приложений через хуки в system_server. " +
                    "Сертификат не подделывается и не добавляется в системные: проверка просто не выполняется.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text("Как включить", style = MaterialTheme.typography.titleMedium)
            Text(
                "1. В LSPosed включите модуль PinGhost.\n" +
                    "2. В области действия отметьте только «Системный фреймворк».\n" +
                    "3. Перезагрузите устройство.\n" +
                    "4. В этом интерфейсе добавьте приложения и выберите для них хуки.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text("Целевых приложений: ${state.targets.size}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Строка выбора хука: название, краткое описание, «?» и переключатель. */
@Composable
fun HookRow(
    hook: HookCatalog.Hook,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onInfo: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(hook.title, style = MaterialTheme.typography.bodyLarge)
            Text(hook.summary, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = onInfo) { Text("?") }
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
}

/** Поле поиска приложений. */
@Composable
fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        placeholder = { Text("Поиск приложений") },
        modifier = Modifier.fillMaxWidth(),
    )
}
