package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import coil.request.ImageRequest
import com.example.data.ContextPanelTarget
import com.example.data.ContextTargetKind
import com.example.engine.BrowserWorkerPool
import com.example.engine.GeckoEngineInfo
import com.example.engine.MobcobWebScripts
import com.example.engine.QrCodeGenerator
import com.example.engine.RiskLevel
import com.example.engine.SecurityScanner
import com.example.engine.UrlHelper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.contrastOn

private enum class PanelSubView { ACTIONS, IMAGE_PREVIEW, PAGE_PREVIEW, QR }

data class ResolvedContextTargets(
    val openUrl: String,
    val newTabUrl: String,
    val downloadUrl: String,
    val wrappedLinkUrl: String?
)

/**
 * Ensures image actions (Open, New Tab, Private, Preview, Save) consistently target the actual
 * image CDN URL (`target.url`), while preserving any wrapping `<a href>` link cleanly as a
 * separate option so Wikipedia-style linked thumbnails never mismatch Open vs New Tab vs Preview.
 */
fun resolveContextTargets(target: ContextPanelTarget): ResolvedContextTargets {
    val pageBase = target.pageUrl.takeIf { it.startsWith("http", ignoreCase = true) }
    val primary = MobcobWebScripts.normalizeWebUrl(target.url.ifBlank { target.pageUrl }, pageBase)
    val wrapping = MobcobWebScripts.normalizeWebUrl(target.pageLinkUrl, pageBase)
    return when (target.kind) {
        ContextTargetKind.IMAGE -> {
            val distinctWrap = wrapping.takeIf {
                it.isNotBlank() &&
                    it != primary &&
                    (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true))
            }
            ResolvedContextTargets(
                openUrl = primary,
                newTabUrl = primary,
                downloadUrl = primary,
                wrappedLinkUrl = distinctWrap
            )
        }
        ContextTargetKind.LINK -> {
            val linkUrl = primary
            ResolvedContextTargets(
                openUrl = linkUrl,
                newTabUrl = linkUrl,
                downloadUrl = linkUrl,
                wrappedLinkUrl = null
            )
        }
        else -> {
            val openDest = wrapping.ifBlank { primary }
            ResolvedContextTargets(
                openUrl = openDest,
                newTabUrl = primary,
                downloadUrl = primary,
                wrappedLinkUrl = wrapping.takeIf { it.isNotBlank() && it != primary }
            )
        }
    }
}

