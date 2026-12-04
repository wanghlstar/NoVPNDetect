package me.hoshino.novpndetect.hooks

import android.net.NetworkCapabilities
import android.net.NetworkRequest
import io.github.libxposed.api.XposedModule
import me.hoshino.novpndetect.XHook

class HookNetworkRequestBuilder(module: XposedModule, loader: ClassLoader) : XHook(module, loader) {

    override fun injectHook() {
        val cls = findClass("android.net.NetworkRequest\$Builder") ?: return

        methods(cls, "addCapability").forEach { method ->
            if (method.parameterTypes.size != 1 || method.parameterTypes[0] != Int::class.javaPrimitiveType) {
                return@forEach
            }
            install(method) { chain ->
                if (chain.getArg(0) == NetworkCapabilities.NET_CAPABILITY_NOT_VPN) {
                    chain.thisObject
                } else {
                    chain.proceed()
                }
            }
        }

        methods(cls, "addTransportType").forEach { method ->
            if (method.parameterTypes.size != 1 || method.parameterTypes[0] != Int::class.javaPrimitiveType) {
                return@forEach
            }
            install(method) { chain ->
                val type = chain.getArg(0) as Int
                if (type != NetworkCapabilities.TRANSPORT_VPN) {
                    (chain.thisObject as? NetworkRequest.Builder)
                        ?.addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                }
                chain.proceed()
            }
        }
    }
}
