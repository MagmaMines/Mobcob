package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BrowserTab
import com.example.data.MOBCOB_HOME_URL
import com.example.data.SiteCertificateInfo
import com.example.engine.RiskLevel
import com.example.engine.SecurityScanner
import com.example.engine.UrlHelper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.contrastOn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteInfoSheet(
    tab: BrowserTab,
    certInfo: SiteCertificateInfo,
    effectiveJsEnabled: Boolean,
    effectiveCookiesEnabled: Boolean,
    effectiveAdBlockEnabled: Boolean,
    onToggleSiteJs: (Boolean) -> Unit,
    onToggleSiteCookies: (Boolean) -> Unit,
    onToggleSiteAdBlock: (Boolean) -> Unit,
    onToggleDesktop: () -> Unit,
    onClearSiteData: () -> Unit,
    onCopyUrl: () -> Unit,
    onShare: () -> Unit,
    onSaveOffline: () -> Unit,
    onDismiss: () -> Unit,
    onToggleMute: () -> Unit = {},
    onLeaveSandbox: () -> Unit = {},
    onSelectContainer: (com.example.data.TabContainer) -> Unit = {},
    isCompatMode: Boolean = false,
    onToggleCompatMode: (Boolean) -> Unit = {},
    sandboxPersonaLabel: String = ""
) {
    val isInternal = UrlHelper.isInternalUrl(tab.url)
    val isHome = tab.url == MOBCOB_HOME_URL
    val assessment = remember(tab.url, tab.blockedCount) {
        SecurityScanner.scanUrl(tab.url, tab.blockedCount)
    }
    val riskAccent = when {
        assessment.level == RiskLevel.DANGER -> Color(0xFFDC2626)
        assessment.level == RiskLevel.CAUTION -> WarningAmber
        tab.isPrivate -> PrivateAccent
        else -> SecureGreen
    }
    val actionAccent = if (tab.isPrivate) PrivateAccent else MaterialTheme.colorScheme.primary
    val shieldContainer = if (tab.isPrivate) PrivateAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondaryContainer
    val shieldContent = if (tab.isPrivate) PrivateAccent else MaterialTheme.colorScheme.onSecondaryContainer

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (tab.isPrivate) {
            lerp(MaterialTheme.colorScheme.surface, PrivateAccent, 0.08f)
        } else {
            MaterialTheme.colorScheme.surface
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Space.md)
                .padding(bottom = Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.md)
        ) {
            // Connection & domain header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = riskAccent.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isHome -> Icons.Rounded.Home
                            assessment.level != RiskLevel.SAFE -> Icons.Outlined.WarningAmber
                            certInfo.isSecure -> Icons.Outlined.Lock
                            else -> Icons.Outlined.LockOpen
                        },
                        contentDescription = null,
                        tint = riskAccent,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHome) "Mobcob Homepage" else certInfo.host,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isHome) "Built-in Start Page · Safe (no HTTP network)" else certInfo.connectionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = riskAccent
                    )
                }
            }

            // On-device heuristic security assessment card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = riskAccent.copy(alpha = 0.10f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, riskAccent.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(Space.md),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (assessment.level == RiskLevel.SAFE) Icons.Rounded.CheckCircle else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = riskAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = assessment.summary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = riskAccent
                        )
                    }
                    if (isInternal) {
                        Text(
                            text = "Runs locally inside Mobcob Browser with zero external HTTP traffic or tracking.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (assessment.reasons.isNotEmpty()) {
                        assessment.reasons.forEach { reason ->
                            Text(
                                text = "• $reason",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Text(
                            text = "Local link & script checks found no obvious phishing or suspicious patterns.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Certificate details card
            if (certInfo.issuedTo.isNotBlank() || certInfo.issuedBy.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(Space.md),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("TLS Certificate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (certInfo.issuedTo.isNotBlank()) {
                            CertRow("Issued to", certInfo.issuedTo)
                        }
                        if (certInfo.issuedBy.isNotBlank()) {
                            CertRow("Issued by", certInfo.issuedBy)
                        }
                        if (certInfo.validFrom.isNotBlank() && certInfo.validUntil.isNotBlank()) {
                            CertRow("Valid", "${certInfo.validFrom} – ${certInfo.validUntil}")
                        }
                    }
                }
            }

            // Sandbox isolation card when active
            if (tab.isSandboxed) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFB45309),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(Space.md),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Isolated Sandbox Active",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.White.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable {
                                        onDismiss()
                                        onLeaveSandbox()
                                    }
                            ) {
                                Text(
                                    text = "Still Watch Normally",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (sandboxPersonaLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Persona: $sandboxPersonaLabel",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Text(
                            text = "Real GPS, screen pixels, timezone, CPU/RAM, WebGL GPU, Canvas & Audio are hidden behind this random persona. Clipboard, media, battery & gamepads are blocked. Use a VPN/Orbot proxy in Settings to mask your public IP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                        if (tab.sandboxActions.isNotEmpty()) {
                            tab.sandboxActions.takeLast(4).forEach { act ->
                                Text(
                                    text = "• $act",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Shield count summary
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (tab.isPrivate) PrivateAccent else SecureGreen,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(Space.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm)
                ) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = Color.White)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (tab.isPrivate) {
                                "Private tab · ${tab.blockedCount} ads & trackers blocked"
                            } else {
                                "${tab.blockedCount} ads & trackers blocked on this tab"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                        if (tab.isPrivate) {
                            Text(
                                text = "Native Gecko anti-fingerprinting ON · approximate location only (exact GPS blocked) · no history or cookies saved. Use a VPN/Orbot proxy to mask your public IP.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            // Pure Gecko Mode (Zero-Interference for IDEs, WASM & 3D WebGL/WebGPU)
            if (!isInternal && !tab.isSandboxed) {
                val compatAccent = if (isCompatMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isCompatMode) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isCompatMode) 1.5.dp else 1.dp,
                            color = compatAccent.copy(alpha = if (isCompatMode) 0.55f else 0.35f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onToggleCompatMode(!isCompatMode) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = Space.md, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.sm)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isCompatMode) "Pure Gecko Mode: ON" else "Pure Gecko Mode (Best for IDEs & 3D)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isCompatMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Turns off ad block & script shields for this site so IDEs (like beyoneer.xyz), Service Workers, WASM & WebGL run 100% natively.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCompatMode) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isCompatMode,
                            onCheckedChange = onToggleCompatMode
                        )
                    }
                }
            }

            // Per-site controls
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SiteToggleRow("Ad & tracker blocker", "AdblockerPro filters ads & trackers for this site", effectiveAdBlockEnabled, onToggleSiteAdBlock)
                SiteToggleRow("JavaScript for this site", "Allow interactive scripts & web apps", effectiveJsEnabled, onToggleSiteJs)
                SiteToggleRow(
                    "Cookies for this site",
                    if (effectiveCookiesEnabled) "First-party allowed · third-party blocked (enforced)" else "All cookies blocked & cleared for this site",
                    effectiveCookiesEnabled,
                    onToggleSiteCookies
                )
                SiteToggleRow("Mute page audio", "Silence videos and music on this tab", tab.isMuted) { onToggleMute() }
                SiteToggleRow("Desktop layout", "Request desktop viewport", tab.isDesktopMode) { onToggleDesktop() }
            }

            if (!tab.isPrivate && !tab.isSandboxed) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Identity Container (isolated cookies & storage)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.data.TabContainer.entries.forEach { container ->
                            val selected = tab.containerId == container.id
                            val bg = if (selected) Color(container.accentHex) else MaterialTheme.colorScheme.surfaceContainerLow
                            val fg = if (selected) contrastOn(bg) else MaterialTheme.colorScheme.onSurface
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = bg,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .border(
                                        0.75.dp,
                                        if (selected) Color(container.accentHex) else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(99.dp)
                                    )
                                    .clickable {
                                        onSelectContainer(container)
                                        onDismiss()
                                    }
                            ) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = container.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                SiteActionChip(Icons.Outlined.ContentCopy, "Copy", actionAccent, { onDismiss(); onCopyUrl() }, Modifier.weight(1f))
                SiteActionChip(Icons.Outlined.Share, "Share", actionAccent, { onDismiss(); onShare() }, Modifier.weight(1f))
                SiteActionChip(Icons.Outlined.SaveAlt, "Offline", actionAccent, { onDismiss(); onSaveOffline() }, Modifier.weight(1f))
                SiteActionChip(Icons.Outlined.DeleteOutline, "Reset", actionAccent, { onDismiss(); onClearSiteData() }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CertRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Space.md)
        )
    }
}

@Composable
private fun SiteToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SiteActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .bouncePress(pressedScale = 0.92f, enableHaptic = true, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconBadge(icon, accent, badgeSize = 28.dp, iconSize = 16.dp, cornerRadius = 9.dp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
        }
    }
}
