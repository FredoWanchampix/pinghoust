package com.pinghoust.hooks

import android.util.Log
import java.util.concurrent.ConcurrentHashMap

/**
 * Статистика применения хуков в system_server.
 *
 * Запись делается НА КАЖДЫЙ МЕТОД: category (hookId) -> класс#метод -> статус.
 *  - GLOBAL (uid = -1): результат установки хука в системе (метод найден,
 *    класс не найден, ошибка установки). Одинаково для всех приложений;
 *  - PER-UID (uid приложения): перехват реального вызова от имени этого uid:
 *    сработал (APPLIED) или пропущен, потому что приложение не в цели.
 *
 * Для каждого метода хранится время последнего события и число срабатываний,
 * чтобы в интерфейсе было видно, какой именно метод встал и как часто вызывался.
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

    /** Статус одного метода. */
    enum class Status(val label: String, val severity: Severity) {
        /** Метод найден и перехвачен (для uid - реально вызван). */
        APPLIED("применён", Severity.SUCCESS),
        /** Класса нет в этом приложении/системе: перехватывать нечего. */
        CLASS_NOT_FOUND("класс не найден", Severity.NEUTRAL),
        /** Класс есть, но нужного метода нет: нечего перехватывать. */
        METHOD_NOT_FOUND("метод не найден", Severity.NEUTRAL),
        /** Хук установлен, но вызова не было: нейтрально. */
        NOT_TRIGGERED("не срабатывал", Severity.NEUTRAL),
        /** Перехвачен вызов, но uid не входит в цели. */
        SKIPPED("пропущен (не цель)", Severity.NEUTRAL),
        /** Абстрактный метод: покрыт хуком на вызывающем классе (доказательство в детали). */
        COVERED("покрыт через вызывающий метод", Severity.SUCCESS),
        /** Абстрактный метод и покрывающего хука нет: на этой системе не перехватывается. */
        NOT_COVERED("не покрыт", Severity.NEUTRAL),
        /** Реальная ошибка при установке или вызове. */
        HOOK_ERROR("ошибка установки", Severity.ERROR),
    }

    /** Запись по одному методу для одного uid. */
    class Entry(
        @JvmField val hookId: String,
        @JvmField val member: String,
        @JvmField val status: Status,
        @JvmField val detail: String,
        @JvmField val updatedAt: Long,
        @JvmField val count: Int,
    )

    /** uid -> (hookId + "#" + member -> последняя запись). */
    private val STATS = ConcurrentHashMap<Int, ConcurrentHashMap<String, Entry>>()

    private const val MAX_DETAIL = 200

    /** Планировщик публикации: Binder-вызов не делается внутри перехвата. */
    private val publishExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "PinGhost-publish").apply { isDaemon = true }
    }

    @Volatile
    private var publishScheduled = false

    /** Записывает результат по методу. Приоритет: HOOK_ERROR > APPLIED > нейтральные. */
    @JvmStatic
    fun record(uid: Int, hookId: String, member: String, status: Status, detail: String) {
        val map = STATS.getOrPut(uid) { ConcurrentHashMap() }
        val key = hookId + "#" + member
        val short = detail.take(MAX_DETAIL)
        val now = System.currentTimeMillis()
        var changed = false
        // Атомарное обновление: два потока не потеряют запись и не раздуют счётчик.
        map.compute(key) { _, previous ->
            if (previous != null && !overrides(previous.status, status)) {
                val count = if (uid != GLOBAL_UID && previous.status == status) previous.count + 1 else previous.count
                Entry(hookId, member, previous.status, previous.detail, now, count)
            } else {
                changed = true
                Entry(hookId, member, status, short, now, 1)
            }
        }
        if (changed) {
            Log.i(TAG, "STATS uid=$uid hook=$hookId member=$member status=${status.name} $short")
            schedulePublish()
        }
    }

    /**
     * Публикует статистику асинхронно, без блокировки системного потока.
     *
     * Вызов провайдера идёт по Binder и может занять миллисекунды, а перехват
     * исполняется в потоке, который обслуживает систему. Поэтому публикация
     * откладывается в отдельный поток: пока одна публикация в работе,
     * новые записи не планируются (она отправит актуальный снимок).
     */
    private fun schedulePublish() {
        val send = publisher ?: return
        if (publishScheduled) return
        publishScheduled = true
        publishExecutor.execute {
            try {
                send(serialize())
            } catch (t: Throwable) {
                Log.w(TAG, "publish failed: " + t.message)
            } finally {
                publishScheduled = false
            }
        }
    }

    /**
     * Решает, заменяет ли новый статус старый.
     *
     * Правило: ошибка самая важная, но успех ВСЕГДА заменяет ошибку
     * (хук мог упасть при установке, а потом встать), а ошибка заменяет всё.
     */
    private fun overrides(old: Status, new: Status): Boolean = when {
        // ошибка заменяет любой не-ошибочный статус и обновляет старую ошибку
        new.severity == Severity.ERROR -> true
        // успех заменяет ошибку и нейтральный статус
        new.severity == Severity.SUCCESS -> old.severity != Severity.SUCCESS
        // нейтральный статус не перетирает успех и ошибку
        else -> old.severity == Severity.NEUTRAL && old != new
    }

    /** Отмечает, что метод реально сработал для приложения. */
    @JvmStatic
    fun markApplied(uid: Int, hookId: String, member: String, detail: String) {
        record(uid, hookId, member, Status.APPLIED, detail)
    }

    /** Последняя запись по uid и категории (чтобы проверить покрытие). */
    @JvmStatic
    fun get(uid: Int, hookId: String): Entry? =
        STATS[uid]?.values?.firstOrNull { it.hookId == hookId }

    /** Есть ли успешная запись именно по этому методу в категории. */
    @JvmStatic
    fun isApplied(uid: Int, hookId: String, member: String): Boolean =
        STATS[uid]?.values?.any {
            it.hookId == hookId && it.member.startsWith(member) && it.status.severity == Severity.SUCCESS
        } == true

    /** Сериализация: строки "uid|hookId|status|updatedAt|count|member|detail". */
    @JvmStatic
    fun serialize(): Array<String> {
        val out = ArrayList<String>()
        for ((uid, map) in STATS) {
            for (entry in map.values) {
                out.add(
                    "$uid|${entry.hookId}|${entry.status.name}|${entry.updatedAt}|${entry.count}|${entry.member}|${entry.detail}"
                )
            }
        }
        return out.toTypedArray()
    }
}
