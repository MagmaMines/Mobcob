package com.example.engine

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.BrowserSettings
import com.example.data.PrivacyPreset
import com.example.data.TabContainer
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.BuildConfig as GeckoBuildConfig
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages the process-wide official Mozilla GeckoView runtime.
 *
 * Provides real Fission Site Isolation (native COOP/COEP, SharedArrayBuffer, Atomics,
 * Service Workers, WebAssembly Threads, WebContainers), Enhanced Tracking Protection,
 * Total Cookie Protection, Safe Browsing, Global Privacy Control, Local Network Access
 * blocking, Encrypted DNS (DoH), HTTPS-Only mode, and isolated multi-account contextIds.
 */
object GeckoEngineInfo {

    private const val TAG = "MobcobGecko"
    const val EXTENSION_ID = "mobcob@fonspublicus.org"
    const val EXTENSION_URI = "resource://android/assets/mobcob_bridge/"
    const val MESSAGE_APP_NAME = "mobcob"
    const val CONTEXT_SANDBOX = "mobcob_sandbox"
    private const val PREF_BRANCH_USER = 1

    @Volatile
    private var runtime: GeckoRuntime? = null

    @Volatile
    private var bridgeExtension: WebExtension? = null

    private val extensionInstalling = AtomicBoolean(false)
    private val extensionFailed = AtomicBoolean(false)
    private val extensionListeners = CopyOnWriteArrayList<(WebExtension) -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var lastAppliedProxy: String? = null

    @Volatile
    private var lastSettingsKey: String? = null

    fun isMainProcess(context: Context): Boolean {
        return runCatching {
            Application.getProcessName() == context.packageName
        }.getOrDefault(true)
    }

    data class EngineCapability(
        val featureId: String,
        val label: String,
        val supported: Boolean,
        val detail: String
    )

    data class EngineSnapshot(
        val packageName: String,
        val versionName: String,
        val majorVersion: Int,
        val fissionEnabled: Boolean,
        val safeBrowsingSupported: Boolean,
        val serviceWorkerSupported: Boolean,
        val multiContainerSupported: Boolean,
        val dohSupported: Boolean,
        val capabilities: List<EngineCapability>
    )

    fun versionName(): String = GeckoBuildConfig.MOZ_APP_VERSION.ifBlank { "162.0" }

    fun majorVersion(): Int =
        versionName().substringBefore('.').toIntOrNull() ?: 162

    fun mobileUserAgent(): String {
        val major = majorVersion()
        return "Mozilla/5.0 (Android ${Build.VERSION.RELEASE}; Mobile; rv:$major.0) Gecko/$major.0 Firefox/$major.0"
    }

    fun isProxyOverrideSupported(): Boolean = true

    fun contextIdFor(isPrivate: Boolean, isSandboxed: Boolean, containerId: String): String? {
        if (isPrivate) return null // GeckoView isolates private mode sessions automatically.
        if (isSandboxed) return CONTEXT_SANDBOX
        val container = TabContainer.entries.firstOrNull { it.id == containerId } ?: TabContainer.PERSONAL
        return when (container) {
            TabContainer.PERSONAL -> null
            else -> container.profileName
        }
    }

