package com.pinghoust.hooks

import android.util.Log
import java.util.concurrent.ConcurrentHashMap

/**
 * Статистика применения хуков в system_server.
 *
 * Записи двух видов:
 *  - GLOBAL (uid = -1): результат установки хука в системе (класс/метод найден
 *    или нет). Одинаково для всех приложений;
 *  - PER-UID (uid приложения): хук реально сработал на вызове этого приложения.
 *
 * Статусы бывают успешные, нейтральные (ничего не сломалось, просто нечего
 * перехватывать в этой версии приложения/системы) и ошибочные.
 *
 * Куда попадают данные:
 *  - logcat (тег PinGhost) сразу при записи: читаемо из другого процесса;
 *  - ContentProvider модуля (метод GET_HOOK_STATS): интерфейс.
 */
object HookStats {

    /** Глобальный uid для записей об установке хука. */
    const val GLOBAL_UID = -1

    private const val TAG = "PinGhost"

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

    class Entry(val hookId: String, val status: Status, val detail: String)

    /** uid -> (hookId -> последняя запись). */
    private val STATS = ConcurrentHashMap<Int, ConcurrentHashMap<String, Entry>>()

    private const val MAX_DETAIL = 160

    /**
     * Записывает результат. Приоритет: HOOK_ERROR > APPLIED > нейтральные.
     * Повторная нейтральная запись не перетирает уже записанный APPLIED.
     */
    @JvmStatic
    fun record(uid: Int, hookId: String, status: Status, detail: String) {
        val map = STATS.getOrPut(uid) { ConcurrentHashMap() }
        val short = detail.take(MAX_DETAIL)
        val previous = map[hookId]
        if (previous != null && !overrides(previous.status, status)) {
            return
        }
        map[hookId] = Entry(hookId, status, short)
        Log.i(TAG, "STATS uid=$uid hook=$hookId status=${status.name} $short")
    }

    /** Решает, заменяет ли новый статус старый. */
    private fun overrides(old: Status, new: Status): Boolean = when {
        new.severity == Severity.ERROR -> old.severity != Severity.ERROR || true
        old.severity == Severity.ERROR -> false
        new.severity == Severity.SUCCESS -> old.severity != Severity.SUCCESS
        else -> old.severity == Severity.NEUTRAL && old != new
    }

    /** Отмечает, что хук сработал для конкретного приложения. */
    @JvmStatic
    fun markApplied(uid: Int, hookId: String, detail: String) {
        record(uid, hookId, Status.APPLIED, detail)
    }

    /** Запись для uid/hookId, если есть. */
    @JvmStatic
    fun get(uid: Int, hookId: String): Entry? = STATS[uid]?.get(hookId)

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
