package com.pinghoust

import android.util.Log
import com.pinghoust.dex.DexKitSession
import com.pinghoust.dex.DexTargets
import com.pinghoust.hooks.ApacheHttpHooks
import com.pinghoust.hooks.CertificatePinnerHooks
import com.pinghoust.hooks.ConscryptHooks
import com.pinghoust.hooks.HookStats
import com.pinghoust.hooks.HostnameVerifierHooks
import com.pinghoust.hooks.MixiumHooks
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
 *
 * Возвращаемые дескрипторы установленных хуков хранятся здесь: при hot reload
 * LSPosed просит снять старые хуки, иначе они остаются в системе дважды.
 */
object HookInstaller {

    private const val TAG = "PinGhost"
    private const val PROVIDER = "content://com.pinghoust.config"

    @Volatile
    private var installed = false

    private val handles = java.util.Collections.synchronizedList(ArrayList<Any>())

    /** Снимает все ранее установленные хуки (перед hot reload). */
    @Synchronized
    @JvmStatic
    fun unhookAll() {
        for (handle in handles) {
            try {
                val unhook = handle.javaClass.getMethod("unhook")
                unhook.invoke(handle)
            } catch (ignored: Throwable) {
            }
        }
        handles.clear()
        DexKitSession.close()
        DexTargets.clear()
        installed = false
    }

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
        Log.i(TAG, "install start, pid=" + android.os.Process.myPid())

        HookStats.publisher = { lines -> publishStats(lines) }
        publishState()

        // Каждая группа возвращает дескрипторы установленных хуков:
        // их снимают при hot reload. OkHttp и Apache - исключение: их классы
        // приходят из APK приложений, в dex system_server их нет.
        add(TrustManagerHooks.install(xposed, classLoader))
        add(SslContextHooks.install(xposed, classLoader))
        add(SslSocketHooks.install(xposed, classLoader))
        add(HostnameVerifierHooks.install(xposed, classLoader))
        add(MixiumHooks.install(xposed, classLoader))
        add(NetworkSecurityConfigHooks.install(xposed, classLoader))
        add(WebViewHooks.install(xposed, classLoader))
        add(ConscryptHooks.install(xposed, classLoader))
        OkHttpHooks.install(xposed, classLoader)
        ApacheHttpHooks.install(xposed, classLoader)
        add(CertificatePinnerHooks.install(xposed, classLoader))

        Log.i(TAG, "all hook groups processed, handles=" + handles.size)
    }

    private fun add(newHandles: List<Any>) {
        handles.addAll(newHandles)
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
