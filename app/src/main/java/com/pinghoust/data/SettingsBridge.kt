package com.pinghoust.data

import android.content.Context
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Синхронный мост к настройкам для ContentProvider.
 *
 * Провайдер вызывается из system_server по Binder и должен ответить сразу.
 * DataStore асинхронен, поэтому:
 *  - в памяти процесса держится последний снимок целей (кэш), обновляемый при
 *    каждом изменении настроек и при старте приложения;
 *  - если кэш ещё не прогрет, чтение ограничено таймаутом, чтобы не держать
 *    Binder-поток бесконечно.
 */
object SettingsBridge {

    private const val TIMEOUT_MS = 1_500L

    /** Строки "<uid>:<hook1>,<hook2>", последний известный снимок. */
    @Volatile
    private var cached: Array<String>? = null

    /** Обновляет кэш (вызывается при изменениях и после загрузки настроек). */
    fun update(targets: Map<Int, Set<String>>) {
        cached = targets
            .filterValues { it.isNotEmpty() }
            .map { (uid, hooks) -> "$uid:${hooks.sorted().joinToString(",")}" }
            .toTypedArray()
    }

    /**
     * Возвращает снимок целей. Если кэш пуст, читает DataStore с таймаутом;
     * по таймауту отдаёт пустой список, а не блокирует вызывающего.
     */
    fun readBlocking(context: Context): Array<String> {
        cached?.let { return it }
        val loaded = runBlocking {
            withTimeoutOrNull(TIMEOUT_MS) {
                SettingsRepository(context).current().targets
            }
        }
        if (loaded == null) {
            return emptyArray()
        }
        update(loaded)
        return cached ?: emptyArray()
    }
}
