package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BrowserTab
import com.example.engine.UrlHelper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.contrastOn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    tab: BrowserTab,
    isBookmarked: Boolean,
    activeAccountName: String,
    activeAccountColorHex: Long,
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSaveOffline: () -> Unit,
    onOpenReader: () -> Unit,
    onOpenPageAudio: () -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktop: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPasswords: () -> Unit,
    onOpenAccounts: () -> Unit,
    onBurnSession: () -> Unit,
    onOpenDocs: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    oledDarkMode: Boolean = false,
    grayscaleMode: Boolean = false,
    linkClickPanelEnabled: Boolean = false,
    canReopenClosed: Boolean = false,
    onToggleOledDark: () -> Unit = {},
    onToggleGrayscale: () -> Unit = {},
    onToggleLinkClickPanel: () -> Unit = {},
    onTranslatePage: () -> Unit = {},
    onPrintPage: () -> Unit = {},
    onReopenClosed: () -> Unit = {},
    onOpenDevTools: () -> Unit = {},
    textZoomPercent: Int = 100,
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
    onZoomReset: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onScrollTop: () -> Unit = {},
    onScrollBottom: () -> Unit = {}
) {
    val isWebPage = !UrlHelper.isInternalUrl(tab.url)
    val initial = activeAccountName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Space.md)
                .padding(bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.item)
        ) {
            // Hero Strip: Profile Avatar + Instant Panic Burn Button
            StaggeredEntrance(index = 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .weight(1f)
                            .border(0.85.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                            .bouncePress(pressedScale = 0.96f, enableHaptic = true) { onDismiss(); onOpenAccounts() }
                            .testTag("menu_accounts")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            val accColor = Color(activeAccountColorHex)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(accColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(initial, color = contrastOn(accColor), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeAccountName, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                                Text("Profiles & Vault", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }

                    // 1-Tap Instant Panic Burn Pill
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF43F5E).copy(alpha = 0.15f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .border(0.85.dp, Color(0xFFF43F5E).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .bouncePress(pressedScale = 0.92f, enableHaptic = true) { onDismiss(); onBurnSession() }
                            .testTag("menu_burn_session")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Outlined.LocalFireDepartment, contentDescription = "Burn session", tint = Color(0xFFF43F5E), modifier = Modifier.size(18.dp))
                            Text("Burn", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFFF43F5E))
                        }
                    }
                }
            }

            // Primary 4-Tile Fast Dock
            StaggeredEntrance(index = 1) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    MenuActionTile(Icons.Outlined.Add, "New Tab", MaterialTheme.colorScheme.primary, onClick = { onDismiss(); onNewTab() }, modifier = Modifier.weight(1f).testTag("menu_new_tab"))
                    MenuActionTile(Icons.Outlined.Lock, "Private", PrivateAccent, onClick = { onDismiss(); onNewPrivateTab() }, modifier = Modifier.weight(1f).testTag("menu_new_private_tab"))
                    MenuActionTile(
                        icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        label = if (isBookmarked) "Saved" else "Save",
                        accent = Color(0xFFD97706),
                        enabled = isWebPage,
                        highlighted = isBookmarked,
                        onClick = { onDismiss(); onToggleBookmark() },
                        modifier = Modifier.weight(1f)
                    )
                    MenuActionTile(Icons.Outlined.Share, "Share", Color(0xFF0284C7), enabled = isWebPage, onClick = { onDismiss(); onShare() }, modifier = Modifier.weight(1f))
                }
            }

            // Active Webpage Tools (only visible when viewing a real website!)
            if (isWebPage) {
                StaggeredEntrance(index = 2) {
                    GlassSectionCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            MenuPageChip(Icons.Rounded.MenuBook, "Reader", Color(0xFF0F766E), { onDismiss(); onOpenReader() }, Modifier.weight(1f).testTag("menu_quick_reader"))
                            MenuPageChip(Icons.Outlined.GraphicEq, "Listen", Color(0xFF9333EA), { onDismiss(); onOpenPageAudio() }, Modifier.weight(1f).testTag("menu_quick_audio"))
                            MenuPageChip(Icons.Outlined.SaveAlt, "Offline", SecureGreen, { onDismiss(); onSaveOffline() }, Modifier.weight(1f).testTag("menu_save_offline"))
                            MenuPageChip(Icons.Outlined.FindInPage, "Find", Color(0xFF0284C7), { onDismiss(); onFindInPage() }, Modifier.weight(1f).testTag("menu_find_in_page"))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            MenuPageChip(
                                icon = Icons.Rounded.Shield,
                                label = if (tab.blockedCount > 0) "${tab.blockedCount} Blocked" else "Site Info",
                                accent = SecureGreen,
                                onClick = { onDismiss(); onOpenSiteInfo() },
                                modifier = Modifier.weight(1f)
                            )
                            MenuPageChip(
                                icon = Icons.Outlined.Translate,
                                label = "Translate",
                                accent = Color(0xFF2563EB),
                                onClick = { onDismiss(); onTranslatePage() },
                                modifier = Modifier.weight(1f)
                            )
                            MenuPageChip(
                                icon = Icons.Outlined.Print,
                                label = "Print",
                                accent = Color(0xFF475569),
                                onClick = { onDismiss(); onPrintPage() },
                                modifier = Modifier.weight(1f)
                            )
                            MenuPageChip(
                                icon = Icons.Outlined.DesktopWindows,
                                label = if (tab.isDesktopMode) "Mobile" else "Desktop",
                                accent = Color(0xFF4F46E5),
                                onClick = { onToggleDesktop(); onDismiss() },
                                modifier = Modifier.weight(1f).testTag("menu_quick_desktop")
                            )
                        }
                        // Chrome-style Live Page Zoom + Mute + Scroll Top/Bottom strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .weight(1.65f)
                                    .height(38.dp)
                                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SpringIconButton(
                                        onClick = onZoomOut,
                                        enabled = textZoomPercent > 75,
                                        modifier = Modifier.testTag("menu_zoom_out")
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .bouncePress(pressedScale = 0.90f, enableHaptic = true, onClick = onZoomReset)
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("menu_zoom_reset"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$textZoomPercent%",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    SpringIconButton(
                                        onClick = onZoomIn,
                                        enabled = textZoomPercent < 160,
                                        modifier = Modifier.testTag("menu_zoom_in")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            MenuIconChip(
                                icon = if (tab.isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                                contentDescription = if (tab.isMuted) "Unmute page" else "Mute page",
                                accent = if (tab.isMuted) Color(0xFFE11D48) else Color(0xFF0D9488),
                                active = tab.isMuted,
                                onClick = onToggleMute,
                                modifier = Modifier.testTag("menu_mute_page")
                            )
                            MenuIconChip(
                                icon = Icons.Outlined.VerticalAlignTop,
                                contentDescription = "Scroll to top",
                                accent = MaterialTheme.colorScheme.primary,
                                active = false,
                                onClick = { onDismiss(); onScrollTop() },
                                modifier = Modifier.testTag("menu_scroll_top")
                            )
                            MenuIconChip(
                                icon = Icons.Outlined.VerticalAlignBottom,
                                contentDescription = "Scroll to bottom",
                                accent = MaterialTheme.colorScheme.secondary,
                                active = false,
                                onClick = { onDismiss(); onScrollBottom() },
                                modifier = Modifier.testTag("menu_scroll_bottom")
                            )
                        }
                    }
                }
            }

            // Power Toggles Strip: True OLED Dark, Black & White, Link Panel, DevTools
            StaggeredEntrance(index = 3) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    MenuTogglePill(
                        icon = Icons.Outlined.DarkMode,
                        label = "OLED",
                        active = oledDarkMode,
                        accent = Color(0xFF0F172A),
                        onClick = onToggleOledDark,
                        modifier = Modifier.weight(1f).testTag("menu_oled_toggle")
                    )
                    MenuTogglePill(
                        icon = Icons.Outlined.Contrast,
                        label = "B&W",
                        active = grayscaleMode,
                        accent = Color(0xFF334155),
                        onClick = onToggleGrayscale,
                        modifier = Modifier.weight(1f).testTag("menu_grayscale_toggle")
                    )
                    MenuTogglePill(
                        icon = Icons.Outlined.TouchApp,
                        label = "Panel",
                        active = linkClickPanelEnabled,
                        accent = Color(0xFF7C3AED),
                        onClick = onToggleLinkClickPanel,
                        modifier = Modifier.weight(1f).testTag("menu_link_panel_toggle")
                    )
                    MenuTogglePill(
                        icon = Icons.Outlined.Code,
                        label = "Dev",
                        active = false,
                        accent = Color(0xFF0284C7),
                        onClick = { onDismiss(); onOpenDevTools() },
                        modifier = Modifier.weight(1f).testTag("menu_devtools")
                    )
                }
            }

            if (canReopenClosed) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .bouncePress(pressedScale = 0.96f, enableHaptic = true) { onDismiss(); onReopenClosed() }
                        .testTag("menu_reopen_closed_tab")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Reopen last closed tab", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            // Library 4-Icon Row
            StaggeredEntrance(index = 4) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    MenuActionTile(Icons.Outlined.BookmarkBorder, "Marks", Color(0xFFD97706), onClick = { onDismiss(); onOpenBookmarks() }, modifier = Modifier.weight(1f).testTag("menu_bookmarks"))
                    MenuActionTile(Icons.Outlined.History, "History", Color(0xFF0284C7), onClick = { onDismiss(); onOpenHistory() }, modifier = Modifier.weight(1f).testTag("menu_history"))
                    MenuActionTile(Icons.Outlined.CloudDone, "Library", SecureGreen, onClick = { onDismiss(); onOpenDownloads() }, modifier = Modifier.weight(1f).testTag("menu_downloads"))
                    MenuActionTile(Icons.Outlined.Key, "Vault", Color(0xFF7C3AED), onClick = { onDismiss(); onOpenPasswords() }, modifier = Modifier.weight(1f).testTag("menu_passwords"))
                }
            }

            // Minimal, High-Utility Footer Card
            StaggeredEntrance(index = 4) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        MenuFooterRow(Icons.Outlined.Settings, MaterialTheme.colorScheme.primary, "Settings & Wallpapers", { onDismiss(); onOpenSettings() }, Modifier.testTag("menu_settings"))
                        MenuFooterRow(Icons.Outlined.MenuBook, Color(0xFF0F766E), "Docs & Python Lab", { onDismiss(); onOpenDocs() }, Modifier.testTag("menu_docs"))
                        MenuFooterRow(Icons.Outlined.Gavel, Color(0xFFB45309), "Licenses & About", { onDismiss(); onOpenLicenses() }, Modifier.testTag("menu_licenses"))
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (enabled) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = if (highlighted) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(15.dp))
            .border(
                width = if (highlighted) 1.dp else 0.75.dp,
                color = if (highlighted) accent.copy(alpha = 0.50f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                shape = RoundedCornerShape(15.dp)
            )
            .then(if (enabled) Modifier.bouncePress(pressedScale = 0.90f, enableHaptic = true, onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconBadge(
                icon = icon,
                tint = tint,
                backgroundColor = if (enabled) tint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                badgeSize = 28.dp,
                iconSize = 16.dp,
                cornerRadius = 9.dp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MenuPageChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .bouncePress(pressedScale = 0.92f, enableHaptic = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.size(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun MenuFooterRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .bouncePress(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconBadge(icon, accent, badgeSize = 28.dp, iconSize = 15.dp, cornerRadius = 8.dp)
        Text(title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f), modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun MenuTogglePill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (active) accent else MaterialTheme.colorScheme.surfaceContainerLow
    val fg = if (active) contrastOn(bg) else MaterialTheme.colorScheme.onSurface
    val iconTint = if (active) contrastOn(bg) else accent
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = bg,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .border(
                width = if (active) 0.dp else 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f),
                shape = RoundedCornerShape(13.dp)
            )
            .bouncePress(pressedScale = 0.92f, enableHaptic = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.size(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MenuIconChip(
    icon: ImageVector,
    contentDescription: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (active) accent else accent.copy(alpha = 0.15f)
    val fg = if (active) contrastOn(bg) else accent
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .bouncePress(pressedScale = 0.88f, enableHaptic = true, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = fg, modifier = Modifier.size(17.dp))
        }
    }
}
