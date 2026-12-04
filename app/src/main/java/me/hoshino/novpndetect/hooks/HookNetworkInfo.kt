package me.hoshino.novpndetect.hooks

import android.net.ConnectivityManager
import io.github.libxposed.api.XposedModule
import me.hoshino.novpndetect.XHook

class HookNetworkInfo(module: XposedModule, loader: ClassLoader) : XHook(module, loader) {

    override fun injectHook() {
        val cls = findClass("android.net.NetworkInfo") ?: return

        methods(cls, "getType").forEach { method ->
            install(method) { chain ->
                val result = chain.proceed()
                if (result == ConnectivityManager.TYPE_VPN) ConnectivityManager.TYPE_WIFI else result
            }
        }

        methods(cls, "getTypeName").forEach { method ->
            install(method) { chain ->
                val result = chain.proceed()
                if (result is String && result.contains("VPN", ignoreCase = true)) "WIFI" else result
            }
        }

        methods(cls, "getSubtypeName").forEach { method ->
            install(method) { chain ->
                val result = chain.proceed()
                if (result is String && result.contains("VPN", ignoreCase = true)) "WIFI" else result
            }
        }
    }
}