    @Synchronized
    fun ensureRuntime(context: Context, initialSettings: BrowserSettings = BrowserSettings()): GeckoRuntime {
        runtime?.let { return it }
        val appCtx = context.applicationContext
        check(isMainProcess(appCtx)) {
            "GeckoRuntime must only be created in the main application process"
        }
        val cb = buildContentBlockingSettings(initialSettings)
        val settingsBuilder = GeckoRuntimeSettings.Builder()
            .javaScriptEnabled(initialSettings.javaScriptEnabled)
            .globalPrivacyControlEnabled(initialSettings.trackerShield)
            .fissionEnabled(true)
            .contentBlocking(cb)
            .allowInsecureConnections(
                if (initialSettings.httpsOnlyMode) GeckoRuntimeSettings.HTTPS_ONLY
                else GeckoRuntimeSettings.ALLOW_ALL
            )
            .trustedRecursiveResolverMode(
                if (initialSettings.dohEnabled) GeckoRuntimeSettings.TRR_MODE_FIRST
                else GeckoRuntimeSettings.TRR_MODE_OFF
            )
            .trustedRecursiveResolverUri(initialSettings.dohProviderUrl)
            .setLnaEnabled(true)
            .setLnaBlocking(initialSettings.blockLocalNetworkAccess)
            .setLnaBlockTrackers(true)
            .aboutConfigEnabled(true)
            .extensionsWebAPIEnabled(true)
            .extensionsProcessEnabled(false)
            .webManifest(true)
            .webFontsEnabled(true)
            .consoleOutput(true)
            .remoteDebuggingEnabled(false)
            .lowMemoryDetection(true)
            .fontSizeFactor(initialSettings.textZoomPercent.coerceIn(75, 160) / 100f)
            .preferredColorScheme(
                if (initialSettings.algorithmDarkening) GeckoRuntimeSettings.COLOR_SCHEME_DARK
                else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
            )
            .automaticFontSizeAdjustment(true)
            .enterpriseRootsEnabled(true)

        val created = GeckoRuntime.create(appCtx, settingsBuilder.build())
        runCatching {
            created.settings.setWebContentIsolationStrategy(GeckoRuntimeSettings.STRATEGY_ISOLATE_HIGH_VALUE)
            created.settings.setCookieBehaviorOptInPartitioning(true)
            created.settings.setCookieBehaviorOptInPartitioningPBM(true)
            created.settings.setFingerprintingProtection(initialSettings.farblingEnabled)
            created.settings.setFingerprintingProtectionPrivateBrowsing(true)
            created.settings.setBaselineFingerprintingProtection(true)
        }.onFailure { err ->
            Log.w(TAG, "Deferred GeckoRuntimeSettings init: ${err.message}")
        }
        runtime = created
        ensureBridgeExtension(created)
        mainHandler.post { applySettings(initialSettings) }
        return created
    }

    fun getRuntimeOrNull(): GeckoRuntime? = runtime

    fun getBridgeExtension(): WebExtension? = bridgeExtension

    fun onBridgeExtensionReady(listener: (WebExtension) -> Unit) {
        val existing = bridgeExtension
        if (existing != null) {
            listener(existing)
            return
        }
        if (extensionFailed.get()) return
        extensionListeners.add(listener)
        runtime?.let { ensureBridgeExtension(it) }
    }

    private fun ensureBridgeExtension(rt: GeckoRuntime) {
        if (bridgeExtension != null || extensionFailed.get()) return
        if (!extensionInstalling.compareAndSet(false, true)) return
        rt.webExtensionController
            .ensureBuiltIn(EXTENSION_URI, EXTENSION_ID)
            .then { ext ->
                if (ext != null) {
                    rt.webExtensionController.setAllowedInPrivateBrowsing(ext, true)
                        .accept(
                            { updated ->
                                val active = updated ?: ext
                                bridgeExtension = active
                                extensionInstalling.set(false)
                                val callbacks = extensionListeners.toList()
                                extensionListeners.clear()
                                callbacks.forEach { cb -> runCatching { cb(active) } }
                            },
                            { _ ->
                                bridgeExtension = ext
                                extensionInstalling.set(false)
                                val callbacks = extensionListeners.toList()
                                extensionListeners.clear()
                                callbacks.forEach { cb -> runCatching { cb(ext) } }
                            }
                        )
                } else {
                    extensionInstalling.set(false)
                }
                GeckoResult.fromValue(null)
            }
            .exceptionally { err ->
                extensionInstalling.set(false)
                extensionFailed.set(true)
                extensionListeners.clear()
                Log.w(TAG, "Built-in bridge extension failed to load: ${err?.message}")
                GeckoResult.fromValue(null)
            }
    }

