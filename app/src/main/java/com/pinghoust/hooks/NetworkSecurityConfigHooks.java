package com.pinghoust.hooks;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на конфигурацию безопасности сети:
 *  - NetworkSecurityConfig: чистка пин-наборов;
 *  - NetworkSecurityPolicy: разрешение cleartext и отключение CT.
 */
public final class NetworkSecurityConfigHooks {

    private NetworkSecurityConfigHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        try {
            Class<?> clazz = Class.forName("android.security.net.config.NetworkSecurityConfig", false, cl);
            for (java.lang.reflect.Method m : clazz.getDeclaredMethods()) {
                String name = m.getName();
                if (name.equals("getConfigForHostname") || name.equals("isCleartextTrafficPermitted")) {
                    m.setAccessible(true);
                    xposed.hook(m).intercept(chain -> {
                        Object result = chain.proceed();
                        if (HookUtil.shouldBypass("network_security_config") && result != null) {
                            HookUtil.log("network_security_config", "NetworkSecurityConfig#" + name);
                            clearPins(result);
                        }
                        return result;
                    });
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            Class<?> policy = Class.forName("android.security.NetworkSecurityPolicy", false, cl);
            for (java.lang.reflect.Method m : policy.getDeclaredMethods()) {
                String name = m.getName();
                if (name.equals("isCleartextTrafficPermitted")) {
                    m.setAccessible(true);
                    xposed.hook(m).intercept(chain -> {
                        if (HookUtil.shouldBypass("network_security_policy")) {
                            HookUtil.log("network_security_policy", "NetworkSecurityPolicy#isCleartextTrafficPermitted");
                            return true;
                        }
                        return chain.proceed();
                    });
                } else if (name.equals("isCertificateTransparencyVerificationRequired")) {
                    m.setAccessible(true);
                    xposed.hook(m).intercept(chain -> {
                        if (HookUtil.shouldBypass("network_security_policy")) {
                            return false;
                        }
                        return chain.proceed();
                    });
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Обнуляет наборы пинов у объекта конфигурации. Поля могут меняться между
     * версиями Android, поэтому перебираем все поля Map/Set и чистим их.
     */
    private static void clearPins(Object config) {
        try {
            for (java.lang.reflect.Field field : config.getClass().getDeclaredFields()) {
                field.setAccessible(true);
                Object value = field.get(config);
                if (value instanceof java.util.Collection) {
                    String fieldName = field.getName().toLowerCase(java.util.Locale.US);
                    if (fieldName.contains("pin")) {
                        ((java.util.Collection<?>) value).clear();
                    }
                } else if (value instanceof java.util.Map) {
                    String fieldName = field.getName().toLowerCase(java.util.Locale.US);
                    if (fieldName.contains("pin")) {
                        ((java.util.Map<?, ?>) value).clear();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
