package com.pinghoust.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pinghoust.HookCatalog
import com.pinghoust.data.AppSettings
import com.pinghoust.data.SettingsRepository
import com.pinghoust.ui.theme.ThemeMode
import com.pinghoust.ui.theme.ThemeVariant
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
)

/** ViewModel: единый источник состояния для Compose-интерфейса. */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = SettingsRepository(app)
    private val transient = MutableStateFlow(MainUiState())
    private val apps = MutableStateFlow<List<AppEntry>>(emptyList())

    val state: StateFlow<MainUiState> = combine(repository.settings, transient, apps) { settings, ui, appsList ->
        ui.copy(
            targets = settings.targets.map { (uid, hooks) ->
                val app = appsList.firstOrNull { it.uid == uid }
                TargetState(
                    uid = uid,
                    packageName = app?.packageName ?: "uid $uid",
                    label = app?.label ?: "uid $uid",
                    enabledHooks = hooks,
                )
            },
            apps = appsList,
            themeVariant = settings.themeVariant,
            themeMode = settings.themeMode,
            language = settings.language,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    fun loadApps(includeSystem: Boolean) {
        viewModelScope.launch {
            val list = TargetsRepository.listInstalledApps(getApplication(), includeSystem)
            apps.value = list
            transient.value = transient.value.copy(includeSystem = includeSystem)
        }
    }

    fun setQuery(query: String) {
        transient.value = transient.value.copy(query = query)
    }

    fun openPicker() {
        loadApps(transient.value.includeSystem)
        transient.value = transient.value.copy(showPicker = true)
    }

    fun closePicker() {
        transient.value = transient.value.copy(showPicker = false)
    }

    fun toggleSystemApps() {
        loadApps(!transient.value.includeSystem)
    }

    fun editApp(app: AppEntry) {
        val existing = state.value.targets.firstOrNull { it.uid == app.uid }
        transient.value = transient.value.copy(
            showPicker = false,
            editing = existing ?: TargetState(app.uid, app.packageName, app.label, emptySet()),
        )
    }

    fun editTarget(target: TargetState) {
        transient.value = transient.value.copy(editing = target)
    }

    fun closeEditor() {
        transient.value = transient.value.copy(editing = null)
    }

    fun saveHooks(uid: Int, enabledHooks: Set<String>) {
        viewModelScope.launch {
            val current = repository.current().targets.toMutableMap()
            if (enabledHooks.isEmpty()) current.remove(uid) else current[uid] = enabledHooks
            repository.setTargets(current)
            transient.value = transient.value.copy(editing = null)
        }
    }

    fun removeTarget(uid: Int) {
        viewModelScope.launch {
            val current = repository.current().targets.toMutableMap()
            current.remove(uid)
            repository.setTargets(current)
        }
    }

    fun clearTargets() {
        viewModelScope.launch { repository.setTargets(emptyMap()) }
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

    fun setLanguage(language: String) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun showHookInfo(id: String) {
        transient.value = transient.value.copy(hookDialog = id)
    }

    fun hideHookInfo() {
        transient.value = transient.value.copy(hookDialog = null)
    }

    fun hooksForCategory(category: HookCatalog.Category): List<HookCatalog.Hook> =
        HookCatalog.all().filter { it.category == category }
}
