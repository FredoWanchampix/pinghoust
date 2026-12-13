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

        // Сообщаем интерфейсу, что модуль действительно загружен в system_server.
        publishState()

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
        callProvider("PUT_HOOK_STATS") { bundle -> bundle.putStringArray("stats", lines) }
    }

    /** Сообщает провайдеру версию и pid загруженного модуля. */
    private fun publishState() {
        val version = try {
            val info = systemContext()?.packageManager
                ?.getPackageInfo("com.pinghoust", 0)
            info?.versionName ?: "?"
        } catch (t: Throwable) {
            "?"
        }
        val state = "$version|${android.os.Process.myPid()}|${System.currentTimeMillis()}"
        callProvider("PUT_MODULE_STATE") { bundle -> bundle.putString("state", state) }
    }

    private fun systemContext(): android.content.Context? = try {
        val activityThreadClass = Class.forName("android.app.ActivityThread")
        val thread = activityThreadClass.getMethod("currentActivityThread").invoke(null) ?: return null
        activityThreadClass.getMethod("getSystemContext").invoke(thread) as android.content.Context?
    } catch (t: Throwable) {
        null
    }

    /** Вызов метода провайдера модуля из system_server. */
    private fun callProvider(method: String, fill: (android.os.Bundle) -> Unit) {
        try {
            val context = systemContext() ?: return
            val bundle = android.os.Bundle()
            fill(bundle)
            context.contentResolver.call(
                android.net.Uri.parse("content://com.pinghoust.config"), method, null, bundle,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "$method failed: " + t.message)
        }
    }
}
