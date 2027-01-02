package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DownloadEntity
import com.example.data.OfflineArchiveEntity
import com.example.engine.RiskLevel
import com.example.engine.SecurityScanner
import com.example.engine.UrlHelper
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.contrastOn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DownloadsOfflineSheet(
    downloads: List<DownloadEntity>,
    archives: List<OfflineArchiveEntity>,
    onOpenArchive: (OfflineArchiveEntity) -> Unit,
    onDeleteArchive: (OfflineArchiveEntity) -> Unit,
    onDeleteDownload: (Long) -> Unit,
    onOpenDownloadUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    var tabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedDownloadType by remember { mutableStateOf("All") }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    fun categoryOf(dl: DownloadEntity): String {
        val m = dl.mimeType.lowercase(Locale.US)
        val name = dl.fileName.lowercase(Locale.US)
        return when {
            m.startsWith("image/") || name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".webp") || name.endsWith(".gif") -> "Images"
            m.startsWith("video/") || name.endsWith(".mp4") || name.endsWith(".mkv") || name.endsWith(".webm") || name.endsWith(".mov") -> "Videos"
            m.startsWith("audio/") || name.endsWith(".mp3") || name.endsWith(".wav") || name.endsWith(".ogg") || name.endsWith(".m4a") || name.endsWith(".flac") -> "Audio"
            m.contains("pdf") || m.contains("document") || m.contains("text") || name.endsWith(".pdf") || name.endsWith(".doc") || name.endsWith(".docx") || name.endsWith(".txt") || name.endsWith(".csv") -> "Docs"
            else -> "Files"
        }
    }

    val totalArchiveBytes = remember(archives) { archives.sumOf { it.sizeBytes } }
    val downloadCounts = remember(downloads) {
        val map = mutableMapOf<String, Int>()
        downloads.forEach { dl ->
            val cat = categoryOf(dl)
            map[cat] = (map[cat] ?: 0) + 1
        }
        map
    }
    val filteredArchives = remember(archives, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) archives else archives.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
    }
    val filteredDownloads = remember(downloads, searchQuery, selectedDownloadType) {
        val q = searchQuery.trim().lowercase()
        downloads.filter { dl ->
            (selectedDownloadType == "All" || categoryOf(dl) == selectedDownloadType) &&
                (q.isEmpty() || dl.fileName.lowercase().contains(q) || dl.url.lowercase().contains(q))
        }
    }

    MobcobAmbientBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .weight(1f)
            ) {
                GlassSheetHeader(
                    title = "Library",
                    subtitle = if (tabIndex == 0) {
                        "${archives.size} offline · ${UrlHelper.formatBytes(totalArchiveBytes)}"
                    } else {
                        "${downloads.size} downloads"
                    },
                    icon = if (tabIndex == 0) Icons.Outlined.CloudDone else Icons.Outlined.CloudDownload,
                    iconAccent = if (tabIndex == 0) SecureGreen else MaterialTheme.colorScheme.primary,
                    onClose = onDismiss,
                    modifier = Modifier.testTag("downloads_close")
                )

                // Segmented glass pill toggle matching Start Page language
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.md)
                        .height(48.dp)
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LibrarySegmentPill(
                            label = "Offline (${archives.size})",
                            icon = Icons.Outlined.CloudDone,
                            selected = tabIndex == 0,
                            onClick = { tabIndex = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        LibrarySegmentPill(
                            label = "Downloads (${downloads.size})",
                            icon = Icons.Outlined.CloudDownload,
                            selected = tabIndex == 1,
                            onClick = { tabIndex = 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(Space.item))

                if ((tabIndex == 0 && archives.isNotEmpty()) || (tabIndex == 1 && downloads.isNotEmpty())) {
                    GlassSearchPill(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = if (tabIndex == 0) "Search saved pages…" else "Search downloads…",
                        modifier = Modifier.padding(horizontal = Space.md)
                    )
                    if (tabIndex == 1) {
                        Spacer(Modifier.height(8.dp))
                        val filterItems = listOf(
                            Triple("All", Icons.Outlined.CloudDownload, downloads.size),
                            Triple("Images", Icons.Outlined.Image, downloadCounts["Images"] ?: 0),
                            Triple("Videos", Icons.Outlined.Videocam, downloadCounts["Videos"] ?: 0),
                            Triple("Audio", Icons.Outlined.GraphicEq, downloadCounts["Audio"] ?: 0),
                            Triple("Docs", Icons.Outlined.Description, downloadCounts["Docs"] ?: 0),
                            Triple("Files", Icons.Outlined.InsertDriveFile, downloadCounts["Files"] ?: 0)
                        ).filter { it.first == "All" || it.third > 0 || selectedDownloadType == it.first }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = Space.md),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filterItems.forEach { (label, icon, count) ->
                                val selected = selectedDownloadType == label
                                val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow
                                val fg = if (selected) contrastOn(bg) else MaterialTheme.colorScheme.onSurface
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = bg,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(34.dp)
                                        .border(
                                            width = 0.75.dp,
                                            color = if (selected) bg else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(99.dp)
                                        )
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { selectedDownloadType = label }
                                        .testTag("download_filter_${label.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "$label ($count)",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = fg,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(Space.sm))
                }

                AnimatedContent(
                    targetState = tabIndex,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { dir * it / 8 })
                            .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -dir * it / 8 })
                    },
                    modifier = Modifier.weight(1f),
                    label = "library_tab_transition"
                ) { activeTabIdx ->
                    if (activeTabIdx == 0) {
                        if (filteredArchives.isEmpty()) {
                            LibraryEmptyState(
                                icon = Icons.Outlined.CloudDone,
                                accent = SecureGreen,
                                title = if (searchQuery.isNotBlank()) "No matching pages" else "No offline pages yet",
                                message = if (searchQuery.isNotBlank()) "Try a different keyword." else "Tap Save Offline in the menu on any article to read it with zero internet."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.sm),
                                verticalArrangement = Arrangement.spacedBy(Space.sm)
                            ) {
                            items(filteredArchives, key = { it.id }) { archive ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onOpenArchive(archive) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = Space.item, top = Space.item, bottom = Space.item, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Space.item)
                                    ) {
                                        IconBadge(Icons.Outlined.Description, SecureGreen, badgeSize = 40.dp, iconSize = 20.dp, cornerRadius = 12.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = archive.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${UrlHelper.displayHost(archive.url)} · ${UrlHelper.formatBytes(archive.sizeBytes)} · ${dateFmt.format(Date(archive.savedAt))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        SpringIconButton(onClick = { onDeleteArchive(archive) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete offline page", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (filteredDownloads.isEmpty()) {
                        LibraryEmptyState(
                            icon = Icons.Outlined.CloudDownload,
                            accent = MaterialTheme.colorScheme.primary,
                            title = if (searchQuery.isNotBlank()) "No matching files" else "Nothing downloaded yet",
                            message = if (searchQuery.isNotBlank()) "Try a different keyword." else stringResource(R.string.empty_downloads)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.sm),
                            verticalArrangement = Arrangement.spacedBy(Space.sm)
                        ) {
                            items(filteredDownloads, key = { it.id }) { dl ->
                                val isAudio = dl.mimeType.startsWith("audio") || dl.fileName.endsWith(".wav", true) || dl.fileName.endsWith(".mp3", true)
                                val isDownloading = dl.status.equals("Downloading", ignoreCase = true)
                                val isComplete = dl.status.equals("Complete", ignoreCase = true)
                                val accent = if (isAudio) Color(0xFF9333EA) else MaterialTheme.colorScheme.primary
                                val scan = remember(dl.url, dl.fileName, dl.mimeType) {
                                    SecurityScanner.scanDownload(dl.url, dl.fileName, dl.mimeType)
                                }
                                val scanAccent = when (scan.level) {
                                    RiskLevel.DANGER -> RoseDanger
                                    RiskLevel.CAUTION -> WarningAmber
                                    RiskLevel.SAFE -> SecureGreen
                                }
                                val scanLabel = when (scan.level) {
                                    RiskLevel.DANGER -> "High risk"
                                    RiskLevel.CAUTION -> "Caution"
                                    RiskLevel.SAFE -> "Safe check"
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onOpenDownloadUrl(dl.url) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = Space.item, top = Space.item, bottom = Space.item, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Space.item)
                                    ) {
                                        if (isAudio && !isDownloading) {
                                            IconBadge(
                                                icon = Icons.Outlined.GraphicEq,
                                                tint = accent,
                                                badgeSize = 40.dp,
                                                iconSize = 20.dp,
                                                cornerRadius = 12.dp
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(accent.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AnimatedDownloadStatusIcon(
                                                    isDownloading = isDownloading,
                                                    isComplete = isComplete,
                                                    tint = if (isComplete) SecureGreen else accent,
                                                    size = 19.dp
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = dl.fileName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${dl.status} · ${UrlHelper.formatBytes(dl.sizeBytes)} · ${dateFmt.format(Date(dl.createdAt))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            if (isDownloading) {
                                                LinearProgressIndicator(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .clip(RoundedCornerShape(99.dp)),
                                                    color = accent,
                                                    trackColor = accent.copy(alpha = 0.16f)
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (scan.level == RiskLevel.SAFE) Icons.Outlined.Shield else Icons.Outlined.WarningAmber,
                                                    contentDescription = scanLabel,
                                                    tint = scanAccent,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = scanLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = scanAccent
                                                )
                                            }
                                        }
                                        SpringIconButton(onClick = { onDeleteDownload(dl.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove download entry", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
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
}

@Composable
private fun LibrarySegmentPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "seg_bg_$label"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) contrastOn(MaterialTheme.colorScheme.primary) else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "seg_fg_$label"
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun LibraryEmptyState(
    icon: ImageVector,
    accent: Color,
    title: String,
    message: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(Space.xl),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.item)
        ) {
            AnimatedBreathingBadge(icon = icon, accent = accent)
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
