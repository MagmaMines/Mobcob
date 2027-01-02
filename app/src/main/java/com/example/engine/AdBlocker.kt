package com.example.engine

/**
 * AdblockerPro-grade ad, tracker, telemetry, annoyance, and cryptominer blocker.
 * Used natively by the Chromium (AndroidX WebKit) network request filter.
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
        "hilltopads.net", "monetag.com", "clickadu.com", "galaksion.com", "evadav.com",
        "adcash.com", "adcolony.com", "unityads.unity3d.com", "vungle.com", "inmobi.com",
        "applovin.com", "ironsrc.com", "chartboost.com", "tapjoy.com", "mopub.com",
        "teads.tv", "spotxchange.com", "stickyadstv.com", "tremorhub.com", "kargo.com",
        "undertone.com", "gumgum.com", "seedtag.com", "nativo.com", "connatix.com",
        "coinhive.com", "coin-hive.com", "jsecoin.com", "cryptoloot.pro", "crypto-loot.com",
        "webminepool.com", "minero.cc", "authedmine.com", "miner.pr0gramm.com", "moneroocean.stream"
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
        "quantserve.com", "chartbeat.net", "chartbeat.com", "branch.io", "app.link",
        "adjust.com", "appsflyer.com", "kochava.com", "singular.net", "tenjin.io",
        "fpjs.io", "fingerprintjs.com", "onesignal.com", "izooto.com", "subscribers.com",
        "permutive.com", "lotame.com", "zeotap.com", "liveramp.com", "agkn.com",
        "doubleverify.com", "adsafeprotected.com", "integralads.com", "comscore.com"
    )

    private val BLOCKED_PATH_HINTS = arrayOf(
        "/pagead/", "/adsense/", "/adserver/", "/doubleclick/", "/tracking/pixel",
        "/gtag/js", "/fbevents.js", "/prebid.js", "/popunder", "/popads",
        "/ad-banner", "/native-ads", "/cryptonight"
    )

    private val SAFE_FIRST_PARTY_HOSTS = hashSetOf(
        "duckduckgo.com", "wikipedia.org", "wikimedia.org", "wikidata.org", "wiktionary.org",
        "youtube.com", "youtu.be", "googlevideo.com", "ytimg.com", "ggpht.com",
        "gstatic.com", "fonts.googleapis.com", "fonts.gstatic.com",
        "translate.google.com", "translate.googleapis.com",
        "cdnjs.cloudflare.com", "jsdelivr.net", "unpkg.com",
        "fonts.bunny.net", "fonts.cdnfonts.com", "use.typekit.net", "p.typekit.net",
        "fonts.adobe.com", "use.fontawesome.com", "kit.fontawesome.com",
        "ka-f.fontawesome.com", "pro.fontawesome.com", "rsms.me",
        "fast.fonts.net", "hello.myfonts.net", "cloud.typography.com", "fonts.net",
        "ajax.googleapis.com", "code.jquery.com", "stackpath.bootstrapcdn.com",
        "maxcdn.bootstrapcdn.com", "cdn.tailwindcss.com", "cdn.shopify.com",
        "assets.vercel.com", "maxst.icons8.com",
        "webcontainer.io", "webcontainer-api.io", "staticblitz.com",
        "w-corp-staticblitz.com", "w-credentialless-staticblitz.com",
        "stackblitz.com", "stackblitz.io", "esm.sh", "pyodide.org",
        "beyoneer.xyz", "github.com", "githubusercontent.com", "githubassets.com",
        "gitlab.com", "cloudflare.com", "workers.dev", "pages.dev",
        "netlify.app", "vercel.app", "emkc.org", "judge0.com",
        "rapidapi.com", "pypi.org", "pythonhosted.org", "npmjs.org", "npmjs.com"
    )

    private val CNAME_TRACKER_PREFIXES = arrayOf(
        "smetrics.", "metrics.", "telemetry.", "analytics.", "adservice.",
        "tr.", "pixel.", "beacons.", "track.", "tracking."
    )

    fun totalRuleCount(): Int =
        AD_DOMAINS.size + TRACKER_DOMAINS.size + BLOCKED_PATH_HINTS.size + CNAME_TRACKER_PREFIXES.size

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
        if (matchesDomainSet(normalized, SAFE_FIRST_PARTY_HOSTS)) return false
        if (blockAds && matchesDomainSet(normalized, AD_DOMAINS)) return true
        if (blockTrackers && matchesDomainSet(normalized, TRACKER_DOMAINS)) return true
        if (blockTrackers && normalized.count { it == '.' } >= 2) {
            for (prefix in CNAME_TRACKER_PREFIXES) {
                if (normalized.startsWith(prefix)) return true
            }
        }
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

    // AdblockerPro cosmetic selector hiding (CSS-only, zero JS global mutations)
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
              '[data-ad-slot], [data-google-query-id]',
              'iframe[src*="doubleclick.net"], iframe[src*="googlesyndication.com"], iframe[src*="adnxs.com"]',
              '.taboola-widget, #taboola-below-article-thumbnails, .OUTBRAIN, [data-widget-id^="taboola"]',
              '.sponsored-ad, .ad-banner-wrap, amp-ad'
            ].join(',') + ' { display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; }';
            (document.head || document.documentElement).appendChild(s);
          } catch(e){}
        })();
    """.trimIndent()
}
