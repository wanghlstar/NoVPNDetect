package me.hoshino.novpndetect.hooks

import io.github.libxposed.api.XposedModule
import me.hoshino.novpndetect.XHook
import java.net.NetworkInterface

class HookLinkProperties(module: XposedModule, loader: ClassLoader) : XHook(module, loader) {

    override fun injectHook() {
        val cls = findClass("android.net.LinkProperties") ?: return

        methods(cls, "getInterfaceName").forEach { method ->
            install(method) { chain ->
                val result = chain.proceed()
                if (result is String && isVpnName(result)) physicalInterfaceName() else result
            }
        }
    }

    private fun isVpnName(name: String): Boolean =
        name.startsWith("tun") || name.startsWith("ppp") ||
            name.startsWith("pptp") || name.startsWith("wg")

    private fun physicalInterfaceName(): String {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        if (interfaces != null) {
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name
                if (name.contains("wlan") || name.contains("rmnet_data") || name.contains("eth")) {
                    return name
                }
            }
        }
        return "wlan0"
    }
}
