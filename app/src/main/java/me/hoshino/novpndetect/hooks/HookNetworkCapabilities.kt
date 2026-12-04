package me.hoshino.novpndetect.hooks

import android.net.NetworkCapabilities
import io.github.libxposed.api.XposedModule
import me.hoshino.novpndetect.XHook
import java.net.NetworkInterface

class HookNetworkCapabilities(module: XposedModule, loader: ClassLoader) : XHook(module, loader) {

    override fun injectHook() {
        val cls = findClass("android.net.NetworkCapabilities") ?: return

        methods(cls, "hasTransport").forEach { method ->
            if (method.parameterTypes.size != 1 || method.parameterTypes[0] != Int::class.javaPrimitiveType) {
                return@forEach
            }
            install(method) { chain ->
                when (val transport = chain.getArg(0) as Int) {
                    NetworkCapabilities.TRANSPORT_VPN -> false
                    probablyTransport() -> true
                    else -> chain.proceed()
                }
            }
        }

        methods(cls, "getCapabilities").forEach { method ->
            install(method) { chain ->
                val result = chain.proceed()
                if (result is IntArray && !result.contains(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) {
                    result + NetworkCapabilities.NET_CAPABILITY_NOT_VPN
                } else {
                    result
                }
            }
        }

        methods(cls, "hasCapability").forEach { method ->
            if (method.parameterTypes.size != 1 || method.parameterTypes[0] != Int::class.javaPrimitiveType) {
                return@forEach
            }
            install(method) { chain ->
                when (chain.getArg(0) as Int) {
                    NetworkCapabilities.NET_CAPABILITY_NOT_VPN,
                    NetworkCapabilities.NET_CAPABILITY_INTERNET,
                    NetworkCapabilities.NET_CAPABILITY_VALIDATED -> true

                    else -> chain.proceed()
                }
            }
        }
    }

    private fun probablyTransport(): Int {
        var transport = NetworkCapabilities.TRANSPORT_WIFI
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return transport
        for (iface in interfaces) {
            if (!iface.isUp || iface.isLoopback) continue
            val name = iface.name
            if (name.contains("wlan")) {
                transport = NetworkCapabilities.TRANSPORT_WIFI
                break
            } else if (name.contains("rmnet_data")) {
                transport = NetworkCapabilities.TRANSPORT_CELLULAR
                break
            } else if (name.contains("eth")) {
                transport = NetworkCapabilities.TRANSPORT_ETHERNET
                break
            }
        }
        return transport
    }
}
