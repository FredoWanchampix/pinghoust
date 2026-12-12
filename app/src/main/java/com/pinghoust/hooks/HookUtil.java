package com.pinghoust.hooks;

import android.os.Binder;
import android.util.Log;

import com.pinghoust.HookCatalog;

import java.util.Set;

/**
 * Общие помощники для всех классов хуков.
 *
 * Ключевая идея: хук ставится БЕЗУСЛОВНО, а решение «вмешиваться или нет»
 * принимается при каждом вызове метода по Binder.getCallingUid():
 *  - uid вызывающего приложения есть в конфиге;
 *  - для этого uid включён конкретный хук.
 *
 * Если Binder.getCallingUid() вернул системный uid (system_server сам вызывает
 * метод), используется uid, сохранённый в thread-local контексте вызова
 * (см. pushCaller/popCaller), иначе фильтрация задела бы саму систему.
 */
public final class HookUtil {

    private static final String TAG = "PinGhost";

    /** Uid system_server и root. */
    public static final int SYSTEM_UID = 1000;

    /** Uid, чей вызов сейчас обрабатывается (для вложенных вызовов). */
    private static final ThreadLocal<Integer> CALLER = new ThreadLocal<>();

    private HookUtil() {
    }

    /** Возвращает uid, от имени которого выполняется текущий код. */
    public static int callerUid() {
        int uid = Binder.getCallingUid();
        if (uid == SYSTEM_UID || uid == 0) {
            Integer saved = CALLER.get();
            if (saved != null) {
                return saved;
            }
        }
        return uid;
    }

    /** Сохраняет uid на время вложенного вызова. Возвращает предыдущее значение. */
    public static Integer pushCaller(int uid) {
        Integer previous = CALLER.get();
        CALLER.set(uid);
        return previous;
    }

    public static void popCaller(Integer previous) {
        if (previous == null) {
            CALLER.remove();
        } else {
            CALLER.set(previous);
        }
    }

    /** Нужно ли этому хуку вмешаться в текущий вызов. */
    public static boolean shouldBypass(HookCatalog.Hook hook) {
        return shouldBypass(hook.id);
    }

    public static boolean shouldBypass(String hookId) {
        int uid = callerUid();
        if (uid <= 0 || uid == SYSTEM_UID) {
            return false;
        }
        return FrameworkConfig.isEnabled(uid, hookId);
    }

    public static void log(String hookId, String where) {
        Log.i(TAG, hookId + " " + where + " uid=" + callerUid());
    }
}
