package com.pinghoust.hooks

import java.util.concurrent.ConcurrentHashMap

/**
 * Статистика применения хуков в system_server.
 *
 * Записи двух видов:
 *  - GLOBAL (uid = -1): результат установки хука в системе (класс/метод найден
 *    или нет). Это одинаково для всех приложений;
 *  - PER-UID (uid приложения): хук реально сработал на вызове этого приложения.
 *
 * Данные отдаются в интерфейс через ContentProvider модуля (GET_HOOK_STATS).
 */
object HookStats {

    /** Глобальный uid для записей об установке хука. */
    const val GLOBAL_UID = -1

    /** Статус одного хука. */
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

    /**
     * Записывает результат. Для установки (GLOBAL_UID) приоритет у APPLIED,
     * для срабатывания на uid фиксируется APPLIED один раз.
     */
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

    /** Отмечает, что хук сработал для конкретного приложения. */
    @JvmStatic
    fun markApplied(uid: Int, hookId: String, detail: String) {
        record(uid, hookId, Status.APPLIED, detail)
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
