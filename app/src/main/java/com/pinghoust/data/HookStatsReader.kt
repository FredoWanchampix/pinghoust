package com.pinghoust.data

import android.content.Context
import android.net.Uri
import com.pinghoust.hooks.HookStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Чтение данных, которые system_server передаёт через ContentProvider модуля.
 *
 * Основной источник - провайдер: system_server публикует туда статистику
 * хуков и состояние модуля. Logcat недоступен обычному приложению на Android 11+.
 */
object HookStatsReader {

    private const val AUTHORITY = "com.pinghoust.config"

    /** Одна запись статистики: какой хук, для какого uid, как сработал. */
    data class Row(
        val uid: Int,
        val hookId: String,
        val status: HookStats.Status,
        val detail: String,
        val updatedAt: Long = 0L,
        val count: Int = 1,
    )

    /** Состояние модуля в system_server. */
    data class ModuleState(
        val active: Boolean,
        val version: String = "",
        val pid: Int = 0,
        val updatedAt: Long = 0L,
    )

    /** Сводка по исходам. */
    data class Summary(val applied: Int = 0, val neutral: Int = 0, val errors: Int = 0)

    fun summarize(rows: List<Row>): Summary = Summary(
        applied = rows.count { it.status.severity == HookStats.Severity.SUCCESS },
        neutral = rows.count { it.status.severity == HookStats.Severity.NEUTRAL },
        errors = rows.count { it.status.severity == HookStats.Severity.ERROR },
    )

    /**
     * Дополняет статистику целями, по которым ещё нет записей: каждому
     * выбранному приложению и каждому его хуку даётся запись «не срабатывал».
     * Так в экране видно и то, что ни разу не вызывалось.
     */
    fun withTargets(rows: List<Row>, targets: List<com.pinghoust.ui.TargetState>): List<Row> {
        val result = ArrayList(rows)
        for (target in targets) {
            for (hookId in target.enabledHooks) {
                if (rows.none { it.uid == target.uid && it.hookId == hookId }) {
                    // Заглушка: реального вызова не было, поэтому count = 0 и нет времени.
                    result.add(
                        Row(
                            uid = target.uid,
                            hookId = hookId,
                            status = HookStats.Status.NOT_TRIGGERED,
                            detail = target.packageName,
                            updatedAt = 0L,
                            count = 0,
                        )
                    )
                }
            }
        }
        return result.sortedWith(
            compareBy({ it.status.severity.ordinal }, { it.uid }, { it.hookId })
        )
    }

    /** Группировка записей по приложению (uid) в порядке серьёзности. */
    fun groupByApp(rows: List<Row>): List<Pair<Int, List<Row>>> =
        rows.groupBy { it.uid }
            .map { (uid, list) ->
                uid to list.sortedWith(compareBy({ it.status.severity.ordinal }, { it.hookId }))
            }
            .sortedWith(
                compareBy(
                    { pair -> pair.first == HookStats.GLOBAL_UID },
                    { pair -> pair.second.minOf { it.status.severity.ordinal } },
                    { pair -> pair.first },
                )
            )

    /**
     * Состояние модуля.
     *
     * Проверять живость pid через /proc нельзя: Android скрывает процессы чужих
     * uid (hidepid). Активным считаем модуль, если system_server вообще
     * опубликовал состояние (значит, загрузился и отработал onSystemServerStarting).
     */
    suspend fun moduleState(context: Context): ModuleState = withContext(Dispatchers.IO) {
        try {
            val bundle = context.contentResolver.call(
                Uri.parse("content://$AUTHORITY"), "GET_MODULE_STATE", null, null,
            ) ?: return@withContext ModuleState(false)
            val raw = bundle.getString("state").orEmpty()
            if (raw.isEmpty()) return@withContext ModuleState(false)
            val parts = raw.split("|")
            ModuleState(
                active = true,
                version = parts.getOrNull(0).orEmpty(),
                pid = parts.getOrNull(1)?.toIntOrNull() ?: 0,
                updatedAt = parts.getOrNull(2)?.toLongOrNull() ?: 0L,
            )
        } catch (_: Throwable) {
            ModuleState(false)
        }
    }

    suspend fun read(context: Context): List<Row> = withContext(Dispatchers.IO) {
        try {
            val bundle = context.contentResolver.call(
                Uri.parse("content://$AUTHORITY"), "GET_HOOK_STATS", null, null,
            ) ?: return@withContext emptyList()
            val lines = bundle.getStringArray("stats") ?: return@withContext emptyList()
            lines.mapNotNull(::parseLine)
                .sortedWith(
                    compareBy({ it.status.severity.ordinal }, { it.uid }, { it.hookId })
                )
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Строка "uid|hookId|STATUS|updatedAt|count|detail" (старый формат без времени тоже принимается).
     */
    private fun parseLine(line: String): Row? {
        val parts = line.split("|", limit = 6)
        if (parts.size < 4) return null
        val uid = parts[0].toIntOrNull() ?: return null
        val status = runCatching { HookStats.Status.valueOf(parts[2]) }.getOrNull() ?: return null
        if (parts.size >= 6) {
            val updatedAt = parts[3].toLongOrNull() ?: 0L
            val count = parts[4].toIntOrNull() ?: 1
            return Row(uid, parts[1], status, parts[5], updatedAt, count)
        }
        return Row(uid, parts[1], status, parts[3])
    }
}
