package me.hoshino.novpndetect

import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import me.hoshino.novpndetect.hooks.HookConnectivityManager
import me.hoshino.novpndetect.hooks.HookLinkProperties
import me.hoshino.novpndetect.hooks.HookNetworkCapabilities
import me.hoshino.novpndetect.hooks.HookNetworkInfo
import me.hoshino.novpndetect.hooks.HookNetworkInterface
import me.hoshino.novpndetect.hooks.HookNetworkRequestBuilder

const val TAG = "NoVPNDetect"

/**
 * Modern libxposed entry point (API 101/102).
 */
class XposedInit : XposedModule() {

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        log(Log.INFO, TAG, "loaded in ${param.processName} | api=$apiVersion")
    }

    override fun onPackageReady(param: PackageReadyParam) {
        val pkg = param.packageName
        if (pkg == "android" || pkg == "me.hoshino.novpndetect") return

        val loader = param.classLoader
        val hooks = arrayOf(
            HookConnectivityManager(this, loader),
            HookNetworkInterface(this, loader),
            HookNetworkCapabilities(this, loader),
            HookNetworkInfo(this, loader),
            HookNetworkRequestBuilder(this, loader),
            HookLinkProperties(this, loader),
        )

        for (hook in hooks) {
            try {
                hook.injectHook()
            } catch (t: Throwable) {
                log(Log.ERROR, TAG, "[$pkg] ${hook.javaClass.simpleName} failed", t)
            }
        }
    }
}
