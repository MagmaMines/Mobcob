package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.BrowserWorkerPool
import com.example.ui.theme.Space

@Composable
fun DocsSheet(
    activeWorkers: Int,
    maxWorkers: Int,
    onOpenDiagnostics: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenPythonLab: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(Space.md)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.sm)
                ) {
                    DocCard(
                        icon = Icons.Outlined.MenuBook,
                        accent = MaterialTheme.colorScheme.primary,
                        title = "Split-Pane Tools",
                        body = "Keep browsing while DevTools, Bookmarks, History, APIs, or Settings stay docked beside the page."
                    )
                    DocCard(
                        icon = Icons.Outlined.Terminal,
                        accent = Color(0xFF0F766E),
                        title = "155+ Web APIs · 1,000+ Window Objects",
                        body = "Inspect live GeckoView APIs and every global window interface with instant search.",
                        actionLabel = "Open API Explorer",
                        onAction = onOpenDiagnostics
                    )
                    DocCard(
                        icon = Icons.Outlined.Code,
                        accent = Color(0xFF0284C7),
                        title = "DevTools & Storage",
                        body = "Console runner, DOM highlighter, cookies/localStorage editor & live perf stats."
                    )
                    DocCard(
                        icon = Icons.Outlined.Shield,
                        accent = Color(0xFF059669),
                        title = "Safety Scanner & Verified Homepage",
                        body = "Local link & download risk checks warn on HTTP, phishing patterns, risky files & trackers. mobcob://home is verified safe."
                    )
                    DocCard(
                        icon = Icons.Outlined.Speed,
                        accent = Color(0xFF1D4ED8),
                        title = "Multi-Core Workers & Fast Undo",
                        body = "1-tap Undo across tabs, shortcuts, history, downloads, offline pages & vault. $activeWorkers/$maxWorkers workers live on ${BrowserWorkerPool.cpuCores} cores."
                    )
                    DocCard(
                        icon = Icons.Outlined.AutoAwesome,
                        accent = Color(0xFFBE185D),
                        title = "OLED Dark, B&W & Shortcut Lock",
                        body = "#000000 dark mode keeping media intact, crisp Black & White mode, plus Rename / Lock / Delete shortcuts on Home."
                    )
                    DocCard(
                        icon = Icons.Outlined.Code,
                        accent = Color(0xFF7C3AED),
                        title = "mobcob://python · WebAssembly Lab",
                        body = "Run CPython, NumPy, Pandas & Polars in WebAssembly inside any tab.",
                        actionLabel = "Open Python Lab",
                        onAction = onOpenPythonLab
                    )
                    DocCard(
                        icon = Icons.Outlined.Gavel,
                        accent = Color(0xFFB45309),
                        title = "Licenses & Credits",
                        body = "Libraries, bundled fonts, Mozilla GeckoView & Mobcob assets.",
                        actionLabel = "View Licenses",
                        onAction = onOpenLicenses
                    )
                    Text(
                        text = "Mobcob Browser · Fons Publicus Org",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Space.xs)
                    )
                }
            }
        }
    }
}

@Composable
private fun DocCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    GlassSectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            IconBadge(icon, accent, badgeSize = 32.dp, iconSize = 17.dp, cornerRadius = 10.dp)
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .bouncePress(pressedScale = 0.95f, onClick = onAction)
                    .padding(vertical = 2.dp)
            )
        }
    }
}
