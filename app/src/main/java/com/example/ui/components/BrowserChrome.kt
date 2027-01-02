package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BrowserTab
import com.example.data.MOBCOB_HOME_URL
import com.example.engine.UrlHelper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.WarningAmber

@Composable
fun DesktopTabStrip(
    tabs: List<BrowserTab>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.sm, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val isActive = tab.id == activeTabId
                    Surface(
                        onClick = { onSelectTab(tab.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shadowElevation = if (isActive) 2.dp else 0.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .widthIn(min = 128.dp, max = 216.dp)
                            .height(36.dp)
                            .border(
                                width = if (isActive) 1.dp else 0.dp,
                                color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.40f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (tab.isPrivate) Icons.Outlined.Lock else Icons.Outlined.Public,
                                contentDescription = null,
                                tint = if (tab.isPrivate) PrivateAccent else if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = tab.title.ifBlank { UrlHelper.displayHost(tab.url) },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            SpringIconButton(onClick = { onCloseTab(tab.id) }, kickRotation = 90f) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close tab",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
            SpringIconButton(onClick = onNewTab, kickRotation = 90f, modifier = Modifier.testTag("desktop_strip_new_tab")) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.action_new_tab),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun BrowserAddressBar(
    tab: BrowserTab,
    isBookmarked: Boolean,
    showCompactNavIcons: Boolean,
    compactDensity: Boolean,
    onOmniboxClick: () -> Unit,
    onSiteInfoClick: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    tabCount: Int,
    modifier: Modifier = Modifier,
    onSwipeTab: (Int) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onHome: () -> Unit = {},
    searchBarGradientBrush: Brush? = null
) {
    val isHome = tab.url == MOBCOB_HOME_URL
    val isSecure = UrlHelper.isSecureUrl(tab.url)
    val haptic = LocalHapticFeedback.current
    var rawSwipeOffset by remember { mutableFloatStateOf(0f) }
    val smoothSwipeOffset by animateFloatAsState(
        targetValue = rawSwipeOffset.coerceIn(-48f, 48f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "omnibox_swipe"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (tab.isLoading && tab.progress in 1..99) {
                AnimatedShimmerProgress(
                    progress = tab.progress / 100f,
                    isPrivate = tab.isPrivate,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Spacer(modifier = Modifier.height(2.dp))
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isUltraNarrow = maxWidth < 340.dp
                val pillHeight = if (compactDensity || isUltraNarrow) 38.dp else 40.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isUltraNarrow) 4.dp else 8.dp,
                            vertical = if (compactDensity) 2.dp else 4.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isUltraNarrow) 0.dp else 2.dp)
                ) {
                    if (showCompactNavIcons) {
                        if (!isUltraNarrow) {
                            SpringIconButton(
                                onClick = onBack,
                                enabled = tab.canGoBack || !isHome,
                                kickTranslationX = -8f,
                                modifier = Modifier.testTag("top_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back), modifier = Modifier.size(19.dp))
                            }
                            SpringIconButton(
                                onClick = onForward,
                                enabled = tab.canGoForward,
                                kickTranslationX = 8f,
                                modifier = Modifier.testTag("top_forward_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = stringResource(R.string.action_forward), modifier = Modifier.size(19.dp))
                            }
                        }
                        AnimatedHomeButton(
                            isHome = isHome,
                            onClick = onHome,
                            modifier = Modifier.testTag("top_home_button")
                        )
                    }

                    // Sleek mobile Omnibox Pill — swipe left/right to switch tabs instantly, spring press feedback
                    val pillInteraction = remember { MutableInteractionSource() }
                    val isPillPressed by pillInteraction.collectIsPressedAsState()
                    val pillPressScale by animateFloatAsState(
                        targetValue = if (isPillPressed) 0.98f else 1f,
                        animationSpec = spring(dampingRatio = 0.56f, stiffness = 560f),
                        label = "omnibox_pill_press"
                    )
                    Surface(
                        onClick = onOmniboxClick,
                        interactionSource = pillInteraction,
                        shape = RoundedCornerShape(99.dp),
                        color = when {
                            tab.isPrivate -> PrivateAccent.copy(alpha = 0.16f)
                            searchBarGradientBrush != null -> Color.Transparent
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                            .height(pillHeight)
                            .then(
                                if (!tab.isPrivate && searchBarGradientBrush != null) {
                                    Modifier.background(searchBarGradientBrush, RoundedCornerShape(99.dp))
                                } else Modifier
                            )
                            .graphicsLayer {
                                translationX = smoothSwipeOffset * 0.45f
                                scaleX = pillPressScale
                                scaleY = pillPressScale
                            }
                            .pointerInput(tabCount) {
                                if (tabCount < 2) return@pointerInput
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        when {
                                            rawSwipeOffset <= -72f -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSwipeTab(1)
                                            }
                                            rawSwipeOffset >= 72f -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSwipeTab(-1)
                                            }
                                        }
                                        rawSwipeOffset = 0f
                                    },
                                    onDragCancel = { rawSwipeOffset = 0f },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        rawSwipeOffset += dragAmount
                                    }
                                )
                            }
                            .border(
                                width = if (tab.isPrivate || tab.isLoading || isPillPressed) 1.45.dp else 1.dp,
                                brush = Brush.horizontalGradient(
                                    if (tab.isPrivate) {
                                        listOf(PrivateAccent.copy(alpha = 0.78f), Color(0xFFEC4899).copy(alpha = 0.58f))
                                    } else if (tab.isLoading || isPillPressed) {
                                        listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.80f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.70f))
                                    } else {
                                        listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f))
                                    }
                                ),
                                shape = RoundedCornerShape(99.dp)
                            )
                            .testTag("address_bar_pill")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isHome) {
                                SpringIconButton(
                                    onClick = onSiteInfoClick,
                                    pressedScale = 0.76f,
                                    kickRotation = -14f,
                                    kickTranslationY = -3f,
                                    modifier = Modifier.testTag("omnibox_site_info_button")
                                ) {
                                    AnimatedSecurityLock(
                                        isSecure = isSecure,
                                        isOffline = tab.isOfflineArchive,
                                        isPrivate = tab.isPrivate,
                                        iconSize = 16.dp
                                    )
                                }
                            } else {
                                SpringIconButton(
                                    onClick = onSiteInfoClick,
                                    pressedScale = 0.76f,
                                    kickRotation = -12f,
                                    kickTranslationY = -3f,
                                    modifier = Modifier.testTag("omnibox_home_safe_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = "Mobcob Homepage · Verified Safe",
                                        tint = if (tab.isPrivate) PrivateAccent else SecureGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Text(
                                text = if (isHome) {
                                    stringResource(R.string.omnibox_placeholder)
                                } else {
                                    UrlHelper.displayHost(tab.url)
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isHome) FontWeight.Normal else FontWeight.Medium
                                ),
                                color = if (isHome) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (tab.isSandboxed) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .padding(end = 3.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color(0xFFD97706))
                                        .bouncePress(pressedScale = 0.88f, enableHaptic = true, onClick = onSiteInfoClick)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                        .testTag("omnibox_sandbox_badge")
                                ) {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = "Sandboxed session",
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Sandbox",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }

                            if (tab.blockedCount > 0) {
                                val badgeAccent = if (tab.isPrivate) PrivateAccent else SecureGreen
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier
                                        .padding(end = 3.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(badgeAccent)
                                        .bouncePress(pressedScale = 0.86f, enableHaptic = true, onClick = onSiteInfoClick)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = "Blocked ads and trackers",
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = tab.blockedCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }

                            if (tab.isMuted) {
                                SpringIconButton(
                                    onClick = onToggleMute,
                                    modifier = Modifier.testTag("omnibox_unmute_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeOff,
                                        contentDescription = "Page muted — tap to unmute",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            if (!isHome && !tab.isOfflineArchive) {
                                AnimatedBookmarkButton(
                                    isBookmarked = isBookmarked,
                                    onClick = onToggleBookmark,
                                    modifier = Modifier.testTag("omnibox_bookmark_button")
                                )
                            } else {
                                Spacer(modifier = Modifier.size(10.dp))
                            }
                        }
                    }

                    if (!isHome) {
                        AnimatedRefreshButton(
                            isLoading = tab.isLoading,
                            onClick = onReloadOrStop,
                            modifier = Modifier.testTag("address_bar_reload_button")
                        )
                    }

                    if (showCompactNavIcons) {
                        TabCountButton(count = tabCount, isPrivate = tab.isPrivate, onClick = onOpenTabs, modifier = Modifier.testTag("top_tabs_button"))
                        AnimatedMenuButton(onClick = onOpenMenu, modifier = Modifier.testTag("top_menu_button"))
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
fun BrowserBottomNavBar(
    tab: BrowserTab,
    tabCount: Int,
    compactDensity: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compactDensity) 44.dp else 48.dp)
                    .padding(horizontal = Space.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpringIconButton(
                    onClick = onBack,
                    enabled = tab.canGoBack || tab.url != MOBCOB_HOME_URL,
                    kickTranslationX = -8f,
                    modifier = Modifier.testTag("nav_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back), modifier = Modifier.size(20.dp))
                }
                SpringIconButton(
                    onClick = onForward,
                    enabled = tab.canGoForward,
                    kickTranslationX = 8f,
                    modifier = Modifier.testTag("nav_forward_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = stringResource(R.string.action_forward), modifier = Modifier.size(20.dp))
                }
                AnimatedHomeButton(
                    isHome = tab.url == MOBCOB_HOME_URL,
                    onClick = onHome,
                    modifier = Modifier.testTag("nav_home_button")
                )
                TabCountButton(count = tabCount, isPrivate = tab.isPrivate, onClick = onOpenTabs, modifier = Modifier.testTag("nav_tabs_button"))
                AnimatedMenuButton(onClick = onOpenMenu, modifier = Modifier.testTag("nav_menu_button"))
            }
        }
    }
}

@Composable
fun TabCountButton(
    count: Int,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedTabBadge(count = count, isPrivate = isPrivate, onClick = onClick, modifier = modifier)
}

@Composable
fun FindInPageBar(
    query: String,
    matchIndex: Int,
    matchTotal: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(19.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(19.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Find in page",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("find_in_page_input")
                            )
                        }
                        if (query.isNotEmpty()) {
                            Text(
                                text = if (matchTotal == 0) "0/0" else "$matchIndex/$matchTotal",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (matchTotal == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                SpringIconButton(onClick = onPrev, enabled = matchTotal > 0, kickTranslationY = -6f) {
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match", modifier = Modifier.size(20.dp))
                }
                SpringIconButton(onClick = onNext, enabled = matchTotal > 0, kickTranslationY = 6f) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match", modifier = Modifier.size(20.dp))
                }
                SpringIconButton(onClick = onClose, modifier = Modifier.testTag("find_in_page_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), modifier = Modifier.size(19.dp))
                }
            }
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        }
    }
}
