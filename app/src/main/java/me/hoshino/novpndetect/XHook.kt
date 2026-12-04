package me.hoshino.novpndetect

import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/**
 * Base class for a group of related hooks on the modern libxposed API (101/102).
 *
 * <p>Hooks are matched by class/name/signature at runtime so the module keeps working across
 * Android revisions without hard-coding a single method id.
 */
abstract class XHook(
    protected val module: XposedModule,
    protected val loader: ClassLoader,
) {
    abstract fun injectHook()

    protected fun findClass(name: String): Class<*>? =
        try {
            Class.forName(name, false, loader)
        } catch (_: Throwable) {
            null
        }

    protected fun methods(cls: Class<*>?, name: String): List<Method> {
        if (cls == null) return emptyList()
        return try {
            cls.declaredMethods.filter { it.name == name && !it.isSynthetic }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    protected fun install(method: Method, hooker: XposedInterface.Hooker) {
        val key = method.declaringClass.name + "#" + method.name + "#" +
                method.parameterTypes.joinToString(",") { it.name }
        if (HOOKED.putIfAbsent(key, true) != null) return
        try {
            try {
                method.isAccessible = true
            } catch (_: Throwable) {
                // the framework may still be able to hook it
            }
            module.hook(method).intercept(hooker)
        } catch (t: Throwable) {
            HOOKED.remove(key)
            module.log(Log.ERROR, TAG, "hook failed: $key", t)
        }
    }

    private companion object {
        val HOOKED = ConcurrentHashMap<String, Boolean>()
    }
}
