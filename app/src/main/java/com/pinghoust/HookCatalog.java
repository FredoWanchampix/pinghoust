package com.pinghoust;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Каталог всех хуков модуля.
 *
 * id        - стабильный ключ, хранится в настройках (не менять!)
 * title     - короткое название для интерфейса
 * summary   - одна строка для списка
 * detail    - подробное объяснение для диалога "?"
 * category  - группа в интерфейсе
 */
public final class HookCatalog {

    public enum Category {
        TRUST("Проверка доверия"),
        CONTEXT("SSL-контекст и сокеты"),
        HOSTNAME("Проверка имени хоста"),
        CONFIG("Конфигурация безопасности сети"),
        WEBVIEW("WebView и HTTP-клиенты"),
        LIBRARIES("Библиотеки (OkHttp, Conscrypt, Apache, pinning)");

        public final String label;

        Category(String label) {
            this.label = label;
        }
    }

    public static final class Hook {
        public final String id;
        public final String title;
        public final String summary;
        public final String detail;
        public final Category category;

        Hook(String id, String title, String summary, String detail, Category category) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.detail = detail;
            this.category = category;
        }
    }

    private static final Map<String, Hook> HOOKS = new LinkedHashMap<>();

    private static void add(Hook hook) {
        HOOKS.put(hook.id, hook);
    }

    static {
        add(new Hook("trust_manager",
                "TrustManager",
                "Глушит checkServerTrusted/checkClientTrusted у всех TrustManager",
                "Перехватывает javax.net.ssl.X509TrustManager и X509ExtendedTrustManager, а также реализации из системы "
                        + "(TrustManagerImpl, RootTrustManager, Platform$TrustManagerImpl, NetworkSecurityTrustManager, "
                        + "PinTrustManager). Метод проверки цепочки просто завершается без исключения, поэтому серверный "
                        + "сертификат считается доверенным независимо от того, кто его выпустил. Это самый широкий хук: "
                        + "он закрывает и Java-проверку, и проверку через NetworkSecurityConfig, потому что все они в итоге "
                        + "вызывают TrustManager. Сертификат не подменяется, ничего не сравнивается.",
                Category.TRUST));

        add(new Hook("ssl_context",
                "SSLContext",
                "Заменяет TrustManager при init() и подменяет getDefault()",
                "Хукает javax.net.ssl.SSLContext.init(KeyManager[], TrustManager[], SecureRandom) и подставляет свой "
                        + "TrustManager, который доверяет всему. Дополнительно getDefault() возвращает готовый "
                        + "«доверяй всему» контекст, а setDefault() игнорируется. Полезно приложениям, которые сами "
                        + "создают SSL-контекст в обход системного.",
                Category.CONTEXT));

        add(new Hook("ssl_socket",
                "SSLSocket",
                "Перехватывает начало рукопожатия",
                "Хукает javax.net.ssl.SSLSocket.startHandshake(), чтобы снять проверку на уровне сокета, "
                        + "если она выполняется до TrustManager (например, в некоторых нативных реализациях).",
                Category.CONTEXT));

        add(new Hook("hostname_verifier",
                "HostnameVerifier",
                "Всегда подтверждает имя хоста",
                "Хукает javax.net.ssl.HostnameVerifier.verify и системные реализации "
                        + "(ConscryptHostnameVerifier, OkHostnameVerifier, RealHostnameVerifier и подобные), "
                        + "а также HttpsURLConnection.setDefaultHostnameVerifier/setHostnameVerifier: "
                        + "любое имя хоста считается совпадающим. Отключает отдельный класс ошибок "
                        + "«сертификат не для этого домена».",
                Category.HOSTNAME));

        add(new Hook("network_security_config",
                "NetworkSecurityConfig",
                "Очищает пины и доверенные якоря в конфиге",
                "Хукает android.security.net.config.NetworkSecurityConfig: getConfigForHostname, "
                        + "isCleartextTrafficPermitted, а также поле mPins. Приложение получает конфиг без "
                        + "pinning-наборов и без ограничений на доверенные сертификаты. Это отключение на уровне "
                        + "данных: в сам процесс приложения ничего не внедряется, он просто получает от system_server "
                        + "пустой конфиг.",
                Category.CONFIG));

        add(new Hook("network_security_policy",
                "NetworkSecurityPolicy",
                "Разрешает cleartext и отключает строгие флаги",
                "Хукает android.security.NetworkSecurityPolicy.isCleartextTrafficPermitted() и "
                        + "isCertificateTransparencyVerificationRequired(): разрешает незашифрованный трафик и "
                        + "отключает обязательную проверку Certificate Transparency.",
                Category.CONFIG));

        add(new Hook("webview",
                "WebView",
                "Подтверждает SSL-ошибки в WebView",
                "Хукает WebViewClient.onReceivedSslError/onReceivedError: при SSL-ошибке вызывается "
                        + "SslErrorHandler.proceed(), то есть страница открывается несмотря на недоверенный "
                        + "сертификат. Затрагивает WebView внутри system_server.",
                Category.WEBVIEW));

        add(new Hook("conscrypt",
                "Conscrypt",
                "Глушит нативные проверки цепочки Conscrypt",
                "Хукает com.android.org.conscrypt.OpenSSLSocketImpl/ConscryptFileDescriptorSocket/"
                        + "NativeCrypto.SSL_verify_cert_chain и TrustManagerImpl.checkTrustedRecursive/"
                        + "checkTrusted/getTrustedChainForCertificate. Это более низкий слой, чем Java TrustManager, "
                        + "и закрывает приложения, которые обращаются к Conscrypt напрямую.",
                Category.LIBRARIES));

        add(new Hook("okhttp",
                "OkHttp",
                "Отключает CertificatePinner и проверку хоста OkHttp",
                "Хукает okhttp3.CertificatePinner.check (все перегрузки), okhttp3.internal.tls."
                        + "CertificateChainCleaner.clean, OkHostnameVerifier.verify, а также "
                        + "OkHttpClient.Builder.certificatePinner/sslSocketFactory/hostnameVerifier. "
                        + "Покрывает OkHttp 2, 3 и 4.",
                Category.LIBRARIES));

        add(new Hook("apache_http",
                "Apache HttpClient",
                "Отключает проверку в Apache HTTP-стеке",
                "Хукает org.apache.http.conn.ssl.SSLSocketFactory.createSocket, "
                        + "org.apache.http.conn.ssl.AbstractVerifier.verify и legacy-реализацию "
                        + "ch.boye.httpclientandroidlib.",
                Category.LIBRARIES));

        add(new Hook("certificate_pinner",
                "Certificate Pinning (общее)",
                "Глушит все известные реализации pinning",
                "Хукает CertificatePinner, CertPinManager.isChainValid/checkChainPinning, "
                        + "TrustKit (PinningTrustManager, OkHostnameVerifier, TrustKitImpl), "
                        + "appcelerator PinningTrustManager, Appmattus Certificate Transparency "
                        + "и com.worklight WLClient.pinTrustedCertificatePublicKey. Все реализации "
                        + "pinning-проверки, которые я нашёл в разобранных приложениях, проходят "
                        + "и возвращают «валидно» или null.",
                Category.LIBRARIES));
    }

    private HookCatalog() {
    }

    public static List<Hook> all() {
        return List.copyOf(HOOKS.values());
    }

    public static Hook get(String id) {
        return HOOKS.get(id);
    }

    public static String[] allIds() {
        return HOOKS.keySet().toArray(new String[0]);
    }
}
