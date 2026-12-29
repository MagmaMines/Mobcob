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
}
