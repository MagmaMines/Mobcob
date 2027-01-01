package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.AdBlocker
import com.example.ui.theme.Space
import com.example.ui.theme.contrastOn

private data class LicenseEntry(
    val name: String,
    val badge: String,
    val category: String,
    val icon: ImageVector,
    val accent: Color,
    val attribution: String,
    val summary: String
)

private data class BrowserFunctionEntry(
    val title: String,
    val badge: String,
    val accent: Color,
    val icon: ImageVector,
    val description: String
)

private val MOBCOB_LICENSES = listOf(
    LicenseEntry("Mozilla GeckoView Engine", "MPL 2.0", "Primary Engine", Icons.Outlined.Public, Color(0xFF059669), "© Mozilla Corporation & Contributors", "Bundled Gecko layout engine, SpiderMonkey JavaScript/WASM runtime, Service Workers, WebGL/WebAudio, HTTP/3 (QUIC), and Fission process isolation — independent of Android System WebView."),
    LicenseEntry("SpiderMonkey, Necko & NSS", "MPL 2.0 / Apache 2.0", "Core Stack", Icons.Outlined.Security, Color(0xFF1D4ED8), "© Mozilla Corporation", "JIT/WASM JavaScript engine with full Atomics & SharedArrayBuffer support, Necko networking with DoH/TRR and proxy routing, and NSS TLS 1.3 cryptography."),
    LicenseEntry("Enhanced Tracking Protection", "MPL 2.0", "Privacy & Safety", Icons.Outlined.Shield, Color(0xFF0284C7), "© Mozilla & Disconnect", "Built-in anti-tracking, Total Cookie Protection (dFPI), query parameter stripping, email/social tracker blocking, and Safe Browsing phishing/malware protection."),
    LicenseEntry("Built-in WebExtensions Bridge", "MPL 2.0", "Bridge", Icons.Outlined.Layers, Color(0xFF9333EA), "Fons Publicus Org / Mozilla", "First-party WebExtension bridge (mobcob@fonspublicus.org) connecting DevTools, Reader Mode, Page Audio, and Python Lab safely across Fission content processes."),
    LicenseEntry("AndroidX & Jetpack Compose", "Apache 2.0", "UI", Icons.Outlined.Layers, Color(0xFF2563EB), "© The Android Open Source Project", "Compose Material 3, Adaptive Navigation, Lifecycle, Credentials & Preferences DataStore."),
    LicenseEntry("Room & KSP", "Apache 2.0", "Storage", Icons.Outlined.Storage, Color(0xFF0F766E), "© The Android Open Source Project", "Local SQLite database for bookmarks, encrypted history, passwords, site permissions & security audits."),
    LicenseEntry("Kotlin, Coroutines & Serialization", "Apache 2.0", "Runtime", Icons.Outlined.Code, Color(0xFF7C3AED), "© JetBrains s.r.o.", "Core Kotlin runtime, structured concurrency, and type-safe serialization."),
    LicenseEntry("Coil Image Loader", "Apache 2.0", "Media", Icons.Outlined.Image, Color(0xFF0284C7), "© Coil Contributors", "Async image decoding, site favicons, and wallpaper rendering."),
    LicenseEntry("Google Fonts (Bundled)", "SIL OFL 1.1", "Fonts", Icons.Outlined.FontDownload, Color(0xFFD97706), "Plus Jakarta Sans · Inter · JetBrains Mono", "Bundled locally in app resources with SIL Open Font License 1.1 notices preserved."),
    LicenseEntry("Pyodide & Scientific Python", "MPL / PSF / BSD / MIT", "Python", Icons.Outlined.Terminal, Color(0xFF4338CA), "Pyodide · Python Software Foundation · NumPy · Pandas", "On-demand mobcob://python WebAssembly scientific notebook environment."),
    LicenseEntry("Mobcob Shields, Icon & Wallpapers", "First-Party", "Assets & Security", Icons.Outlined.Shield, Color(0xFFBE185D), "Fons Publicus Org", "Built-in launcher icon, wallpapers, AdblockerPro rule lists, behavioral URL threat heuristics & Sandbox isolation."),
    LicenseEntry("Search Engine Trademarks", "Notice", "Brands", Icons.Outlined.Gavel, Color(0xFFB45309), "Google, DuckDuckGo, Brave, Startpage, Bing", "All search engine logos and trademarks belong strictly to their respective owners.")
)

