package com.pinghoust.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.pinghoust.ConfigStore
import com.pinghoust.HookCatalog

/** Приложение, которое можно добавить в цели. */
data class AppEntry(
    val label: String,
    val packageName: String,
    val uid: Int,
    val system: Boolean,
)

/** Состояние цели: какие хуки включены. */
data class TargetState(
    val uid: Int,
    val packageName: String,
    val label: String,
    val enabledHooks: Set<String>,
)

/** Хранилище и логика работы с целями из интерфейса. */
object TargetsRepository {

    fun listInstalledApps(context: Context, includeSystem: Boolean): List<AppEntry> {
        val pm = context.packageManager
        val result = ArrayList<AppEntry>()
        for (info in pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            val system = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (system && !includeSystem) continue
            result.add(
                AppEntry(
                    label = pm.getApplicationLabel(info).toString(),
                    packageName = info.packageName,
                    uid = info.uid,
                    system = system,
                )
            )
        }
        return result.sortedWith(compareBy({ it.system }, { it.label.lowercase() }))
    }

    fun readTargets(context: Context): List<TargetState> {
        val entries = ConfigStore.readEntries(context)
        val pm = context.packageManager
        val byUid = LinkedHashMap<Int, MutableSet<String>>()
        for (entry in entries) {
            val uid = ConfigStore.entryUid(entry)
            if (uid < 0 || !ConfigStore.entryEnabled(entry)) continue
            byUid.getOrPut(uid) { LinkedHashSet() }.add(ConfigStore.entryHook(entry))
        }
        val result = ArrayList<TargetState>()
        for ((uid, hooks) in byUid) {
            val packages = pm.getPackagesForUid(uid)
            val packageName = packages?.firstOrNull() ?: "uid $uid"
            val label = try {
                if (packages != null) pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
                else packageName
            } catch (_: PackageManager.NameNotFoundException) {
                packageName
            }
            result.add(TargetState(uid, packageName, label, hooks))
        }
        return result.sortedBy { it.label.lowercase() }
    }

    fun saveTarget(context: Context, uid: Int, enabledHooks: Set<String>) {
        val entries = ConfigStore.readEntries(context).toMutableSet()
        entries.removeAll { ConfigStore.entryUid(it) == uid }
        for (hook in HookCatalog.allIds()) {
            entries.add(ConfigStore.entry(uid, hook, hook in enabledHooks))
        }
        ConfigStore.writeEntries(context, entries)
    }

    fun removeTarget(context: Context, uid: Int) {
        val entries = ConfigStore.readEntries(context).toMutableSet()
        entries.removeAll { ConfigStore.entryUid(it) == uid }
        ConfigStore.writeEntries(context, entries)
    }

    /** Останавливает приложение и запускает его заново через root. */
    fun restartApp(packageName: String) {
        try {
            Runtime.getRuntime().exec(arrayOf("su", "-c", "am force-stop $packageName")).waitFor()
            Runtime.getRuntime().exec(arrayOf("su", "-c", "monkey -p $packageName 1")).waitFor()
        } catch (_: Throwable) {
            // нет root или приложение не запускается - молча игнорируем
        }
    }
}
