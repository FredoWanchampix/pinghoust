package com.pinghoust.data

import android.content.Context
import android.net.Uri
import com.pinghoust.hooks.HookStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Чтение статистики хуков, которую system_server публикует через ContentProvider.
 *
 * Иерархия для интерфейса:
 *  приложение (uid)  ->  категория хука (hookId)  ->  методы с результатом.
 *
 * uid -1 это глобальные записи об установке хуков в системе, они всегда
 * идут отдельной группой.
 */
object HookStatsReader {

    private const val AUTHORITY = "com.pinghoust.config"

    /** Одна запись: категория, метод, статус, причина, время, счётчик. */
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
        val hookId: String,
        val rows: List<Row>,
    ) {
        val applied: Int get() = rows.count { it.status.severity == HookStats.Severity.SUCCESS }
        val neutral: Int get() = rows.count { it.status.severity == HookStats.Severity.NEUTRAL }
        val errors: Int get() = rows.count { it.status.severity == HookStats.Severity.ERROR }
    }

    /** Все категории одного приложения. */
    data class AppGroup(
        val uid: Int,
        val categories: List<CategoryGroup>,
    ) {
        val applied: Int get() = categories.sumOf { it.applied }
        val neutral: Int get() = categories.sumOf { it.neutral }
        val errors: Int get() = categories.sumOf { it.errors }
        val methods: Int get() = categories.sumOf { it.rows.size }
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
     * Полная иерархия: приложение -> категория -> методы.
     * Глобальная группа (установка в системе) всегда первая.
     */
    fun groupByApp(rows: List<Row>): List<AppGroup> =
        rows.groupBy { it.uid }
            .map { (uid, list) ->
                AppGroup(
                    uid = uid,
                    categories = list.groupBy { it.hookId }
                        .map { (hookId, methods) ->
                            CategoryGroup(hookId, methods.sortedBy { it.member })
                        }
                        .sortedWith(
                            compareBy({ -it.errors }, { -it.applied }, { it.hookId })
                        ),
                )
            }
            .sortedWith(
                compareBy({ it.uid != HookStats.GLOBAL_UID }, { -it.errors }, { it.uid })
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
