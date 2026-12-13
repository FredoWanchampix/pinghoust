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

    data class Row(
        val uid: Int,
        val hookId: String,
        val status: HookStats.Status,
        val detail: String,
    )

    /** Состояние модуля в system_server. */
    data class ModuleState(
        val active: Boolean,
        val version: String = "",
        val pid: Int = 0,
        val updatedAt: Long = 0,
    )

    /** Сводка по исходам. */
    data class Summary(val applied: Int = 0, val neutral: Int = 0, val errors: Int = 0)

    fun summarize(rows: List<Row>): Summary = Summary(
        applied = rows.count { it.status.severity == HookStats.Severity.SUCCESS },
        neutral = rows.count { it.status.severity == HookStats.Severity.NEUTRAL },
        errors = rows.count { it.status.severity == HookStats.Severity.ERROR },
    )

    /** Состояние модуля: активен, пока жив system_server с отчитавшимся pid. */
    suspend fun moduleState(context: Context): ModuleState = withContext(Dispatchers.IO) {
        try {
            val bundle = context.contentResolver.call(
                Uri.parse("content://$AUTHORITY"), "GET_MODULE_STATE", null, null,
            ) ?: return@withContext ModuleState(false)
            val raw = bundle.getString("state").orEmpty()
            if (raw.isEmpty()) return@withContext ModuleState(false)
            val parts = raw.split("|")
            val version = parts.getOrNull(0).orEmpty()
            val pid = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val updatedAt = parts.getOrNull(2)?.toLongOrNull() ?: 0L
            // Модуль живёт в system_server: пока этот процесс существует, состояние актуально.
            val alive = pid > 0 && java.io.File("/proc/$pid").exists()
            ModuleState(alive, version, pid, updatedAt)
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
                .sortedWith(compareBy({ it.status.severity.ordinal }, { it.uid }, { it.hookId }))
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /** "uid|hookId|STATUS|detail" */
    private fun parseLine(line: String): Row? {
        val parts = line.split("|", limit = 4)
        if (parts.size < 4) return null
        val uid = parts[0].toIntOrNull() ?: return null
        val status = runCatching { HookStats.Status.valueOf(parts[2]) }.getOrNull() ?: return null
        return Row(uid, parts[1], status, parts[3])
    }
}
