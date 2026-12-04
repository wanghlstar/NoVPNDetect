package me.hoshino.novpndetect.hooks

import android.net.ConnectivityManager
import io.github.libxposed.api.XposedModule
import me.hoshino.novpndetect.XHook

class HookConnectivityManager(module: XposedModule, loader: ClassLoader) : XHook(module, loader) {

    override fun injectHook() {
        val cls = findClass("android.net.ConnectivityManager") ?: return

        methods(cls, "getNetworkInfo").forEach { method ->
            if (method.parameterTypes.size != 1 || method.parameterTypes[0] != Int::class.javaPrimitiveType) {
                return@forEach
            }
            install(method) { chain ->
                if (chain.getArg(0) == ConnectivityManager.TYPE_VPN) null else chain.proceed()
            }
        }
    }
}
