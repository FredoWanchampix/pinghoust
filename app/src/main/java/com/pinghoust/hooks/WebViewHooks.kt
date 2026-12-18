package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хуки на WebView: SSL-ошибку пропускаем, вызвав proceed() у обработчика.
 *
 * Метод onReceivedSslError находится DexKit по сигнатуре
 * (WebView, SslErrorHandler, SslError): сам класс WebViewClient лежит
 * во фреймворке, а его имя не обфусцируется, поэтому отбор по сигнатуре
 * остаётся устойчивым и без привязки к имени класса.
 */
object WebViewHooks {

    private const val HOOK_ID = "webview"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return handles
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID,
            paramTypes = listOf("android.webkit.WebView", "android.webkit.SslErrorHandler", "android.net.http.SslError"),
            names = listOf("onReceivedSslError"),
        )) {
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                HookStats.record(HookStats.GLOBAL_UID, HOOK_ID, target.key(), HookStats.Status.CLASS_NOT_FOUND, t.message ?: "")
                continue
            }
            val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_NULL, HOOK_ID)
            if (handle != null) handles.add(handle)
        }
        return handles
    }
}
