package com.pinghoust.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.pinghoust.HookCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Приложение, которое можно добавить в цели. */
data class AppEntry(
    val label: String,
    val packageName: String,
    val uid: Int,
    val system: Boolean,
    val icon: android.graphics.drawable.Drawable?,
)

/** Состояние цели: какие хуки включены. */
data class TargetState(
    val uid: Int,
    val packageName: String,
    val label: String,
    val enabledHooks: Set<String>,
)

/** Доступ к системе: список установленных приложений и перезапуск цели. */
object TargetsRepository {

    /**
     * Список установленных приложений.
     *
     * includeSystem = false -> все приложения;
     * includeSystem = true  -> только системные.
     *
     * Системным считается приложение с FLAG_SYSTEM ИЛИ FLAG_UPDATED_SYSTEM_APP
     * (обновлённые системные приложения, типичные на MIUI/One UI).
     */
    suspend fun listInstalledApps(context: Context, includeSystem: Boolean): List<AppEntry> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val result = ArrayList<AppEntry>()
            for (info in pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                val system = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                if (includeSystem && !system) continue
                result.add(
                    AppEntry(
                        label = pm.getApplicationLabel(info).toString(),
                        packageName = info.packageName,
                        uid = info.uid,
                        system = system,
                        icon = runCatching { info.loadIcon(pm) }.getOrNull(),
                    )
                )
            }
            result.sortedWith(compareBy({ it.system }, { it.label.lowercase() }))
        }

    suspend fun restartApp(packageName: String) = withContext(Dispatchers.IO) {
        try {
            Runtime.getRuntime().exec(arrayOf("su", "-c", "am force-stop $packageName")).waitFor()
            Runtime.getRuntime().exec(arrayOf("su", "-c", "monkey -p $packageName 1")).waitFor()
        } catch (_: Throwable) {
            // нет root или приложение не запускается
        }
    }

    /**
     * Останавливает процессы перечисленных приложений через root.
     *
     * @return true, если root доступен и все команды отработали успешно;
     *         false, если root не выдан (тогда приложения нужно остановить вручную).
     */
    suspend fun forceStopAll(packageNames: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (packageNames.isEmpty()) return@withContext true
        var allOk = true
        // одна команда su на все пакеты: быстрее и меньше запросов разрешения
        val command = packageNames.joinToString("; ") { "am force-stop $it" }
        try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            val exit = process.waitFor()
            allOk = exit == 0
        } catch (_: Throwable) {
            allOk = false
        }
        allOk
    }

    fun allHookIds(): List<String> = HookCatalog.allIds().toList()
}
