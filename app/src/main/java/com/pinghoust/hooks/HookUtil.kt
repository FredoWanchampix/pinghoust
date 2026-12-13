package com.pinghoust.hooks

import android.os.Binder
import android.util.Log

/**
 * Общие помощники для всех хуков.
 *
 * Хук ставится БЕЗУСЛОВНО, а решение «вмешиваться или нет» принимается при
 * каждом вызове метода по Binder.getCallingUid():
 *  - uid вызывающего приложения есть в конфиге;
 *  - для этого uid включён конкретный хук.
 *
 * Если Binder.getCallingUid() вернул системный uid (метод вызвала сама
 * система), используется uid, сохранённый в thread-local (pushCaller),
 * иначе фильтрация задела бы систему.
 */
object HookUtil {

    private const val TAG = "PinGhost"

    /** uid system_server и root. */
    const val SYSTEM_UID = 1000

    private val CALLER = ThreadLocal<Int>()

    /** true, если модуль работает внутри процесса целевого приложения. */
    @Volatile
    var localProcess = false

    /** uid, от имени которого выполняется текущий код. */
    @JvmStatic
    fun callerUid(): Int {
        val uid = Binder.getCallingUid()
        if (uid == SYSTEM_UID || uid == 0) {
            CALLER.get()?.let { return it }
        }
        return uid
    }

    /** Сохраняет uid на время вложенного вызова; возвращает предыдущее значение. */
    @JvmStatic
    fun pushCaller(uid: Int): Int? {
        val previous = CALLER.get()
        CALLER.set(uid)
        return previous
    }

    @JvmStatic
    fun popCaller(previous: Int?) {
        if (previous == null) CALLER.remove() else CALLER.set(previous)
    }

    /** Нужно ли этому хуку вмешаться в текущий вызов. */
    @JvmStatic
    fun shouldBypass(hookId: String): Boolean {
        // В процессе целевого приложения фильтр по uid не нужен: всё в этом
        // процессе принадлежит приложению, которое мы выбрали.
        if (localProcess) return true
        val uid = callerUid()
        if (uid <= 0 || uid == SYSTEM_UID) return false
        return FrameworkConfig.isEnabled(uid, hookId)
    }

    @JvmStatic
    fun log(hookId: String, where: String) {
        Log.i(TAG, "$hookId $where uid=${callerUid()}")
    }
}
