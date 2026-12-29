package com.example.engine

/**
 * Built-in ad, tracker, telemetry, and cryptominer domain blocker.
 * Keeps cosmetic CSS conservative so sites like DuckDuckGo and Wikipedia never lose layout elements.
 */
object AdBlocker {

    private val AD_AND_TRACKER_DOMAINS = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "pagead2.googlesyndication.com", "tpc.googlesyndication.com", "securepubads.g.doubleclick.net",
        "pubads.g.doubleclick.net", "adnxs.com", "rubiconproject.com", "pubmatic.com", "openx.net",
        "casalemedia.com", "criteo.com", "criteo.net", "taboola.com", "outbrain.com", "revcontent.com",
        "mgid.com", "zergnet.com", "smartadserver.com", "adroll.com", "advertising.com", "adform.net",
        "mediamath.com", "media.net", "yieldmo.com", "sharethrough.com", "triplelift.com", "indexww.com",
        "33across.com", "lijit.com", "sovrn.com", "appnexus.com", "amazon-adsystem.com",
        "aax.amazon-adsystem.com", "moatads.com", "adsrvr.org", "turn.com", "bidswitch.net",
        "quantserve.com", "chartbeat.net", "chartbeat.com", "popads.net", "popcash.net", "propellerads.com",
        "exoclick.com", "juicyads.com", "trafficjunky.net", "adsterra.com", "highperformanceformat.com",
        "profitableratecpm.com", "ad-maven.com", "onclickalgo.com", "richpush.co", "pushwoosh.com",

        "google-analytics.com", "googletagmanager.com", "analytics.google.com", "ssl.google-analytics.com",
        "scorecardresearch.com", "hotjar.com", "hotjar.io", "mixpanel.com", "segment.io", "segment.com",
        "amplitude.com", "heap.io", "heapanalytics.com", "fullstory.com", "mouseflow.com", "crazyegg.com",
        "luckyorange.com", "inspectlet.com", "newrelic.com", "nr-data.net", "bugsnag.com", "sentry-cdn.com",
        "bat.bing.com", "connect.facebook.net", "pixel.facebook.com", "tr.snapchat.com", "sc-static.net",
        "analytics.tiktok.com", "ads-twitter.com", "analytics.twitter.com", "px.ads.linkedin.com",
        "snap.licdn.com", "ct.pinterest.com", "analytics.yahoo.com", "clarity.ms", "mc.yandex.ru",
        "metrica.yandex.com", "omtrdc.net", "demdex.net", "everesttech.net", "krxd.net",
        "bluekai.com", "exelator.com", "rlcdn.com", "crwdcntrl.net", "tapad.com",

        "coinhive.com", "coin-hive.com", "jsecoin.com", "cryptoloot.pro", "crypto-loot.com",
        "webminepool.com", "minero.cc", "authedmine.com", "miner.pr0gramm.com",

        "fpjs.io", "fingerprintjs.com", "onesignal.com", "izooto.com", "subscribers.com"
    )

    private val BLOCKED_PATH_HINTS = listOf(
        "/pagead/", "/adsense/", "/adserver/", "/doubleclick/", "/tracking/pixel",
        "/gtag/js", "/fbevents.js", "/prebid.js", "/popunder"
    )

    private val SAFE_FIRST_PARTY_HOSTS = setOf(
        "duckduckgo.com", "wikipedia.org", "wikimedia.org", "wikidata.org", "wiktionary.org",
        "youtube.com", "youtu.be", "googlevideo.com", "ytimg.com", "ggpht.com",
        "gstatic.com", "fonts.googleapis.com", "fonts.gstatic.com"
    )

    fun shouldBlock(host: String, path: String = "", blockAds: Boolean, blockTrackers: Boolean): Boolean {
        if (!blockAds && !blockTrackers) return false
        val normalized = host.lowercase()
        // Fast allowlist bypass for critical reference/search/media CDN hosts
        if (SAFE_FIRST_PARTY_HOSTS.any { normalized == it || normalized.endsWith(".$it") }) {
            return false
        }
        var current = normalized
        while (current.contains('.')) {
            if (current in AD_AND_TRACKER_DOMAINS) return true
            current = current.substringAfter('.')
        }
        if (blockAds && path.isNotEmpty()) {
            val lowerPath = path.lowercase()
            if (BLOCKED_PATH_HINTS.any { lowerPath.contains(it) }) return true
        }
        return false
    }

    private fun registrableDomain(host: String): String {
        val parts = host.lowercase().split('.').filter { it.isNotBlank() }
        return if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host.lowercase()
    }

    fun isThirdPartyScriptBlocked(pageHost: String, reqHost: String, path: String): Boolean {
        val lowerPath = path.lowercase().substringBefore('?')
        val looksLikeScript = lowerPath.endsWith(".js") || lowerPath.endsWith(".mjs")
        if (!looksLikeScript) return false
        val reqNorm = reqHost.lowercase()
        val pageNorm = pageHost.lowercase()
        if (reqNorm.isBlank() || pageNorm.isBlank()) return false
        if (registrableDomain(reqNorm) == registrableDomain(pageNorm)) return false
        if (SAFE_FIRST_PARTY_HOSTS.any { reqNorm == it || reqNorm.endsWith(".$it") }) return false
        return true
    }

    fun blockedResponseMime(path: String): String {
        val lower = path.lowercase().substringBefore('?')
        return when {
            lower.endsWith(".js") || lower.contains("/gtag/js") -> "application/javascript"
            lower.endsWith(".css") -> "text/css"
            lower.endsWith(".json") -> "application/json"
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
