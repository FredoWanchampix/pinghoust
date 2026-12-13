package com.pinghoust.data

import android.content.Context
import android.net.Uri
import com.pinghoust.hooks.HookStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Чтение статистики хуков, которую system_server публикует через ContentProvider.
 *
 * Запись ведётся по каждому методу: категория хука (hookId), класс#метод,
 * статус, время и число вызовов. Приложение-владелец в статистике показывается
 * по uid (uid -1 = глобальные записи об установке хуков в системе).
 */
object HookStatsReader {

    private const val AUTHORITY = "com.pinghoust.config"

    /** Одна запись: категория, метод, статус, время, счётчик. */
    data class Row(
        val uid: Int,
        val hookId: String,
        val member: String,
        val status: HookStats.Status,
        val detail: String,
        val updatedAt: Long = 0L,
        val count: Int = 0,
    )

    /** Все методы одной категории для одного uid. */
    data class CategoryGroup(
        val uid: Int,
        val hookId: String,
        val rows: List<Row>,
    ) {
        val applied: Int get() = rows.count { it.status.severity == HookStats.Severity.SUCCESS }
        val neutral: Int get() = rows.count { it.status.severity == HookStats.Severity.NEUTRAL }
        val errors: Int get() = rows.count { it.status.severity == HookStats.Severity.ERROR }
    }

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
     * Группировка по uid и категории: каждая категория раскрывается в список методов.
     * Порядок: сначала приложения (по uid), в конце глобальные записи системы.
     */
    fun groupCategories(rows: List<Row>): List<CategoryGroup> =
        rows.groupBy { it.uid to it.hookId }
            .map { (key, list) -> CategoryGroup(key.first, key.second, list.sortedBy { it.member }) }
            .sortedWith(
                compareBy(
                    { it.uid == HookStats.GLOBAL_UID },
                    { -it.errors },
                    { it.uid },
                    { it.hookId },
                )
            )

    /**
     * Состояние модуля.
     *
     * Живость pid через /proc проверить нельзя: Android скрывает процессы чужих
     * uid. Активным считаем модуль, если system_server опубликовал состояние.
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
                .sortedWith(compareBy({ it.uid }, { it.hookId }, { it.member }))
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Формат: "uid|hookId|STATUS|updatedAt|count|member|detail".
     * Старый формат (без member) тоже принимается: member = detail.
     */
    private fun parseLine(line: String): Row? {
        val parts = line.split("|")
        if (parts.size < 4) return null
        val uid = parts[0].toIntOrNull() ?: return null
        val status = runCatching { HookStats.Status.valueOf(parts[2]) }.getOrNull() ?: return null
        return if (parts.size >= 7) {
            Row(
                uid = uid,
                hookId = parts[1],
                member = parts[5],
                status = status,
                detail = parts[6],
                updatedAt = parts[3].toLongOrNull() ?: 0L,
                count = parts[4].toIntOrNull() ?: 0,
            )
        } else {
            Row(uid, parts[1], parts.getOrElse(3) { "" }, status, parts.getOrElse(3) { "" })
        }
    }
}
