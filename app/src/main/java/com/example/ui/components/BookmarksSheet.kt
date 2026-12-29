package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.BookmarkEntity
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.engine.BrowserWorkerPool
import com.example.engine.UrlHelper
import com.example.ui.theme.Space
import com.example.ui.theme.contrastOn

@Composable
fun BookmarksSheet(
    bookmarks: List<BookmarkEntity>,
    startWithAddDialog: Boolean = false,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (title: String, url: String, folder: String, pinned: Boolean) -> Unit,
    onUpdateBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(startWithAddDialog) }

    val folders = remember(bookmarks) {
        listOf("All") + bookmarks.map { it.folder }.distinct().sorted()
    }

    val filtered = remember(bookmarks, searchQuery, selectedFolder) {
        val q = searchQuery.trim().lowercase()
        bookmarks.filter { bm ->
            val matchFolder = selectedFolder == "All" || bm.folder == selectedFolder
            val matchQuery = q.isEmpty() || bm.title.lowercase().contains(q) || bm.url.lowercase().contains(q)
            matchFolder && matchQuery
        }
    }

    MobcobAmbientBackdrop(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .weight(1f)
                ) {
                    GlassSheetHeader(
                        title = stringResource(R.string.section_bookmarks),
                        subtitle = "${bookmarks.size} saved · pin any to Start Page",
                        icon = Icons.Outlined.BookmarkBorder,
                        iconAccent = Color(0xFFD97706),
                        onClose = onDismiss,
                        modifier = Modifier.testTag("bookmarks_close")
                    )

                    GlassSearchPill(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Search saved sites…",
                        modifier = Modifier
                            .padding(horizontal = Space.md)
                            .testTag("bookmarks_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = Space.md, vertical = Space.item),
                        horizontalArrangement = Arrangement.spacedBy(Space.sm)
                    ) {
                        folders.forEach { folder ->
                            val selected = selectedFolder == folder
                            val pillBg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                            val pillFg = if (selected) contrastOn(pillBg) else MaterialTheme.colorScheme.onSurface
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = pillBg,
                                shadowElevation = if (selected) 4.dp else 1.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .border(
                                        width = if (selected) 0.dp else 0.75.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(99.dp)
                                    )
                                    .bouncePress(pressedScale = 0.92f, enableHaptic = true) { selectedFolder = folder }
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = folder,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = pillFg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(Space.item)
                            ) {
                                AnimatedBreathingBadge(
                                    icon = Icons.Outlined.BookmarkBorder,
                                    accent = Color(0xFFD97706)
                                )
                                Text(stringResource(R.string.empty_bookmarks), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = Space.md, end = Space.md, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(Space.sm)
                        ) {
                            items(filtered, key = { it.id }) { bm ->
                                val faviconUrl = BrowserWorkerPool.faviconUrlFor(bm.url)
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onOpenUrl(bm.url) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = Space.item, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Space.item)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (faviconUrl != null) {
                                                SubcomposeAsyncImage(
                                                    model = faviconUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.size(22.dp),
                                                    error = {
                                                        Text(UrlHelper.initialLetter(bm.title, bm.url), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                                    }
                                                )
                                            } else {
                                                Text(UrlHelper.initialLetter(bm.title, bm.url), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bm.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${UrlHelper.displayHost(bm.url)} · ${bm.folder}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        SpringIconButton(onClick = { onUpdateBookmark(bm.copy(isPinned = !bm.isPinned)) }) {
                                            Icon(
                                                imageVector = if (bm.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = if (bm.isPinned) "Unpin from Start Page" else "Pin to Start Page",
                                                tint = if (bm.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        SpringIconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete bookmark", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Space.lg)
                    .testTag("bookmarks_fab_add")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add bookmark")
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var folder by remember { mutableStateOf("General") }
        var pinned by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            icon = { IconBadge(Icons.Outlined.BookmarkBorder, Color(0xFFD97706)) },
            title = { Text("Add Shortcut") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, placeholder = { Text("https://example.com") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { pinned = !pinned }) {
                        Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                        Text("Pin to Start Page", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (url.isNotBlank()) {
                            onAddBookmark(title.ifBlank { url }, url, folder.ifBlank { "General" }, pinned)
                            showAddDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
