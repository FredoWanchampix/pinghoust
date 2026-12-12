package com.pinghoust.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pinghoust.HookCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Состояние экрана. */
data class MainUiState(
    val targets: List<TargetState> = emptyList(),
    val apps: List<AppEntry> = emptyList(),
    val query: String = "",
    val includeSystem: Boolean = false,
    val showPicker: Boolean = false,
    val editing: TargetState? = null,
    val hookDialog: String? = null,
    val loading: Boolean = true,
)

/** ViewModel: загрузка списков, фильтр и сохранение настроек. */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val targets = withContext(Dispatchers.IO) { TargetsRepository.readTargets(context) }
            _state.value = _state.value.copy(targets = targets, loading = false)
        }
    }

    fun loadApps(includeSystem: Boolean) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val apps = withContext(Dispatchers.IO) {
                TargetsRepository.listInstalledApps(context, includeSystem)
            }
            _state.value = _state.value.copy(apps = apps, includeSystem = includeSystem)
        }
    }

    fun setQuery(query: String) {
        _state.value = _state.value.copy(query = query)
    }

    fun openPicker() {
        loadApps(_state.value.includeSystem)
        _state.value = _state.value.copy(showPicker = true)
    }

    fun closePicker() {
        _state.value = _state.value.copy(showPicker = false)
    }

    fun toggleSystemApps() {
        loadApps(!_state.value.includeSystem)
    }

    /** Открыть настройку хуков. Если приложения ещё нет в списке, все хуки выключены. */
    fun editApp(app: AppEntry) {
        val existing = _state.value.targets.firstOrNull { it.uid == app.uid }
        _state.value = _state.value.copy(
            showPicker = false,
            editing = existing ?: TargetState(app.uid, app.packageName, app.label, emptySet()),
        )
    }

    fun editTarget(target: TargetState) {
        _state.value = _state.value.copy(editing = target)
    }

    fun closeEditor() {
        _state.value = _state.value.copy(editing = null)
    }

    fun saveEditing(enabledHooks: Set<String>) {
        val editing = _state.value.editing ?: return
        viewModelScope.launch {
            val context = getApplication<Application>()
            withContext(Dispatchers.IO) {
                if (enabledHooks.isEmpty()) {
                    TargetsRepository.removeTarget(context, editing.uid)
                } else {
                    TargetsRepository.saveTarget(context, editing.uid, enabledHooks)
                }
            }
            _state.value = _state.value.copy(editing = null)
            refresh()
        }
    }

    fun removeTarget(uid: Int) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            withContext(Dispatchers.IO) { TargetsRepository.removeTarget(context, uid) }
            refresh()
        }
    }

    /** Перезапуск приложения через root (su), чтобы хуки применились к новому процессу. */
    fun restartApp(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            TargetsRepository.restartApp(packageName)
        }
    }

    fun showHookInfo(id: String) {
        _state.value = _state.value.copy(hookDialog = id)
    }

    fun hideHookInfo() {
        _state.value = _state.value.copy(hookDialog = null)
    }

    fun hooksForCategory(category: HookCatalog.Category): List<HookCatalog.Hook> =
        HookCatalog.all().filter { it.category == category }
}
