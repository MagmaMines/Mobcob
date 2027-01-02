package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.BrowserTab
import com.example.data.MOBCOB_HOME_URL
import com.example.data.TabAutoDelete
import com.example.engine.BrowserWorkerPool
import com.example.engine.UrlHelper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.Space
import com.example.ui.theme.contrastOn
import kotlin.math.abs
import kotlin.math.roundToInt

private fun folderIconFor(name: String): ImageVector = when (name) {
    "All" -> Icons.Outlined.Tab
    "Pinned" -> Icons.Outlined.PushPin
    "Private" -> Icons.Outlined.Lock
    "Work" -> Icons.Outlined.WorkOutline
    "Research" -> Icons.Outlined.AutoAwesome
    else -> Icons.Outlined.Folder
}

@Composable
fun TabSwitcherSheet(
    tabs: List<BrowserTab>,
    activeTabId: String,
    selectedFolder: String,
    autoDeleteLabel: String,
    canReopenClosed: Boolean,
    onSelectFolder: (String) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onPinTab: (String) -> Unit,
    onDuplicateTab: (String) -> Unit,
    onMoveTabToFolder: (String, String) -> Unit,
    onMergeTabsIntoFolder: (sourceTabId: String, targetTabId: String) -> Unit,
    onNewTab: (isPrivate: Boolean, folderName: String) -> Unit,
    onReopenClosed: () -> Unit,
    onCloseAll: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var tabForFolderMove by remember { mutableStateOf<BrowserTab?>(null) }

    val cardBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingTabId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var hoveredTargetTabId by remember { mutableStateOf<String?>(null) }

    val isPrivateView = selectedFolder == "Private"

    val customFolders = remember(tabs) {
        val base = listOf("All", "Pinned", "Private", "General", "Work", "Research")
        val extras = tabs.map { it.groupName }.filter { it.isNotBlank() && it !in base }.distinct().sorted()
        base + extras
    }

    val filteredTabs = remember(tabs, selectedFolder, searchQuery) {
        val q = searchQuery.trim().lowercase()
        tabs.filter { tab ->
            val matchFolder = when (selectedFolder) {
                "All" -> true
                "Pinned" -> tab.isPinned
                "Private" -> tab.isPrivate
                else -> !tab.isPrivate && tab.groupName.equals(selectedFolder, ignoreCase = true)
            }
            val matchSearch = q.isEmpty() ||
                tab.title.lowercase().contains(q) ||
                tab.url.lowercase().contains(q) ||
                tab.groupName.lowercase().contains(q)
            matchFolder && matchSearch
        }.sortedByDescending { it.isPinned }
    }

    fun findMergeTarget(sourceId: String, pointerWindow: Offset): String? {
        return cardBounds.entries.firstOrNull { (id, rect) ->
            id != sourceId && rect.contains(pointerWindow)
        }?.key
    }

    MobcobAmbientBackdrop(isPrivate = isPrivateView, modifier = modifier) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val columns = when {
                maxWidth >= 900.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Clean, uncrowded Glass Header
                GlassSheetHeader(
                    title = "${tabs.size} ${if (tabs.size == 1) "Tab" else "Tabs"}",
                    subtitle = when {
                        draggingTabId != null && hoveredTargetTabId != null -> "Release to group into folder"
                        draggingTabId != null -> "Drop onto another tab to group"
                        autoDeleteLabel != TabAutoDelete.NEVER.label -> "Auto-close · $autoDeleteLabel"
                        else -> "Swipe to close · Hold to group"
                    },
                    icon = if (isPrivateView) Icons.Outlined.Lock else Icons.Outlined.Tab,
                    iconAccent = if (isPrivateView) PrivateAccent else MaterialTheme.colorScheme.primary,
                    onClose = onDismiss,
                    modifier = Modifier.testTag("tab_switcher_close"),
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            SpringIconButton(onClick = { showSearch = !showSearch }) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (showSearch) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
                                        )
                                        .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Search,
                                        contentDescription = "Search tabs",
                                        tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (canReopenClosed) {
                                SpringIconButton(onClick = onReopenClosed, modifier = Modifier.testTag("tab_reopen_closed")) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                                            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Restore, contentDescription = "Reopen closed tab", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            SpringIconButton(onClick = { showCreateFolderDialog = true }) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                                        .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New tab folder", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                )

                // Expandable Glass Search Pill (zero clutter when not needed!)
                AnimatedVisibility(
                    visible = showSearch,
                    enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    GlassSearchPill(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Find an open tab…",
                        modifier = Modifier
                            .padding(horizontal = Space.md, vertical = 4.dp)
                            .testTag("tab_search_input")
                    )
                }

                // Perfectly aligned Folder Pill Strip with icons & live counts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = Space.md, vertical = Space.sm),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    customFolders.forEach { folder ->
                        val count = when (folder) {
                            "All" -> tabs.size
                            "Pinned" -> tabs.count { it.isPinned }
                            "Private" -> tabs.count { it.isPrivate }
                            else -> tabs.count { !it.isPrivate && it.groupName.equals(folder, ignoreCase = true) }
                        }
                        val selected = selectedFolder == folder
                        val accent = if (folder == "Private") PrivateAccent else MaterialTheme.colorScheme.primary
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                            label = "folder_bg_$folder"
                        )
                        val selectedFg = contrastOn(accent)
                        val pillFg by animateColorAsState(
                            targetValue = if (selected) selectedFg else MaterialTheme.colorScheme.onSurface,
                            label = "folder_fg_$folder"
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = pillBg,
                            shadowElevation = if (selected) 4.dp else 1.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(34.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .border(
                                    width = if (selected) 0.dp else 0.85.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.60f),
                                    shape = RoundedCornerShape(99.dp)
                                )
                                .bouncePress(pressedScale = 0.92f, enableHaptic = true) { onSelectFolder(folder) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = folderIconFor(folder),
                                    contentDescription = null,
                                    tint = pillFg,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = folder,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = pillFg,
                                    maxLines = 1
                                )
                                if (count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) selectedFg.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) selectedFg else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab Grid or Spacious Empty State
                if (filteredTabs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Space.item)
                        ) {
                            AnimatedBreathingBadge(
                                icon = folderIconFor(selectedFolder),
                                accent = if (isPrivateView) PrivateAccent else MaterialTheme.colorScheme.primary,
                                containerSize = 76.dp
                            )
                            Text(
                                text = if (searchQuery.isNotBlank()) "No matching tabs" else "Empty folder",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (searchQuery.isNotBlank()) "Try another keyword" else "Tap + below to open a tab in $selectedFolder",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(start = Space.md, end = Space.md, top = 4.dp, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(Space.item),
                        verticalArrangement = Arrangement.spacedBy(Space.item),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredTabs, key = { it.id }) { tab ->
                            val isBeingDragged = draggingTabId == tab.id
                            val isMergeTarget = hoveredTargetTabId == tab.id

                            TabPreviewCard(
                                tab = tab,
                                isActive = tab.id == activeTabId,
                                isDragging = isBeingDragged,
                                isMergeTarget = isMergeTarget,
                                externalDragOffset = if (isBeingDragged) dragOffset else Offset.Zero,
                                onBoundsChanged = { rect -> cardBounds[tab.id] = rect },
                                onStartDrag = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingTabId = tab.id
                                    dragOffset = Offset.Zero
                                    hoveredTargetTabId = null
                                },
                                onDragDelta = { delta ->
                                    dragOffset += delta
                                    val srcBounds = cardBounds[tab.id]
                                    if (srcBounds != null) {
                                        val center = srcBounds.center + dragOffset
                                        val nextTarget = findMergeTarget(tab.id, center)
                                        if (nextTarget != hoveredTargetTabId && nextTarget != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        hoveredTargetTabId = nextTarget
                                    }
                                },
                                onEndDrag = {
                                    val target = hoveredTargetTabId
                                    val source = draggingTabId
                                    if (source != null && target != null) {
                                        onMergeTabsIntoFolder(source, target)
                                    }
                                    draggingTabId = null
                                    dragOffset = Offset.Zero
                                    hoveredTargetTabId = null
                                },
                                onCancelDrag = {
                                    draggingTabId = null
                                    dragOffset = Offset.Zero
                                    hoveredTargetTabId = null
                                },
                                onSelect = { onSelectTab(tab.id) },
                                onClose = { onCloseTab(tab.id) },
                                onPin = { onPinTab(tab.id) },
                                onDuplicate = { onDuplicateTab(tab.id) },
                                onFolder = { tabForFolderMove = tab }
                            )
                        }
                    }
                }
            }

            // Sleek Compact Floating Bottom Glass Action Dock
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = Space.md, vertical = 12.dp)
                    .border(
                        width = 0.9.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(28.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Close all pill
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.90f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .bouncePress(pressedScale = 0.92f, enableHaptic = true) { onCloseAll(isPrivateView) }
                            .testTag("tab_close_all_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = "Close all", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(17.dp))
                            Text("Clear", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }

                    // Primary New Tab Pill
                    GradientActionPill(
                        label = if (isPrivateView) "Private" else "New Tab",
                        icon = Icons.Rounded.Add,
                        startColor = if (isPrivateView) PrivateAccent else MaterialTheme.colorScheme.primary,
                        endColor = if (isPrivateView) Color(0xFFEC4899) else MaterialTheme.colorScheme.secondary,
                        height = 42.dp,
                        onClick = {
                            val targetFolder = if (selectedFolder in listOf("All", "Pinned", "Private")) "General" else selectedFolder
                            onNewTab(isPrivateView, targetFolder)
                        },
                        modifier = Modifier.testTag("tab_switcher_fab_new_tab")
                    )

                    // Instant Private Tab Toggle
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = PrivateAccent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .bouncePress(pressedScale = 0.92f, enableHaptic = true) { onNewTab(true, "Private") }
                            .testTag("tab_new_private_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = "New private tab", tint = PrivateAccent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            icon = { IconBadge(Icons.Rounded.CreateNewFolder, MaterialTheme.colorScheme.primary) },
            title = { Text("New Tab Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    placeholder = { Text("Shopping, Study, News…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = name.trim()
                        if (cleaned.isNotEmpty()) {
                            onMoveTabToFolder(activeTabId, cleaned)
                            onSelectFolder(cleaned)
                        }
                        showCreateFolderDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    tabForFolderMove?.let { tab ->
        var customName by remember { mutableStateOf(tab.groupName) }
        AlertDialog(
            onDismissRequest = { tabForFolderMove = null },
            icon = { IconBadge(Icons.Outlined.FolderOpen, MaterialTheme.colorScheme.primary) },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Folder name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("General", "Work", "Research", "Shopping", "Games", "Social", "Docs").forEach { preset ->
                            FilterChip(
                                selected = customName == preset,
                                onClick = { customName = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onMoveTabToFolder(tab.id, customName.trim().ifBlank { "General" })
                        tabForFolderMove = null
                    }
                ) { Text("Move") }
            },
            dismissButton = {
                TextButton(onClick = { tabForFolderMove = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TabPreviewCard(
    tab: BrowserTab,
    isActive: Boolean,
    isDragging: Boolean,
    isMergeTarget: Boolean,
    externalDragOffset: Offset,
    onBoundsChanged: (Rect) -> Unit,
    onStartDrag: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onPin: () -> Unit,
    onDuplicate: () -> Unit,
    onFolder: () -> Unit
) {
    val faviconUrl = BrowserWorkerPool.faviconUrlFor(tab.url)
    var swipeX by remember { mutableFloatStateOf(0f) }
    val animatedSwipeX by animateFloatAsState(
        targetValue = swipeX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tab_swipe_x"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.08f
            isMergeTarget -> 0.94f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "tab_drag_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isMergeTarget -> MaterialTheme.colorScheme.primary
            isDragging -> MaterialTheme.colorScheme.tertiary
            isActive && tab.isPrivate -> PrivateAccent
            isActive -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
        label = "tab_border_color"
    )
    val dismissAlpha = (1f - abs(animatedSwipeX) / 360f).coerceIn(0.28f, 1f)

    Box(
        modifier = Modifier
            .zIndex(if (isDragging) 10f else 0f)
            .onGloballyPositioned { coords ->
                if (!isDragging) onBoundsChanged(coords.boundsInWindow())
            }
            .offset {
                IntOffset(
                    x = (externalDragOffset.x + animatedSwipeX).roundToInt(),
                    y = externalDragOffset.y.roundToInt()
                )
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (isDragging) 0.95f else dismissAlpha
            }
            .pointerInput(tab.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onStartDrag() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount)
                    },
                    onDragEnd = onEndDrag,
                    onDragCancel = onCancelDrag
                )
            }
            .pointerInput(tab.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(swipeX) > 200f) onClose() else swipeX = 0f
                    },
                    onDragCancel = { swipeX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        if (!isDragging) swipeX += dragAmount
                    }
                )
            }
    ) {
        Surface(
            onClick = onSelect,
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shadowElevation = if (isActive || isDragging) 10.dp else 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.76f)
                .border(
                    width = if (isActive || isMergeTarget || isDragging) 2.dp else 0.75.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Compact aligned top strip with favicon + title + close button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(
                            if (tab.isPrivate) PrivateAccent.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f)
                        )
                        .padding(start = 8.dp, end = 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (tab.isPrivate) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = PrivateAccent, modifier = Modifier.size(13.dp))
                        } else if (faviconUrl != null) {
                            SubcomposeAsyncImage(
                                model = faviconUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(14.dp),
                                error = {
                                    Icon(Icons.Outlined.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                }
                            )
                        } else {
                            Icon(Icons.Outlined.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                        }
                    }

                    Text(
                        text = tab.title.ifBlank { UrlHelper.displayHost(tab.url) },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    SpringIconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close tab",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Preview Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center
                ) {
                    if (tab.thumbnail != null) {
                        Image(
                            bitmap = tab.thumbnail.asImageBitmap(),
                            contentDescription = tab.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(Space.sm)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (tab.isPrivate) PrivateAccent.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = UrlHelper.initialLetter(tab.title, tab.url),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (tab.isPrivate) PrivateAccent else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = if (tab.url == MOBCOB_HOME_URL) "Start Page" else UrlHelper.displayHost(tab.url),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Unmistakable tab mode pill (NORMAL / PRIVATE / SANDBOX)
                    val modeLabel = when {
                        tab.isSandboxed -> "SANDBOX"
                        tab.isPrivate -> "PRIVATE"
                        else -> "NORMAL"
                    }
                    val modeBg = when {
                        tab.isSandboxed -> Color(0xFFD97706)
                        tab.isPrivate -> PrivateAccent
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = modeBg.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }

                    // Folder chip neatly anchored top-left when grouped
                    if (tab.groupName.isNotBlank() && tab.groupName != "General" && !tab.isPrivate) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Outlined.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                Text(tab.groupName, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
                            }
                        }
                    }

                    if (isMergeTarget) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                            contentAlignment = Alignment.Center
                        ) {
                            val onPrimary = contrastOn(MaterialTheme.colorScheme.primary)
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primary) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Merge, contentDescription = null, tint = onPrimary, modifier = Modifier.size(16.dp))
                                    Text("Group", style = MaterialTheme.typography.labelMedium, color = onPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Compact aligned 3-button footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f)),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpringIconButton(onClick = onPin) {
                        Icon(
                            imageVector = if (tab.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (tab.isPinned) "Unpin tab" else "Pin tab",
                            tint = if (tab.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    SpringIconButton(onClick = onFolder) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = "Assign folder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    SpringIconButton(onClick = onDuplicate) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Duplicate tab",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
