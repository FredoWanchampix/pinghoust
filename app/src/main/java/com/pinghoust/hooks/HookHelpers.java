package com.pinghoust.hooks;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.libxposed.api.XposedInterface;

/**
 * Установка хуков через libxposed API 102.
 *
 * Одна hooker-реализация: если хук для текущего uid включён, подменяем
 * результат метода, иначе вызываем оригинал (chain.proceed()).
 */
public final class HookHelpers {

    /** Режим подмены результата. */
    public enum Mode {
        /** вернуть null (для void-методов и методов, бросающих исключения при ошибке) */
        RETURN_NULL,
        /** вернуть true */
        RETURN_TRUE,
        /** вернуть false */
        RETURN_FALSE,
        /** вернуть this */
        RETURN_THIS,
        /** вернуть готовый объект */
        RETURN_VALUE
    }

    private HookHelpers() {
    }

    /**
     * Ставит хук на все перегрузки метода с указанным именем.
     *
     * @param xposed интерфейс платформы
     * @param clazz  класс
     * @param method имя метода
     * @param mode   что вернуть при срабатывании
     * @param value  значение для Mode.RETURN_VALUE
     * @param hookId id хука из HookCatalog
     */
    public static void hookAll(XposedInterface xposed, Class<?> clazz, String method, Mode mode,
                               Object value, String hookId) {
        try {
            for (Method target : clazz.getDeclaredMethods()) {
                if (!target.getName().equals(method)) {
                    continue;
                }
                hookOne(xposed, clazz, target, mode, value, hookId);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Ставит хук на конкретную перегрузку. */
    public static void hook(XposedInterface xposed, Class<?> clazz, String method, Mode mode,
                            Object value, String hookId, Class<?>... params) {
        try {
            Method target = clazz.getDeclaredMethod(method, params);
            hookOne(xposed, clazz, target, mode, value, hookId);
        } catch (Throwable ignored) {
        }
    }

    private static void hookOne(XposedInterface xposed, Class<?> clazz, Method target,
                                Mode mode, Object value, String hookId) {
        try {
            target.setAccessible(true);
            xposed.hook(target).intercept(chain -> {
                if (HookUtil.shouldBypass(hookId)) {
                    HookUtil.log(hookId, clazz.getName() + "#" + target.getName());
                    return replace(mode, value, chain.getThisObject(), target.getReturnType());
                }
                return chain.proceed();
            });
        } catch (Throwable ignored) {
        }
    }

    /** Подбирает значение по режиму и типу возврата метода. */
    private static Object replace(Mode mode, Object value, Object thisObject, Class<?> returnType) {
        switch (mode) {
            case RETURN_TRUE:
                return returnType == boolean.class ? Boolean.TRUE : null;
            case RETURN_FALSE:
                return returnType == boolean.class ? Boolean.FALSE : null;
            case RETURN_THIS:
                return thisObject;
            case RETURN_VALUE:
                return value;
            case RETURN_NULL:
            default:
                if (returnType == boolean.class) {
                    return Boolean.TRUE;
                }
                if (returnType == int.class) {
                    return 0;
                }
                if (returnType == long.class) {
                    return 0L;
                }
                if (List.class.isAssignableFrom(returnType)) {
                    return new java.util.ArrayList<>();
                }
                if (Set.class.isAssignableFrom(returnType)) {
                    return new java.util.HashSet<>();
                }
                if (Map.class.isAssignableFrom(returnType)) {
                    return new java.util.HashMap<>();
                }
                return null;
        }
    }
}
