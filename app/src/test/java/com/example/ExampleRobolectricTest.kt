package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BrowserSettings
import com.example.data.ContextPanelTarget
import com.example.data.ContextTargetKind
import com.example.data.PageErrorKind
import com.example.data.PageErrorState
import com.example.engine.MobcobWebViewFactory
import com.example.engine.RiskLevel
import com.example.engine.SecurityScanner
import com.example.engine.UrlHelper
import com.example.ui.components.resolveContextTargets
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `youtube with many blocked ad requests is marked safe`() {
    val assessment = SecurityScanner.scanUrl(
      url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      blockedTrackerCount = 24
    )
    assertEquals(RiskLevel.SAFE, assessment.level)
    assertTrue(assessment.tags.contains("24 blocked"))
  }

  @Test
  fun `unencrypted http link triggers caution only when scanned`() {
    val assessment = SecurityScanner.scanUrl(
      url = "http://example.com/test",
      blockedTrackerCount = 0
    )
    assertEquals(RiskLevel.CAUTION, assessment.level)
  }

  @Test
  fun `safety alert banner is disabled by default while app handoff and adblocker remain on`() {
    val defaults = BrowserSettings()
    assertFalse(defaults.safetyAlertsEnabled)
    assertTrue(defaults.openLinksInApps)
    assertTrue(defaults.adBlockerEnabled)
    assertEquals(com.example.data.BrowserEngine.CHROMIUM.id, defaults.browserEngine)
  }

  @Test
  fun `strip tracking params preserves video id and clean url`() {
    val cleaned = UrlHelper.stripTrackingParams("https://youtu.be/abc123?si=trackme&t=12")
    assertEquals("https://youtu.be/abc123?t=12", cleaned)
  }

  @Test
  fun `wikipedia linked image resolves open new tab preview and save consistently to image cdn`() {
    val target = ContextPanelTarget(
      kind = ContextTargetKind.IMAGE,
      url = "//upload.wikimedia.org/wikipedia/commons/thumb/a/a7/Sample.jpg/440px-Sample.jpg",
      pageLinkUrl = "/wiki/File:Sample.jpg",
      pageUrl = "https://en.wikipedia.org/wiki/Sample"
    )
    val resolved = resolveContextTargets(target)
    val expectedCdn = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/a7/Sample.jpg/440px-Sample.jpg"
    assertEquals(expectedCdn, resolved.openUrl)
    assertEquals(expectedCdn, resolved.newTabUrl)
    assertEquals(expectedCdn, resolved.downloadUrl)
    assertEquals("https://en.wikipedia.org/wiki/File:Sample.jpg", resolved.wrappedLinkUrl)
  }

  @Test
  fun `normalizeWebUrl resolves protocol relative and site relative links`() {
    assertEquals(
      "https://upload.wikimedia.org/test.png",
      MobcobWebViewFactory.normalizeWebUrl("//upload.wikimedia.org/test.png", "https://en.wikipedia.org/wiki/Main")
    )
    assertEquals(
      "https://en.wikipedia.org/wiki/File:A.png",
      MobcobWebViewFactory.normalizeWebUrl("/wiki/File:A.png", "https://en.wikipedia.org/wiki/Main")
    )
  }

  @Test
  fun `page error state supports retrying flag cleanly`() {
    val err = PageErrorState(kind = PageErrorKind.OFFLINE, failedUrl = "https://example.com")
    val retrying = err.copy(isRetrying = true)
    assertFalse(err.isRetrying)
    assertTrue(retrying.isRetrying)
    assertEquals("https://example.com", retrying.failedUrl)
  }

  @Test
  fun `youtube and google oauth continue redirects stay inside mobcob`() {
    val continueTarget = android.net.Uri.parse("https://m.youtube.com/signin?action_handle_signin=true&continue=https://m.youtube.com/")
    assertFalse(
      com.example.engine.ExternalAppRouter.isEligibleForExternalAppHandoff(
        "https://accounts.google.com/ServiceLogin?continue=https://m.youtube.com/",
        continueTarget
      )
    )
    assertFalse(
      com.example.engine.ExternalAppRouter.isEligibleForExternalAppHandoff(
        "https://accounts.google.com/CheckCookie",
        android.net.Uri.parse("https://www.youtube.com/")
      )
    )
    assertFalse(
      com.example.engine.ExternalAppRouter.isEligibleForExternalAppHandoff(
        "https://example.com/",
        android.net.Uri.parse("https://app.example.org/auth/callback?code=123&state=abc")
      )
    )
    assertTrue(
      com.example.engine.ExternalAppRouter.isEligibleForExternalAppHandoff(
        "https://news.ycombinator.com/",
        android.net.Uri.parse("https://open.spotify.com/track/12345")
      )
    )
  }

  @Test
  fun `per host cookie blocking matches subdomains cleanly`() {
    com.example.engine.WebPlatformBridge.clearAllBlockedHosts()
    com.example.engine.WebPlatformBridge.setHostCookieBlocked("www.Example.com", null, blocked = true)
    assertTrue(com.example.engine.WebPlatformBridge.isCookieBlockedForHost("example.com"))
    assertTrue(com.example.engine.WebPlatformBridge.isCookieBlockedForHost("sub.example.com"))
    assertFalse(com.example.engine.WebPlatformBridge.isCookieBlockedForHost("other.org"))
    com.example.engine.WebPlatformBridge.setHostCookieBlocked("example.com", null, blocked = false)
    assertFalse(com.example.engine.WebPlatformBridge.isCookieBlockedForHost("example.com"))
  }

  @Test
  fun `adblocker returns false immediately when both ad and tracker shields are off and separates rules`() {
    assertFalse(
      com.example.engine.AdBlocker.shouldBlock(
        host = "doubleclick.net",
        path = "/pagead/js/adsbygoogle.js",
        blockAds = false,
        blockTrackers = false
      )
    )
    assertTrue(
      com.example.engine.AdBlocker.shouldBlock(
        host = "sub.doubleclick.net",
        path = "/pagead/js/adsbygoogle.js",
        blockAds = true,
        blockTrackers = false
      )
    )
    assertFalse(
      com.example.engine.AdBlocker.shouldBlock(
        host = "google-analytics.com",
        path = "/analytics.js",
        blockAds = true,
        blockTrackers = false
      )
    )
    assertTrue(
      com.example.engine.AdBlocker.shouldBlock(
        host = "google-analytics.com",
        path = "/analytics.js",
        blockAds = false,
        blockTrackers = true
      )
    )
    assertFalse(
      com.example.engine.AdBlocker.shouldBlock(
        host = "i.ytimg.com",
        path = "/vi/abc/hqdefault.jpg",
        blockAds = true,
        blockTrackers = true
      )
    )
  }

  @Test
  fun `distributed memory manager caps per tab ram safely and respects battery saver`() {
    assertEquals(
      3072,
      com.example.engine.DistributedMemoryManager.computeEffectivePerTabCapMb(
        requestedLimitMb = 3072,
        deviceTotalMb = 12288L,
        deviceAvailableMb = 6144L,
        liveWorkers = 1
      )
    )
    assertEquals(
      2,
      com.example.engine.DistributedMemoryManager.resolveRecommendedWorkerLimit(
        requestedWorkers = 6,
        isBatterySaverActive = true,
        isLowMemory = false
      )
    )
    assertEquals(
      1,
      com.example.engine.DistributedMemoryManager.resolveRecommendedWorkerLimit(
        requestedWorkers = 6,
        isBatterySaverActive = false,
        isLowMemory = true
      )
    )
  }

  @Test
  fun `localhost and RFC1918 LAN servers are allowed over http while public hosts upgrade to https`() {
    assertTrue(UrlHelper.isLocalhostUrl("http://localhost:3000"))
    assertTrue(UrlHelper.isLocalhostUrl("http://app.localhost:8080"))
    assertTrue(UrlHelper.isLocalhostUrl("http://127.0.0.1:5173"))
    assertTrue(UrlHelper.isLocalhostUrl("http://0.0.0.0:8000"))
    assertTrue(UrlHelper.isLocalhostUrl("http://192.168.1.42:8080"))
    assertTrue(UrlHelper.isLocalhostUrl("http://10.0.0.5:3000"))
    assertTrue(UrlHelper.isLocalhostUrl("http://172.16.0.10:9000"))
    assertFalse(UrlHelper.isLocalhostUrl("http://172.32.0.1"))
    assertFalse(UrlHelper.isLocalhostUrl("http://8.8.8.8"))
    assertFalse(UrlHelper.isLocalhostUrl("http://example.com"))

    assertEquals(
      "http://192.168.1.42:8080",
      UrlHelper.resolveUserInput("192.168.1.42:8080", "DUCKDUCKGO", httpsOnly = true)
    )
    assertEquals(
      "https://example.com/test",
      UrlHelper.resolveUserInput("http://example.com/test", "DUCKDUCKGO", httpsOnly = true)
    )
  }

  @Test
  fun `adblockerPro blocks extended trackers miners and prebid paths while keeping high rule count`() {
    assertTrue(com.example.engine.AdBlocker.totalRuleCount() >= 50)
    assertTrue(
      com.example.engine.AdBlocker.shouldBlock(
        host = "script.hotjar.com",
        path = "/modules.js",
        blockAds = false,
        blockTrackers = true
      )
    )
    assertTrue(
      com.example.engine.AdBlocker.shouldBlock(
        host = "coinhive.com",
        path = "/lib/coinhive.min.js",
        blockAds = true,
        blockTrackers = true
      )
    )
    assertTrue(
      com.example.engine.AdBlocker.shouldBlock(
        host = "cdn.example.org",
        path = "/assets/prebid.js",
        blockAds = true,
        blockTrackers = false
      )
    )
  }

  @Test
  fun `security scanner flags phishing domains data html and double extension malware downloads`() {
    val phishing = SecurityScanner.scanUrl("https://login-verify-bank.xyz/signin")
    assertEquals(RiskLevel.DANGER, phishing.level)

    val dataPhish = SecurityScanner.scanUrl("data:text/html,<html>fake</html>")
    assertEquals(RiskLevel.DANGER, dataPhish.level)

    val doubleExt = SecurityScanner.scanDownload(
      url = "https://files.example.org/dl",
      fileName = "invoice.pdf.apk",
      mimeType = "application/vnd.android.package-archive"
    )
    assertEquals(RiskLevel.DANGER, doubleExt.level)
  }

  @Test
  fun `google translate pages remain inside mobcob for normal back navigation`() {
    assertFalse(
      com.example.engine.ExternalAppRouter.isEligibleForExternalAppHandoff(
        "https://en.wikipedia.org/wiki/Kotlin",
        android.net.Uri.parse("https://translate.google.com/translate?sl=auto&tl=en&u=https%3A%2F%2Fen.wikipedia.org%2Fwiki%2FKotlin")
      )
    )
  }

  @Test
  fun `security audit dao supports insert status update delete and clear`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.MobcobDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val dao = db.securityAuditDao()
      val id = kotlinx.coroutines.runBlocking {
        dao.insert(
          com.example.data.SecurityAuditEntity(
            url = "https://evil-test.xyz/phish",
            host = "evil-test.xyz",
            title = "evil-test.xyz",
            riskLevel = "DANGER",
            summary = "Suspicious domain",
            reasons = "Risky TLD .xyz",
            sandboxActions = "Blocked navigator.geolocation access",
            status = "SANDBOXED"
          )
        )
      }
      val list1 = kotlinx.coroutines.runBlocking { dao.getAll().first() }
      assertEquals(1, list1.size)
      assertEquals("SANDBOXED", list1.first().status)

      kotlinx.coroutines.runBlocking { dao.updateStatus(id, "WATCHED_BY_USER") }
      val list2 = kotlinx.coroutines.runBlocking { dao.getAll().first() }
      assertEquals("WATCHED_BY_USER", list2.first().status)

      kotlinx.coroutines.runBlocking { dao.deleteById(id) }
      assertTrue(kotlinx.coroutines.runBlocking { dao.getAll().first() }.isEmpty())

      kotlinx.coroutines.runBlocking {
        dao.insert(
          com.example.data.SecurityAuditEntity(
            url = "https://a.xyz",
            host = "a.xyz",
            title = "a.xyz",
            riskLevel = "CAUTION",
            summary = "Test",
            reasons = "TLD",
            sandboxActions = "",
            status = "SANDBOXED"
          )
        )
        dao.clearAll()
      }
      assertTrue(kotlinx.coroutines.runBlocking { dao.getAll().first() }.isEmpty())
    } finally {
      db.close()
    }
  }

  @Test
  fun `chromium engine uses single official engine and distinct isolated profiles`() {
    val engines = com.example.data.BrowserEngine.entries
    assertEquals(1, engines.size)
    assertEquals(com.example.data.BrowserEngine.CHROMIUM, engines.first())

    val defaultProfile = com.example.engine.ChromiumEngineInfo.profileNameFor(isPrivate = false, isSandboxed = false)
    val privateProfile = com.example.engine.ChromiumEngineInfo.profileNameFor(isPrivate = true, isSandboxed = false)
    val sandboxProfile = com.example.engine.ChromiumEngineInfo.profileNameFor(isPrivate = false, isSandboxed = true)
    assertTrue(defaultProfile != privateProfile)
    assertTrue(defaultProfile != sandboxProfile)
    assertTrue(privateProfile != sandboxProfile)
  }

  @Test
  fun `cross origin isolated origin rule rejects wildcards and public http`() {
    assertEquals(
      "https://example.com",
      com.example.engine.ChromiumEngineInfo.originRuleForUrl("https://example.com/app?x=1")
    )
    assertEquals(
      "https://app.example.com:8443",
      com.example.engine.ChromiumEngineInfo.originRuleForUrl("https://app.example.com:8443/editor")
    )
    assertEquals(
      "http://localhost:3000",
      com.example.engine.ChromiumEngineInfo.originRuleForUrl("http://localhost:3000/wasm")
    )
    assertEquals(
      "http://127.0.0.1:8080",
      com.example.engine.ChromiumEngineInfo.originRuleForUrl("http://127.0.0.1:8080/")
    )
    assertEquals(null, com.example.engine.ChromiumEngineInfo.originRuleForUrl("*"))
    assertEquals(null, com.example.engine.ChromiumEngineInfo.originRuleForUrl("https://*.example.com"))
    assertEquals(null, com.example.engine.ChromiumEngineInfo.originRuleForUrl("http://example.com/insecure"))
    assertEquals(null, com.example.engine.ChromiumEngineInfo.originRuleForUrl("about:blank"))
  }

  @Test
  fun `privacy shield blocks public to lan probes applies presets and detects bounce trackers`() {
    assertTrue(
      com.example.engine.PrivacyShieldEngine.isLocalNetworkSubresourceBlocked(
        "https://example.com/page",
        "http://192.168.1.1/router"
      )
    )
    assertTrue(
      com.example.engine.PrivacyShieldEngine.isLocalNetworkSubresourceBlocked(
        "https://example.com/page",
        "http://127.0.0.1:9222/json"
      )
    )
    assertFalse(
      com.example.engine.PrivacyShieldEngine.isLocalNetworkSubresourceBlocked(
        "http://localhost:3000/app",
        "http://localhost:3000/api/data"
      )
    )
    assertFalse(
      com.example.engine.PrivacyShieldEngine.isLocalNetworkSubresourceBlocked(
        "https://example.com/page",
        "https://cdn.example.com/style.css"
      )
    )

    val balanced = com.example.engine.PrivacyShieldEngine.applyPreset(BrowserSettings(), com.example.data.PrivacyPreset.STANDARD)
    assertFalse(balanced.farblingEnabled)
    assertTrue(balanced.blockLocalNetworkAccess)
    assertTrue(balanced.stripTrackingOnNavigate)

    val lockdown = com.example.engine.PrivacyShieldEngine.applyPreset(BrowserSettings(), com.example.data.PrivacyPreset.LOCKDOWN)
    assertTrue(lockdown.farblingEnabled)
    assertTrue(lockdown.blockHardwareApis)
    assertTrue(lockdown.letterboxingEnabled)
    assertTrue(lockdown.wipeCookiesOnExit)

    assertTrue(com.example.engine.PrivacyShieldEngine.isKnownBounceTrackerHost("l.facebook.com"))
    assertFalse(com.example.engine.PrivacyShieldEngine.isKnownBounceTrackerHost("en.wikipedia.org"))
  }

  @Test
  fun `adblocker catches cname tracker subdomains without blocking cdn fonts`() {
    assertTrue(com.example.engine.AdBlocker.shouldBlock("smetrics.example.com", "/b/ss/test", blockAds = false, blockTrackers = true))
    assertTrue(com.example.engine.AdBlocker.shouldBlock("telemetry.someapp.io", "/collect", blockAds = false, blockTrackers = true))
    assertFalse(com.example.engine.AdBlocker.shouldBlock("fonts.googleapis.com", "/css2?family=Inter", blockAds = true, blockTrackers = true))
    assertFalse(com.example.engine.AdBlocker.shouldBlock("fonts.gstatic.com", "/s/inter/v1/font.woff2", blockAds = true, blockTrackers = true))
    assertFalse(com.example.engine.AdBlocker.shouldBlock("cdnjs.cloudflare.com", "/ajax/libs/font.css", blockAds = true, blockTrackers = true))
  }

  @Test
  fun `multi account container profiles are strictly distinct`() {
    val names = buildSet {
      com.example.data.TabContainer.entries.forEach {
        add(com.example.engine.ChromiumEngineInfo.profileNameFor(false, false, it.id))
      }
      add(com.example.engine.ChromiumEngineInfo.profileNameFor(true, false))
      add(com.example.engine.ChromiumEngineInfo.profileNameFor(false, true))
    }
    assertEquals(com.example.data.TabContainer.entries.size + 2, names.size)
  }

  @Test
  fun `shouldInterceptRequest page url lookup works without touching webview`() {
    val tabId = "tab-io-thread-test"
    MobcobWebViewFactory.clearTabPageUrl(tabId)
    assertEquals(
      "https://referer.example.com/",
      MobcobWebViewFactory.resolvePageUrlForRequest(tabId, "https://referer.example.com/")
    )
    MobcobWebViewFactory.setTabPageUrl(tabId, "https://public.example.org/article")
    val resolvedPublic = MobcobWebViewFactory.resolvePageUrlForRequest(tabId, null)
    assertEquals("https://public.example.org/article", resolvedPublic)
    assertTrue(
      com.example.engine.PrivacyShieldEngine.isLocalNetworkSubresourceBlocked(
        resolvedPublic,
        "http://192.168.1.1/admin"
      )
    )
    MobcobWebViewFactory.clearTabPageUrl(tabId)
    assertEquals(null, MobcobWebViewFactory.resolvePageUrlForRequest(tabId, null))
  }

  @Test
  fun `legitimate xyz domains and standalone tlds are not unfairly flagged suspicious`() {
    val beyoneer = SecurityScanner.scanUrl("https://beyoneer.xyz")
    assertEquals(RiskLevel.SAFE, beyoneer.level)
    assertTrue(beyoneer.reasons.isEmpty())

    val standaloneClick = SecurityScanner.scanUrl("https://example.click")
    assertEquals(RiskLevel.SAFE, standaloneClick.level)

    val realPhish = SecurityScanner.scanUrl("https://login-verify-bank.xyz/signin")
    assertEquals(RiskLevel.DANGER, realPhish.level)
  }

  @Test
  fun `adblocker never blocks webcontainer runtime or dev cdn hosts`() {
    assertFalse(com.example.engine.AdBlocker.shouldBlock("abc.w-corp-staticblitz.com", "/headless.js", true, true))
    assertFalse(com.example.engine.AdBlocker.shouldBlock("metrics.webcontainer.io", "/boot.wasm", true, true))
    assertFalse(com.example.engine.AdBlocker.shouldBlock("esm.sh", "/react@18", true, true))
    assertFalse(com.example.engine.AdBlocker.shouldBlock("staticblitz.com", "/runtime.js", true, true))
  }

  @Test
  fun `isolation bridge parses static _headers rules matches paths and rejects html fallback`() {
    val parsed = com.example.engine.CrossOriginIsolationBridge.parseHeadersFile(
      """
      # Global isolation headers
      /*
        Cross-Origin-Opener-Policy: same-origin
        Cross-Origin-Embedder-Policy: require-corp
      /workspace/*
        Cross-Origin-Embedder-Policy: credentialless
      """.trimIndent()
    )
    assertEquals(2, parsed.size)
    val rootMatched = com.example.engine.CrossOriginIsolationBridge.resolveHeadersRulesForPath(parsed, "/index.html")
    assertEquals("same-origin", rootMatched["Cross-Origin-Opener-Policy"])
    assertEquals("require-corp", rootMatched["Cross-Origin-Embedder-Policy"])

    val workspaceMatched = com.example.engine.CrossOriginIsolationBridge.resolveHeadersRulesForPath(parsed, "/workspace/project-1")
    assertEquals("same-origin", workspaceMatched["Cross-Origin-Opener-Policy"])
    assertEquals("credentialless", workspaceMatched["Cross-Origin-Embedder-Policy"])

    val html404 = com.example.engine.CrossOriginIsolationBridge.parseHeadersFile("<!DOCTYPE html><html><body>404</body></html>")
    assertTrue(html404.isEmpty())
  }

  @Test
  fun `indie startup tlds and deep subdomains are never flagged suspicious`() {
    listOf(
      "https://app.top",
      "https://login.indie-startup.click",
      "https://v2.preview.edge.workers.dev",
      "https://studio.beyoneer.xyz/workspace"
    ).forEach { url ->
      val result = SecurityScanner.scanUrl(url)
      assertEquals("Expected SAFE for $url", RiskLevel.SAFE, result.level)
      assertTrue("Expected no penalty reasons for $url: ${result.reasons}", result.reasons.isEmpty())
    }
  }

  @Test
  fun `permission probe detector flags http third party frames and rapid bursts`() {
    SecurityScanner.clearPermissionProbeHistory()

    val sameOriginHttps = SecurityScanner.assessPermissionProbe(
      requestingOriginUrl = "https://meet.beyoneer.xyz",
      topLevelPageUrl = "https://beyoneer.xyz/call",
      permissionType = "Camera",
      nowMs = 1_000L
    )
    assertFalse(sameOriginHttps.isSuspicious)

    val httpProbe = SecurityScanner.assessPermissionProbe(
      requestingOriginUrl = "http://insecure-app.example",
      topLevelPageUrl = "http://insecure-app.example/cam",
      permissionType = "Camera",
      nowMs = 2_000L
    )
    assertTrue(httpProbe.isSuspicious)
    assertEquals(RiskLevel.DANGER, httpProbe.level)

    val thirdPartyProbe = SecurityScanner.assessPermissionProbe(
      requestingOriginUrl = "https://tracker-ad.example",
      topLevelPageUrl = "https://news.example.org/article",
      permissionType = "Location",
      nowMs = 3_000L
    )
    assertTrue(thirdPartyProbe.isSuspicious)
    assertEquals(RiskLevel.CAUTION, thirdPartyProbe.level)

    val rapidSecond = SecurityScanner.assessPermissionProbe(
      requestingOriginUrl = "https://meet.beyoneer.xyz",
      topLevelPageUrl = "https://beyoneer.xyz/call",
      permissionType = "Location",
      nowMs = 5_000L
    )
    assertTrue(rapidSecond.isSuspicious)
    SecurityScanner.clearPermissionProbeHistory()
  }

  @Test
  fun `service worker script fetch header is detected case insensitively`() {
    val swReq = object : android.webkit.WebResourceRequest {
      override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://beyoneer.xyz/sw.js")
      override fun isForMainFrame(): Boolean = false
      override fun isRedirect(): Boolean = false
      override fun hasGesture(): Boolean = false
      override fun getMethod(): String = "GET"
      override fun getRequestHeaders(): Map<String, String> = mapOf("service-worker" to "script")
    }
    val normalReq = object : android.webkit.WebResourceRequest {
      override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://beyoneer.xyz/app.js")
      override fun isForMainFrame(): Boolean = false
      override fun isRedirect(): Boolean = false
      override fun hasGesture(): Boolean = false
      override fun getMethod(): String = "GET"
      override fun getRequestHeaders(): Map<String, String> = emptyMap()
    }
    assertTrue(com.example.engine.WebPlatformBridge.isServiceWorkerScriptRequest(swReq))
    assertFalse(com.example.engine.WebPlatformBridge.isServiceWorkerScriptRequest(normalReq))
  }

  @Test
  fun `cross origin isolation bridge converts coop coep and webcontainer iframe coep to document isolation policy`() {
    assertEquals(
      "isolate-and-require-corp",
      com.example.engine.CrossOriginIsolationBridge.computeDocumentIsolationPolicy(
        coopHeader = "same-origin",
        coepHeader = "require-corp",
        existingDipHeader = null,
        isMainFrame = true,
        parentIsolated = false,
        url = "https://beyoneer.xyz/"
      )
    )
    assertEquals(
      "isolate-and-credentialless",
      com.example.engine.CrossOriginIsolationBridge.computeDocumentIsolationPolicy(
        coopHeader = "same-origin; report-to=\"coop\"",
        coepHeader = "credentialless; report-to=\"coep\"",
        existingDipHeader = null,
        isMainFrame = true,
        parentIsolated = false,
        url = "https://beyoneer.xyz/editor"
      )
    )
    assertEquals(
      "isolate-and-require-corp",
      com.example.engine.CrossOriginIsolationBridge.computeDocumentIsolationPolicy(
        coopHeader = null,
        coepHeader = "require-corp",
        existingDipHeader = null,
        isMainFrame = false,
        parentIsolated = true,
        url = "https://abc123.w-corp-staticblitz.com/blitz.html"
      )
    )
    assertEquals(
      "isolate-and-require-corp",
      com.example.engine.CrossOriginIsolationBridge.computeDocumentIsolationPolicy(
        coopHeader = null,
        coepHeader = null,
        existingDipHeader = "isolate-and-require-corp",
        isMainFrame = true,
        parentIsolated = false,
        url = "https://example.org/wasm"
      )
    )
    assertEquals(
      null,
      com.example.engine.CrossOriginIsolationBridge.computeDocumentIsolationPolicy(
        coopHeader = null,
        coepHeader = null,
        existingDipHeader = null,
        isMainFrame = true,
        parentIsolated = false,
        url = "https://en.wikipedia.org/"
      )
    )
  }

  @Test
  fun `cross origin isolation bridge sanitizes compressed headers preserves _headers and handles http2 reason phrases`() {
    val raw = linkedMapOf<String?, List<String>>(
      null to listOf("HTTP/2 200"),
      "Content-Type" to listOf("text/html; charset=\"UTF-8\""),
      "Content-Encoding" to listOf("gzip"),
      "Content-Length" to listOf("4096"),
      "Transfer-Encoding" to listOf("chunked"),
      "Set-Cookie" to listOf("sid=abc; Path=/; HttpOnly"),
      "Cross-Origin-Opener-Policy" to listOf("same-origin"),
      "Cross-Origin-Embedder-Policy" to listOf("require-corp"),
      "Cross-Origin-Resource-Policy" to listOf("cross-origin"),
      "Access-Control-Allow-Origin" to listOf("*"),
      "Vary" to listOf("Origin", "Accept-Encoding")
    )
    val sanitized = com.example.engine.CrossOriginIsolationBridge.sanitizeResponseHeaders(
      rawHeaders = raw,
      documentIsolationPolicy = "isolate-and-require-corp"
    )
    assertFalse(sanitized.containsKey("Content-Encoding"))
    assertFalse(sanitized.containsKey("Content-Length"))
    assertFalse(sanitized.containsKey("Transfer-Encoding"))
    assertFalse(sanitized.containsKey("Set-Cookie"))
    assertEquals("isolate-and-require-corp", sanitized["Document-Isolation-Policy"])
    assertEquals("cross-origin", sanitized["Cross-Origin-Resource-Policy"])
    assertEquals("*", sanitized["Access-Control-Allow-Origin"])
    assertEquals("Origin, Accept-Encoding", sanitized["Vary"])

    assertEquals(
      "text/html" to "UTF-8",
      com.example.engine.CrossOriginIsolationBridge.parseContentType("text/html; charset=\"UTF-8\"")
    )
    assertEquals(
      "OK",
      com.example.engine.CrossOriginIsolationBridge.sanitizeReasonPhrase("", 200)
    )
    assertEquals(
      "OK",
      com.example.engine.CrossOriginIsolationBridge.sanitizeReasonPhrase(null, 200)
    )
  }

  @Test
  fun `cross origin isolation bridge skips static js wasm css subresources and tracks isolated tabs`() {
    val tabId = "tab-webcontainer-test"
    com.example.engine.CrossOriginIsolationBridge.clearTab(tabId)
    assertFalse(com.example.engine.CrossOriginIsolationBridge.isTabIsolated(tabId))
    com.example.engine.CrossOriginIsolationBridge.markTabIsolated(tabId)
    assertTrue(com.example.engine.CrossOriginIsolationBridge.isTabIsolated(tabId))

    assertTrue(com.example.engine.CrossOriginIsolationBridge.isKnownWebContainerHost("abc.w-corp-staticblitz.com"))
    assertTrue(com.example.engine.CrossOriginIsolationBridge.isKnownWebContainerHost("https://boot.webcontainer-api.io/v1"))
    assertFalse(com.example.engine.CrossOriginIsolationBridge.isKnownWebContainerHost("https://en.wikipedia.org"))

    fun fakeReq(
      url: String,
      isMainFrame: Boolean,
      headers: Map<String, String> = emptyMap()
    ): android.webkit.WebResourceRequest = object : android.webkit.WebResourceRequest {
      override fun getUrl(): android.net.Uri = android.net.Uri.parse(url)
      override fun isForMainFrame(): Boolean = isMainFrame
      override fun isRedirect(): Boolean = false
      override fun hasGesture(): Boolean = false
      override fun getMethod(): String = "GET"
      override fun getRequestHeaders(): Map<String, String> = headers
    }

    // Subframe static assets without Sec-Fetch-Dest must never be intercepted
    assertFalse(
      com.example.engine.CrossOriginIsolationBridge.isDocumentCandidate(
        fakeReq("https://abc.w-corp-staticblitz.com/runtime.js", isMainFrame = false),
        tabId
      )
    )
    assertFalse(
      com.example.engine.CrossOriginIsolationBridge.isDocumentCandidate(
        fakeReq("https://abc.w-corp-staticblitz.com/engine.wasm", isMainFrame = false),
        tabId
      )
    )
    // Subframe HTML document on WebContainer host should be treated as candidate
    assertTrue(
      com.example.engine.CrossOriginIsolationBridge.isDocumentCandidate(
        fakeReq(
          "https://abc.w-corp-staticblitz.com/iframe.html",
          isMainFrame = false,
          headers = mapOf("Sec-Fetch-Dest" to "iframe")
        ),
        tabId
      )
    )
    // Subframe WebContainer document without Sec-Fetch-Dest (no static extension)
    assertTrue(
      com.example.engine.CrossOriginIsolationBridge.isDocumentCandidate(
        fakeReq("https://abc.w-corp-staticblitz.com/embed", isMainFrame = false),
        tabId
      )
    )

    com.example.engine.CrossOriginIsolationBridge.clearTab(tabId)
    assertFalse(com.example.engine.CrossOriginIsolationBridge.isTabIsolated(tabId))
  }

  @Test
  fun `cross origin isolation bridge supports coep without coop and marks coi service worker origins`() {
    assertEquals(
      "isolate-and-require-corp",
      com.example.engine.CrossOriginIsolationBridge.computeDocumentIsolationPolicy(
        coopHeader = "same-origin-allow-popups",
        coepHeader = "require-corp",
        existingDipHeader = null,
        isMainFrame = true,
        parentIsolated = false,
        url = "https://beyoneer.xyz/"
      )
    )
    assertEquals(
      "isolate-and-credentialless",
      com.example.engine.CrossOriginIsolationBridge.computeDocumentIsolationPolicy(
        coopHeader = null,
        coepHeader = "credentialless",
        existingDipHeader = null,
        isMainFrame = true,
        parentIsolated = false,
        url = "https://beyoneer.xyz/ide"
      )
    )
    assertEquals(
      "isolate-and-require-corp",
      com.example.engine.CrossOriginIsolationBridge.computeDocumentIsolationPolicy(
        coopHeader = null,
        coepHeader = null,
        existingDipHeader = "isolate",
        isMainFrame = true,
        parentIsolated = false,
        url = "https://beyoneer.xyz/app"
      )
    )

    val swTabId = "tab-sw-isolation-test"
    com.example.engine.CrossOriginIsolationBridge.clearTab(swTabId)
    com.example.engine.CrossOriginIsolationBridge.onServiceWorkerScriptDetected(
      swTabId,
      "https://beyoneer.xyz/coi-serviceworker.js"
    )
    assertTrue(com.example.engine.CrossOriginIsolationBridge.isTabIsolated(swTabId))
    assertTrue(com.example.engine.CrossOriginIsolationBridge.isOriginKnownIsolated("https://beyoneer.xyz/editor"))
    com.example.engine.CrossOriginIsolationBridge.clearTab(swTabId)
  }
}
