package com.pinghoust

import android.util.Log
import com.pinghoust.hooks.ApacheHttpHooks
import com.pinghoust.hooks.CertificatePinnerHooks
import com.pinghoust.hooks.ConscryptHooks
import com.pinghoust.hooks.CronetHooks
import com.pinghoust.hooks.HookStats
import com.pinghoust.hooks.HookUtil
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
    private const val PROVIDER = "content://com.pinghoust.config"

    @Volatile
    private var installed = false

    @Volatile
    private var installedInApp = false

    /** Сбрасывает флаг после hot reload, чтобы хуки установились заново. */
    @JvmStatic
    fun reset() {
        installed = false
        installedInApp = false
    }

    /**
     * Установка хуков в процессе целевого приложения (не system_server).
     *
     * Здесь Binder.getCallingUid() не работает как фильтр «приложение», поэтому
     * хуки ставятся для всех вызовов внутри этого процесса: раз LSPosed загрузил
     * модуль в приложение, скрывать нужно всё, что оно проверяет.
     */
    @Synchronized
    @JvmStatic
    fun installInApp(xposed: XposedInterface, classLoader: ClassLoader) {
        if (installedInApp) return
        installedInApp = true
        Log.i(TAG, "installInApp start, pid=" + android.os.Process.myPid())
        HookUtil.localProcess = true

        TrustManagerHooks.install(xposed, classLoader)
        SslContextHooks.install(xposed, classLoader)
        SslSocketHooks.install(xposed, classLoader)
        HostnameVerifierHooks.install(xposed, classLoader)
        NetworkSecurityConfigHooks.install(xposed, classLoader)
        WebViewHooks.install(xposed, classLoader)
        ConscryptHooks.install(xposed, classLoader)
        ApacheHttpHooks.install(xposed, classLoader)

        // Cronet: проверка сертификатов в этом приложении идёт через X509Util.
        CronetHooks.install(xposed, classLoader)

        Log.i(TAG, "installInApp done")
    }

    @Synchronized
    @JvmStatic
    fun install(xposed: XposedInterface, classLoader: ClassLoader) {
        if (installed) return
        installed = true
        Log.i(TAG, "install start, pid=" + android.os.Process.myPid())

        HookStats.publisher = { lines -> publishStats(lines) }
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

    private fun publishStats(lines: Array<String>) {
        callProvider("PUT_HOOK_STATS") { bundle -> bundle.putStringArray("stats", lines) }
    }

    /** Сообщает провайдеру версию и pid загруженного модуля. */
    private fun publishState() {
        val version = try {
            systemContext()?.packageManager?.getPackageInfo("com.pinghoust", 0)?.versionName ?: "?"
        } catch (t: Throwable) {
            "?"
        }
        val state = "$version|${android.os.Process.myPid()}|${System.currentTimeMillis()}"
        callProvider("PUT_MODULE_STATE") { bundle -> bundle.putString("state", state) }
    }

    private fun systemContext(): android.content.Context? = try {
        val activityThreadClass = Class.forName("android.app.ActivityThread")
        val thread = activityThreadClass.getMethod("currentActivityThread").invoke(null)
        if (thread == null) null
        else activityThreadClass.getMethod("getSystemContext").invoke(thread) as android.content.Context?
    } catch (t: Throwable) {
        Log.w(TAG, "systemContext failed: " + t.message)
        null
    }

    /** Вызов метода провайдера модуля из system_server с диагностикой. */
    private fun callProvider(method: String, fill: (android.os.Bundle) -> Unit) {
        try {
            val context = systemContext()
            if (context == null) {
                Log.w(TAG, "$method: no system context")
                return
            }
            val bundle = android.os.Bundle()
            fill(bundle)
            val result = context.contentResolver.call(
                android.net.Uri.parse(PROVIDER), method, null, bundle,
            )
            Log.i(TAG, "$method -> sent, reply=" + result)
        } catch (t: Throwable) {
            Log.w(TAG, "$method failed: " + t.javaClass.simpleName + ": " + t.message)
        }
    }
}
