package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/**
 * Хуки на низкоуровневые проверки Conscrypt.
 *
 * Внутренние методы проверки цепочки Conscrypt (verifyCertificateChain,
 * checkTrustedRecursive) не разложены в dex фреймворка, их поиск по dex
 * ничего не даёт. Проверку закрывает уже найденный
 * TrustManagerImpl#checkServerTrusted (см. TrustManagerHooks), поэтому
 * отдельные хуки здесь не нужны.
 */
object ConscryptHooks {

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        return emptyList()
    }
}
