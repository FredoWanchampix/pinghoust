package com.pinghoust.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pinghoust.HookCatalog
import com.pinghoust.data.AppSettings
import com.pinghoust.data.HookStatsReader
import com.pinghoust.data.SettingsRepository
import com.pinghoust.ui.theme.ThemeMode
import com.pinghoust.ui.theme.ThemeVariant
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Состояние экрана. */
data class MainUiState(
    val targets: List<TargetState> = emptyList(),
    val apps: List<AppEntry> = emptyList(),
    val query: String = "",
    val includeSystem: Boolean = false,
    val showPicker: Boolean = false,
    val editing: TargetState? = null,
    val hookDialog: String? = null,
    val themeVariant: ThemeVariant = ThemeVariant.DYNAMIC,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: String = "",
    val snackbar: String? = null,
    val stats: List<HookStatsReader.Row> = emptyList(),
    val statsTarget: TargetState? = null,
    val moduleActive: Boolean = false,
)

/** ViewModel: единый источник состояния для Compose-интерфейса (UDF). */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = SettingsRepository(app)
    private val transient = MutableStateFlow(MainUiState())
    private val apps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val stats = MutableStateFlow<List<HookStatsReader.Row>>(emptyList())

    private var settings: AppSettings = AppSettings()

    init {
        // Имена приложений нужны не только вкладке «Цели», но и подписям в статистике.
        loadApps(false)
    }

    val state: StateFlow<MainUiState> = combine(repository.settings, transient, apps, stats) { prefs, ui, appsList, statsList ->
        settings = prefs
        ui.copy(
            targets = prefs.targets.map { (uid, hooks) ->
                val app = appsList.firstOrNull { it.uid == uid }
                TargetState(
                    uid = uid,
                    packageName = app?.packageName ?: "uid $uid",
                    label = app?.label ?: "uid $uid",
                    enabledHooks = hooks,
                )
            },
            apps = appsList,
            themeVariant = prefs.themeVariant,
            themeMode = prefs.themeMode,
            language = prefs.language,
            stats = statsList,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    fun loadApps(includeSystem: Boolean) {
        viewModelScope.launch {
            apps.value = TargetsRepository.listInstalledApps(getApplication(), includeSystem)
            transient.value = transient.value.copy(includeSystem = includeSystem)
        }
    }

    fun setQuery(query: String) {
        transient.value = transient.value.copy(query = query)
    }

    fun openPicker() {
        transient.value = transient.value.copy(showPicker = true)
        loadApps(transient.value.includeSystem)
    }

    fun closePicker() {
        transient.value = transient.value.copy(showPicker = false)
    }

    fun toggleSystemApps() {
        // Переключатель: включён -> только системные, выключен -> все приложения.
        loadApps(!transient.value.includeSystem)
    }


    fun editTarget(target: TargetState) {
        transient.value = transient.value.copy(editing = target)
        loadStats()
    }

    fun editApp(app: AppEntry) {
        val existing = state.value.targets.firstOrNull { it.uid == app.uid }
        transient.value = transient.value.copy(
            showPicker = false,
            editing = existing ?: TargetState(app.uid, app.packageName, app.label, emptySet()),
        )
        loadStats()
    }

    fun closeEditor() {
        transient.value = transient.value.copy(editing = null)
    }

    fun saveHooks(uid: Int, enabledHooks: Set<String>) {
        viewModelScope.launch {
            // Актуальные данные из DataStore, а не устаревший кэш combine.
            val current = repository.current().targets.toMutableMap()
            if (enabledHooks.isEmpty()) current.remove(uid) else current[uid] = enabledHooks
            repository.setTargets(current)
            // Mixium читает переключатель через LSPosed remote preferences,
            // а не через данные модуля (у приложения нет к ним доступа).
            if (resolvePackage(uid) == "com.mixagent.ai") {
                val on = "mixium" in enabledHooks
                withContext(Dispatchers.IO) {
                    com.pinghoust.ModuleCache.writeRemoteString(
                        getApplication<Application>(), "mixium", on.toString(),
                    )
                    Unit
                }
            }
            transient.value = transient.value.copy(editing = null)
        }
    }

    fun removeTarget(uid: Int) {
        viewModelScope.launch {
            // Актуальные данные из DataStore, а не устаревший кэш combine.
            val current = repository.current().targets.toMutableMap()
            current.remove(uid)
            repository.setTargets(current)
        }
    }

    /**
     * Сбрасывает хуки у всех приложений: очищает список целей, затем
     * останавливает процессы приложений через root. Если root недоступен,
     * сообщает, какие приложения нужно остановить вручную.
     */
    fun clearTargets() {
        viewModelScope.launch {
            val targets = repository.current().targets.keys.toList()
            if (targets.isEmpty()) {
                transient.value = transient.value.copy(
                    snackbar = getApplication<Application>().getString(com.pinghoust.R.string.clear_targets_none),
                )
                return@launch
            }
            repository.setTargets(emptyMap())
            val packages = targets.mapNotNull { uid -> resolvePackage(uid) }
            val stopped = TargetsRepository.forceStopAll(packages)
            val app = getApplication<Application>()
            transient.value = transient.value.copy(
                snackbar = when {
                    stopped -> app.getString(com.pinghoust.R.string.clear_targets_done, targets.size)
                    else -> app.getString(
                        com.pinghoust.R.string.clear_targets_manual, targets.size, packages.joinToString(", "),
                    )
                }
            )
        }
    }

    /** Имя пакета по uid (для остановки процесса). */
    private fun resolvePackage(uid: Int): String? =
        state.value.apps.firstOrNull { it.uid == uid }?.packageName
            ?: getApplication<Application>().packageManager.getPackagesForUid(uid)?.firstOrNull()

    fun snackbarShown() {
        transient.value = transient.value.copy(snackbar = null)
    }

    fun restartApp(packageName: String) {
        viewModelScope.launch { TargetsRepository.restartApp(packageName) }
    }

    fun setThemeVariant(variant: ThemeVariant) {
        viewModelScope.launch { repository.setThemeVariant(variant) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    /** Язык: пишется в DataStore и сразу в системный per-app locale. */
    fun setLanguage(language: String) {
        viewModelScope.launch {
            repository.setLanguage(language)
            LocaleManager.apply(getApplication(), language)
        }
    }

    /** Перечитывает статистику применения хуков из system_server. */
    fun loadStats() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            stats.value = HookStatsReader.read(context)
            val moduleState = HookStatsReader.moduleState(context)
            transient.value = transient.value.copy(moduleActive = moduleState.active)
        }
    }

    /**
     * Проверяет свежесть статистики у выбранного приложения:
     * если последняя запись старше [STALE_MS], обновляет её.
     */
    fun ensureFreshStats(now: Long = System.currentTimeMillis()) {
        val target = transient.value.statsTarget ?: return
        val latest = stats.value.filter { it.uid == target.uid }.maxOfOrNull { it.updatedAt } ?: 0L
        if (now - latest > STALE_MS) {
            loadStats()
        }
    }

    fun openStats(target: TargetState) {
        loadStats()
        transient.value = transient.value.copy(statsTarget = target)
    }

    fun closeStats() {
        transient.value = transient.value.copy(statsTarget = null)
    }

    fun showHookInfo(id: String) {
        transient.value = transient.value.copy(hookDialog = id)
    }

    fun hideHookInfo() {
        transient.value = transient.value.copy(hookDialog = null)
    }

    fun hooksForCategory(category: HookCatalog.Category): List<HookCatalog.Hook> =
        HookCatalog.all().filter { it.category == category }

    private companion object {
        /** Через сколько статистика считается устаревшей и перечитывается. */
        const val STALE_MS = 15_000L
    }
}
