package com.pinghoust.data

import android.content.Context
import android.net.Uri
import android.os.Bundle
import com.pinghoust.hooks.HookStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Чтение статистики хуков из system_server через ContentProvider модуля.
 *
 * Provider живёт в процессе модуля и отдаёт данные, собранные хуками
 * в system_server (HookStats). Здесь мы только читаем их для интерфейса.
 */
object HookStatsReader {

    private const val AUTHORITY = "com.pinghoust.config"
    private const val METHOD_GET_HOOK_STATS = "GET_HOOK_STATS"

    data class Row(
        val uid: Int,
        val hookId: String,
        val status: HookStats.Status,
        val detail: String,
    )

    suspend fun read(context: Context): List<Row> = withContext(Dispatchers.IO) {
        try {
            val bundle: Bundle = context.contentResolver.call(
                Uri.parse("content://$AUTHORITY"), METHOD_GET_HOOK_STATS, null, null,
            ) ?: return@withContext emptyList()
            val lines = bundle.getStringArray("stats") ?: return@withContext emptyList()
            lines.mapNotNull { line ->
                val parts = line.split("|", limit = 4)
                if (parts.size < 4) return@mapNotNull null
                val uid = parts[0].toIntOrNull() ?: return@mapNotNull null
                val status = runCatching { HookStats.Status.valueOf(parts[2]) }.getOrNull()
                    ?: return@mapNotNull null
                Row(uid, parts[1], status, parts[3])
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
