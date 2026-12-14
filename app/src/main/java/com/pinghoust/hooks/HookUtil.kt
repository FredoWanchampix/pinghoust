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
 * система), используется uid, сохранённый в thread-local (enterAppContext),
 * иначе фильтрация задела бы систему.
 */
object HookUtil {

    private const val TAG = "PinGhost"

    /** uid system_server и root. */
    const val SYSTEM_UID = 1000

    private val CALLER = ThreadLocal<Int>()

    /** uid, от имени которого выполняется текущий код. */
    @JvmStatic
    fun callerUid(): Int {
        val uid = Binder.getCallingUid()
        if (uid == SYSTEM_UID || uid == 0) {
            CALLER.get()?.let { return it }
        }
        return uid
    }

    /**
     * Помечает, что проверка сертификата вызвана приложением [uid]
     * (используется, когда проверка исполняется в самом приложении).
     */
    @JvmStatic
    fun enterAppContext(uid: Int): Int? {
        val previous = CALLER.get()
        CALLER.set(uid)
        return previous
    }

    /** Восстанавливает предыдущий контекст после [enterAppContext]. */
    @JvmStatic
    fun exitAppContext(previous: Int?) {
        if (previous == null) CALLER.remove() else CALLER.set(previous)
    }



    /** Нужно ли этому хуку вмешаться в текущий вызов. */
    @JvmStatic
    fun shouldBypass(hookId: String): Boolean {
        val uid = callerUid()
        if (uid <= 0 || uid == SYSTEM_UID) return false
        return FrameworkConfig.isEnabled(uid, hookId)
    }

    @JvmStatic
    fun log(hookId: String, where: String) {
        Log.i(TAG, "$hookId $where uid=${callerUid()}")
    }
}
