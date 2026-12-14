package com.pinghoust.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pinghoust.ui.theme.ThemeMode
import com.pinghoust.ui.theme.ThemeVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pinghoust_settings")

/** Настройки интерфейса, сохранённые через DataStore. */
data class AppSettings(
    val themeVariant: ThemeVariant = ThemeVariant.DYNAMIC,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: String = "",
    /** uid -> включённые хуки */
    val targets: Map<Int, Set<String>> = emptyMap(),
)

/** Хранилище настроек (DataStore Preferences). */
class SettingsRepository(private val context: Context) {

    companion object {
        private val KEY_THEME_VARIANT = stringPreferencesKey("theme_variant")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_LANGUAGE = stringPreferencesKey("language")
        private val KEY_TARGETS = stringSetPreferencesKey("targets")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val parsed = AppSettings(
            themeVariant = runCatching { ThemeVariant.valueOf(prefs[KEY_THEME_VARIANT] ?: "") }
                .getOrDefault(ThemeVariant.DYNAMIC),
            themeMode = runCatching { ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: "") }
                .getOrDefault(ThemeMode.SYSTEM),
            language = prefs[KEY_LANGUAGE] ?: "",
            targets = parseTargets(prefs[KEY_TARGETS].orEmpty()),
        )
        // Держим синхронный снимок для ContentProvider в актуальном состоянии.
        SettingsBridge.update(parsed.targets)
        parsed
    }

    suspend fun setThemeVariant(variant: ThemeVariant) {
        context.dataStore.edit { it[KEY_THEME_VARIANT] = variant.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit { it[KEY_LANGUAGE] = language }
    }

    suspend fun setTargets(targets: Map<Int, Set<String>>) {
        context.dataStore.edit { it[KEY_TARGETS] = serializeTargets(targets) }
    }

    suspend fun current(): AppSettings = settings.first()

    /** Сериализация: "<uid>:<hook1>,<hook2>" на каждую цель. */
    private fun serializeTargets(targets: Map<Int, Set<String>>): Set<String> =
        targets.filterValues { it.isNotEmpty() }
            .map { (uid, hooks) -> "$uid:${hooks.sorted().joinToString(",")}" }
            .toSet()

    private fun parseTargets(raw: Set<String>): Map<Int, Set<String>> {
        val result = LinkedHashMap<Int, Set<String>>()
        for (entry in raw) {
            val colon = entry.indexOf(':')
            if (colon <= 0) continue
            val uid = entry.substring(0, colon).toIntOrNull() ?: continue
            val hooks = entry.substring(colon + 1).split(",").filter { it.isNotBlank() }.toSet()
            if (hooks.isNotEmpty()) result[uid] = hooks
        }
        return result
    }
}
