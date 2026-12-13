package com.pinghoust.data

import android.content.Context
import android.net.Uri
import android.os.Bundle
import com.pinghoust.hooks.HookStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Чтение статистики хуков.
 *
 * Основной источник - файл в каталоге модуля, куда HookStats дописывает строки
 * из system_server. Logcat обычному приложению на Android 11+ недоступен,
 * поэтому он используется только как запасной вариант (при наличии доступа).
 */
object HookStatsReader {

    private const val AUTHORITY = "com.pinghoust.config"
    private const val METHOD_GET_HOOK_STATS = "GET_HOOK_STATS"
    private const val FILE_NAME = "hook_stats.txt"

    data class Row(
        val uid: Int,
        val hookId: String,
        val status: HookStats.Status,
        val detail: String,
    )

    /** Сводка по исходам. */
    data class Summary(val applied: Int = 0, val neutral: Int = 0, val errors: Int = 0)

    fun summarize(rows: List<Row>): Summary = Summary(
        applied = rows.count { it.status.severity == HookStats.Severity.SUCCESS },
        neutral = rows.count { it.status.severity == HookStats.Severity.NEUTRAL },
        errors = rows.count { it.status.severity == HookStats.Severity.ERROR },
    )

    suspend fun read(context: Context): List<Row> = withContext(Dispatchers.IO) {
        val rows = LinkedHashMap<String, Row>()
        for (r in readFromFile(context)) rows[r.uid.toString() + ":" + r.hookId] = r
        for (r in readFromProvider(context)) rows[r.uid.toString() + ":" + r.hookId] = r
        for (r in readFromLogcat()) rows[r.uid.toString() + ":" + r.hookId] = r
        rows.values.sortedWith(compareBy({ it.status.severity.ordinal }, { it.uid }, { it.hookId }))
    }

    /** Файл, который пишет system_server: последняя запись по каждому uid:hookId. */
    private fun readFromFile(context: Context): List<Row> {
        return try {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) return emptyList()
            val last = LinkedHashMap<String, Row>()
            file.forEachLine { line ->
                val row = parseLine(line) ?: return@forEachLine
                last[row.uid.toString() + ":" + row.hookId] = row
            }
            last.values.toList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun readFromProvider(context: Context): List<Row> {
        return try {
            val bundle: Bundle = context.contentResolver.call(
                Uri.parse("content://$AUTHORITY"), METHOD_GET_HOOK_STATS, null, null,
            ) ?: return emptyList()
            val lines = bundle.getStringArray("stats") ?: return emptyList()
            lines.mapNotNull(::parseLine)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun readFromLogcat(): List<Row> {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-s", "PinGhost:I"))
            val text = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            text.lineSequence().mapNotNull { line ->
                val body = line.substringAfter("PinGhost", "").trim().removePrefix(":").trim()
                if (!body.startsWith("STATS ")) return@mapNotNull null
                parseStats(body.removePrefix("STATS "))
            }.toList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /** "uid=10306 hook=trust_manager status=APPLIED детали" */
    private fun parseStats(body: String): Row? {
        val tokens = body.split(" ")
        val uid = tokens.firstOrNull { it.startsWith("uid=") }?.removePrefix("uid=")?.toIntOrNull() ?: return null
        val hook = tokens.firstOrNull { it.startsWith("hook=") }?.removePrefix("hook=") ?: return null
        val status = tokens.firstOrNull { it.startsWith("status=") }?.removePrefix("status=")
            ?.let { runCatching { HookStats.Status.valueOf(it) }.getOrNull() } ?: return null
        val detail = tokens.dropWhile { !it.startsWith("status=") }.drop(1).joinToString(" ")
        return Row(uid, hook, status, detail)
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
