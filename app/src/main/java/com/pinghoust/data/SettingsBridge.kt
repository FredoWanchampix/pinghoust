package com.pinghoust.data

import android.content.Context
import kotlinx.coroutines.runBlocking

/**
 * Синхронный мост к настройкам для ContentProvider.
 *
 * Провайдер вызывается из system_server через Binder, поэтому чтение
 * должно быть блокирующим; DataStore асинхронен, поэтому используем runBlocking.
 */
object SettingsBridge {

    /** Возвращает строки "<uid>:<hook1>,<hook2>" для всех целей. */
    fun readBlocking(context: Context): Array<String> = runBlocking {
        val settings = SettingsRepository(context).current()
        settings.targets
            .filterValues { it.isNotEmpty() }
            .map { (uid, hooks) -> "$uid:${hooks.sorted().joinToString(",")}" }
            .toTypedArray()
    }
}
