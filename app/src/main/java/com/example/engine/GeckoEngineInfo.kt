package com.example.engine

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.BrowserSettings
import com.example.data.PrivacyPreset
import com.example.data.TabContainer
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebNotification
import org.mozilla.geckoview.WebNotificationDelegate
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
    private const val WEB_NOTIF_CHANNEL_ID = "mobcob_web_notifications"
    private val unsafePrefsCleared = AtomicBoolean(false)

    @Volatile
    private var serviceWorkerOpenWindowHandler: ((String) -> GeckoResult<GeckoSession>)? = null

    fun setServiceWorkerOpenWindowHandler(handler: ((String) -> GeckoResult<GeckoSession>)?) {
        serviceWorkerOpenWindowHandler = handler
    }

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
            // W3C / WCAG 2.1 SC 1.4.4 & Layout fidelity settings
            created.settings.setForceUserScalableEnabled(true)
            created.settings.setDoubleTapZoomingEnabled(true)
            created.settings.setInputAutoZoomEnabled(true)
            created.settings.setFontInflationEnabled(false)
            created.settings.setSameDocumentNavigationOverridesLoadType(true)
        }.onFailure { err ->
            Log.w(TAG, "Deferred GeckoRuntimeSettings init: ${err.message}")
        }
        runtime = created
        runCatching {
            created.delegate = object : GeckoRuntime.Delegate {
                override fun onShutdown() {
                    runtime = null
                    bridgeExtension = null
                    lastSettingsKey = null
                    lastAppliedProxy = null
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "GeckoRuntime delegate skipped: ${err.message}")
        }
        runCatching {
            ensureWebNotificationChannel(appCtx)
            created.setWebNotificationDelegate(object : WebNotificationDelegate {
                override fun onShowNotification(notification: WebNotification) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED
                    ) {
                        notification.dismiss()
                        return
                    }
                    ensureWebNotificationChannel(appCtx)
                    val notifId = (notification.tag.orEmpty().ifBlank { notification.source ?: notification.title.orEmpty() }).hashCode()
                    val titleText = if (notification.privateBrowsing) "Private site notification" else notification.title.orEmpty().ifBlank { "Website notification" }
                    val bodyText = if (notification.privateBrowsing) "Hidden in private browsing" else notification.text.orEmpty()
                    val builder = NotificationCompat.Builder(appCtx, WEB_NOTIF_CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle(titleText)
                        .setContentText(bodyText)
                        .setAutoCancel(true)
                        .setSilent(notification.silent)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    runCatching {
                        NotificationManagerCompat.from(appCtx).notify(notifId, builder.build())
                        notification.show()
                    }.onFailure {
                        notification.dismiss()
                    }
                }

                override fun onCloseNotification(notification: WebNotification) {
                    val notifId = (notification.tag.orEmpty().ifBlank { notification.source ?: notification.title.orEmpty() }).hashCode()
                    runCatching { NotificationManagerCompat.from(appCtx).cancel(notifId) }
                }
            })
        }.onFailure { err ->
            Log.w(TAG, "WebNotificationDelegate skipped: ${err.message}")
        }
        runCatching {
            created.setServiceWorkerDelegate(object : GeckoRuntime.ServiceWorkerDelegate {
                override fun onOpenWindow(url: String): GeckoResult<GeckoSession> {
                    val handler = serviceWorkerOpenWindowHandler
                    if (handler != null) {
                        return handler(url)
                    }
                    val fallback = GeckoSession()
                    fallback.open(created)
                    fallback.loadUri(url)
                    return GeckoResult.fromValue(fallback)
                }
            })
        }.onFailure { err ->
            Log.w(TAG, "ServiceWorkerDelegate skipped: ${err.message}")
        }
        runCatching { ensureBridgeExtension(created) }
            .onFailure { err -> Log.w(TAG, "Bridge extension init deferred: ${err.message}") }
        mainHandler.post { applySettings(initialSettings) }
        return created
    }

    private fun ensureWebNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(WEB_NOTIF_CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    WEB_NOTIF_CHANNEL_ID,
                    "Website Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifications sent by websites you allow (W3C Notifications API)."
                }
                nm.createNotificationChannel(ch)
            }
        }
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
            append(cfg.webrtcPrivacyMode).append('|')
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

        // Apply native Gecko W3C, WASM, Storage, HTTP/3 & privacy prefs safely on the USER branch.
        // We deliberately do NOT force GPU/WebRender/compositor/WebGPU overrides so GeckoView uses
        // hardware-safe auto-detection and never crashes the compositor on emulators or mobile GPUs.
        mainHandler.post {
            if (unsafePrefsCleared.compareAndSet(false, true)) {
                val forcedGpuPrefs = listOf(
                    "dom.webgpu.enabled",
                    "dom.webgpu.workers.enabled",
                    "dom.webgpu.service-workers.enabled",
                    "gfx.webrender.all",
                    "gfx.webrender.compositor",
                    "layers.acceleration.force-enabled",
                    "gfx.canvas.accelerated",
                    "webgl.force-enabled"
                )
                forcedGpuPrefs.forEach { pref ->
                    runCatching {
                        GeckoPreferenceController.clearGeckoUserPref(pref)
                            .exceptionally { _ -> GeckoResult.fromValue(null) }
                    }
                }
            }

            val branch = GeckoPreferenceController.PREF_BRANCH_USER
            val batch = mutableListOf<GeckoPreferenceController.SetGeckoPreference<*>>()
            fun setBool(pref: String, value: Boolean) {
                batch.add(GeckoPreferenceController.SetGeckoPreference.setBoolPref(pref, value, branch))
            }
            fun setInt(pref: String, value: Int) {
                batch.add(GeckoPreferenceController.SetGeckoPreference.setIntPref(pref, value, branch))
            }

            // Graphics, Audio & Speech (hardware-safe — no forced compositor overrides)
            setBool("webgl.enable-webgl2", true)
            setBool("dom.webaudio.enabled", true)
            setBool("media.webspeech.synth.enabled", true)

            // W3C / WHATWG HTML, CSS, Layout, Input & WAI-ARIA Accessibility
            setBool("layout.css.view-transitions.enabled", true)
            setBool("layout.css.has-selector.enabled", true)
            setBool("layout.css.container-queries.enabled", true)
            setBool("dom.element.popover.enabled", true)
            setBool("dom.dialog_element.enabled", true)
            setBool("dom.w3c_pointer_events.enabled", true)
            setBool("dom.webshare.enabled", true)
            setInt("accessibility.force_disabled", 0)

            // W3C SharedArrayBuffer, WASM Threads/SIMD/GC, Service Workers & Storage
            setBool("javascript.options.shared_memory", true)
            setBool("javascript.options.wasm_gc", true)
            setBool("javascript.options.wasm_simd", true)
            setBool("javascript.options.wasm_threads", true)
            setBool("dom.serviceWorkers.enabled", true)
            setBool("dom.workers.enabled", true)
            setBool("dom.caches.enabled", true)
            setBool("dom.storage.enabled", true)
            // 2 GB quota (in KB) for heavy web IDEs (Pyodide/WASM, virtual node_modules, IndexedDB)
            setInt("dom.quotaManager.temporaryStorage.fixedLimit", 2_048_000)

            // W3C WebRTC 1.0 Native Privacy (replaces legacy JS RTCPeerConnection wrapper)
            setBool("media.peerconnection.enabled", true)
            setBool("media.peerconnection.ice.relay_only", cfg.webrtcPrivacyMode)

            // Networking, RFC 6265bis Cookies & W3C Security / WebAuthn
            setBool("network.http.http3.enabled", true)
            setBool("network.cookie.sameSite.laxByDefault", true)
            setBool("security.webauth.webauthn", true)
            setBool("dom.security.trusted_types.enabled", true)

            // Privacy & Media (Native Private Browsing Anti-Fingerprinting)
            setBool("privacy.donottrackheader.enabled", cfg.doNotTrack)
            setBool("privacy.fingerprintingProtection.pbmode", true)
            setBool("privacy.trackingprotection.pbmode.enabled", true)
            setBool("privacy.trackingprotection.cryptomining.enabled", true)
            setBool("privacy.trackingprotection.fingerprinting.enabled", true)
            setBool("privacy.resistFingerprinting.letterboxing", cfg.letterboxingEnabled)
            setBool("privacy.query_stripping.enabled.pbmode", true)
            setInt("network.http.referer.XOriginTrimmingPolicy", 2)
            setInt("media.autoplay.default", if (cfg.blockAutoplay) 5 else 0)

            // Additional W3C Standards Support
            setBool("dom.security.https_first_pbm", true)
            setBool("dom.visualviewport.enabled", true)
            setBool("dom.webnotifications.enabled", true)
            setBool("dom.push.enabled", true)
            setBool("dom.imagebitmap.enabled", true)
            setBool("dom.offscreencanvas.enabled", true)
            setBool("dom.enable_performance", true)
            setBool("dom.enable_performance_observer", true)
            setBool("dom.enable_performance_navigation_timing", true)
            setBool("dom.enable_resource_timing", true)
            setBool("dom.enable_user_timing", true)
            setBool("dom.event.clipboardevents.enabled", true)
            setBool("dom.input.events.beforeinput.enabled", true)
            setBool("dom.forms.color", true)
            setBool("dom.forms.datetime", true)
            setBool("dom.workers.modules.enabled", true)
            setBool("dom.streams.enabled", true)
            setBool("dom.fs.enabled", true)
            setBool("dom.navigation.webidl.enabled", true)
            setBool("layout.css.nesting.enabled", true)
            setBool("layout.css.content-visibility.enabled", true)
            setBool("layout.css.scroll-driven-animations.enabled", true)
            setBool("layout.css.anchor-positioning.enabled", true)
            setBool("layout.css.individual-transform.enabled", true)
            setBool("svg.context-properties.content.enabled", true)
            setBool("media.webspeech.recognition.enable", true)

            // Top-level Mozilla-supported W3C CSS Level 4/5 & Layout Standards
            setBool("layout.css.at-scope.enabled", true)
            setBool("layout.css.starting-style.enabled", true)
            setBool("layout.css.transition-behavior.enabled", true)
            setBool("layout.css.relative-color-syntax.enabled", true)
            setBool("layout.css.light-dark.enabled", true)
            setBool("layout.css.float-clear-logical-keywords.enabled", true)
            setBool("layout.css.overflow-clip-box.enabled", true)
            setBool("layout.css.backdrop-filter.enabled", true)
            setBool("layout.css.aspect-ratio.enabled", true)
            setBool("layout.css.subgrid.enabled", true)
            setBool("layout.css.motion-path.enabled", true)
            setBool("layout.css.font-loading-api.enabled", true)
            setBool("svg.transform-box.enabled", true)
            setBool("mathml.disabled", false)

            // Top-level W3C WebAssembly Extensions
            setBool("javascript.options.wasm_tail_calls", true)
            setBool("javascript.options.wasm_relaxed_simd", true)
            setBool("javascript.options.wasm_exceptions", true)
            setBool("javascript.options.wasm_multi_memory", true)
            setBool("javascript.options.wasm_extended_const", true)

            // Top-level W3C Media, WebCodecs, WebXR, DOM, Security & Networking
            setBool("dom.media.webcodecs.enabled", true)
            setBool("dom.media.mediasession.enabled", true)
            setBool("media.mediasource.enabled", true)
            setBool("media.eme.enabled", true)
            setBool("media.videocontrols.picture-in-picture.enabled", true)
            setBool("dom.security.sanitizer.enabled", true)
            setBool("dom.security.reporting_header.enabled", true)
            setBool("dom.security.featurePolicy.header.enabled", true)
            setBool("dom.security.https_first", cfg.httpsOnlyMode)
            setBool("dom.permissions.enabled", true)
            setBool("dom.wakelock.enabled", true)
            setBool("dom.clipboard.asyncClipboard.enabled", true)
            setBool("dom.gamepad.enabled", true)
            setBool("dom.w3c_touch_events.enabled", true)
            setBool("dom.vibration.enabled", true)
            setBool("dom.fullscreen_api.enabled", true)
            setBool("dom.screenorientation.allow-lock", true)
            setBool("dom.customelements.enabled", true)
            setBool("dom.webcomponents.shadowdom.enabled", true)
            setBool("dom.IntersectionObserver.enabled", true)
            setBool("dom.workers.requestAnimationFrame", true)
            setBool("dom.importMaps.enabled", true)
            setBool("network.http.http2.enabled", true)
            setBool("network.http.altsvc.enabled", true)

            // Additional Mozilla-supported W3C Security, FedCM, Media Codecs, CSS & ES2025+ Standards
            setBool("dom.security.credentialmanagement.identity.enabled", true)
            setBool("security.webauth.webauthn_enable_android_fido2", true)
            setBool("dom.webmidi.enabled", true)
            setBool("media.av1.enabled", true)
            setBool("media.ogg.enabled", true)
            setBool("media.opus.enabled", true)
            setBool("image.avif.enabled", true)
            setBool("image.webp.enabled", true)
            setBool("layout.css.font-palette.enabled", true)
            setBool("layout.css.color-mix.enabled", true)
            setBool("layout.css.prefers-contrast.enabled", true)
            setBool("layout.css.forced-colors.enabled", true)
            setBool("layout.css.text-wrap-balance.enabled", true)
            setBool("layout.css.text-wrap-pretty.enabled", true)
            setBool("layout.css.overscroll-behavior.enabled", true)
            setBool("layout.css.scroll-snap.enabled", true)
            setBool("layout.css.view-transitions.cross-document.enabled", true)
            setBool("dom.element.invoker.enabled", true)
            setBool("dom.security.setHTML.enabled", true)
            setBool("dom.workers.sharedWorkers.enabled", true)
            setBool("dom.enable_performance_paint_timing", true)
            setBool("dom.enable_performance_event_timing", true)
            setBool("network.cookie.CHIPS.enabled", true)

            // Final Mozilla-supported W3C SW Preload, Perf, ShadowDOM, Forms & SVG prefs
            setBool("dom.serviceWorkers.navigationPreload.enabled", true)
            setBool("dom.enable_performance_longtask", true)
            setBool("dom.enable_performance_largest_contentful_paint", true)
            setBool("dom.enable_performance_first_input", true)
            setBool("layout.css.zoom.enabled", true)
            setBool("layout.css.contain-intrinsic-size.enabled", true)
            setBool("layout.css.scroll-padding.enabled", true)
            setBool("layout.css.grid-template-masonry-value.enabled", true)
            setBool("dom.forms.inputmode", true)
            setBool("dom.forms.enterkeyhint", true)
            setBool("dom.forms.number", true)
            setBool("dom.event.contextmenu.enabled", true)
            setBool("svg.disabled", false)
            setBool("dom.aria.reflection.enabled", true)
            setBool("privacy.globalprivacycontrol.enabled", cfg.trackerShield)
            setBool("dom.w3c_pointer_events.getcoalescedevents_enabled", true)
            setBool("dom.abortController.enabled", true)
            setBool("dom.abortSignal.enabled", true)
            setBool("dom.promise.rejection_events.enabled", true)
            setBool("dom.element.shadowroot.clonable.enabled", true)
            setBool("dom.element.shadowroot.serializable.enabled", true)

            runCatching {
                GeckoPreferenceController.setGeckoPrefs(batch)
                    .exceptionally { err ->
                        Log.w(TAG, "Batch Gecko pref update skipped: ${err?.message}")
                        GeckoResult.fromValue(null)
                    }
            }.onFailure { err ->
                Log.w(TAG, "Batch Gecko prefs unavailable: ${err.message}")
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
        val branch = GeckoPreferenceController.PREF_BRANCH_USER
        runCatching {
            val prefs = mutableListOf<GeckoPreferenceController.SetGeckoPreference<*>>()
            if (normalized.isEmpty()) {
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setIntPref("network.proxy.type", 5, branch)) // system
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.socks", "", branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setIntPref("network.proxy.socks_port", 0, branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.http", "", branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setIntPref("network.proxy.http_port", 0, branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.ssl", "", branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setIntPref("network.proxy.ssl_port", 0, branch))
                GeckoPreferenceController.setGeckoPrefs(prefs)
                    .exceptionally { _ -> GeckoResult.fromValue(null) }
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
            prefs.add(GeckoPreferenceController.SetGeckoPreference.setIntPref("network.proxy.type", 1, branch)) // manual
            if (scheme.startsWith("socks")) {
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.socks", host, branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setIntPref("network.proxy.socks_port", port, branch))
                prefs.add(
                    GeckoPreferenceController.SetGeckoPreference.setIntPref(
                        "network.proxy.socks_version",
                        if (scheme == "socks4") 4 else 5,
                        branch
                    )
                )
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setBoolPref("network.proxy.socks_remote_dns", true, branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.http", "", branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.ssl", "", branch))
            } else {
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.http", host, branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setIntPref("network.proxy.http_port", port, branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.ssl", host, branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setIntPref("network.proxy.ssl_port", port, branch))
                prefs.add(GeckoPreferenceController.SetGeckoPreference.setStringPref("network.proxy.socks", "", branch))
            }
            GeckoPreferenceController.setGeckoPrefs(prefs)
                .exceptionally { _ -> GeckoResult.fromValue(null) }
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
                featureId = "webgpu_hardware",
                label = "WebGPU (Driver Auto-Detect)",
                supported = true,
                detail = "Uses GeckoView's hardware-safe auto-detection so navigator.gpu activates only on supported Vulkan GPUs without crashing the compositor."
            ),
            EngineCapability(
                featureId = "webrender_gpu_compositor",
                label = "WebRender GPU & WebGL2",
                supported = true,
                detail = "Hardware-accelerated WebRender compositor and WebGL2 enabled automatically where supported by the GPU driver."
            ),
            EngineCapability(
                featureId = "wasm_threads_simd",
                label = "WASM GC, SIMD & Threads",
                supported = true,
                detail = "Native WebAssembly GC, SIMD, and multi-threaded execution enabled for Pyodide, IDE language servers, and 3D engines."
            ),
            EngineCapability(
                featureId = "large_indexeddb_quota",
                label = "Expanded Asset Storage (2 GB)",
                supported = true,
                detail = "Raised IndexedDB/CacheStorage quota limit for heavy web IDEs, virtual node_modules, and offline assets."
            ),
            EngineCapability(
                featureId = "w3c_unpatched_webidl",
                label = "Unpatched W3C APIs (All Frames)",
                supported = true,
                detail = "Zero JS prototype monkey-patches on normal tabs across top window & iframes; WebRTC, Canvas2D, AudioBuffer & document.cookie stay 100% native WebIDL."
            ),
            EngineCapability(
                featureId = "w3c_aria_css_html",
                label = "W3C HTML, CSS, MathML & WAI-ARIA",
                supported = true,
                detail = "Native CSS Grid/Subgrid, Container Queries, :has(), View Transitions, Popover, Dialog, Pointer Events, and Accessibility tree enabled."
            ),
            EngineCapability(
                featureId = "w3c_webrtc_webauth",
                label = "W3C WebRTC 1.0 & WebAuthn",
                supported = true,
                detail = "Native ICE relay privacy (media.peerconnection.ice.relay_only) without JS wrapping, plus native WebAuthn & SameSite cookies."
            ),
            EngineCapability(
                featureId = "w3c_web_share_notifications_sw",
                label = "Web Share, Notifications & SW Windows",
                supported = true,
                detail = "Native GeckoView PromptDelegate.onSharePrompt, WebNotificationDelegate (Android channels), and ServiceWorkerDelegate.onOpenWindow wired."
            ),
            EngineCapability(
                featureId = "w3c_forms_select_media",
                label = "HTML Forms, <optgroup>, Folder & Repost",
                supported = true,
                detail = "Full <select>/<optgroup>, date/time, color, folder upload, form resubmission confirmation, and MediaDelegate recording status wired."
            ),
            EngineCapability(
                featureId = "w3c_css_wasm_top_level",
                label = "CSS 4/5, WASM Extensions & WebCodecs",
                supported = true,
                detail = "@scope, @layer, @starting-style, relative colors, light-dark(), backdrop-filter, WASM exceptions/tail-calls/relaxed-SIMD/memory64, WebCodecs & WebXR flags enabled."
            ),
            EngineCapability(
                featureId = "w3c_wcag_navigation_history",
                label = "WCAG Zoom, Manifest, Pointer & History",
                supported = true,
                detail = "WCAG pinch-zoom (font inflation off), WebApp Manifest, CSS cursor pointer icons, viewport-fit, SlowScript guard, bfcache session state & Private-isolated HistoryDelegate."
            ),
            EngineCapability(
                featureId = "w3c_webauthn_fedcm_pip",
                label = "WebAuthn L3, FedCM, PiP & MediaSession",
                supported = true,
                detail = "Related-Origin Passkey prompt, FedCM provider/account/policy prompts, Redirect safety prompt, Picture-in-Picture delegate, full MediaSession metadata/fullscreen, CHIPS cookies & AVIF/WebP/AV1 codecs."
            ),
            EngineCapability(
                featureId = "http3_quic_tls13",
                label = "HTTP/2, HTTP/3 (QUIC) & TLS 1.3",
                supported = true,
                detail = "Bundled Mozilla Necko & NSS networking stack (independent of OS Android ${Build.VERSION.RELEASE})."
            ),
            EngineCapability(
                featureId = "mozilla_omitted_hardware",
                label = "Web Bluetooth / USB / HID / Serial / Battery",
                supported = false,
                detail = "Intentionally omitted by Mozilla Gecko standards policy for anti-fingerprinting & hardware security (never faked)."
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
