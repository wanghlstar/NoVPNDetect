package me.hoshino.novpndetect.hooks

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.github.libxposed.api.XposedInterface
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

        hookGetAllNetworks(cls)
    }

    /**
     * Drop VPN networks from ConnectivityManager.getAllNetworks(). The per-network capability checks
     * are bypassed elsewhere, but some apps instead look at which networks exist in the first place.
     */
    private fun hookGetAllNetworks(cls: Class<*>) {
        val networkCls = findClass("android.net.Network") ?: return
        val capsCls = findClass("android.net.NetworkCapabilities") ?: return

        val getCaps = try {
            cls.getDeclaredMethod("getNetworkCapabilities", networkCls)
        } catch (_: Throwable) {
            null
        }
        val hasTransport = try {
            capsCls.getDeclaredMethod("hasTransport", Int::class.javaPrimitiveType)
        } catch (_: Throwable) {
            null
        }
        val capsInvoker = getCaps?.let {
            runCatching {
                module.getInvoker(it).setType(XposedInterface.Invoker.Type.ORIGIN)
            }.getOrNull()
        }
        val transportInvoker = hasTransport?.let {
            runCatching {
                module.getInvoker(it).setType(XposedInterface.Invoker.Type.ORIGIN)
            }.getOrNull()
        }

        methods(cls, "getAllNetworks").forEach { method ->
            if (method.parameterTypes.isNotEmpty()) return@forEach
            install(method) { chain ->
                val result = chain.proceed()
                if (result !is Array<*> || capsInvoker == null || transportInvoker == null) {
                    return@install result
                }

                val kept = result.filter { network ->
                    if (network == null) return@filter false
                    val caps = runCatching {
                        capsInvoker.invoke(chain.thisObject, network)
                    }.getOrNull()
                    val isVpn = caps != null && runCatching {
                        transportInvoker.invoke(caps, NetworkCapabilities.TRANSPORT_VPN) as? Boolean ?: false
                    }.getOrDefault(false)
                    !isVpn
                }

                val typed = java.lang.reflect.Array.newInstance(networkCls, kept.size)
                kept.forEachIndexed { index, network ->
                    java.lang.reflect.Array.set(typed, index, network)
                }
                typed
            }
        }
    }
}
