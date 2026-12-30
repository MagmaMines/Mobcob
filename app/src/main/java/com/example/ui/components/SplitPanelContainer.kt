package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Space
import kotlinx.coroutines.launch

/**
 * Resizable Split-Screen tool dock so users keep viewing and scrolling the live webpage
 * while using DevTools, Bookmarks, History, Downloads, Settings, Docs, APIs, Passwords, or Reader.
 * Tracks drag deltas in root screen coordinates to prevent frame-lag oscillation near bounds.
 */
@Composable
fun SplitToolDock(
    title: String,
    icon: ImageVector,
    accent: Color,
    isExpandedScreen: Boolean,
    totalDimensionPx: Float,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    canGoBack: Boolean = false,
    canGoForward: Boolean = false,
    onBack: (() -> Unit)? = null,
    onForward: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    var splitFraction by remember(isExpandedScreen) {
        mutableFloatStateOf(if (isExpandedScreen) 0.45f else 0.52f)
    }
    var isDragging by remember { mutableStateOf(false) }
    val animFraction = remember(isExpandedScreen) {
        Animatable(if (isExpandedScreen) 0.45f else 0.52f)
    }
    val targetFraction = if (isFullscreen && !isExpandedScreen) 1f else if (isFullscreen) 0.92f else splitFraction

    LaunchedEffect(targetFraction, isDragging) {
        if (!isDragging) {
            animFraction.animateTo(
                targetValue = targetFraction,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 460f)
            )
        }
    }

    val containerShape = if (isExpandedScreen) {
        RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
    } else if (isFullscreen) {
        RoundedCornerShape(0.dp)
    } else {
        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    }

    val safeFrac = animFraction.value.coerceIn(0.26f, 1f)
    val sizingModifier = if (isExpandedScreen) {
        Modifier
            .fillMaxHeight()
            .fillMaxWidth(safeFrac)
    } else {
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(safeFrac)
    }

    Surface(
        shape = containerShape,
        color = MaterialTheme.colorScheme.background,
        shadowElevation = 10.dp,
        modifier = modifier
            .then(sizingModifier)
            .border(
                width = if (isFullscreen && !isExpandedScreen) 0.dp else 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = containerShape
            )
            .clip(containerShape)
            .clipToBounds()
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            if (isExpandedScreen) {
                Row(modifier = Modifier.fillMaxSize()) {
                    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(16.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .onGloballyPositioned { handleCoords = it }
                            .pointerInput(totalDimensionPx, isFullscreen) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var lastRoot = handleCoords?.localToRoot(down.position) ?: down.position
                                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                        change.consume()
                                    }
                                    if (drag != null && !isFullscreen && totalDimensionPx > 1f) {
                                        isDragging = true
                                        lastRoot = handleCoords?.localToRoot(drag.position) ?: drag.position
                                        horizontalDrag(drag.id) { change ->
                                            val curRoot = handleCoords?.localToRoot(change.position) ?: change.position
                                            val dx = curRoot.x - lastRoot.x
                                            lastRoot = curRoot
                                            val next = (splitFraction - dx / totalDimensionPx).coerceIn(0.28f, 0.72f)
                                            splitFraction = next
                                            scope.launch { animFraction.snapTo(next) }
                                            change.consume()
                                        }
                                        isDragging = false
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        SplitDockHeader(
                            title = title,
                            icon = icon,
                            accent = accent,
                            showDragPill = false,
                            isFullscreen = isFullscreen,
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            onBack = onBack,
                            onForward = onForward,
                            onToggleFullscreen = onToggleFullscreen,
                            onClose = onClose
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                            content()
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    var headerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .onGloballyPositioned { headerCoords = it }
                            .pointerInput(totalDimensionPx, isFullscreen) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var lastRoot = headerCoords?.localToRoot(down.position) ?: down.position
                                    val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ ->
                                        change.consume()
                                    }
                                    if (drag != null && totalDimensionPx > 1f) {
                                        isDragging = true
                                        lastRoot = headerCoords?.localToRoot(drag.position) ?: drag.position
                                        var exitTriggered = false
                                        verticalDrag(drag.id) { change ->
                                            val curRoot = headerCoords?.localToRoot(change.position) ?: change.position
                                            val dy = curRoot.y - lastRoot.y
                                            lastRoot = curRoot
                                            if (isFullscreen) {
                                                if (!exitTriggered && dy > 16f) {
                                                    exitTriggered = true
                                                    splitFraction = 0.72f
                                                    scope.launch { animFraction.snapTo(0.72f) }
                                                    onToggleFullscreen()
                                                }
                                            } else {
                                                val next = (splitFraction - dy / totalDimensionPx).coerceIn(0.26f, 0.88f)
                                                splitFraction = next
                                                scope.launch { animFraction.snapTo(next) }
                                            }
                                            change.consume()
                                        }
                                        isDragging = false
                                    }
                                }
                            }
                    ) {
                        SplitDockHeader(
                            title = title,
                            icon = icon,
                            accent = accent,
                            showDragPill = true,
                            isFullscreen = isFullscreen,
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            onBack = onBack,
                            onForward = onForward,
                            onToggleFullscreen = onToggleFullscreen,
                            onClose = onClose
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitDockHeader(
    title: String,
    icon: ImageVector,
    accent: Color,
    showDragPill: Boolean,
    isFullscreen: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: (() -> Unit)?,
    onForward: (() -> Unit)?,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showDragPill) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(start = Space.md, end = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconBadge(icon, accent, badgeSize = 26.dp, iconSize = 15.dp, cornerRadius = 8.dp)
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onBack != null || onForward != null) {
                IconButton(
                    onClick = { onBack?.invoke() },
                    enabled = canGoBack && onBack != null,
                    modifier = Modifier.testTag("split_page_undo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo to previous page",
                        tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { onForward?.invoke() },
                    enabled = canGoForward && onForward != null,
                    modifier = Modifier.testTag("split_page_redo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo to next page",
                        tint = if (canGoForward) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .height(26.dp)
                    .padding(end = 2.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFullscreen) "Full" else "Split",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier.testTag("split_toggle_expand")
            ) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                    contentDescription = if (isFullscreen) "Half screen" else "Expand full",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("split_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close panel",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
