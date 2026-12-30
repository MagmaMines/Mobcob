package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.BrowserSettings
import com.example.data.HomepageWallpaper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.Space

val LocalAppWallpaperSettings = compositionLocalOf<BrowserSettings?> { null }

/**
 * Unified opaque atmospheric backdrop with GPU-drawn radial aurora orbs so every overlay
 * (Tabs, History, Offline, Bookmarks, Settings, Docs, Search, DevTools) feels rich, airy,
 * and effortless to read with zero bleed-through from webpages behind it.
 */
@Composable
fun MobcobAmbientBackdrop(
    isPrivate: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bg = MaterialTheme.colorScheme.background
    val isDark = (0.2126f * bg.red + 0.7152f * bg.green + 0.0722f * bg.blue) < 0.45f
    val primary = if (isPrivate) PrivateAccent else MaterialTheme.colorScheme.primary
    val secondary = if (isPrivate) Color(0xFFEC4899) else MaterialTheme.colorScheme.secondary
    val tertiary = if (isPrivate) Color(0xFF4F46E5) else MaterialTheme.colorScheme.tertiary
    val appWp = LocalAppWallpaperSettings.current
    val showAppWideWallpaper = !isPrivate &&
        appWp != null &&
        appWp.wallpaperAppWideEnabled &&
        appWp.homepageWallpaper != HomepageWallpaper.NONE.id

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                if (!showAppWideWallpaper) {
                    val w = size.width
                    val h = size.height
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = when {
                                    isPrivate -> 0.34f
                                    isDark -> 0.28f
                                    else -> 0.20f
                                }),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.12f, h * 0.04f),
                            radius = w * 0.96f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondary.copy(alpha = when {
                                    isPrivate -> 0.24f
                                    isDark -> 0.20f
                                    else -> 0.16f
                                }),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.95f, h * 0.22f),
                            radius = w * 0.82f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                tertiary.copy(alpha = when {
                                    isPrivate -> 0.22f
                                    isDark -> 0.18f
                                    else -> 0.14f
                                }),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.45f, h * 0.96f),
                            radius = w * 0.88f
                        )
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        if (showAppWideWallpaper && appWp != null) {
            HomepageBackgroundLayer(
                settings = appWp.copy(wallpaperAppWideEnabled = false),
                isPrivate = false,
                isBatterySaverActive = true,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg.copy(alpha = if (isDark) 0.72f else 0.78f))
            )
        }
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

/**
 * Compact, crisp frosted glass top bar shared across full-screen Mobcob sheets.
 */
@Composable
fun GlassSheetHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconAccent: Color = MaterialTheme.colorScheme.primary,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Space.item, vertical = if (compact) 2.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SpringIconButton(onClick = onClose, kickRotation = -90f) {
            Box(
                modifier = Modifier
                    .size(if (compact) 30.dp else 34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                    .border(
                        width = 0.9.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp)
                )
            }
        }

        IconBadge(
            icon = icon,
            tint = iconAccent,
            badgeSize = if (compact) 28.dp else 32.dp,
            iconSize = if (compact) 15.dp else 17.dp,
            cornerRadius = 10.dp
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = (if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium).copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (!compact && !subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        trailing()
    }
}

/**
 * Compact mobile-proportioned floating search pill with vibrant gradient hairline border.
 */
@Composable
fun GlassSearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    imeAction: ImeAction = ImeAction.Search,
    onImeAction: () -> Unit = {}
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 1.75.dp else 1.15.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "search_border_w"
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (isFocused) 0.85f else 0.42f,
        animationSpec = tween(200),
        label = "search_border_alpha"
    )
    val shadowElev by animateDpAsState(
        targetValue = if (isFocused) 7.dp else 4.dp,
        animationSpec = tween(200),
        label = "search_shadow"
    )
    val leadingPop = remember { Animatable(1f) }
    LaunchedEffect(isFocused) {
        if (isFocused) {
            leadingPop.snapTo(0.84f)
            leadingPop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 540f))
        }
    }

    Surface(
        shape = RoundedCornerShape(21.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = shadowElev,
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .border(
                width = borderWidth,
                brush = Brush.horizontalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = borderAlpha),
                        MaterialTheme.colorScheme.secondary.copy(alpha = borderAlpha * 0.82f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = borderAlpha * 0.76f)
                    )
                ),
                shape = RoundedCornerShape(21.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = if (leading != null) 8.dp else 13.dp, end = if (trailing != null) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = leadingPop.value
                    scaleY = leadingPop.value
                },
                contentAlignment = Alignment.Center
            ) {
                if (leading != null) {
                    leading()
                } else {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = imeAction),
                    keyboardActions = KeyboardActions(onAny = { onImeAction() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                )
            }
            if (trailing != null) {
                trailing()
            } else {
                AnimatedVisibility(
                    visible = value.isNotEmpty(),
                    enter = scaleIn(spring(dampingRatio = 0.52f, stiffness = 500f)) + fadeIn(tween(130)),
                    exit = scaleOut(tween(110)) + fadeOut(tween(110))
                ) {
                    SpringIconButton(onClick = { onValueChange("") }, kickRotation = 90f) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean elevated glass card for grouped settings, docs, or lists.
 */
@Composable
fun GlassSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.58f)
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}
