package com.example

import android.app.Application
import android.util.Log
import com.example.engine.GeckoEngineInfo

/**
 * Bootstraps the official Mozilla GeckoView runtime before the first tab opens.
 *
 * - Enables Fission Site Isolation (process-per-origin COOP/COEP, SharedArrayBuffer,
 *   Service Workers, WebAssembly Threads, and WebContainers natively).
 * - Configures Enhanced Tracking Protection, Total Cookie Protection, Safe Browsing,
 *   Global Privacy Control, and the built-in WebExtensions bridge.
 */
class MobcobApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        if (!GeckoEngineInfo.isMainProcess(this)) {
            return
        }
        configureGeckoRuntime()
    }

    private fun configureGeckoRuntime() {
        runCatching {
            GeckoEngineInfo.ensureRuntime(this)
        }.onFailure { err ->
            Log.w("MobcobGecko", "GeckoRuntime startup deferred: ${err.message}")
        }
    }
}
