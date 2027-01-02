package com.example.engine

import android.net.Uri
import com.example.data.BrowserSettings
import com.example.data.PrivacyPreset
import java.util.Locale
import kotlin.random.Random

/**
 * Unified 6-layer browser privacy engine matching mainstream hardened browsers
 * (Chrome, Brave, Firefox, Mullvad) without breaking everyday websites:
 *
 * 1. Tracking & Ad Defense: native Gecko ETP, GPC signal, query param stripping, cookie purging
 * 2. Fingerprinting Resistance: native Gecko fingerprinting protection, opt-in farbling, hardware shield, letterboxing
 * 3. Network Masking: native Gecko HTTP/SOCKS5 proxy prefs (Tor/Orbot) & LNA blocking
 * 4. State Partitioning: Multi-Account Containers via official GeckoSession contextId & Total Cookie Protection
 * 5. Storage/Session/Permissions: Private screenshot guard (FLAG_SECURE) & forgetful browsing
 * 6. Zero Telemetry: no outbound vendor analytics or crash beacons
 */
object PrivacyShieldEngine {

    private val sessionSeed: Int = Random.nextInt(1, 29)

    fun sessionFarblingSeed(): Int = sessionSeed

    private val BOUNCE_TRACKER_HOSTS = hashSetOf(
        "l.facebook.com", "lm.facebook.com", "l.instagram.com", "t.co",
        "click.linksynergy.com", "www.anrdoezrs.net", "www.dpbolvw.net",
        "www.jdoqocy.com", "www.kqzyfj.com", "www.tkqlhce.com",
        "ojrq.net", "goto.target.com", "go.redirectingat.com",
        "go.skimresources.com", "prf.hn", "shareasale.com",
        "track.flexlinkspro.com", "clickserve.dartsearch.net"
    )

    fun isKnownBounceTrackerHost(host: String?): Boolean {
        val h = host?.trim()?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return false
        if (h.isBlank()) return false
        return h in BOUNCE_TRACKER_HOSTS || BOUNCE_TRACKER_HOSTS.any { h.endsWith(".$it") }
    }

    /**
     * Blocks public websites from probing private RFC1918 LAN / loopback addresses (192.168.x.x,
     * 10.x.x.x, 172.16-31.x.x, 127.0.0.1, localhost), while keeping direct local dev pages working.
     */
    fun isLocalNetworkSubresourceBlocked(pageUrl: String?, requestUrl: String?): Boolean {
        if (pageUrl.isNullOrBlank() || requestUrl.isNullOrBlank()) return false
        if (UrlHelper.isInternalUrl(pageUrl)) return false
        if (UrlHelper.isLocalhostUrl(pageUrl)) return false
        val reqScheme = runCatching { Uri.parse(requestUrl).scheme?.lowercase(Locale.ROOT) }.getOrNull()
        if (reqScheme != "http" && reqScheme != "https" && reqScheme != "ws" && reqScheme != "wss") {
            return false
        }
        return UrlHelper.isLocalhostUrl(requestUrl)
    }

    fun applyPreset(current: BrowserSettings, preset: PrivacyPreset): BrowserSettings = when (preset) {
        PrivacyPreset.STANDARD -> current.copy(
            privacyPreset = preset.id,
            adBlockerEnabled = true,
            trackerShield = true,
            thirdPartyCookies = false,
            httpsOnlyMode = true,
            doNotTrack = true,
            stripTrackingOnNavigate = true,
            stripTrackingOnCopy = true,
            trimReferrerHeader = true,
            webrtcPrivacyMode = true,
            blockLocalNetworkAccess = true,
            blockPrivateScreenshots = true,
            bounceTrackingMitigation = true,
            farblingEnabled = false,
            blockHardwareApis = false,
            letterboxingEnabled = false,
            blockAutoplay = true,
            wipeCookiesOnExit = false
        )
        PrivacyPreset.STRICT -> current.copy(
            privacyPreset = preset.id,
            adBlockerEnabled = true,
            trackerShield = true,
            thirdPartyCookies = false,
            httpsOnlyMode = true,
            doNotTrack = true,
            stripTrackingOnNavigate = true,
            stripTrackingOnCopy = true,
            trimReferrerHeader = true,
            webrtcPrivacyMode = true,
            blockLocalNetworkAccess = true,
            blockPrivateScreenshots = true,
            bounceTrackingMitigation = true,
            farblingEnabled = true,
            blockHardwareApis = true,
            letterboxingEnabled = false,
            blockAutoplay = true,
            fingerprintShield = true
        )
        PrivacyPreset.LOCKDOWN -> current.copy(
            privacyPreset = preset.id,
            adBlockerEnabled = true,
            trackerShield = true,
            thirdPartyCookies = false,
            httpsOnlyMode = true,
            doNotTrack = true,
            stripTrackingOnNavigate = true,
            stripTrackingOnCopy = true,
            trimReferrerHeader = true,
            webrtcPrivacyMode = true,
            blockLocalNetworkAccess = true,
            blockPrivateScreenshots = true,
            bounceTrackingMitigation = true,
            farblingEnabled = true,
            blockHardwareApis = true,
            letterboxingEnabled = true,
            blockAutoplay = true,
            fingerprintShield = true,
            wipeCookiesOnExit = true
        )
    }

    fun applyProxyOverride(proxyRule: String) {
        GeckoEngineInfo.applyProxyOverride(proxyRule)
    }

    fun isProxyOverrideSupported(): Boolean = GeckoEngineInfo.isProxyOverrideSupported()

    /**
     * All privacy, tracking, cookie partitioning, WebRTC relay, GPC, fingerprinting, and
     * letterboxing protections are enforced natively inside Mozilla GeckoView so W3C/WHATWG
     * WebIDL prototypes stay 100% unpatched across all windows, iframes, and workers.
     */
    @Suppress("UNUSED_PARAMETER")
    fun buildDocumentStartShieldJs(settings: BrowserSettings, isSandboxed: Boolean): String? = null
}
