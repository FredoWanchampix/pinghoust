package com.pinghoust

import android.util.Log
import com.pinghoust.hooks.ApacheHttpHooks
import com.pinghoust.hooks.CertificatePinnerHooks
import com.pinghoust.hooks.ConscryptHooks
import com.pinghoust.hooks.HostnameVerifierHooks
import com.pinghoust.hooks.NetworkSecurityConfigHooks
import com.pinghoust.hooks.OkHttpHooks
import com.pinghoust.hooks.SslContextHooks
import com.pinghoust.hooks.SslSocketHooks
import com.pinghoust.hooks.TrustManagerHooks
import com.pinghoust.hooks.WebViewHooks
import io.github.libxposed.api.XposedInterface

/**
 * Устанавливает все хуки в system_server. Каждый класс хуков сам решает,
 * какие методы существуют в этой версии Android (отсутствующие пропускаются).
 */
object HookInstaller {

    private const val TAG = "PinGhost"

    @Volatile
    private var installed = false

    @Synchronized
    @JvmStatic
    fun install(xposed: XposedInterface, classLoader: ClassLoader) {
        if (installed) return
        installed = true

        // Файл статистики в каталоге модуля: system_server пишет, интерфейс читает.
        try {
            val context = Class.forName("android.app.ActivityThread")
                .getMethod("currentActivityThread").invoke(null)
            val systemContext = Class.forName("android.app.ActivityThread")
                .getMethod("getSystemContext").invoke(context) as android.content.Context?
            val moduleContext = systemContext?.createPackageContext(
                "com.pinghoust", android.content.Context.CONTEXT_INCLUDE_CODE or
                    android.content.Context.CONTEXT_IGNORE_SECURITY,
            )
            com.pinghoust.hooks.HookStats.statsFile = java.io.File(moduleContext?.filesDir, "hook_stats.txt")
            android.util.Log.i(TAG, "stats file: " + com.pinghoust.hooks.HookStats.statsFile)
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "stats file unavailable: " + t.message)
        }

        TrustManagerHooks.install(xposed, classLoader)
        SslContextHooks.install(xposed, classLoader)
        SslSocketHooks.install(xposed, classLoader)
        HostnameVerifierHooks.install(xposed, classLoader)
        NetworkSecurityConfigHooks.install(xposed, classLoader)
        WebViewHooks.install(xposed, classLoader)
        ConscryptHooks.install(xposed, classLoader)
        OkHttpHooks.install(xposed, classLoader)
        ApacheHttpHooks.install(xposed, classLoader)
        CertificatePinnerHooks.install(xposed, classLoader)

        Log.i(TAG, "all hook groups processed")
    }
}
