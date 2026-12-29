package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SmartButton
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.SubcomposeAsyncImage
import com.example.data.ContextPanelTarget
import com.example.data.ContextTargetKind
import com.example.engine.BrowserWorkerPool
import com.example.engine.QrCodeGenerator
import com.example.engine.RiskLevel
import com.example.engine.SecurityScanner
import com.example.engine.UrlHelper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.contrastOn

private enum class PanelSubView { ACTIONS, PREVIEW, QR }
private enum class ActionCategory(val label: String) {
    ALL("All"),
    TABS("Tabs"),
    SAVE("Save"),
    SHARE("Share"),
    TOOLS("Tools")
}

private data class ChromeActionItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val category: ActionCategory,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContextActionSheet(
    target: ContextPanelTarget,
    linkClickPanelEnabled: Boolean,
    oledDarkMode: Boolean,
    grayscaleMode: Boolean,
    isDesktopMode: Boolean,
    onToggleLinkClickPanel: () -> Unit,
    onOpenPage: (String) -> Unit,
    onActivateButton: (ContextPanelTarget) -> Unit,
    onOpenNewTab: (String) -> Unit,
    onOpenBackgroundTab: (String) -> Unit,
    onOpenPrivateTab: (String) -> Unit,
    onOpenInGroup: (String, String) -> Unit,
    onDuplicateCurrentTab: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onDownload: (String) -> Unit,
    onSaveOffline: () -> Unit,
    onBookmarkUrl: (String, String) -> Unit,
    onPinShortcut: (String, String) -> Unit,
    onOpenReader: () -> Unit,
    onOpenListen: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onShare: (String) -> Unit,
    onFindInPage: () -> Unit,
    onTranslate: (String) -> Unit,
    onPrintPdf: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleOledDark: () -> Unit,
    onToggleGrayscale: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onViewSource: (String) -> Unit,
    onInspectSelector: (String) -> Unit,
    onSearchText: (String) -> Unit,
    onReverseImageSearch: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPasswords: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var subView by remember(target) { mutableStateOf(PanelSubView.ACTIONS) }
    var selectedCategory by remember(target) { mutableStateOf(ActionCategory.ALL) }

    val primaryUrl = when {
        target.kind == ContextTargetKind.BUTTON -> target.url.ifBlank { target.pageUrl }
        target.kind == ContextTargetKind.LINK -> target.url
        else -> target.url
    }
    val pageTargetUrl = when {
        target.kind == ContextTargetKind.LINK -> target.url
        target.pageLinkUrl.isNotBlank() -> target.pageLinkUrl
        else -> target.pageUrl.ifBlank { target.url }
    }
    val cleanUrl = remember(primaryUrl) { UrlHelper.stripTrackingParams(primaryUrl) }
    val displayHost = remember(primaryUrl) { UrlHelper.displayHost(primaryUrl) }
    val displayTitle = remember(target, displayHost) {
        when (target.kind) {
            ContextTargetKind.BUTTON -> target.linkText.ifBlank { "Page Button" }
            ContextTargetKind.LINK -> target.linkText.ifBlank { displayHost }
            ContextTargetKind.IMAGE -> target.linkText.ifBlank { "Image · $displayHost" }
            ContextTargetKind.VIDEO -> target.linkText.ifBlank { "Video · $displayHost" }
            ContextTargetKind.AUDIO -> target.linkText.ifBlank { "Audio · $displayHost" }
        }
    }
    val assessment = remember(primaryUrl) { SecurityScanner.scanUrl(primaryUrl) }
    val riskColor = when (assessment.level) {
        RiskLevel.DANGER -> Color(0xFFDC2626)
        RiskLevel.CAUTION -> WarningAmber
        RiskLevel.SAFE -> SecureGreen
    }
    val faviconUrl = remember(primaryUrl) { BrowserWorkerPool.faviconUrlFor(primaryUrl) }
    val isDirectDownloadable = !target.isProtectedStream &&
        (primaryUrl.startsWith("http://") || primaryUrl.startsWith("https://"))
    val isPageWebUrl = pageTargetUrl.startsWith("http://") || pageTargetUrl.startsWith("https://")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 18.dp,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = 560.dp)
                    .border(
                        width = 0.85.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .testTag("chrome_action_panel")
            ) {
                AnimatedContent(
                    targetState = subView,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "panel_subview"
                ) { view ->
                    when (view) {
                        PanelSubView.PREVIEW -> SitePreviewPane(
                            url = pageTargetUrl,
                            onOpenFull = {
                                onDismiss()
                                onOpenPage(pageTargetUrl)
                            },
                            onOpenNewTab = {
                                onDismiss()
                                onOpenNewTab(pageTargetUrl)
                            },
                            onClose = { subView = PanelSubView.ACTIONS }
                        )

                        PanelSubView.QR -> QrCodePane(
                            title = displayTitle,
                            url = cleanUrl,
                            onCopyClean = {
                                onCopyText(cleanUrl, "Clean link copied")
                            },
                            onShare = {
                                onDismiss()
                                onShare(cleanUrl)
                            },
                            onClose = { subView = PanelSubView.ACTIONS }
                        )

                        PanelSubView.ACTIONS -> {
                            val allActions = remember(
                                target, primaryUrl, pageTargetUrl, cleanUrl, displayTitle,
                                oledDarkMode, grayscaleMode, isDesktopMode, isDirectDownloadable
                            ) {
                                buildList {
                                    // --- TABS ---
                                    if (target.kind == ContextTargetKind.BUTTON) {
                                        add(ChromeActionItem("tap_btn", "Activate", Icons.Rounded.PlayArrow, Color(0xFF16A34A), ActionCategory.TABS) {
                                            onDismiss(); onActivateButton(target)
                                        })
                                    } else {
                                        add(ChromeActionItem("open_page", "Open page", Icons.Outlined.OpenInBrowser, Color(0xFF2563EB), ActionCategory.TABS) {
                                            onDismiss(); onOpenPage(pageTargetUrl)
                                        })
                                    }
                                    add(ChromeActionItem("new_tab", "New tab", Icons.Outlined.Add, Color(0xFF0284C7), ActionCategory.TABS) {
                                        onDismiss(); onOpenNewTab(primaryUrl)
                                    })
                                    add(ChromeActionItem("bg_tab", "Background tab", Icons.Outlined.Tab, Color(0xFF4F46E5), ActionCategory.TABS) {
                                        onDismiss(); onOpenBackgroundTab(primaryUrl)
                                    })
                                    add(ChromeActionItem("incognito", "Incognito tab", Icons.Outlined.Lock, PrivateAccent, ActionCategory.TABS) {
                                        onDismiss(); onOpenPrivateTab(primaryUrl)
                                    })
                                    add(ChromeActionItem("group_tab", "Tab group", Icons.Outlined.Layers, Color(0xFF7C3AED), ActionCategory.TABS) {
                                        onDismiss(); onOpenInGroup(primaryUrl, "Research")
                                    })
                                    add(ChromeActionItem("dup_tab", "Duplicate tab", Icons.Outlined.FileCopy, Color(0xFF0891B2), ActionCategory.TABS) {
                                        onDismiss(); onDuplicateCurrentTab()
                                    })
                                    add(ChromeActionItem("external", "Open external", Icons.Outlined.OpenInNew, Color(0xFF0F766E), ActionCategory.TABS) {
                                        onDismiss(); onOpenExternal(primaryUrl)
                                    })

                                    // --- SAVE & READ ---
                                    if (isPageWebUrl) {
                                        add(ChromeActionItem("preview", "Preview site", Icons.Outlined.Preview, Color(0xFF0284C7), ActionCategory.SAVE) {
                                            subView = PanelSubView.PREVIEW
                                        })
                                    }
                                    if (isDirectDownloadable) {
                                        val dlLabel = when (target.kind) {
                                            ContextTargetKind.IMAGE -> "Save image"
                                            ContextTargetKind.VIDEO -> "Save video"
                                            ContextTargetKind.AUDIO -> "Save audio"
                                            else -> "Download link"
                                        }
                                        add(ChromeActionItem("download", dlLabel, Icons.Outlined.CloudDownload, SecureGreen, ActionCategory.SAVE) {
                                            onDismiss(); onDownload(primaryUrl)
                                        })
                                    }
                                    if (isPageWebUrl) {
                                        add(ChromeActionItem("bookmark", "Bookmark", Icons.Outlined.BookmarkAdd, Color(0xFFD97706), ActionCategory.SAVE) {
                                            onDismiss(); onBookmarkUrl(displayTitle, pageTargetUrl)
                                        })
                                        add(ChromeActionItem("pin_home", "Add to Home", Icons.Outlined.AddToHomeScreen, Color(0xFFEA580C), ActionCategory.SAVE) {
                                            onDismiss(); onPinShortcut(displayTitle, pageTargetUrl)
                                        })
                                        add(ChromeActionItem("offline", "Reading list", Icons.Outlined.SaveAlt, Color(0xFF059669), ActionCategory.SAVE) {
                                            onDismiss(); onSaveOffline()
                                        })
                                        add(ChromeActionItem("reader", "Reader mode", Icons.Outlined.MenuBook, Color(0xFF0F766E), ActionCategory.SAVE) {
                                            onDismiss(); onOpenReader()
                                        })
                                        add(ChromeActionItem("listen", "Read aloud", Icons.Outlined.GraphicEq, Color(0xFF9333EA), ActionCategory.SAVE) {
                                            onDismiss(); onOpenListen()
                                        })
                                    }

                                    // --- SHARE & COPY ---
                                    add(ChromeActionItem("copy_url", "Copy link", Icons.Outlined.ContentCopy, Color(0xFF2563EB), ActionCategory.SHARE) {
                                        onDismiss(); onCopyText(primaryUrl, "Link copied")
                                    })
                                    add(ChromeActionItem("copy_clean", "Copy clean URL", Icons.Outlined.CleaningServices, SecureGreen, ActionCategory.SHARE) {
                                        onDismiss(); onCopyText(cleanUrl, "Clean link copied (trackers stripped)")
                                    })
                                    if (target.linkText.isNotBlank()) {
                                        add(ChromeActionItem("copy_text", "Copy text", Icons.Outlined.TextFields, Color(0xFF475569), ActionCategory.SHARE) {
                                            onDismiss(); onCopyText(target.linkText, "Text copied")
                                        })
                                    }
                                    if (target.cssSelector.isNotBlank()) {
                                        add(ChromeActionItem("copy_sel", "Copy selector", Icons.Outlined.Code, Color(0xFF7C3AED), ActionCategory.SHARE) {
                                            onDismiss(); onCopyText(target.cssSelector, "Selector copied")
                                        })
                                    }
                                    add(ChromeActionItem("copy_title_url", "Copy title+URL", Icons.Outlined.Link, Color(0xFF0369A1), ActionCategory.SHARE) {
                                        onDismiss(); onCopyText("$displayTitle\n$cleanUrl", "Title & link copied")
                                    })
                                    add(ChromeActionItem("share", "Share", Icons.Outlined.Share, Color(0xFF0284C7), ActionCategory.SHARE) {
                                        onDismiss(); onShare(cleanUrl)
                                    })
                                    add(ChromeActionItem("qr", "QR Code", Icons.Outlined.QrCode2, Color(0xFF111827), ActionCategory.SHARE) {
                                        subView = PanelSubView.QR
                                    })

                                    // --- CHROME TOOLS ---
                                    add(ChromeActionItem("find", "Find in page", Icons.Outlined.FindInPage, Color(0xFF0284C7), ActionCategory.TOOLS) {
                                        onDismiss(); onFindInPage()
                                    })
                                    if (isPageWebUrl) {
                                        add(ChromeActionItem("translate", "Translate", Icons.Outlined.Translate, Color(0xFF2563EB), ActionCategory.TOOLS) {
                                            onDismiss(); onTranslate(pageTargetUrl)
                                        })
                                        add(ChromeActionItem("print", "Print / PDF", Icons.Outlined.Print, Color(0xFF475569), ActionCategory.TOOLS) {
                                            onDismiss(); onPrintPdf()
                                        })
                                    }
                                    add(ChromeActionItem(
                                        "desktop",
                                        if (isDesktopMode) "Mobile site" else "Desktop site",
                                        Icons.Outlined.DesktopWindows,
                                        Color(0xFF4338CA),
                                        ActionCategory.TOOLS
                                    ) {
                                        onDismiss(); onToggleDesktop()
                                    })
                                    add(ChromeActionItem(
                                        "oled",
                                        if (oledDarkMode) "OLED ON" else "OLED dark",
                                        Icons.Outlined.DarkMode,
                                        Color(0xFF0F172A),
                                        ActionCategory.TOOLS
                                    ) {
                                        onToggleOledDark()
                                    })
                                    add(ChromeActionItem(
                                        "bw",
                                        if (grayscaleMode) "B&W ON" else "B&W mode",
                                        Icons.Outlined.Contrast,
                                        Color(0xFF334155),
                                        ActionCategory.TOOLS
                                    ) {
                                        onToggleGrayscale()
                                    })
                                    add(ChromeActionItem("site_info", "Site info", Icons.Outlined.Shield, riskColor, ActionCategory.TOOLS) {
                                        onDismiss(); onOpenSiteInfo()
                                    })
                                    add(ChromeActionItem("inspect", "Inspect", Icons.Outlined.Code, Color(0xFF0284C7), ActionCategory.TOOLS) {
                                        onDismiss(); onInspectSelector(target.cssSelector)
                                    })
                                    add(ChromeActionItem("source", "Page source", Icons.Outlined.Code, Color(0xFF0F766E), ActionCategory.TOOLS) {
                                        onDismiss(); onViewSource(pageTargetUrl)
                                    })
                                    if (target.linkText.isNotBlank()) {
                                        add(ChromeActionItem("search_text", "Web search", Icons.Outlined.Search, Color(0xFF1D4ED8), ActionCategory.TOOLS) {
                                            onDismiss(); onSearchText(target.linkText)
                                        })
                                    }
                                    if (target.kind == ContextTargetKind.IMAGE && primaryUrl.startsWith("http")) {
                                        add(ChromeActionItem("lens", "Image search", Icons.Outlined.ImageSearch, Color(0xFFDB2777), ActionCategory.TOOLS) {
                                            onDismiss(); onReverseImageSearch(primaryUrl)
                                        })
                                    }
                                }
                            }

                            val visibleActions = remember(allActions, selectedCategory) {
                                if (selectedCategory == ActionCategory.ALL) allActions
                                else allActions.filter { it.category == selectedCategory }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Drag bar + compact modern header
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Thumbnail / Favicon / Kind badge
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            target.kind == ContextTargetKind.IMAGE && primaryUrl.startsWith("http") -> {
                                                SubcomposeAsyncImage(
                                                    model = primaryUrl,
                                                    contentDescription = "Image preview",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            target.kind == ContextTargetKind.BUTTON -> {
                                                Icon(
                                                    Icons.Outlined.SmartButton,
                                                    contentDescription = "Button",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                            faviconUrl != null -> {
                                                SubcomposeAsyncImage(
                                                    model = faviconUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)),
                                                    error = {
                                                        Icon(Icons.Outlined.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                                    }
                                                )
                                            }
                                            else -> {
                                                Icon(Icons.Outlined.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(99.dp),
                                                color = riskColor.copy(alpha = 0.14f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (assessment.level == RiskLevel.SAFE) Icons.Outlined.Shield else Icons.Outlined.WarningAmber,
                                                        contentDescription = null,
                                                        tint = riskColor,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Text(
                                                        text = when (assessment.level) {
                                                            RiskLevel.DANGER -> "Risky"
                                                            RiskLevel.CAUTION -> "Caution"
                                                            RiskLevel.SAFE -> "Safe"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                                        color = riskColor
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (target.kind == ContextTargetKind.BUTTON && target.cssSelector.isNotBlank()) {
                                                    target.cssSelector
                                                } else {
                                                    displayHost
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // 1-tap toggle to switch Direct Tap vs Ask-on-Tap mode
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = if (linkClickPanelEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(32.dp)
                                            .bouncePress(pressedScale = 0.92f, enableHaptic = true, onClick = onToggleLinkClickPanel)
                                            .testTag("panel_toggle_ask_on_tap")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.TouchApp,
                                                contentDescription = "Ask before opening links",
                                                tint = if (linkClickPanelEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = if (linkClickPanelEnabled) "Ask tap" else "Hold only",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (linkClickPanelEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("chrome_panel_close")) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Close panel",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                // Protected stream notice when relevant
                                if (target.isProtectedStream) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = WarningAmber.copy(alpha = 0.12f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.Info, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(15.dp))
                                            Text(
                                                "Protected stream — direct file download unavailable.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                // Hero 4-Action Squircle Strip (instant primary Chrome actions)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (target.kind == ContextTargetKind.BUTTON) {
                                        HeroActionButton(Icons.Rounded.PlayArrow, "Tap", Color(0xFF16A34A), true, Modifier.weight(1f)) {
                                            onDismiss(); onActivateButton(target)
                                        }
                                        HeroActionButton(Icons.Outlined.Code, "Inspect", Color(0xFF0284C7), false, Modifier.weight(1f)) {
                                            onDismiss(); onInspectSelector(target.cssSelector)
                                        }
                                        HeroActionButton(Icons.Outlined.ContentCopy, "Copy", Color(0xFF475569), false, Modifier.weight(1f)) {
                                            onDismiss(); onCopyText(target.linkText.ifBlank { primaryUrl }, "Copied")
                                        }
                                        HeroActionButton(Icons.Outlined.QrCode2, "QR", Color(0xFF111827), false, Modifier.weight(1f)) {
                                            subView = PanelSubView.QR
                                        }
                                    } else {
                                        HeroActionButton(Icons.Rounded.OpenInBrowser, "Open", MaterialTheme.colorScheme.primary, true, Modifier.weight(1f)) {
                                            onDismiss(); onOpenPage(pageTargetUrl)
                                        }
                                        HeroActionButton(Icons.Outlined.Add, "New Tab", Color(0xFF0284C7), false, Modifier.weight(1f)) {
                                            onDismiss(); onOpenNewTab(primaryUrl)
                                        }
                                        HeroActionButton(Icons.Outlined.Lock, "Private", PrivateAccent, false, Modifier.weight(1f)) {
                                            onDismiss(); onOpenPrivateTab(primaryUrl)
                                        }
                                        HeroActionButton(Icons.Outlined.Preview, "Preview", Color(0xFF0F766E), false, Modifier.weight(1f)) {
                                            subView = PanelSubView.PREVIEW
                                        }
                                    }
                                }

                                // Sleek Category Filter Pills
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ActionCategory.entries.forEach { cat ->
                                        val active = selectedCategory == cat
                                        val bg by animateColorAsState(
                                            targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                            label = "cat_bg_${cat.name}"
                                        )
                                        val fg by animateColorAsState(
                                            targetValue = if (active) contrastOn(MaterialTheme.colorScheme.primary) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            label = "cat_fg_${cat.name}"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(bg)
                                                .clickable { selectedCategory = cat }
                                                .padding(horizontal = 13.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = cat.label,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = fg,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                // Scrollable Compact Grid of EVERY Chrome Feature
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val chunked = visibleActions.chunked(4)
                                    chunked.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            rowItems.forEach { item ->
                                                CompactGridTile(
                                                    item = item,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(4 - rowItems.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }

                                // Bottom Chrome Library Quick Jump Strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    QuickJumpChip(Icons.Outlined.History, "History", Modifier.weight(1f)) { onDismiss(); onOpenHistory() }
                                    QuickJumpChip(Icons.Outlined.CloudDownload, "Downloads", Modifier.weight(1f)) { onDismiss(); onOpenDownloads() }
                                    QuickJumpChip(Icons.Outlined.Key, "Vault", Modifier.weight(1f)) { onDismiss(); onOpenPasswords() }
                                    QuickJumpChip(Icons.Outlined.Settings, "Settings", Modifier.weight(1f)) { onDismiss(); onOpenSettings() }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroActionButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (filled) accent else accent.copy(alpha = 0.12f)
    val fg = if (filled) contrastOn(accent) else accent
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = modifier
            .height(50.dp)
            .bouncePress(pressedScale = 0.92f, enableHaptic = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactGridTile(
    item: ChromeActionItem,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .height(66.dp)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .bouncePress(pressedScale = 0.91f, enableHaptic = true, onClick = item.onClick)
            .testTag("chrome_action_${item.id}")
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(item.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(item.icon, contentDescription = item.label, tint = item.accent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun QuickJumpChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SitePreviewPane(
    url: String,
    onOpenFull: () -> Unit,
    onOpenNewTab: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val previewWebView = remember(url) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.WHITE)
            settings.javaScriptEnabled = false
            settings.domStorageEnabled = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                settings.isAlgorithmicDarkeningAllowed = false
            }
            if (android.os.Build.VERSION.SDK_INT in android.os.Build.VERSION_CODES.Q..android.os.Build.VERSION_CODES.S_V2) {
                @Suppress("DEPRECATION")
                settings.forceDark = android.webkit.WebSettings.FORCE_DARK_OFF
            }
            webViewClient = WebViewClient()
            loadUrl(url)
        }
    }
    DisposableEffect(previewWebView) {
        onDispose {
            previewWebView.stopLoading()
            previewWebView.destroy()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Sandboxed Preview", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    UrlHelper.displayHost(url),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Back to actions")
            }
        }

        AndroidView(
            factory = { previewWebView },
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .background(Color.White)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Button(onClick = onOpenFull, modifier = Modifier.weight(1f).height(48.dp)) {
                Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Page")
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .height(48.dp)
                    .bouncePress(pressedScale = 0.94f, onClick = onOpenNewTab)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    Text("New Tab", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
}

@Composable
private fun QrCodePane(
    title: String,
    url: String,
    onCopyClean: () -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit
) {
    val matrix = remember(url) { QrCodeGenerator.encode(url) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("QR Code (Offline)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close QR")
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 4.dp,
            modifier = Modifier
                .size(220.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
        ) {
            if (matrix != null) {
                Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    val count = matrix.size
                    val cell = size.width / count
                    for (r in 0 until count) {
                        for (c in 0 until count) {
                            if (matrix[r][c]) {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(c * cell, r * cell),
                                    size = Size(cell + 0.5f, cell + 0.5f)
                                )
                            }
                        }
                    }
                }
            } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Text("URL too long for compact QR", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray, textAlign = TextAlign.Center)
                }
            }
        }

        Text(
            text = url,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Button(onClick = onCopyClean, modifier = Modifier.weight(1f).height(48.dp)) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy URL")
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .height(48.dp)
                    .bouncePress(pressedScale = 0.94f, onClick = onShare)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    Text("Share", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
}
