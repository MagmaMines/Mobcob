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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Space

private data class LicenseEntry(
    val name: String,
    val badge: String,
    val category: String,
    val icon: ImageVector,
    val accent: Color,
    val attribution: String,
    val summary: String
)

private val MOBCOB_LICENSES = listOf(
    LicenseEntry("AndroidX & Compose", "Apache 2.0", "UI", Icons.Outlined.Layers, Color(0xFF1D4ED8), "© The Android Open Source Project", "Compose UI, Material 3, Lifecycle & DataStore."),
    LicenseEntry("Room & KSP", "Apache 2.0", "Storage", Icons.Outlined.Storage, Color(0xFF0F766E), "© The Android Open Source Project", "Local SQLite for bookmarks, history & vaults."),
    LicenseEntry("Kotlin & Coroutines", "Apache 2.0", "Runtime", Icons.Outlined.Code, Color(0xFF7C3AED), "© JetBrains s.r.o.", "Core language & async Flow pipelines."),
    LicenseEntry("Coil", "Apache 2.0", "Media", Icons.Outlined.Image, Color(0xFF0284C7), "© Coil Contributors", "Async icons, previews & wallpapers."),
    LicenseEntry("Google Fonts (Bundled)", "SIL OFL 1.1", "Fonts", Icons.Outlined.FontDownload, Color(0xFFD97706), "Plus Jakarta Sans · Inter · JetBrains Mono", "Bundled locally with font notices preserved."),
    LicenseEntry("Chromium / WebView", "BSD-3", "Engine", Icons.Outlined.Public, Color(0xFF059669), "© The Chromium Authors & Google LLC", "System rendering, V8, WASM, WebRTC & media."),
    LicenseEntry("Pyodide & Scientific Python", "MPL / PSF / BSD / MIT", "Python", Icons.Outlined.Code, Color(0xFF4338CA), "Pyodide · PSF · NumPy · Pandas · Polars", "Optional mobcob://python WebAssembly runtime."),
    LicenseEntry("Mobcob Media & Icon", "First-Party", "Assets", Icons.Outlined.Image, Color(0xFFBE185D), "Fons Publicus Org", "Built-in wallpapers, art & launcher icon."),
    LicenseEntry("Security & Filters", "Platform / MIT", "Privacy", Icons.Outlined.Security, Color(0xFF475569), "Android Keystore & Fons Publicus Org", "AES-256-GCM vault & tracker blocklist."),
    LicenseEntry("Search Trademarks", "Notice", "Brands", Icons.Outlined.Gavel, Color(0xFFB45309), "Google, DuckDuckGo, Brave, Startpage, Bing", "Belong to their respective owners.")
)

@Composable
fun LicensesSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)
    var expandedIndex by remember { mutableStateOf<Int?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            itemsIndexed(MOBCOB_LICENSES) { idx, entry ->
                val expanded = expandedIndex == idx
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
                            expandedIndex = if (expanded) null else idx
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
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .background(entry.accent.copy(alpha = 0.22f), RoundedCornerShape(99.dp))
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
