package com.pinghoust.hooks

import android.util.Log
import java.util.concurrent.ConcurrentHashMap

/**
 * Статистика применения хуков в system_server.
 *
 * Записи двух видов:
 *  - GLOBAL (uid = -1): результат установки хука в системе (класс/метод найден
 *    или нет). Одинаково для всех приложений;
 *  - PER-UID (uid приложения): хук перехватил вызов от имени этого приложения:
 *    сработал (APPLIED) или был пропущен, потому что приложение не в цели.
 *
 * Для каждой записи хранится время последнего события и число срабатываний,
 * чтобы в интерфейсе было видно не только «какой хук», но и «куда» и «как часто».
 *
 * Куда попадают данные:
 *  - logcat (тег PinGhost) сразу при записи;
 *  - ContentProvider модуля (метод PUT_HOOK_STATS): интерфейс.
 */
object HookStats {

    /** Глобальный uid для записей об установке хука. */
    const val GLOBAL_UID = -1

    private const val TAG = "PinGhost"

    /** Функция публикации строк наружу (ставится HookInstaller). */
    @Volatile
    var publisher: ((Array<String>) -> Unit)? = null

    /** Насколько серьёзен исход. */
    enum class Severity { SUCCESS, NEUTRAL, ERROR }

    /** Статус одного хука. */
    enum class Status(val label: String, val severity: Severity) {
        /** Хук установлен и сработал (или установлен без ошибки для глобальной записи). */
        APPLIED("применён", Severity.SUCCESS),

        /** Класса нет в этом приложении/системе: перехватывать нечего, это не ошибка. */
        CLASS_NOT_FOUND("класс не найден", Severity.NEUTRAL),

        /** Класс есть, но нужного метода нет: не ошибка, просто нечего перехватывать. */
        METHOD_NOT_FOUND("метод не найден", Severity.NEUTRAL),

        /** Хук установлен, но ни разу не вызывался: нейтрально. */
        NOT_TRIGGERED("не срабатывал", Severity.NEUTRAL),

        /** Хук есть, но вызывающий uid не входит в цели: нейтрально. */
        SKIPPED("пропущен (не цель)", Severity.NEUTRAL),

        /** Реальная ошибка при установке или вызове. */
        HOOK_ERROR("ошибка установки", Severity.ERROR),
    }

    /** Запись по одному хуку для одного uid. */
    class Entry(
        @JvmField val hookId: String,
        @JvmField val status: Status,
        @JvmField val detail: String,
        @JvmField val updatedAt: Long,
        @JvmField val count: Int,
    )

    /** uid -> (hookId -> последняя запись). */
    private val STATS = ConcurrentHashMap<Int, ConcurrentHashMap<String, Entry>>()

    private const val MAX_DETAIL = 200

    /** Записывает результат. Приоритет: HOOK_ERROR > APPLIED > нейтральные. */
    @JvmStatic
    fun record(uid: Int, hookId: String, status: Status, detail: String) {
        val map = STATS.getOrPut(uid) { ConcurrentHashMap() }
        val short = detail.take(MAX_DETAIL)
        val now = System.currentTimeMillis()
        val previous = map[hookId]
        if (previous != null && !overrides(previous.status, status)) {
            // Повторная установка/запись того же статуса не должна раздувать счётчик:
            // считаем только реальные перехваты вызовов (uid приложения).
            val count = if (uid != GLOBAL_UID && previous.status == status) previous.count + 1 else previous.count
            map[hookId] = Entry(hookId, previous.status, previous.detail, now, count)
            return
        }
        map[hookId] = Entry(hookId, status, short, now, 1)
        Log.i(TAG, "STATS uid=$uid hook=$hookId status=${status.name} $short")
        publisher?.invoke(serialize())
    }

    /** Решает, заменяет ли новый статус старый. */
    private fun overrides(old: Status, new: Status): Boolean = when {
        new.severity == Severity.ERROR -> old.severity != Severity.ERROR
        old.severity == Severity.ERROR -> false
        new.severity == Severity.SUCCESS -> old.severity != Severity.SUCCESS
        else -> old.severity == Severity.NEUTRAL && old != new
    }

    /** Отмечает, что хук сработал для конкретного приложения. */
    @JvmStatic
    fun markApplied(uid: Int, hookId: String, detail: String) {
        record(uid, hookId, Status.APPLIED, detail)
    }

    /** Сериализация: строки "uid|hookId|status|updatedAt|count|detail". */
    @JvmStatic
    fun serialize(): Array<String> {
        val out = ArrayList<String>()
        for ((uid, map) in STATS) {
            for (entry in map.values) {
                out.add(
                    "$uid|${entry.hookId}|${entry.status.name}|${entry.updatedAt}|${entry.count}|${entry.detail}"
                )
            }
        }
        return out.toTypedArray()
    }
}
