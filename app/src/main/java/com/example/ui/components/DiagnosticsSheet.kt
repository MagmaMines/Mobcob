package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ApiDiagnosticItem
import com.example.data.WebApiDiagnosticsReport
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.contrastOn

import androidx.compose.ui.platform.LocalContext
import com.example.engine.GeckoEngineInfo

@Composable
fun DiagnosticsSheet(
    items: List<ApiDiagnosticItem>,
    isRunning: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    report: WebApiDiagnosticsReport = WebApiDiagnosticsReport(apiItems = items),
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val engineSnap = remember(context) { GeckoEngineInfo.snapshot(context) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Web APIs, 1 = Window (1k+)
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val apiList = report.apiItems.ifEmpty { items }
    val supportedCount = remember(apiList) { apiList.count { it.supported } }
    val totalWindow = report.totalWindowProps

    val apiCategories = remember(apiList) { listOf("All") + apiList.map { it.category }.distinct().sorted() }
    val winCategories = remember(report.windowInterfaces) { listOf("All") + report.windowInterfaces.map { it.category }.distinct().sorted() }
    val engineLiveCount = remember(engineSnap) { engineSnap.capabilities.count { it.supported } }

    val filteredApis = remember(apiList, search, selectedCategory) {
        val q = search.trim().lowercase()
        apiList.filter { item ->
            (selectedCategory == "All" || item.category == selectedCategory) &&
                (q.isEmpty() || item.name.lowercase().contains(q) || item.category.lowercase().contains(q))
        }
    }
    val filteredWindow = remember(report.windowInterfaces, search, selectedCategory) {
        val q = search.trim().lowercase()
        report.windowInterfaces.filter { entry ->
            (selectedCategory == "All" || entry.category == selectedCategory) &&
                (q.isEmpty() || entry.name.lowercase().contains(q) || entry.category.lowercase().contains(q) || entry.kind.lowercase().contains(q))
        }
    }
    val filteredEngineCaps = remember(engineSnap, search) {
        val q = search.trim().lowercase()
        engineSnap.capabilities.filter { cap ->
            q.isEmpty() || cap.label.lowercase().contains(q) ||
                cap.detail.lowercase().contains(q) ||
                cap.featureId.lowercase().contains(q)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fast compact stats strip + refresh
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.md, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "$supportedCount/${apiList.size} Web APIs live",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "$totalWindow window APIs · Mozilla GeckoView ${engineSnap.versionName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "Fission Isolation ${if (engineSnap.fissionEnabled) "On" else "Off"} · Containers ${if (engineSnap.multiContainerSupported) "On" else "Off"} · Safe Browsing ${if (engineSnap.safeBrowsingSupported) "On" else "Off"} · DoH ${if (engineSnap.dohSupported) "On" else "Off"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                            )
                        }
                        IconButton(onClick = onRefresh, modifier = Modifier.testTag("diagnostics_refresh")) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = "Rescan APIs",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Tab toggle: Web APIs / Window (1,000+) / Mozilla GeckoView Engine
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.md, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                val tabs = listOf(
                    Triple(0, "APIs (${apiList.size})", Icons.Outlined.Terminal),
                    Triple(1, "Window ($totalWindow)", Icons.Outlined.Code),
                    Triple(2, "Engine ($engineLiveCount/${engineSnap.capabilities.size})", Icons.Outlined.CheckCircle)
                )
                tabs.forEach { (idx, label, icon) ->
                    val active = selectedTab == idx
                    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow
                    val fg = if (active) contrastOn(bg) else MaterialTheme.colorScheme.onSurface
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = bg,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .bouncePress(pressedScale = 0.95f) {
                                selectedTab = idx
                                selectedCategory = "All"
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
                            Text(
                                text = " $label",
                                style = MaterialTheme.typography.labelLarge,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Fast search bar
            Box(modifier = Modifier.padding(horizontal = Space.md, vertical = 4.dp)) {
                GlassSearchPill(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = when (selectedTab) {
                        0 -> "Filter APIs (WebRTC, GPU, Fetch…)"
                        1 -> "Filter 1,000+ window objects…"
                        else -> "Filter GeckoView engine features…"
                    }
                )
            }

            // Category filter pills (shown on Web APIs & Window tabs)
            if (selectedTab != 2) {
                val activeCats = if (selectedTab == 0) apiCategories else winCategories
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = Space.md, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeCats.forEach { cat ->
                        val selected = selectedCategory == cat
                        val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                        val fg = if (selected) contrastOn(bg) else MaterialTheme.colorScheme.onSurfaceVariant
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = bg,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(32.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .bouncePress(pressedScale = 0.94f) { selectedCategory = cat }
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(cat, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (isRunning && apiList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.sm),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredApis, key = { it.name }) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val badgeText = when {
                                    item.supported -> "LIVE"
                                    item.name == "SharedArrayBuffer" || item.name == "Cross-Origin Isolated" -> "HDR"
                                    else -> "N/A"
                                }
                                val badgeColor = when {
                                    item.supported -> SecureGreen
                                    badgeText == "HDR" -> WarningAmber
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = badgeColor,
                                    modifier = Modifier
                                        .background(badgeColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = item.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            } else if (selectedTab == 1) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.sm),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(filteredWindow, key = { it.name }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = entry.kind,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = entry.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.sm),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "sab_explainer") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "W3C Open Web Platform · Native GeckoView (Unpatched)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Mobcob runs unpatched native GeckoView WebIDL APIs across every frame (top window & iframes) — zero JS prototype monkey-patches on Canvas2D, WebAudio, WebRTC, or document.cookie. Fission Site Isolation, WebRender GPU, WebGL2, WASM GC/SIMD/Threads, WAI-ARIA, 2 GB IndexedDB/CacheStorage quota, Web Share, Android Notifications, ServiceWorker openWindow, HTML <optgroup>, Folder Upload, Repost Confirmation, and Media recording indicators are all wired natively. No browser implements 100% of evolving W3C drafts: SharedArrayBuffer requires site COOP + COEP headers, WebGPU depends on Android Vulkan drivers, and Battery / Web Bluetooth / WebUSB / WebHID / Web Serial / Web NFC are intentionally omitted by Mozilla Gecko for privacy & security.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(filteredEngineCaps, key = { it.featureId }) { cap ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (cap.supported) "LIVE" else "N/A",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (cap.supported) SecureGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .background(
                                            (if (cap.supported) SecureGreen else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.14f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cap.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = cap.detail.ifBlank { cap.featureId },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                                Text(
                                    text = if (cap.supported) "ON" else "OS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (cap.supported) SecureGreen else WarningAmber,
                                    modifier = Modifier
                                        .background(
                                            (if (cap.supported) SecureGreen else WarningAmber).copy(alpha = 0.12f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