    private fun buildContentBlockingSettings(cfg: BrowserSettings): ContentBlocking.Settings {
        val strict = cfg.privacyPreset == PrivacyPreset.STRICT.id ||
            cfg.privacyPreset == PrivacyPreset.LOCKDOWN.id
        val etpLevel = when {
            !cfg.adBlockerEnabled && !cfg.trackerShield -> ContentBlocking.EtpLevel.NONE
            strict -> ContentBlocking.EtpLevel.STRICT
            else -> ContentBlocking.EtpLevel.DEFAULT
        }
        val antiTracking = when {
            !cfg.trackerShield && !cfg.adBlockerEnabled -> ContentBlocking.AntiTracking.NONE
            strict -> ContentBlocking.AntiTracking.STRICT
            else -> ContentBlocking.AntiTracking.DEFAULT
        }
        val cookieBehavior = when {
            !cfg.acceptCookies -> ContentBlocking.CookieBehavior.ACCEPT_NONE
            cfg.thirdPartyCookies -> ContentBlocking.CookieBehavior.ACCEPT_ALL
            else -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        }
        return ContentBlocking.Settings.Builder()
            .enhancedTrackingProtectionLevel(etpLevel)
            .antiTracking(antiTracking)
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .cookieBehavior(cookieBehavior)
            .cookieBehaviorPrivateMode(
                if (!cfg.acceptCookies) ContentBlocking.CookieBehavior.ACCEPT_NONE
                else ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
            )
            .cookiePurging(cfg.bounceTrackingMitigation)
            .queryParameterStrippingEnabled(cfg.stripTrackingOnNavigate)
            .queryParameterStrippingPrivateBrowsingEnabled(true)
            .strictSocialTrackingProtection(strict)
            .emailTrackerBlockingPrivateMode(true)
            .build()
    }

