package com.pinghoust.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pinghoust.HookCatalog
import com.pinghoust.R
import com.pinghoust.ui.theme.ThemeMode
import com.pinghoust.ui.theme.ThemeVariant

/**
 * Главный экран: вкладки «Цели» и «Настройки».
 *
 * Выбранная вкладка хранится в rememberSaveable, поэтому смена темы или языка
 * не возвращает пользователя на «Цели».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbar) {
        val message = state.snackbar
        if (message != null) {
            snackbar.showSnackbar(message)
            viewModel.snackbarShown()
        }
    }

    val statsTarget = state.statsTarget
    if (statsTarget != null) {
        // Полноэкранный режим: свой Scaffold, никакой нижней навигации и чужого top bar.
        // Системный Back закрывает экран статистики (Predictive Back через OnBackPressedDispatcher).
        BackHandler(enabled = true) { viewModel.closeStats() }
        AppStatsScreen(
            target = statsTarget,
            rows = state.stats,
            onRefresh = viewModel::loadStats,
            onBack = viewModel::closeStats,
        )
        return
    }

    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text("PinGhost 0.0.0.6") }) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Shield, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_targets)) },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_settings)) },
                )
            }
        },
        floatingActionButton = {
            if (tab == 0) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::openPicker,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_app)) },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                0 -> TargetsScreen(viewModel, state)
                else -> SettingsScreen(viewModel, state)
            }
        }
    }

    val editing = state.editing
    if (editing != null) {
        HookEditorDialog(
            target = editing,
            onInfo = viewModel::showHookInfo,
            onDismiss = viewModel::closeEditor,
            onSave = { hooks -> viewModel.saveHooks(editing.uid, hooks) },
        )
    }

    if (state.showPicker) {
        AppPickerDialog(
            apps = state.apps,
            query = state.query,
            includeSystem = state.includeSystem,
            onQueryChange = viewModel::setQuery,
            onToggleSystem = viewModel::toggleSystemApps,
            onPick = { app ->
                val existing = state.targets.firstOrNull { it.uid == app.uid }
                if (existing != null) viewModel.editTarget(existing) else viewModel.editApp(app)
            },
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
    // Список установленных приложений нужен для имён и иконок целей:
    // при первом показе вкладки загружаем его.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.loadApps(state.includeSystem)
    }
    if (state.targets.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(32.dp),
            ) {
                Icon(
                    Icons.Default.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.no_targets_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.no_targets),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.targets, key = { it.packageName + ":" + it.uid }) { target ->
            Card(
                onClick = { viewModel.editTarget(target) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                ListItem(
                    headlineContent = { Text(target.label, fontWeight = FontWeight.SemiBold) },
                    supportingContent = {
                        Column {
                            Text(target.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.hooks_count, target.enabledHooks.size, HookCatalog.all().size))
                        }
                    },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { viewModel.openStats(target) }) {
                                Icon(Icons.Default.Description, contentDescription = stringResource(R.string.stats_open))
                            }
                            IconButton(onClick = { viewModel.restartApp(target.packageName) }) {
                                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.restart_app))
                            }
                            IconButton(onClick = { viewModel.removeTarget(target.uid) }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.remove_app))
                            }
                        }
                    },
                    colors = androidx.compose.material3.ListItemDefaults.colors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    ),
                )
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun SettingsScreen(viewModel: MainViewModel, state: MainUiState) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.loadStats()
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            SectionCard(stringResource(R.string.status_title)) {
                    StatusRow(
                        stringResource(R.string.status_module),
                        stringResource(if (state.moduleActive) R.string.module_active else R.string.module_inactive),
                        if (state.moduleActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    StatusRow(stringResource(R.string.status_scope), stringResource(R.string.scope_value))
                    StatusRow(
                        stringResource(R.string.status_targets),
                        state.targets.size.toString(),
                        MaterialTheme.colorScheme.tertiary,
                    )
                    StatusRow(
                        stringResource(R.string.status_hooks),
                        HookCatalog.all().size.toString(),
                        MaterialTheme.colorScheme.tertiary,
                    )
            }
        }
        item {
            SectionCard(stringResource(R.string.appearance_title)) {
                ThemePicker(state, viewModel)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LanguagePicker(state, viewModel)
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.actions_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { viewModel.clearTargets() },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null)
                Text(stringResource(R.string.clear_targets), modifier = Modifier.padding(start = 8.dp))
            }
        }
        item {
            SectionCard(stringResource(R.string.about_title)) {
                Text(stringResource(R.string.about_text), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.how_to_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(stringResource(R.string.how_to_text), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Карточка раздела: заголовок над поверхностью surfaceContainerHigh. */
@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.primary) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}

@Composable
private fun ThemePicker(state: MainUiState, viewModel: MainViewModel) {
    Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.bodyLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeChip(stringResource(R.string.theme_dynamic), state.themeVariant == ThemeVariant.DYNAMIC) {
            viewModel.setThemeVariant(ThemeVariant.DYNAMIC)
        }
        ThemeChip(stringResource(R.string.theme_blue), state.themeVariant == ThemeVariant.BLUE) {
            viewModel.setThemeVariant(ThemeVariant.BLUE)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeChip(stringResource(R.string.theme_green), state.themeVariant == ThemeVariant.GREEN) {
            viewModel.setThemeVariant(ThemeVariant.GREEN)
        }
        ThemeChip(stringResource(R.string.theme_purple), state.themeVariant == ThemeVariant.PURPLE) {
            viewModel.setThemeVariant(ThemeVariant.PURPLE)
        }
    }
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = state.themeMode == ThemeMode.LIGHT,
            onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
            colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary,
                activeContentColor = MaterialTheme.colorScheme.onPrimary,
                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            label = { Text(stringResource(R.string.theme_light)) },
        )
        SegmentedButton(
            selected = state.themeMode == ThemeMode.SYSTEM,
            onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
            colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary,
                activeContentColor = MaterialTheme.colorScheme.onPrimary,
                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            label = { Text(stringResource(R.string.theme_system)) },
        )
        SegmentedButton(
            selected = state.themeMode == ThemeMode.DARK,
            onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
            colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary,
                activeContentColor = MaterialTheme.colorScheme.onPrimary,
                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            label = { Text(stringResource(R.string.theme_dark)) },
        )
    }
}

/** Чип темы: выбранный - заливка primary, остальные - тональная подложка. */
@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            labelColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@Composable
private fun LanguagePicker(state: MainUiState, viewModel: MainViewModel) {
    Text(stringResource(R.string.language_title), style = MaterialTheme.typography.bodyLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeChip(stringResource(R.string.language_ru), state.language == "ru") {
            viewModel.setLanguage("ru")
        }
        ThemeChip(stringResource(R.string.language_en), state.language == "en") {
            viewModel.setLanguage("en")
        }
    }
}
