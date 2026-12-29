package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.BookmarkEntity
import com.example.data.BrowserSettings
import com.example.data.HistoryEntity
import com.example.data.HomepageWallpaper
import com.example.engine.BrowserWorkerPool
import com.example.engine.UrlHelper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.contrastOn
import kotlin.math.roundToInt

@Composable
fun StartPage(
    settings: BrowserSettings,
    isPrivate: Boolean,
    isOnline: Boolean,
    totalBlockedTrackers: Int,
    pinnedBookmarks: List<BookmarkEntity>,
    recentHistory: List<HistoryEntity>,
    clipboardCandidate: String?,
    activeAccountInitial: String,
    activeAccountColorHex: Long,
    onOpenAccounts: () -> Unit,
    onOpenWallpapers: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onDeleteShortcut: (BookmarkEntity) -> Unit,
    onRenameShortcut: (BookmarkEntity, String) -> Unit = { _, _ -> },
    onToggleLockShortcut: (BookmarkEntity) -> Unit = {},
    onReorderShortcuts: (List<Long>) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenOffline: () -> Unit,
    onAddShortcut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasRichWallpaper = !isPrivate && settings.homepageWallpaper != HomepageWallpaper.NONE.id
    val heroTextColor = if (hasRichWallpaper) Color.White else MaterialTheme.colorScheme.onSurface
    val heroMutedColor = if (hasRichWallpaper) Color.White.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant
    val plateColor = if (hasRichWallpaper) {
        Color.Black.copy(alpha = 0.36f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
    }
    val glassPill = if (hasRichWallpaper) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderStroke = if (hasRichWallpaper) {
        Color.White.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
    }

    val haptic = LocalHapticFeedback.current
    var isEditingShortcuts by remember { mutableStateOf(false) }
    var orderedShortcuts by remember { mutableStateOf(pinnedBookmarks.take(12)) }
    LaunchedEffect(pinnedBookmarks) {
        orderedShortcuts = pinnedBookmarks.take(12)
    }

    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var isOverTrash by remember { mutableStateOf(false) }
    var renamingItem by remember { mutableStateOf<BookmarkEntity?>(null) }
    var actionMenuItemId by remember { mutableStateOf<Long?>(null) }

    val recentUnique = remember(recentHistory) {
        val seenHosts = mutableSetOf<String>()
        buildList {
            for (item in recentHistory) {
                val host = UrlHelper.displayHost(item.url)
                if (host.isNotBlank() && seenHosts.add(host)) {
                    add(item)
                    if (size >= 6) break
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        HomepageBackgroundLayer(
            settings = settings,
            isPrivate = isPrivate,
            modifier = Modifier.fillMaxSize()
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.sm)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Vibrant, compact top identity strip
                    StaggeredEntrance(index = 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                val gradStart = if (isPrivate) PrivateAccent else MaterialTheme.colorScheme.primary
                                val gradEnd = if (isPrivate) Color(0xFFEC4899) else MaterialTheme.colorScheme.secondary
                                if (isPrivate) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
                                            .border(1.dp, Color.White.copy(alpha = 0.36f), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "Private session",
                                            tint = contrastOn(gradStart),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                } else {
                                    MobcobLogoBadge(
                                        badgeSize = 32.dp,
                                        cornerRadius = 10.dp,
                                        startColor = gradStart,
                                        endColor = gradEnd
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (isPrivate) "Private" else stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = heroTextColor
                                    )
                                    Text(
                                        text = if (isPrivate) {
                                            "Zero history · sealed session"
                                        } else if (totalBlockedTrackers > 0) {
                                            "$totalBlockedTrackers trackers blocked"
                                        } else {
                                            "Shield active · fast engine"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroMutedColor,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (!isPrivate) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    SpringIconButton(
                                        onClick = onOpenWallpapers,
                                        modifier = Modifier.testTag("start_page_wallpaper_button")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(plateColor)
                                                .border(1.dp, borderStroke, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.Wallpaper,
                                                contentDescription = "Wallpaper & theme",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .bouncePress(pressedScale = 0.88f, enableHaptic = true, onClick = onOpenAccounts)
                                            .testTag("start_page_account_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val accColor = Color(activeAccountColorHex)
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(accColor)
                                                .border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = activeAccountInitial,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = contrastOn(accColor)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Crisp mobile hero + glowing search command pill
                    StaggeredEntrance(index = 1) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (isPrivate) "Browse Privately" else "Where to next?",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = heroTextColor,
                                textAlign = TextAlign.Center
                            )

                            if (!isOnline || settings.offlineFirstMode) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.CloudOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = if (!isOnline) "Offline mode" else "Offline cache active",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            // Glowing compact 46dp search command pill with reactive icon & shield spring animations
                            val searchBarInteraction = remember { MutableInteractionSource() }
                            val isSearchBarPressed by searchBarInteraction.collectIsPressedAsState()
                            val searchBarScale by animateFloatAsState(
                                targetValue = if (isSearchBarPressed) 0.96f else 1f,
                                animationSpec = spring(dampingRatio = 0.54f, stiffness = 520f),
                                label = "start_search_scale"
                            )
                            val lensScale by animateFloatAsState(
                                targetValue = if (isSearchBarPressed) 1.18f else 1f,
                                animationSpec = spring(dampingRatio = 0.42f, stiffness = 560f),
                                label = "start_lens_scale"
                            )
                            val lensTilt by animateFloatAsState(
                                targetValue = if (isSearchBarPressed) -16f else 0f,
                                animationSpec = spring(dampingRatio = 0.46f, stiffness = 500f),
                                label = "start_lens_tilt"
                            )
                            Surface(
                                shape = RoundedCornerShape(23.dp),
                                color = glassPill,
                                shadowElevation = if (isSearchBarPressed) 3.dp else 8.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .height(46.dp)
                                    .graphicsLayer {
                                        scaleX = searchBarScale
                                        scaleY = searchBarScale
                                    }
                                    .clip(RoundedCornerShape(23.dp))
                                    .border(
                                        width = if (isSearchBarPressed) 1.8.dp else 1.35.dp,
                                        brush = Brush.horizontalGradient(
                                            if (isPrivate) {
                                                listOf(PrivateAccent, Color(0xFFEC4899), MaterialTheme.colorScheme.tertiary)
                                            } else {
                                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.tertiary)
                                            }
                                        ),
                                        shape = RoundedCornerShape(23.dp)
                                    )
                                    .clickable(
                                        interactionSource = searchBarInteraction,
                                        indication = androidx.compose.material3.ripple()
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSearchClick()
                                    }
                                    .testTag("start_page_search_bar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 8.dp, end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    val searchAccent = if (isPrivate) PrivateAccent else MaterialTheme.colorScheme.primary
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .graphicsLayer {
                                                scaleX = lensScale
                                                scaleY = lensScale
                                                rotationZ = lensTilt
                                            }
                                            .clip(CircleShape)
                                            .background(searchAccent.copy(alpha = if (isSearchBarPressed) 0.24f else 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = searchAccent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.omnibox_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = if (isSearchBarPressed) 1.08f else 1f
                                                scaleY = if (isSearchBarPressed) 1.08f else 1f
                                            }
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(SecureGreen.copy(alpha = if (isSearchBarPressed) 0.24f else 0.16f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Shield,
                                                contentDescription = "Shield active",
                                                tint = SecureGreen,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Safe",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = SecureGreen
                                            )
                                        }
                                    }
                                }
                            }

                            // Instant 1-tap Clipboard Fast Action
                            AnimatedVisibility(
                                visible = !clipboardCandidate.isNullOrBlank(),
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                val clip = clipboardCandidate.orEmpty()
                                val isUrl = clip.startsWith("http://", true) ||
                                    clip.startsWith("https://", true) ||
                                    UrlHelper.looksLikeHost(clip)
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(99.dp))
                                        .bouncePress(pressedScale = 0.94f, enableHaptic = true) {
                                            onOpenUrl(clip)
                                        }
                                        .testTag("start_page_clipboard_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.ContentPasteGo,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isUrl) "Open copied link" else "Search \"$clip\"",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 220.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Draggable & Deletable Shortcuts Grid (floating squircles — no clunky card walls)
                    StaggeredEntrance(index = 2) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(Space.item)
                        ) {
                            // Drag-to-Remove Trash Drop Zone appears smoothly while dragging
                            AnimatedVisibility(
                                visible = draggingId != null,
                                enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                val trashBg by animateColorAsState(
                                    targetValue = if (isOverTrash) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                                    animationSpec = tween(180),
                                    label = "trash_bg"
                                )
                                val trashFg by animateColorAsState(
                                    targetValue = if (isOverTrash) Color.White else MaterialTheme.colorScheme.onErrorContainer,
                                    animationSpec = tween(180),
                                    label = "trash_fg"
                                )
                                val trashScale by animateFloatAsState(
                                    targetValue = if (isOverTrash) 1.04f else 1f,
                                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                                    label = "trash_scale"
                                )
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = trashBg,
                                    shadowElevation = if (isOverTrash) 12.dp else 4.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .graphicsLayer {
                                            scaleX = trashScale
                                            scaleY = trashScale
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            if (isOverTrash) Icons.Rounded.DeleteForever else Icons.Outlined.DeleteOutline,
                                            contentDescription = "Drop to remove shortcut",
                                            tint = trashFg,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isOverTrash) "Release to remove (Undo available)" else "Drag here to remove",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = trashFg
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isEditingShortcuts) "Tap a site for Rename, Lock, or Delete" else "Favorites",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = heroTextColor
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val editFg = if (isEditingShortcuts) contrastOn(MaterialTheme.colorScheme.primary) else heroTextColor
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = if (isEditingShortcuts) MaterialTheme.colorScheme.primary else plateColor,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .border(1.dp, if (isEditingShortcuts) Color.Transparent else borderStroke, RoundedCornerShape(99.dp))
                                            .bouncePress(pressedScale = 0.92f, enableHaptic = true) {
                                                isEditingShortcuts = !isEditingShortcuts
                                            }
                                            .testTag("start_page_edit_shortcuts")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isEditingShortcuts) Icons.Rounded.Check else Icons.Outlined.Tune,
                                                contentDescription = if (isEditingShortcuts) "Done editing" else "Edit shortcuts",
                                                tint = editFg,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (isEditingShortcuts) "Done" else "Edit",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = editFg
                                            )
                                        }
                                    }
                                }
                            }

                            // Clean frosted container housing crisp mobile-proportioned squircle icons
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (hasRichWallpaper) Color.Black.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                                    .border(1.dp, borderStroke.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                                    .padding(vertical = 8.dp, horizontal = 6.dp)
                            ) {
                                val density = LocalDensity.current
                                val cols = 4
                                val cellWidthDp = maxWidth / cols
                                val cellWidthPx = with(density) { cellWidthDp.toPx() }
                                val cellHeightPx = with(density) { 80.dp.toPx() }
                                val trashZoneTopThresholdPx = with(density) { (-30).dp.toPx() }

                                val totalItems = orderedShortcuts.size + 1 // +1 for Add slot
                                val rowCount = (totalItems + cols - 1) / cols
                                val gridHeightDp = with(density) { (rowCount * cellHeightPx).toDp() }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(gridHeightDp)
                                ) {
                                    orderedShortcuts.forEachIndexed { index, item ->
                                        val isDragging = draggingId == item.id
                                        val col = index % cols
                                        val row = index / cols
                                        val baseX = col * cellWidthPx
                                        val baseY = row * cellHeightPx

                                        val animatedX by animateFloatAsState(
                                            targetValue = if (isDragging) baseX + dragDelta.x else baseX,
                                            animationSpec = if (isDragging) spring(stiffness = 2800f) else spring(dampingRatio = 0.72f, stiffness = 420f),
                                            label = "tile_x_${item.id}"
                                        )
                                        val animatedY by animateFloatAsState(
                                            targetValue = if (isDragging) baseY + dragDelta.y else baseY,
                                            animationSpec = if (isDragging) spring(stiffness = 2800f) else spring(dampingRatio = 0.72f, stiffness = 420f),
                                            label = "tile_y_${item.id}"
                                        )

                                        DraggableShortcutSquircle(
                                            item = item,
                                            isDragging = isDragging,
                                            isOverTrash = isDragging && isOverTrash,
                                            isEditing = isEditingShortcuts,
                                            showMenu = actionMenuItemId == item.id,
                                            labelColor = heroTextColor,
                                            squircleBg = glassPill,
                                            onClick = {
                                                if (isEditingShortcuts) {
                                                    actionMenuItemId = item.id
                                                } else {
                                                    onOpenUrl(item.url)
                                                }
                                            },
                                            onDismissMenu = { actionMenuItemId = null },
                                            onRename = {
                                                actionMenuItemId = null
                                                renamingItem = item
                                            },
                                            onToggleLock = {
                                                actionMenuItemId = null
                                                onToggleLockShortcut(item)
                                            },
                                            onDelete = {
                                                actionMenuItemId = null
                                                onDeleteShortcut(item)
                                            },
                                            onOpenNewTab = {
                                                actionMenuItemId = null
                                                onOpenInNewTab(item.url)
                                            },
                                            modifier = Modifier
                                                .zIndex(if (isDragging) 20f else 1f)
                                                .offset { IntOffset(animatedX.roundToInt(), animatedY.roundToInt()) }
                                                .size(width = cellWidthDp, height = 80.dp)
                                                .pointerInput(item.id, item.isLocked, orderedShortcuts.size) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            if (item.isLocked) {
                                                                actionMenuItemId = item.id
                                                                return@detectDragGesturesAfterLongPress
                                                            }
                                                            draggingId = item.id
                                                            dragDelta = Offset.Zero
                                                            isOverTrash = false
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            if (draggingId != item.id) return@detectDragGesturesAfterLongPress
                                                            change.consume()
                                                            dragDelta += dragAmount
                                                            val activeIdx = orderedShortcuts.indexOfFirst { it.id == item.id }
                                                            if (activeIdx == -1) return@detectDragGesturesAfterLongPress
                                                            val curCol = activeIdx % cols
                                                            val curRow = activeIdx / cols
                                                            val centerX = (curCol + 0.5f) * cellWidthPx + dragDelta.x
                                                            val centerY = (curRow + 0.5f) * cellHeightPx + dragDelta.y

                                                            if (centerY < trashZoneTopThresholdPx) {
                                                                if (!isOverTrash) {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    isOverTrash = true
                                                                }
                                                            } else {
                                                                isOverTrash = false
                                                                val targetCol = (centerX / cellWidthPx).toInt().coerceIn(0, cols - 1)
                                                                val targetRow = (centerY / cellHeightPx).toInt().coerceIn(0, (orderedShortcuts.lastIndex) / cols)
                                                                val targetIdx = (targetRow * cols + targetCol).coerceIn(0, orderedShortcuts.lastIndex)
                                                                if (targetIdx != activeIdx && !orderedShortcuts[targetIdx].isLocked) {
                                                                    val mutable = orderedShortcuts.toMutableList()
                                                                    val moved = mutable.removeAt(activeIdx)
                                                                    mutable.add(targetIdx, moved)
                                                                    orderedShortcuts = mutable
                                                                    // Shift dragDelta by slot displacement so finger stays glued to icon
                                                                    val newCol = targetIdx % cols
                                                                    val newRow = targetIdx / cols
                                                                    dragDelta = Offset(
                                                                        x = dragDelta.x - (newCol - curCol) * cellWidthPx,
                                                                        y = dragDelta.y - (newRow - curRow) * cellHeightPx
                                                                    )
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            if (draggingId != item.id) return@detectDragGesturesAfterLongPress
                                                            val totalDragDist = dragDelta.getDistance()
                                                            val shouldDelete = isOverTrash
                                                            val finishedItem = orderedShortcuts.firstOrNull { it.id == item.id }
                                                            val newOrder = orderedShortcuts.map { it.id }
                                                            draggingId = null
                                                            dragDelta = Offset.Zero
                                                            isOverTrash = false
                                                            if (shouldDelete && finishedItem != null) {
                                                                onDeleteShortcut(finishedItem)
                                                            } else if (totalDragDist < 12f) {
                                                                actionMenuItemId = item.id
                                                            } else {
                                                                onReorderShortcuts(newOrder)
                                                            }
                                                        },
                                                        onDragCancel = {
                                                            draggingId = null
                                                            dragDelta = Offset.Zero
                                                            isOverTrash = false
                                                        }
                                                    )
                                                }
                                        )
                                    }

                                    // Crisp "+ Add" slot anchored at end of grid
                                    val addIndex = orderedShortcuts.size
                                    val addCol = addIndex % cols
                                    val addRow = addIndex / cols
                                    Column(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    (addCol * cellWidthPx).roundToInt(),
                                                    (addRow * cellHeightPx).roundToInt()
                                                )
                                            }
                                            .size(width = cellWidthDp, height = 80.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .bouncePress(pressedScale = 0.88f, enableHaptic = true, onClick = onAddShortcut)
                                            .testTag("speed_dial_add_button"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.Add,
                                                contentDescription = "Add shortcut",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Add",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = heroMutedColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Jump Back In — Recent Sites (Arc / Chrome most-used quick resume)
                    if (!isPrivate && recentUnique.isNotEmpty()) {
                        StaggeredEntrance(index = 3) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(Space.sm)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Jump back in",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = heroTextColor
                                    )
                                    Text(
                                        text = "History",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (hasRichWallpaper) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onOpenHistory)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(Space.sm)
                                ) {
                                    recentUnique.forEach { entry ->
                                        RecentHistoryPill(
                                            entry = entry,
                                            surfaceColor = glassPill,
                                            borderColor = borderStroke,
                                            onClick = { onOpenUrl(entry.url) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Vibrant color-coded quick-access pills
                    StaggeredEntrance(index = 4) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickPillLink("Bookmarks", Icons.Outlined.BookmarkBorder, Color(0xFFF59E0B), plateColor, borderStroke, heroTextColor, onOpenBookmarks)
                            QuickPillLink("History", Icons.Outlined.History, Color(0xFF0EA5E9), plateColor, borderStroke, heroTextColor, onOpenHistory)
                            QuickPillLink("Downloads", Icons.Outlined.CloudDownload, Color(0xFF8B5CF6), plateColor, borderStroke, heroTextColor, onOpenDownloads)
                            QuickPillLink("Offline", Icons.Outlined.CloudDone, SecureGreen, plateColor, borderStroke, heroTextColor, onOpenOffline)
                        }
                    }

                    Text(
                        text = "Mobcob Browser · Fons Publicus Org",
                        style = MaterialTheme.typography.labelSmall,
                        color = heroMutedColor.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = Space.xs, bottom = Space.md)
                    )
                }
            }
        }

        // Rename Shortcut Dialog
        renamingItem?.let { target ->
            var newTitle by remember(target.id) { mutableStateOf(target.title) }
            AlertDialog(
                onDismissRequest = { renamingItem = null },
                title = { Text("Rename shortcut") },
                text = {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        singleLine = true,
                        label = { Text("Shortcut name") },
                        modifier = Modifier.fillMaxWidth().testTag("shortcut_rename_input")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onRenameShortcut(target, newTitle)
                            renamingItem = null
                        },
                        enabled = newTitle.isNotBlank()
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { renamingItem = null }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun DraggableShortcutSquircle(
    item: BookmarkEntity,
    isDragging: Boolean,
    isOverTrash: Boolean,
    isEditing: Boolean,
    showMenu: Boolean,
    labelColor: Color,
    squircleBg: Color,
    onClick: () -> Unit,
    onDismissMenu: () -> Unit,
    onRename: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit,
    onOpenNewTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val faviconUrl = BrowserWorkerPool.faviconUrlFor(item.url)
    val fallbackInitial = UrlHelper.initialLetter(item.title, item.url)

    val jiggle = if (isEditing && !isDragging && !item.isLocked) {
        val infinite = rememberInfiniteTransition(label = "jiggle_${item.id}")
        val rot by infinite.animateFloat(
            initialValue = -2.2f,
            targetValue = 2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(150 + ((item.id % 4) * 20).toInt(), easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "jiggle_rot_${item.id}"
        )
        rot
    } else {
        0f
    }

    val scale by animateFloatAsState(
        targetValue = when {
            isOverTrash -> 0.82f
            isDragging -> 1.15f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 460f),
        label = "shortcut_scale_${item.id}"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isOverTrash) 0.55f else 1f,
        animationSpec = tween(140),
        label = "shortcut_alpha_${item.id}"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = jiggle
                this.alpha = alpha
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !isDragging, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = squircleBg,
                shadowElevation = if (isDragging) 12.dp else 3.dp,
                modifier = Modifier
                    .padding(top = 4.dp, end = 4.dp, start = 4.dp)
                    .size(46.dp)
                    .border(
                        width = if (isDragging) 1.5.dp else 0.75.dp,
                        color = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f),
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (faviconUrl != null) {
                        SubcomposeAsyncImage(
                            model = faviconUrl,
                            contentDescription = "${item.title} icon",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)),
                            loading = {
                                Text(
                                    fallbackInitial,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            },
                            error = {
                                Text(
                                    fallbackInitial,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        )
                    } else {
                        Text(
                            fallbackInitial,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Lock badge when shortcut is pinned/locked in place
            if (item.isLocked && !isEditing) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .testTag("shortcut_locked_badge_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = "${item.title} locked in place",
                        tint = contrastOn(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            // Crisp animated action badge in Edit mode (Lock shows lock; unlocked shows More/Delete)
            androidx.compose.animation.AnimatedVisibility(
                visible = isEditing && !isDragging,
                enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (item.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        .border(1.5.dp, Color.White, CircleShape)
                        .clickable { if (item.isLocked) onClick() else onDelete() }
                        .testTag("shortcut_badge_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isLocked) Icons.Rounded.Lock else Icons.Rounded.Close,
                        contentDescription = if (item.isLocked) "Locked shortcut options" else "Remove ${item.title}",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = onDismissMenu
            ) {
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    onClick = onRename
                )
                DropdownMenuItem(
                    text = { Text(if (item.isLocked) "Unlock position" else "Lock in place") },
                    leadingIcon = {
                        Icon(
                            if (item.isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                            contentDescription = null
                        )
                    },
                    onClick = onToggleLock
                )
                DropdownMenuItem(
                    text = { Text("Open in new tab") },
                    leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                    onClick = onOpenNewTab
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            if (item.isLocked) "Delete (unlock first)" else "Delete",
                            color = if (item.isLocked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = if (item.isLocked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = onDelete
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun RecentHistoryPill(
    entry: HistoryEntity,
    surfaceColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    val host = UrlHelper.displayHost(entry.url)
    val faviconUrl = BrowserWorkerPool.faviconUrlFor(entry.url)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = surfaceColor,
        shadowElevation = 2.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = 124.dp, max = 176.dp)
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(0.85.dp, borderColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .bouncePress(pressedScale = 0.94f, enableHaptic = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                if (faviconUrl != null) {
                    SubcomposeAsyncImage(
                        model = faviconUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)),
                        error = {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    )
                } else {
                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title.ifBlank { host },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = host,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickPillLink(
    label: String,
    icon: ImageVector,
    accent: Color,
    bgColor: Color,
    borderColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = bgColor,
        shadowElevation = 2.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clip(RoundedCornerShape(99.dp))
            .border(0.9.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(99.dp))
            .bouncePress(pressedScale = 0.93f, enableHaptic = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = textColor,
                maxLines = 1
            )
        }
    }
}