    fun applySettings(cfg: BrowserSettings) {
        val rt = runtime ?: return
        val key = buildString {
            append(cfg.javaScriptEnabled).append('|')
            append(cfg.privacyPreset).append('|')
            append(cfg.adBlockerEnabled).append('|')
            append(cfg.trackerShield).append('|')
            append(cfg.acceptCookies).append('|')
            append(cfg.thirdPartyCookies).append('|')
            append(cfg.httpsOnlyMode).append('|')
            append(cfg.dohEnabled).append('|')
            append(cfg.dohProviderUrl).append('|')
            append(cfg.fingerprintShield).append('|')
            append(cfg.farblingEnabled).append('|')
            append(cfg.letterboxingEnabled).append('|')
            append(cfg.blockLocalNetworkAccess).append('|')
            append(cfg.bounceTrackingMitigation).append('|')
            append(cfg.stripTrackingOnNavigate).append('|')
            append(cfg.doNotTrack).append('|')
            append(cfg.blockAutoplay).append('|')
            append(cfg.algorithmDarkening).append('|')
            append(cfg.textZoomPercent).append('|')
            append(cfg.customProxyRule)
        }
        if (key == lastSettingsKey) return
        lastSettingsKey = key

        val s = rt.settings
        runCatching {
            s.setJavaScriptEnabled(cfg.javaScriptEnabled)
            s.setGlobalPrivacyControl(cfg.trackerShield)
            s.setAllowInsecureConnections(
                if (cfg.httpsOnlyMode) GeckoRuntimeSettings.HTTPS_ONLY
                else GeckoRuntimeSettings.ALLOW_ALL
            )
            s.setTrustedRecursiveResolverMode(
                if (cfg.dohEnabled) GeckoRuntimeSettings.TRR_MODE_FIRST
                else GeckoRuntimeSettings.TRR_MODE_OFF
            )
            if (cfg.dohProviderUrl.isNotBlank()) {
                s.setTrustedRecursiveResolverUri(cfg.dohProviderUrl)
            }
            s.setLnaEnabled(true)
            s.setLnaBlocking(cfg.blockLocalNetworkAccess)
            s.setLnaBlockTrackers(true)
            s.setFingerprintingProtection(cfg.farblingEnabled)
            s.setBaselineFingerprintingProtection(true)
            s.setFontSizeFactor(cfg.textZoomPercent.coerceIn(75, 160) / 100f)
            s.setPreferredColorScheme(
                if (cfg.algorithmDarkening) GeckoRuntimeSettings.COLOR_SCHEME_DARK
                else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
            )
            s.setWebContentIsolationStrategy(GeckoRuntimeSettings.STRATEGY_ISOLATE_HIGH_VALUE)

            val strict = cfg.privacyPreset == PrivacyPreset.STRICT.id ||
                cfg.privacyPreset == PrivacyPreset.LOCKDOWN.id
            val cb = s.contentBlocking
            cb.setEnhancedTrackingProtectionLevel(
                when {
                    !cfg.adBlockerEnabled && !cfg.trackerShield -> ContentBlocking.EtpLevel.NONE
                    strict -> ContentBlocking.EtpLevel.STRICT
                    else -> ContentBlocking.EtpLevel.DEFAULT
                }
            )
            cb.setAntiTracking(
                when {
                    !cfg.trackerShield && !cfg.adBlockerEnabled -> ContentBlocking.AntiTracking.NONE
                    strict -> ContentBlocking.AntiTracking.STRICT
                    else -> ContentBlocking.AntiTracking.DEFAULT
                }
            )
            cb.setCookieBehavior(
                when {
                    !cfg.acceptCookies -> ContentBlocking.CookieBehavior.ACCEPT_NONE
                    cfg.thirdPartyCookies -> ContentBlocking.CookieBehavior.ACCEPT_ALL
                    else -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
                }
            )
            cb.setCookieBehaviorPrivateMode(
                if (!cfg.acceptCookies) ContentBlocking.CookieBehavior.ACCEPT_NONE
                else ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
            )
            cb.setCookiePurging(cfg.bounceTrackingMitigation)
            cb.setQueryParameterStrippingEnabled(cfg.stripTrackingOnNavigate)
            cb.setStrictSocialTrackingProtection(strict)
        }.onFailure { err ->
            Log.w(TAG, "Failed updating GeckoRuntimeSettings: ${err.message}")
        }

        // Apply additional native Gecko preferences on the main thread safely
        mainHandler.post {
            runCatching {
                GeckoPreferenceController.setGeckoPref("javascript.options.shared_memory", true, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("privacy.donottrackheader.enabled", cfg.doNotTrack, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref(
                    "privacy.resistFingerprinting.letterboxing",
                    cfg.letterboxingEnabled,
                    PREF_BRANCH_USER
                )
                GeckoPreferenceController.setGeckoPref(
                    "media.autoplay.default",
                    if (cfg.blockAutoplay) 5 else 0,
                    PREF_BRANCH_USER
                )
            }.onFailure { err ->
                Log.w(TAG, "Failed applying Gecko prefs: ${err.message}")
            }
            applyProxyOverride(cfg.customProxyRule)
        }
    }

    fun applyProxyOverride(proxyRule: String) {
        val normalized = proxyRule.trim()
        if (lastAppliedProxy == normalized) return
        if (runtime == null) {
            lastAppliedProxy = normalized
            return
        }
        runCatching {
            if (normalized.isEmpty()) {
                GeckoPreferenceController.setGeckoPref("network.proxy.type", 5, PREF_BRANCH_USER) // system
                GeckoPreferenceController.setGeckoPref("network.proxy.socks", "", PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.socks_port", 0, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.http", "", PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.http_port", 0, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.ssl", "", PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.ssl_port", 0, PREF_BRANCH_USER)
                lastAppliedProxy = ""
                return
            }
            val parsed = if (normalized.contains("://")) URI(normalized) else URI("http://$normalized")
            val scheme = parsed.scheme?.lowercase().orEmpty()
            val host = parsed.host.orEmpty()
            val port = if (parsed.port > 0) parsed.port else when {
                scheme.startsWith("socks") -> 9050
                scheme == "https" -> 443
                else -> 8080
            }
            if (host.isBlank()) return
            GeckoPreferenceController.setGeckoPref("network.proxy.type", 1, PREF_BRANCH_USER) // manual
            if (scheme.startsWith("socks")) {
                GeckoPreferenceController.setGeckoPref("network.proxy.socks", host, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.socks_port", port, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref(
                    "network.proxy.socks_version",
                    if (scheme == "socks4") 4 else 5,
                    PREF_BRANCH_USER
                )
                GeckoPreferenceController.setGeckoPref("network.proxy.socks_remote_dns", true, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.http", "", PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.ssl", "", PREF_BRANCH_USER)
            } else {
                GeckoPreferenceController.setGeckoPref("network.proxy.http", host, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.http_port", port, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.ssl", host, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.ssl_port", port, PREF_BRANCH_USER)
                GeckoPreferenceController.setGeckoPref("network.proxy.socks", "", PREF_BRANCH_USER)
            }
            lastAppliedProxy = normalized
        }.onFailure { err ->
            Log.w(TAG, "Proxy preference override failed for '$normalized': ${err.message}")
        }
    }

    fun clearData(flags: Long) {
        runCatching { runtime?.storageController?.clearData(flags) }
    }

    fun clearSiteStorage(hostOrUrl: String) {
        val host = runCatching {
            if (hostOrUrl.contains("://")) URI(hostOrUrl).host else hostOrUrl
        }.getOrNull().orEmpty().trim()
        if (host.isBlank()) return
        runCatching {
            runtime?.storageController?.clearDataFromHost(
                host,
                StorageController.ClearFlags.SITE_DATA or StorageController.ClearFlags.COOKIES
            )
        }
    }

    fun clearContext(contextId: String) {
        if (contextId.isBlank()) return
        runCatching { runtime?.storageController?.clearDataForSessionContext(contextId) }
    }

    fun clearAllContainerContexts() {
        clearContext(CONTEXT_SANDBOX)
        TabContainer.entries.forEach {
            if (it != TabContainer.PERSONAL) {
                clearContext(it.profileName)
            }
        }
    }

    fun snapshot(@Suppress("UNUSED_PARAMETER") context: Context): EngineSnapshot {
        val ver = versionName()
        val major = majorVersion()
        val caps = listOf(
            EngineCapability(
                featureId = "fission_site_isolation",
                label = "Fission Site Isolation",
                supported = true,
                detail = "Cross-origin & high-value process isolation (STRATEGY_ISOLATE_HIGH_VALUE) active natively for Android stability."
            ),
            EngineCapability(
                featureId = "cross_origin_isolation_coop_coep",
                label = "COOP / COEP & SharedArrayBuffer",
                supported = true,
                detail = "Full native Cross-Origin Isolation, Atomics, WASM Threads & WebContainers without System WebView limits."
            ),
            EngineCapability(
                featureId = "service_workers_full",
                label = "Service Workers & Cache API",
                supported = true,
                detail = "Full Gecko ServiceWorker runtime with Fetch interception & coi-serviceworker support."
            ),
            EngineCapability(
                featureId = "enhanced_tracking_protection",
                label = "Enhanced Tracking Protection (ETP)",
                supported = true,
                detail = "Blocks ad trackers, cryptominers, fingerprinters, email & social trackers natively in Necko."
            ),
            EngineCapability(
                featureId = "total_cookie_protection",
                label = "Total Cookie Protection (dFPI)",
                supported = true,
                detail = "ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS partitions cross-site cookies per top-level origin."
            ),
            EngineCapability(
                featureId = "multi_account_containers",
                label = "Multi-Account Containers & Sandbox",
                supported = true,
                detail = "GeckoSession contextId partitions Personal, Work, Shopping, Banking, Sandbox & Private tabs."
            ),
            EngineCapability(
                featureId = "safe_browsing",
                label = "Safe Browsing Threat Protection",
                supported = true,
                detail = "Native Gecko malware, phishing & unwanted software protection."
            ),
            EngineCapability(
                featureId = "doh_trr",
                label = "Encrypted DNS (DoH / TRR)",
                supported = true,
                detail = "Native Gecko Trusted Recursive Resolver supporting Cloudflare & Quad9 DoH."
            ),
            EngineCapability(
                featureId = "global_privacy_control",
                label = "Global Privacy Control (GPC)",
                supported = true,
                detail = "Native Sec-GPC header and navigator.globalPrivacyControl signal."
            ),
            EngineCapability(
                featureId = "lna_blocking",
                label = "Local Network Access Guard",
                supported = true,
                detail = "Native Gecko LNA blocking prevents public sites from probing LAN devices."
            ),
            EngineCapability(
                featureId = "https_only",
                label = "HTTPS-Only Mode",
                supported = true,
                detail = "Native Gecko HTTPS-Only upgrade enforcement for all insecure HTTP navigations."
            ),
            EngineCapability(
                featureId = "query_param_stripping",
                label = "Query Parameter Stripping",
                supported = true,
                detail = "Native Gecko stripping of known tracking query parameters."
            ),
            EngineCapability(
                featureId = "web_extensions",
                label = "Built-in WebExtensions Bridge",
                supported = true,
                detail = "WebExtension API (mobcob@fonspublicus.org) powers DevTools, Reader Mode & Audio controls."
            ),
            EngineCapability(
                featureId = "http3_quic_tls13",
                label = "HTTP/2, HTTP/3 (QUIC) & TLS 1.3",
                supported = true,
                detail = "Bundled Mozilla Necko & NSS networking stack (independent of OS Android ${Build.VERSION.RELEASE})."
            )
        )
        return EngineSnapshot(
            packageName = "org.mozilla.geckoview",
            versionName = ver,
            majorVersion = major,
            fissionEnabled = true,
            safeBrowsingSupported = true,
            serviceWorkerSupported = true,
            multiContainerSupported = true,
            dohSupported = true,
            capabilities = caps
        )
    }
}
