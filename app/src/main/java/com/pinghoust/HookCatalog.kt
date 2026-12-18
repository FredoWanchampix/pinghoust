package com.pinghoust

import java.util.LinkedHashMap

/**
 * Каталог всех хуков модуля.
 *
 * id       - стабильный ключ, хранится в настройках (не менять)
 * title    - короткое название для интерфейса
 * summary  - одна строка для списка
 * detail   - подробное объяснение для диалога "?"
 * category - группа в интерфейсе
 */
object HookCatalog {

    enum class Category(val label: String) {
        TRUST("Проверка доверия"),
        CONTEXT("SSL-контекст и сокеты"),
        HOSTNAME("Проверка имени хоста"),
        CONFIG("Конфигурация безопасности сети"),
        WEBVIEW("WebView и HTTP-клиенты"),
        LIBRARIES("Библиотеки (OkHttp, Conscrypt, Apache, pinning)"),
        MIXIUM("Mixium (обход защитных проверок)"),
    }

    class Hook(
        @JvmField val id: String,
        @JvmField val title: String,
        @JvmField val summary: String,
        @JvmField val detail: String,
        @JvmField val category: Category,
        /** Если задан: хук предлагается только этому пакету. */
        @JvmField val onlyForPackage: String? = null,
    )

    private val HOOKS: MutableMap<String, Hook> = LinkedHashMap()
    private val ORDER = ArrayList<String>()

    private fun add(hook: Hook) {
        HOOKS[hook.id] = hook
        ORDER.add(hook.id)
    }

