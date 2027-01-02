package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BrowserTab
import com.example.data.ConsoleLogEntry
import com.example.data.DomNodeSnapshot
import com.example.data.PagePerfSnapshot
import com.example.data.StorageItem
import com.example.engine.BrowserWorkerPool
import com.example.engine.UrlHelper
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.contrastOn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DevToolTab(val label: String, val icon: ImageVector) {
    CONSOLE("Console", Icons.Outlined.Terminal),
    ELEMENTS("DOM", Icons.Outlined.AccountTree),
    STORAGE("Storage", Icons.Outlined.Storage),
    NETWORK("Perf", Icons.Outlined.Speed)
}

@Composable
fun DevToolsSheet(
    tab: BrowserTab,
    consoleLogs: List<ConsoleLogEntry>,
    domNodes: List<DomNodeSnapshot>,
    storageItems: List<StorageItem>,
    perfSnapshot: PagePerfSnapshot,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onRunJs: (String) -> Unit,
    onClearConsole: () -> Unit,
    onHighlightSelector: (String) -> Unit,
    onSaveStorage: (scope: String, key: String, value: String) -> Unit,
    onDeleteStorage: (scope: String, key: String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    var selectedTab by remember { mutableIntStateOf(0) }
    var jsCommand by remember { mutableStateOf("") }
    var logFilter by remember { mutableStateOf("ALL") }
    var storageFilter by remember { mutableStateOf("LOCAL") }
    var domFilter by remember { mutableStateOf("") }
    var showAddStorageDialog by remember { mutableStateOf(false) }

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    MobcobAmbientBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .weight(1f)
            ) {
                GlassSheetHeader(
                    title = "DevTools",
                    subtitle = if (UrlHelper.isInternalUrl(tab.url)) "No active webpage" else UrlHelper.displayHost(tab.url),
                    icon = Icons.Outlined.Code,
                    iconAccent = Color(0xFF0284C7),
                    onClose = onDismiss,
                    modifier = Modifier.testTag("devtools_close"),
                    trailing = {
                        SpringIconButton(onClick = onRefresh, modifier = Modifier.testTag("devtools_refresh")) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh DevTools", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                )

                // Segmented animated tab strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = Space.md, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm)
                ) {
                    DevToolTab.entries.forEachIndexed { idx, dt ->
                        val selected = selectedTab == idx
                        val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                        val fg = if (selected) contrastOn(bg) else MaterialTheme.colorScheme.onSurface
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = bg,
                            shadowElevation = if (selected) 3.dp else 0.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .border(
                                    width = if (selected) 0.dp else 0.75.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(99.dp)
                                )
                                .clip(RoundedCornerShape(99.dp))
                                .bouncePress(pressedScale = 0.93f, enableHaptic = true) { selectedTab = idx }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(dt.icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                                Text(dt.label, style = MaterialTheme.typography.labelLarge, color = fg)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(Space.xs))

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier.weight(1f),
                    label = "devtools_tab_content"
                ) { index ->
                    when (index) {
                        // --- CONSOLE + INTERACTIVE JS RUNNER ---
                        0 -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Space.md, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("ALL", "ERROR", "WARN", "LOG").forEach { lvl ->
                                        val active = logFilter == lvl
                                        val chipBg = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = chipBg,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(34.dp)
                                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                                                .clip(RoundedCornerShape(99.dp))
                                                .bouncePress(pressedScale = 0.94f) { logFilter = lvl }
                                        ) {
                                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                                Text(
                                                    lvl,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = if (active) contrastOn(chipBg) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    SpringIconButton(onClick = onClearConsole) {
                                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear console", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                    }
                                }

                                val visibleLogs = remember(consoleLogs, logFilter) {
                                    if (logFilter == "ALL") consoleLogs else consoleLogs.filter { it.level == logFilter }
                                }

                                if (visibleLogs.isEmpty()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text(
                                            "No console logs yet. Try running JS below (e.g. document.title).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.xs),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(visibleLogs, key = { it.id }) { entry ->
                                            val accent = when (entry.level) {
                                                "ERROR" -> Color(0xFFDC2626)
                                                "WARN" -> Color(0xFFD97706)
                                                "EVAL" -> Color(0xFF7C3AED)
                                                else -> Color(0xFF0284C7)
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(0.75.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Surface(shape = RoundedCornerShape(6.dp), color = accent) {
                                                            Text(
                                                                entry.level,
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = contrastOn(accent),
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = buildString {
                                                                append(timeFmt.format(Date(entry.timestamp)))
                                                                if (entry.source.isNotBlank()) append(" · ${entry.source}:${entry.lineNumber}")
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = entry.message,
                                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Live JS evaluator input
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Space.md, vertical = Space.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Space.sm)
                                ) {
                                    OutlinedTextField(
                                        value = jsCommand,
                                        onValueChange = { jsCommand = it },
                                        placeholder = { Text("Run JS: document.title") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                        keyboardActions = KeyboardActions(onSend = {
                                            if (jsCommand.isNotBlank()) {
                                                onRunJs(jsCommand)
                                                jsCommand = ""
                                            }
                                        }),
                                        modifier = Modifier.weight(1f).testTag("devtools_js_input")
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .bouncePress(pressedScale = 0.90f, enableHaptic = true) {
                                                if (jsCommand.isNotBlank()) {
                                                    onRunJs(jsCommand)
                                                    jsCommand = ""
                                                }
                                            }
                                            .testTag("devtools_js_run")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "Run JS",
                                                tint = contrastOn(MaterialTheme.colorScheme.primary),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // --- ELEMENTS / DOM INSPECTOR ---
                        1 -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                GlassSearchPill(
                                    value = domFilter,
                                    onValueChange = { domFilter = it },
                                    placeholder = "Filter tag, #id, or .class…",
                                    modifier = Modifier.padding(horizontal = Space.md, vertical = 4.dp)
                                )
                                val filteredDom = remember(domNodes, domFilter) {
                                    val q = domFilter.trim().lowercase()
                                    if (q.isEmpty()) domNodes
                                    else domNodes.filter {
                                        it.tag.contains(q) || it.id.lowercase().contains(q) ||
                                            it.className.lowercase().contains(q) || it.textPreview.lowercase().contains(q)
                                    }
                                }
                                if (filteredDom.isEmpty()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text(
                                            if (isLoading) "Inspecting DOM tree…" else "No DOM nodes captured yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(Space.md),
                                        verticalArrangement = Arrangement.spacedBy(Space.sm)
                                    ) {
                                        items(filteredDom) { node ->
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            text = buildString {
                                                                append("<${node.tag}")
                                                                if (node.id.isNotBlank()) append(" #${node.id}")
                                                                if (node.className.isNotBlank()) append(" .${node.className}")
                                                                append(">")
                                                            },
                                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold),
                                                            color = MaterialTheme.colorScheme.primary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (node.textPreview.isNotBlank()) {
                                                            Text(
                                                                node.textPreview,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    SpringIconButton(onClick = { onHighlightSelector(node.selector) }) {
                                                        Icon(Icons.Outlined.Visibility, contentDescription = "Highlight on page", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // --- STORAGE & COOKIE INSPECTOR ---
                        2 -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Space.md, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("LOCAL" to "Local", "SESSION" to "Session", "COOKIE" to "Cookies").forEach { (id, label) ->
                                        val active = storageFilter == id
                                        val count = storageItems.count { it.scope == id }
                                        val chipBg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = chipBg,
                                            modifier = Modifier
                                                .height(36.dp)
                                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                                                .clip(RoundedCornerShape(99.dp))
                                                .bouncePress(pressedScale = 0.94f) { storageFilter = id }
                                        ) {
                                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                                Text("$label ($count)", style = MaterialTheme.typography.labelMedium, color = if (active) contrastOn(chipBg) else MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    SpringIconButton(onClick = { showAddStorageDialog = true }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Add storage entry", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }

                                val filteredStorage = remember(storageItems, storageFilter) {
                                    storageItems.filter { it.scope == storageFilter }
                                }
                                if (filteredStorage.isEmpty()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text(
                                            "No $storageFilter keys found on this page.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(Space.md),
                                        verticalArrangement = Arrangement.spacedBy(Space.sm)
                                    ) {
                                        items(filteredStorage, key = { "${it.scope}:${it.key}" }) { item ->
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            item.key,
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace),
                                                            color = MaterialTheme.colorScheme.primary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            item.value.ifBlank { "(empty)" },
                                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    SpringIconButton(onClick = { onCopyText(item.value, "Value copied") }) {
                                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy value", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                                    }
                                                    SpringIconButton(onClick = { onDeleteStorage(item.scope, item.key) }) {
                                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete key", tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // --- NETWORK & PERFORMANCE ---
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(Space.md),
                                verticalArrangement = Arrangement.spacedBy(Space.item)
                            ) {
                                item {
                                    GlassSectionCard {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                            IconBadge(Icons.Outlined.Speed, Color(0xFF0284C7))
                                            Text("Page Load Timing", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                            PerfStatTile("TTFB", "${perfSnapshot.ttfbMs} ms", Color(0xFF0284C7), Modifier.weight(1f))
                                            PerfStatTile("DOM Ready", "${perfSnapshot.domReadyMs} ms", SecureGreen, Modifier.weight(1f))
                                            PerfStatTile("Load", "${perfSnapshot.loadMs} ms", Color(0xFF7C3AED), Modifier.weight(1f))
                                        }
                                        if (perfSnapshot.transferNote.isNotBlank()) {
                                            Text(perfSnapshot.transferNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                item {
                                    GlassSectionCard {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                            IconBadge(Icons.Outlined.Memory, Color(0xFF1D4ED8))
                                            Text("Engine & Shields", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                        }
                                        DevInfoRow("DOM Elements", perfSnapshot.domNodes.toString())
                                        DevInfoRow("Scripts / Images / CSS", "${perfSnapshot.scriptsCount} / ${perfSnapshot.imagesCount} / ${perfSnapshot.stylesheetsCount}")
                                        DevInfoRow("Ads & Trackers Blocked", tab.blockedCount.toString())
                                        DevInfoRow("Parallel V8 Pool", "${BrowserWorkerPool.computeParallelism} compute · ${BrowserWorkerPool.ioParallelism} I/O (${BrowserWorkerPool.cpuCores}c)")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddStorageDialog) {
        var newKey by remember { mutableStateOf("") }
        var newValue by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddStorageDialog = false },
            title = { Text("Add $storageFilter Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(value = newKey, onValueChange = { newKey = it }, label = { Text("Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newValue, onValueChange = { newValue = it }, label = { Text("Value") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newKey.isNotBlank()) {
                        onSaveStorage(storageFilter, newKey, newValue)
                        showAddStorageDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddStorageDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PerfStatTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DevInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
    }
}
