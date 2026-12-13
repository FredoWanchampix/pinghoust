package com.pinghoust.hooks

import java.util.concurrent.ConcurrentHashMap

/**
 * Статистика применения хуков в system_server.
 *
 * Каждый хук регистрирует запись: для какого uid он сработал (APPLIED)
 * или не смог примениться: класс не найден (CLASS_NOT_FOUND),
 * метод не найден (METHOD_NOT_FOUND), ошибка установки (HOOK_ERROR).
 *
 * Данные отдаются в интерфейс через ContentProvider модуля
 * (метод GET_HOOK_STATS).
 */
object HookStats {

    /** Статус одного хука для одного uid. */
    enum class Status(val label: String) {
        APPLIED("применён"),
        CLASS_NOT_FOUND("класс не найден"),
        METHOD_NOT_FOUND("метод не найден"),
        HOOK_ERROR("ошибка установки"),
    }

    class Entry(val hookId: String, val status: Status, val detail: String)

    /** uid -> (hookId -> последняя запись). */
    private val STATS: MutableMap<Int, MutableMap<String, Entry>> = ConcurrentHashMap()

    private const val MAX_DETAIL = 120

    /** Записывает результат установки хука. Приоритет у APPLIED. */
    @JvmStatic
    fun record(uid: Int, hookId: String, status: Status, detail: String) {
        val map = STATS.getOrPut(uid) { ConcurrentHashMap() }
        val short = detail.take(MAX_DETAIL)
        val previous = map[hookId]
        if (previous != null && previous.status == Status.APPLIED && status != Status.APPLIED) {
            return
        }
        map[hookId] = Entry(hookId, status, short)
    }

    /** Сериализация для ContentProvider: строки "uid|hookId|status|detail". */
    @JvmStatic
    fun serialize(): Array<String> {
        val out = ArrayList<String>()
        for ((uid, map) in STATS) {
            for (entry in map.values) {
                out.add("$uid|${entry.hookId}|${entry.status.name}|${entry.detail}")
            }
        }
        return out.toTypedArray()
    }
}