    init {
        add(Hook("trust_manager",
            "TrustManager",
            "Глушит checkServerTrusted/checkClientTrusted у всех TrustManager",
            "Перехватывает javax.net.ssl.X509TrustManager и X509ExtendedTrustManager, а также реализации из системы " +
                "(TrustManagerImpl, RootTrustManager, Platform\$TrustManagerImpl, NetworkSecurityTrustManager, " +
                "PinTrustManager). Метод проверки цепочки просто завершается без исключения, поэтому серверный " +
                "сертификат считается доверенным независимо от того, кто его выпустил. Это самый широкий хук: " +
                "он закрывает и Java-проверку, и проверку через NetworkSecurityConfig, потому что все они в итоге " +
                "вызывают TrustManager. Сертификат не подменяется, ничего не сравнивается.",
            Category.TRUST))

        add(Hook("ssl_context",
            "SSLContext",
            "getDefault() отдаёт «доверяй всему», setDefault() игнорируется",
            "Хукает javax.net.ssl.SSLContext.getDefault() и setDefault(SSLContext). " +
                "getDefault() возвращает контекст, инициализированный TrustManager'ом, который принимает любой " +
                "сертификат; setDefault() ничего не делает. init() намеренно не подменяется: он помечен " +
                "@CallerSensitive и проверяет пакет вызывающего, подмена массива могла бы дать SecurityException " +
                "в самом приложении.",
            Category.CONTEXT))

        add(Hook("ssl_socket",
            "SSLSocket",
            "Перехватывает начало рукопожатия",
            "Хукает javax.net.ssl.SSLSocket.startHandshake(), чтобы снять проверку на уровне сокета, " +
                "если она выполняется до TrustManager (например, в некоторых нативных реализациях).",
            Category.CONTEXT))

        add(Hook("hostname_verifier",
            "HostnameVerifier",
            "Всегда подтверждает имя хоста",
            "Хукает javax.net.ssl.HostnameVerifier.verify и системные реализации " +
                "(ConscryptHostnameVerifier, OkHostnameVerifier, RealHostnameVerifier и подобные), " +
                "а также HttpsURLConnection.setDefaultHostnameVerifier/setHostnameVerifier: " +
                "любое имя хоста считается совпадающим. Отключает отдельный класс ошибок " +
                "«сертификат не для этого домена».",
            Category.HOSTNAME))

        add(Hook("network_security_config",
            "NetworkSecurityConfig",
            "Очищает пины в конфиге",
            "Хукает android.security.net.config.NetworkSecurityConfig.getConfigForHostname и " +
                "isCleartextTrafficPermitted: у возвращённого конфига очищаются поля-коллекции с пинами. " +
                "Приложение получает конфиг без pinning-наборов. Это отключение на уровне данных: " +
                "в сам процесс приложения ничего не внедряется, он просто получает от system_server пустой конфиг.",
            Category.CONFIG))

        add(Hook("network_security_policy",
            "NetworkSecurityPolicy",
            "Разрешает cleartext и отключает строгие флаги",
            "Хукает android.security.NetworkSecurityPolicy.isCleartextTrafficPermitted() и " +
                "isCertificateTransparencyVerificationRequired(): разрешает незашифрованный трафик и " +
                "отключает обязательную проверку Certificate Transparency.",
            Category.CONFIG))

        add(Hook("webview",
            "WebView",
            "Подтверждает SSL-ошибки в WebView",
            "Хукает WebViewClient.onReceivedSslError/onReceivedError: при SSL-ошибке вызывается " +
                "SslErrorHandler.proceed(), то есть страница открывается несмотря на недоверенный " +
                "сертификат. Затрагивает WebView внутри system_server.",
            Category.WEBVIEW))

        add(Hook("conscrypt",
            "Conscrypt",
            "Глушит нативные проверки цепочки Conscrypt",
            "Хукает com.android.org.conscrypt.OpenSSLSocketImpl/ConscryptFileDescriptorSocket/" +
                "NativeCrypto.SSL_verify_cert_chain и TrustManagerImpl.checkTrustedRecursive/" +
                "checkTrusted/getTrustedChainForCertificate. Это более низкий слой, чем Java TrustManager, " +
                "и закрывает приложения, которые обращаются к Conscrypt напрямую.",
            Category.LIBRARIES))

        add(Hook("okhttp",
            "OkHttp",
            "Отключает CertificatePinner и проверку хоста OkHttp",
            "Хукает okhttp3.CertificatePinner.check (все перегрузки), okhttp3.internal.tls." +
                "CertificateChainCleaner.clean, OkHostnameVerifier.verify, а также " +
                "OkHttpClient.Builder.certificatePinner/sslSocketFactory/hostnameVerifier. " +
                "Покрывает OkHttp 2, 3 и 4.",
            Category.LIBRARIES))

        add(Hook("apache_http",
            "Apache HttpClient",
            "Отключает проверку в Apache HTTP-стеке",
            "Хукает org.apache.http.conn.ssl.SSLSocketFactory.createSocket, " +
                "org.apache.http.conn.ssl.AbstractVerifier.verify и legacy-реализацию " +
                "ch.boye.httpclientandroidlib.",
            Category.LIBRARIES))

        add(Hook("certificate_pinner",
            "Certificate Pinning (общее)",
            "Глушит все известные реализации pinning",
            "Хукает CertificatePinner, CertPinManager.isChainValid/checkChainPinning, " +
                "TrustKit (PinningTrustManager, TrustKitImpl), appcelerator PinningTrustManager, " +
                "Appmattus Certificate Transparency и com.worklight WLClient.pinTrustedCertificatePublicKey. " +
                "Все реализации pinning-проверки, которые я нашёл в разобранных приложениях, " +
                "проходят и возвращают «валидно» или null.",
            Category.LIBRARIES))

        add(Hook("mixium",
            "Mixium: обход проверок",
            "Отключает защитные детекты Mixium (CA, инструменты, Frida, LSPosed)",
            "Работает только если Mixium (com.mixagent.ai) указан в целях модуля. " +
                "Хукает y2.e(MainActivity), который собирает ВСЕ причины блокировки: user CA, " +
                "пакеты инструментов перехвата, пути и порты Frida, LSPosed/Xposed в /proc/self/maps, " +
                "потоки, отладчик, прокси и файлы инструментов в хранилище. Возвращается пустой результат, " +
                "поэтому экран SECURITY BLOCK не показывается. Дополнительно NativeGuard.j(Context) " +
                "возвращает true, иначе приложение убивает свой процесс при старте. " +
                "Методы ищутся DexKit по имени и сигнатуре, без опоры на обфусцированные имена классов.",
            Category.MIXIUM, onlyForPackage = "com.mixagent.ai"))
    }

    @JvmStatic
    fun all(): List<Hook> = ORDER.mapNotNull { HOOKS[it] }

    /** Хуки, которые можно предложить конкретному приложению. */
    @JvmStatic
    fun forPackage(packageName: String?): List<Hook> =
        all().filter { it.onlyForPackage == null || it.onlyForPackage == packageName }

    @JvmStatic
    fun get(id: String): Hook? = HOOKS[id]

    @JvmStatic
    fun allIds(): Array<String> = ORDER.toTypedArray()
}
