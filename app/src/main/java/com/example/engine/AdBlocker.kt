package com.example.engine

/**
 * High-speed built-in ad, tracker, telemetry, and cryptominer domain blocker.
 * Designed for minimal allocations on WebView's IO thread (runs per subresource request).
 */
object AdBlocker {

    private val AD_DOMAINS = hashSetOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "pagead2.googlesyndication.com", "tpc.googlesyndication.com", "securepubads.g.doubleclick.net",
        "pubads.g.doubleclick.net", "adnxs.com", "rubiconproject.com", "pubmatic.com", "openx.net",
        "casalemedia.com", "criteo.com", "criteo.net", "taboola.com", "outbrain.com", "revcontent.com",
        "mgid.com", "zergnet.com", "smartadserver.com", "adroll.com", "advertising.com", "adform.net",
        "mediamath.com", "media.net", "yieldmo.com", "sharethrough.com", "triplelift.com", "indexww.com",
        "33across.com", "lijit.com", "sovrn.com", "appnexus.com", "amazon-adsystem.com",
        "aax.amazon-adsystem.com", "moatads.com", "adsrvr.org", "turn.com", "bidswitch.net",
        "popads.net", "popcash.net", "propellerads.com", "exoclick.com", "juicyads.com",
        "trafficjunky.net", "adsterra.com", "highperformanceformat.com", "profitableratecpm.com",
        "ad-maven.com", "onclickalgo.com", "richpush.co", "pushwoosh.com",
        "coinhive.com", "coin-hive.com", "jsecoin.com", "cryptoloot.pro", "crypto-loot.com",
        "webminepool.com", "minero.cc", "authedmine.com", "miner.pr0gramm.com"
    )

    private val TRACKER_DOMAINS = hashSetOf(
        "google-analytics.com", "googletagmanager.com", "analytics.google.com", "ssl.google-analytics.com",
        "scorecardresearch.com", "hotjar.com", "hotjar.io", "mixpanel.com", "segment.io", "segment.com",
        "amplitude.com", "heap.io", "heapanalytics.com", "fullstory.com", "mouseflow.com", "crazyegg.com",
        "luckyorange.com", "inspectlet.com", "newrelic.com", "nr-data.net", "bugsnag.com", "sentry-cdn.com",
        "bat.bing.com", "connect.facebook.net", "pixel.facebook.com", "tr.snapchat.com", "sc-static.net",
        "analytics.tiktok.com", "ads-twitter.com", "analytics.twitter.com", "px.ads.linkedin.com",
        "snap.licdn.com", "ct.pinterest.com", "analytics.yahoo.com", "clarity.ms", "mc.yandex.ru",
        "metrica.yandex.com", "omtrdc.net", "demdex.net", "everesttech.net", "krxd.net",
        "bluekai.com", "exelator.com", "rlcdn.com", "crwdcntrl.net", "tapad.com",
        "quantserve.com", "chartbeat.net", "chartbeat.com",
        "fpjs.io", "fingerprintjs.com", "onesignal.com", "izooto.com", "subscribers.com"
    )

    private val BLOCKED_PATH_HINTS = arrayOf(
        "/pagead/", "/adsense/", "/adserver/", "/doubleclick/", "/tracking/pixel",
        "/gtag/js", "/fbevents.js", "/prebid.js", "/popunder"
    )

    private val SAFE_FIRST_PARTY_HOSTS = hashSetOf(
        "duckduckgo.com", "wikipedia.org", "wikimedia.org", "wikidata.org", "wiktionary.org",
        "youtube.com", "youtu.be", "googlevideo.com", "ytimg.com", "ggpht.com",
        "gstatic.com", "fonts.googleapis.com", "fonts.gstatic.com"
    )

    /**
     * Walks domain suffixes with O(1) HashSet probes per label level.
     */
    private fun matchesDomainSet(normalizedHost: String, set: HashSet<String>): Boolean {
        if (normalizedHost in set) return true
        var dot = normalizedHost.indexOf('.')
        while (dot != -1 && dot + 1 < normalizedHost.length) {
            val parent = normalizedHost.substring(dot + 1)
            if (parent in set) return true
            dot = normalizedHost.indexOf('.', dot + 1)
        }
        return false
    }

    fun shouldBlock(host: String, path: String = "", blockAds: Boolean, blockTrackers: Boolean): Boolean {
        if ((!blockAds && !blockTrackers) || host.isEmpty()) return false
        val normalized = host.lowercase()
        // Fast O(1)-per-label allowlist bypass for critical search/reference/media CDN hosts
        if (matchesDomainSet(normalized, SAFE_FIRST_PARTY_HOSTS)) return false
        if (blockAds && matchesDomainSet(normalized, AD_DOMAINS)) return true
        if (blockTrackers && matchesDomainSet(normalized, TRACKER_DOMAINS)) return true
        if (blockAds && path.length >= 8) {
            for (hint in BLOCKED_PATH_HINTS) {
                if (path.indexOf(hint, ignoreCase = true) != -1) return true
            }
        }
        return false
    }

    private fun registrableDomain(host: String): String {
        val lastDot = host.lastIndexOf('.')
        if (lastDot <= 0) return host.lowercase()
        val prevDot = host.lastIndexOf('.', lastDot - 1)
        return (if (prevDot >= 0) host.substring(prevDot + 1) else host).lowercase()
    }

    fun isThirdPartyScriptBlocked(pageHost: String, reqHost: String, path: String): Boolean {
        val qIdx = path.indexOf('?')
        val end = if (qIdx >= 0) qIdx else path.length
        val looksLikeScript = (end >= 3 && path.regionMatches(end - 3, ".js", 0, 3, ignoreCase = true)) ||
            (end >= 4 && path.regionMatches(end - 4, ".mjs", 0, 4, ignoreCase = true))
        if (!looksLikeScript || reqHost.isEmpty() || pageHost.isEmpty()) return false
        val reqNorm = reqHost.lowercase()
        if (registrableDomain(reqNorm) == registrableDomain(pageHost)) return false
        if (matchesDomainSet(reqNorm, SAFE_FIRST_PARTY_HOSTS)) return false
        return true
    }

    fun blockedResponseMime(path: String): String {
        val qIdx = path.indexOf('?')
        val end = if (qIdx >= 0) qIdx else path.length
        return when {
            (end >= 3 && path.regionMatches(end - 3, ".js", 0, 3, ignoreCase = true)) ||
                path.indexOf("/gtag/js", ignoreCase = true) != -1 -> "application/javascript"
            end >= 4 && path.regionMatches(end - 4, ".css", 0, 4, ignoreCase = true) -> "text/css"
            end >= 5 && path.regionMatches(end - 5, ".json", 0, 5, ignoreCase = true) -> "application/json"
            else -> "text/plain"
        }
    }

    // Precision cosmetic hiding: strictly scoped to unambiguous ad network containers
    val COSMETIC_HIDE_JS = """
        (function(){
          try {
            if (document.getElementById('__mobcob_ad_cosmetic')) return;
            var s = document.createElement('style');
            s.id = '__mobcob_ad_cosmetic';
            s.textContent = [
              'ins.adsbygoogle',
              '[id^="google_ads_iframe"]',
              '[id^="div-gpt-ad"]',
              'iframe[src*="doubleclick.net"], iframe[src*="googlesyndication.com"]',
              '.taboola-widget, #taboola-below-article-thumbnails, .OUTBRAIN'
            ].join(',') + ' { display: none !important; visibility: hidden !important; height: 0 !important; }';
            (document.head || document.documentElement).appendChild(s);
          } catch(e){}
        })();
    """.trimIndent()
}
