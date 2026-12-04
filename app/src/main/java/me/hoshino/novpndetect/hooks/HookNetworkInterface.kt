package me.hoshino.novpndetect.hooks

import io.github.libxposed.api.XposedModule
import me.hoshino.novpndetect.XHook
import me.hoshino.novpndetect.util.getRandomString
import java.net.NetworkInterface
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

class HookNetworkInterface(module: XposedModule, loader: ClassLoader) : XHook(module, loader) {

    private val renamed = ConcurrentHashMap<String, String>()

    private fun isVpnName(name: String): Boolean =
        name.startsWith("tun") || name.startsWith("ppp") ||
            name.startsWith("pptp") || name.startsWith("wg")

    override fun injectHook() {
        val cls = findClass("java.net.NetworkInterface") ?: return

        methods(cls, "isVirtual").forEach { method ->
            install(method) { false }
        }

        methods(cls, "getName").forEach { method ->
            install(method) { chain ->
                val result = chain.proceed()
                if (result is String && isVpnName(result)) {
                    renamed.getOrPut(result) { getRandomString(result.length) }
                } else {
                    result
                }
            }
        }

        methods(cls, "getByName").forEach { method ->
            if (method.parameterTypes.size != 1 || method.parameterTypes[0] != String::class.java) {
                return@forEach
            }
            install(method) { chain ->
                val name = chain.getArg(0) as? String
                if (name != null && isVpnName(name)) null else chain.proceed()
            }
        }

        methods(cls, "isUp").forEach { method ->
            install(method) { chain ->
                val iface = chain.thisObject as? NetworkInterface
                val current = iface?.name
                if (current != null && renamed.containsValue(current)) false else chain.proceed()
            }
        }

        // Hide VPN interfaces from NetworkInterface.getNetworkInterfaces() enumeration.
        methods(cls, "getNetworkInterfaces").forEach { method ->
            if (method.parameterTypes.isNotEmpty()) return@forEach
            install(method) { chain ->
                val result = chain.proceed()
                if (result !is java.util.Enumeration<*>) return@install result
                val kept = Collections.list(result).filterNot { iface ->
                    val current = (iface as? NetworkInterface)?.name
                    current != null && renamed.containsValue(current)
                }
                Collections.enumeration(kept)
            }
        }
    }
}