private val MOBCOB_FUNCTIONS = listOf(
    BrowserFunctionEntry(
        title = "Mozilla GeckoView + Fission Site Isolation",
        badge = "GeckoView",
        accent = Color(0xFF059669),
        icon = Icons.Outlined.Bolt,
        description = "Runs on the bundled Mozilla GeckoView engine with Fission process-per-origin isolation, native COOP/COEP, SharedArrayBuffer, Atomics, Service Workers, WebAssembly Threads, and WebContainers — zero Android System WebView limits."
    ),
    BrowserFunctionEntry(
        title = "6-Layer Privacy Shield & 1-Tap Presets",
        badge = "Balanced / Strict / Lockdown",
        accent = Color(0xFF0F766E),
        icon = Icons.Outlined.Shield,
        description = "One-tap presets covering Enhanced Tracking Protection, Total Cookie Protection, optional Farbling/Hardware Shield/Letterboxing, native Local Network Access blocking, SOCKS5/HTTP proxy routing (Orbot/Tor), FLAG_SECURE private screenshots, and zero vendor telemetry."
    ),
    BrowserFunctionEntry(
        title = "Multi-Account Containers & Sandbox",
        badge = "contextId Isolation",
        accent = Color(0xFFD97706),
        icon = Icons.Outlined.Security,
        description = "Uses GeckoSession contextId partitioning so Personal, Work, Shopping, Banking, Private, and Sandbox tabs get genuinely isolated cookies, storage, and permissions, plus quarantined downloads logged in Settings → Audit."
    ),
    BrowserFunctionEntry(
        title = "AdblockerPro & Enhanced Tracking Protection",
        badge = "${AdBlocker.totalRuleCount()}+ Rules",
        accent = Color(0xFFDC2626),
        icon = Icons.Outlined.Block,
        description = "Combines Gecko's native Necko content blocking with Mobcob's custom rules to filter ad networks, tracking pixels, session-replay scripts, email trackers, and cryptominers without breaking WebContainer runtimes."
    ),
    BrowserFunctionEntry(
        title = "Total Cookie Protection, GPC & Query Stripping",
        badge = "Enforced",
        accent = Color(0xFF0284C7),
        icon = Icons.Outlined.Cookie,
        description = "Enforces ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS cookie partitioning, native Global Privacy Control (Sec-GPC), automatic utm_/fbclid/gclid stripping, cookie purging for bounce trackers, and DNT headers."
    ),
    BrowserFunctionEntry(
        title = "Safe Browsing, HTTPS-Only & DoH",
        badge = "Necko / NSS",
        accent = Color(0xFF9333EA),
        icon = Icons.Outlined.Dns,
        description = "Native Gecko Safe Browsing blocks malware and phishing pages, paired with HTTPS-Only upgrade enforcement and Encrypted DNS over HTTPS (TRR) using Cloudflare or Quad9."
    ),
    BrowserFunctionEntry(
        title = "Native Text Selection → Search Web",
        badge = "Selection",
        accent = Color(0xFF7C3AED),
        icon = Icons.Outlined.Search,
        description = "Floating selection toolbar + system PROCESS_TEXT action lets you highlight text anywhere and search it using your chosen Mobcob search engine."
    ),
    BrowserFunctionEntry(
        title = "Encrypted Vault, Reader & DevTools",
        badge = "AES-256-GCM",
        accent = Color(0xFF4338CA),
        icon = Icons.Outlined.VisibilityOff,
        description = "AES-256-GCM history & password vault, Reader Mode, native MediaSession tab audio mute, PDF saving/printing, Pull-to-Refresh, OLED/B&W modes, Split DevTools, and mobcob://python."
    )
)

@Composable
fun LicensesSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)
    var activeTab by remember { mutableIntStateOf(0) }
    var expandedLicenseIndex by remember { mutableStateOf<Int?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = Space.md, vertical = Space.sm),
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                val licSelected = activeTab == 0
                val fnSelected = activeTab == 1
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (licSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(42.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .border(
                            0.75.dp,
                            if (licSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(99.dp)
                        )
                        .bouncePress(pressedScale = 0.96f) { activeTab = 0 }
                        .testTag("licenses_tab_licenses")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Licenses (${MOBCOB_LICENSES.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (licSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (fnSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(42.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .border(
                            0.75.dp,
                            if (fnSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(99.dp)
                        )
                        .bouncePress(pressedScale = 0.96f) { activeTab = 1 }
                        .testTag("licenses_tab_functions")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Browser Functions (${MOBCOB_FUNCTIONS.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (fnSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.xs),
                verticalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                if (activeTab == 0) {
                    itemsIndexed(MOBCOB_LICENSES) { idx, entry ->
                        val expanded = expandedLicenseIndex == idx
                        val arrowRot by animateFloatAsState(
                            targetValue = if (expanded) 180f else 0f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
                            label = "lic_arrow_$idx"
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                                .border(
                                    width = 0.75.dp,
                                    color = if (expanded) entry.accent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .bouncePress(pressedScale = 0.98f) {
                                    expandedLicenseIndex = if (expanded) null else idx
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    IconBadge(entry.icon, entry.accent, badgeSize = 32.dp, iconSize = 17.dp, cornerRadius = 10.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = entry.badge,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = contrastOn(entry.accent),
                                                modifier = Modifier
                                                    .background(entry.accent, RoundedCornerShape(99.dp))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                            Text(
                                                text = entry.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Rounded.ExpandMore,
                                        contentDescription = if (expanded) "Collapse" else "Expand",
                                        modifier = Modifier.size(20.dp).rotate(arrowRot),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AnimatedVisibility(
                                    visible = expanded,
                                    enter = expandVertically(spring(dampingRatio = 0.75f)) + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            entry.attribution,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            entry.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(MOBCOB_FUNCTIONS) { _, fn ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    IconBadge(fn.icon, fn.accent, badgeSize = 32.dp, iconSize = 17.dp, cornerRadius = 10.dp)
                                    Text(
                                        text = fn.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = fn.badge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier
                                            .background(fn.accent, RoundedCornerShape(99.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = fn.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = "Mobcob Browser · Fons Publicus Org",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Space.sm)
                    )
                }
            }
        }
    }
}
