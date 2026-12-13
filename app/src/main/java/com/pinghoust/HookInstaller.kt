package com.pinghoust

import android.util.Log
import com.pinghoust.hooks.ApacheHttpHooks
import com.pinghoust.hooks.CertificatePinnerHooks
import com.pinghoust.hooks.ConscryptHooks
import com.pinghoust.hooks.HookStats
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

    /** Сбрасывает флаг после hot reload, чтобы хуки установились заново. */
    @JvmStatic
    fun reset() {
        installed = false
    }

    @Synchronized
    @JvmStatic
    fun install(xposed: XposedInterface, classLoader: ClassLoader) {
        if (installed) return
        installed = true

        // HookStats публикует записи через провайдер модуля: system_server
        // обращается к нему по Binder, без доступа к каталогу приложения.
        HookStats.publisher = { lines -> publishStats(lines) }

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

    /** Отправляет строки статистики провайдеру модуля. */
    private fun publishStats(lines: Array<String>) {
        try {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            val thread = activityThreadClass.getMethod("currentActivityThread").invoke(null) ?: return
            val systemContext = activityThreadClass.getMethod("getSystemContext").invoke(thread)
                as android.content.Context? ?: return
            val bundle = android.os.Bundle()
            bundle.putStringArray("stats", lines)
            systemContext.contentResolver.call(
                android.net.Uri.parse("content://com.pinghoust.config"),
                "PUT_HOOK_STATS", null, bundle,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "stats publish failed: " + t.message)
        }
    }
}