private data class ContextMenuRowItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContextActionSheet(
    target: ContextPanelTarget,
    onOpenPage: (String) -> Unit,
    onOpenNewTab: (String) -> Unit,
    onOpenBackgroundTab: (String) -> Unit,
    onOpenPrivateTab: (String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onDownload: (String) -> Unit,
    onBookmarkUrl: (String, String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onShare: (String) -> Unit,
    onSearchText: (String) -> Unit,
    onReverseImageSearch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var subView by remember(target) { mutableStateOf(PanelSubView.ACTIONS) }

    val resolved = remember(target) { resolveContextTargets(target) }
    val primaryUrl = resolved.newTabUrl
    val openUrl = resolved.openUrl
    val wrappedLinkUrl = resolved.wrappedLinkUrl
    val cleanPrimaryUrl = remember(primaryUrl) { UrlHelper.stripTrackingParams(primaryUrl) }
    val displayHost = remember(primaryUrl) { UrlHelper.displayHost(primaryUrl) }
    val displayTitle = remember(target, displayHost) {
        when (target.kind) {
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
        (primaryUrl.startsWith("http://", ignoreCase = true) || primaryUrl.startsWith("https://", ignoreCase = true))
    val isWebUrl = openUrl.startsWith("http://", ignoreCase = true) || openUrl.startsWith("https://", ignoreCase = true)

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
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 18.dp,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .heightIn(max = 580.dp)
                    .border(
                        width = 0.85.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .testTag("chrome_action_panel")
            ) {
                AnimatedContent(
                    targetState = subView,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "panel_subview"
                ) { view ->
                    when (view) {
                        PanelSubView.IMAGE_PREVIEW -> ImagePreviewPane(
                            title = displayTitle,
                            imageUrl = primaryUrl,
                            refererUrl = target.pageUrl,
                            onOpenImage = {
                                onDismiss()
                                onOpenPage(primaryUrl)
                            },
                            onOpenNewTab = {
                                onDismiss()
                                onOpenNewTab(primaryUrl)
                            },
                            onSaveImage = {
                                onDismiss()
                                onDownload(primaryUrl)
                            },
                            onClose = { subView = PanelSubView.ACTIONS }
                        )

                        PanelSubView.PAGE_PREVIEW -> {
                            val previewUrl = if (target.kind == ContextTargetKind.IMAGE && wrappedLinkUrl != null) {
                                wrappedLinkUrl
                            } else {
                                openUrl
                            }
                            SitePreviewPane(
                                url = previewUrl,
                                onOpenFull = {
                                    onDismiss()
                                    onOpenPage(previewUrl)
                                },
                                onOpenNewTab = {
                                    onDismiss()
                                    onOpenNewTab(previewUrl)
                                },
                                onClose = { subView = PanelSubView.ACTIONS }
                            )
                        }

                        PanelSubView.QR -> QrCodePane(
                            title = displayTitle,
                            url = cleanPrimaryUrl,
                            onCopyClean = {
                                onCopyText(cleanPrimaryUrl, "Link copied")
                            },
                            onShare = {
                                onDismiss()
                                onShare(cleanPrimaryUrl)
                            },
                            onClose = { subView = PanelSubView.ACTIONS }
                        )

                        PanelSubView.ACTIONS -> {
                            val qrAccent = MaterialTheme.colorScheme.onSurface
                            val rows = remember(target, primaryUrl, openUrl, wrappedLinkUrl, cleanPrimaryUrl, isDirectDownloadable, isWebUrl, qrAccent) {
                                buildList {
                                    if (target.kind == ContextTargetKind.IMAGE && wrappedLinkUrl != null) {
                                        add(ContextMenuRowItem("open_wrapped", "Open linked page", Icons.Outlined.OpenInBrowser, Color(0xFF2563EB)) {
                                            onDismiss(); onOpenPage(wrappedLinkUrl)
                                        })
                                        add(ContextMenuRowItem("new_tab_wrapped", "Open link in new tab", Icons.Outlined.Add, Color(0xFF0284C7)) {
                                            onDismiss(); onOpenNewTab(wrappedLinkUrl)
                                        })
                                        add(ContextMenuRowItem("preview_wrapped", "Preview linked page", Icons.Outlined.Preview, Color(0xFF0F766E)) {
                                            subView = PanelSubView.PAGE_PREVIEW
                                        })
                                    }

                                    add(ContextMenuRowItem("bg_tab", "Open in background tab", Icons.Outlined.Tab, Color(0xFF4F46E5)) {
                                        onDismiss(); onOpenBackgroundTab(primaryUrl)
                                    })

                                    if (isDirectDownloadable) {
                                        val dlLabel = when (target.kind) {
                                            ContextTargetKind.IMAGE -> "Save image"
                                            ContextTargetKind.VIDEO -> "Save video"
                                            ContextTargetKind.AUDIO -> "Save audio"
                                            else -> "Download link"
                                        }
                                        add(ContextMenuRowItem("download", dlLabel, Icons.Outlined.CloudDownload, SecureGreen) {
                                            onDismiss(); onDownload(primaryUrl)
                                        })
                                    }

                                    val copyLabel = if (target.kind == ContextTargetKind.IMAGE) "Copy image address" else "Copy link address"
                                    add(ContextMenuRowItem("copy_url", copyLabel, Icons.Outlined.ContentCopy, Color(0xFF2563EB)) {
                                        onDismiss(); onCopyText(cleanPrimaryUrl, "Copied to clipboard")
                                    })

                                    if (target.linkText.isNotBlank()) {
                                        add(ContextMenuRowItem("copy_text", "Copy link text", Icons.Outlined.TextFields, Color(0xFF475569)) {
                                            onDismiss(); onCopyText(target.linkText, "Text copied")
                                        })
                                        if (target.kind == ContextTargetKind.LINK) {
                                            add(ContextMenuRowItem("search_text", "Search web for \"${target.linkText.take(24)}\"", Icons.Outlined.Search, Color(0xFF1D4ED8)) {
                                                onDismiss(); onSearchText(target.linkText)
                                            })
                                        }
                                    }

                                    if (target.kind == ContextTargetKind.IMAGE && primaryUrl.startsWith("http")) {
                                        add(ContextMenuRowItem("lens", "Search web for image", Icons.Outlined.ImageSearch, Color(0xFFDB2777)) {
                                            onDismiss(); onReverseImageSearch(primaryUrl)
                                        })
                                    }

                                    if (isWebUrl && target.kind == ContextTargetKind.LINK) {
                                        add(ContextMenuRowItem("bookmark", "Bookmark link", Icons.Outlined.BookmarkAdd, Color(0xFFD97706)) {
                                            onDismiss(); onBookmarkUrl(displayTitle, openUrl)
                                        })
                                    }

                                    add(ContextMenuRowItem("share", "Share", Icons.Outlined.Share, Color(0xFF0284C7)) {
                                        onDismiss(); onShare(cleanPrimaryUrl)
                                    })

                                    add(ContextMenuRowItem("qr", "QR Code", Icons.Outlined.QrCode2, qrAccent) {
                                        subView = PanelSubView.QR
                                    })

                                    if (isWebUrl) {
                                        add(ContextMenuRowItem("external", "Open in external app", Icons.Outlined.OpenInNew, Color(0xFF0F766E)) {
                                            onDismiss(); onOpenExternal(openUrl)
                                        })
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )

                                // Brave/Chrome clean target header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            target.kind == ContextTargetKind.IMAGE && (primaryUrl.startsWith("http", true) || primaryUrl.startsWith("data:", true)) -> {
                                                val thumbReq = remember(primaryUrl, target.pageUrl) {
                                                    ImageRequest.Builder(context)
                                                        .data(primaryUrl)
                                                        .addHeader("User-Agent", GeckoEngineInfo.mobileUserAgent())
                                                        .apply {
                                                            val ref = target.pageUrl.takeIf { it.startsWith("http", true) }
                                                            if (ref != null) addHeader("Referer", ref)
                                                        }
                                                        .crossfade(true)
                                                        .build()
                                                }
                                                SubcomposeAsyncImage(
                                                    model = thumbReq,
                                                    contentDescription = "Image thumbnail",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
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
                                            Icon(
                                                imageVector = if (assessment.level == RiskLevel.SAFE) Icons.Outlined.Shield else Icons.Outlined.WarningAmber,
                                                contentDescription = null,
                                                tint = riskColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = cleanPrimaryUrl,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("chrome_panel_close")) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Close",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                if (target.isProtectedStream) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = WarningAmber.copy(alpha = 0.12f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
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

                                // Primary 4-Button Hero Strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val isImage = target.kind == ContextTargetKind.IMAGE
                                    HeroActionButton(Icons.Rounded.OpenInBrowser, "Open", MaterialTheme.colorScheme.primary, true, Modifier.weight(1f)) {
                                        onDismiss(); onOpenPage(openUrl)
                                    }
                                    HeroActionButton(Icons.Outlined.Add, "New Tab", Color(0xFF0284C7), false, Modifier.weight(1f)) {
                                        onDismiss(); onOpenNewTab(primaryUrl)
                                    }
                                    HeroActionButton(Icons.Outlined.Lock, "Private", PrivateAccent, false, Modifier.weight(1f)) {
                                        onDismiss(); onOpenPrivateTab(primaryUrl)
                                    }
                                    HeroActionButton(Icons.Outlined.Preview, "Preview", Color(0xFF0F766E), false, Modifier.weight(1f)) {
                                        subView = if (isImage) PanelSubView.IMAGE_PREVIEW else PanelSubView.PAGE_PREVIEW
                                    }
                                }

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                // Clean Brave/Chrome-style Vertical Action Rows (zero bloat!)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .heightIn(max = 310.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    rows.forEach { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable(onClick = item.onClick)
                                                .padding(horizontal = 10.dp)
                                                .testTag("chrome_action_${item.id}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            IconBadge(
                                                icon = item.icon,
                                                tint = item.accent,
                                                badgeSize = 32.dp,
                                                iconSize = 17.dp,
                                                cornerRadius = 10.dp
                                            )
                                            Text(
                                                text = item.label,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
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
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
            .height(48.dp)
            .bouncePress(pressedScale = 0.92f, enableHaptic = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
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
private fun ImagePreviewPane(
    title: String,
    imageUrl: String,
    refererUrl: String,
    onOpenImage: () -> Unit,
    onOpenNewTab: () -> Unit,
    onSaveImage: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val previewRequest = remember(imageUrl, refererUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .addHeader("User-Agent", GeckoEngineInfo.mobileUserAgent())
            .apply {
                val ref = refererUrl.takeIf { it.startsWith("http", true) }
                if (ref != null) addHeader("Referer", ref)
            }
            .crossfade(true)
            .build()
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = UrlHelper.displayHost(imageUrl),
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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0F172A))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            SubcomposeAsyncImage(
                model = previewRequest,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(30.dp)
                    )
                },
                error = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(34.dp))
                        Text("Could not preview image", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                    }
                }
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Button(onClick = onSaveImage, modifier = Modifier.weight(1f).height(48.dp)) {
                Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save")
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .bouncePress(pressedScale = 0.94f, onClick = onOpenImage)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .height(48.dp)
                    .bouncePress(pressedScale = 0.94f, onClick = onOpenNewTab)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    Text("Tab", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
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
    val previewSession = remember(url) {
        val rt = GeckoEngineInfo.ensureRuntime(context)
        val settings = org.mozilla.geckoview.GeckoSessionSettings.Builder()
            .usePrivateMode(true)
            .allowJavascript(true)
            .useTrackingProtection(true)
            .build()
        org.mozilla.geckoview.GeckoSession(settings).apply {
            navigationDelegate = object : org.mozilla.geckoview.GeckoSession.NavigationDelegate {
                override fun onLoadRequest(
                    session: org.mozilla.geckoview.GeckoSession,
                    request: org.mozilla.geckoview.GeckoSession.NavigationDelegate.LoadRequest
                ): org.mozilla.geckoview.GeckoResult<org.mozilla.geckoview.AllowOrDeny> {
                    val scheme = runCatching { Uri.parse(request.uri).scheme?.lowercase() }.getOrNull().orEmpty()
                    return if (scheme == "http" || scheme == "https" || scheme == "about") {
                        org.mozilla.geckoview.GeckoResult.allow()
                    } else {
                        org.mozilla.geckoview.GeckoResult.deny()
                    }
                }
            }
            open(rt)
            loadUri(url)
        }
    }
    DisposableEffect(previewSession) {
        onDispose {
            runCatching { previewSession.stop() }
            runCatching { previewSession.close() }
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
                Text("Page Preview", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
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
            factory = { ctx ->
                org.mozilla.geckoview.GeckoView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setSession(previewSession)
                }
            },
            update = { gv ->
                if (gv.session !== previewSession) {
                    runCatching { gv.releaseSession() }
                    gv.setSession(previewSession)
                }
            },
            onRelease = { gv ->
                if (gv.session === previewSession) {
                    runCatching { gv.releaseSession() }
                }
            },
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
