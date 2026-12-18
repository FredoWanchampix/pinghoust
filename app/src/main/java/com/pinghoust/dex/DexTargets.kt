package com.pinghoust.dex

import android.util.Log
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.enums.StringMatchType
import org.luckypray.dexkit.query.matchers.MethodMatcher
import org.luckypray.dexkit.result.MethodData

/**
 * Поиск целей в dex приложения по ПРИЗНАКАМ, а не по именам: имена классов
 * и методов обфусцируются и меняются в каждой версии, а строки, сигнатуры,
 * вызовы и модификаторы остаются.
 *
 * Возвращаются MethodData: из них получается реальный java.lang.reflect.Method
 * через getMethodInstance(classLoader).
 */
object DexTargets {

    private const val TAG = "PinGhost"

    /** Метод, который проверяет цепочку сертификатов. */
    class Target(val method: MethodData, val where: String) {
        fun key(): String = method.className + "#" + method.name + "/" + method.paramCount
        override fun toString(): String = key() + " (" + where + ")"
    }

    /** Строки, которые встречаются в коде проверки доверия сертификатам. */
    private val TRUST_STRINGS = listOf(
        "X509TrustManager", "TrustManagerImpl", "checkServerTrusted",
        "verifyCertificateChain", "AndroidCAStore",
    )

    /**
     * Методы, принимающие цепочку сертификатов и строку authType:
     * это checkServerTrusted/checkClientTrusted в любой реализации,
     * включая обфусцированную.
     */
    fun findTrustChecks(apkPath: String): List<Target> = query(apkPath, "trust") { bridge ->
        val methods = bridge.findMethod(
            FindMethod.create().matcher(
                MethodMatcher.create()
                    .paramTypes("java.security.cert.X509Certificate[]", "java.lang.String")
                    .usingStrings(TRUST_STRINGS, StringMatchType.Contains)
            )
        )
        methods.map { Target(it, "trust") }
    }

    /**
     * Методы, вызывающие проверку цепочки (verifyCertificateChain и подобные).
     */
    fun findChainVerifiers(apkPath: String): List<Target> = query(apkPath, "chain") { bridge ->
        val methods = bridge.findMethod(
            FindMethod.create().matcher(
                MethodMatcher.create()
                    .addInvoke {
                        name("verifyCertificateChain")
                    }
            )
        )
        methods.map { Target(it, "chain") }
    }

    private fun query(apkPath: String, label: String, block: (DexKitBridge) -> List<Target>): List<Target> {
        val result = DexKitSession.use(apkPath, block)
        Log.i(TAG, "dex targets [$label]: " + (result?.size ?: -1))
        return result ?: emptyList()
    }
}
