package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.theme.contrastOn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.data.PageAudioState
import com.example.data.SearchEngine
import com.example.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val animatedEntranceKeys = mutableSetOf<String>()

/**
 * Staggered spring entrance animation for cards, settings groups, and menu rows.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    animateOnceKey: String? = null,
    content: @Composable () -> Unit
) {
    val alreadyShown = remember(animateOnceKey) {
        animateOnceKey != null && animatedEntranceKeys.contains(animateOnceKey)
    }
    val alpha = remember { Animatable(if (alreadyShown) 1f else 0f) }
    val offsetY = remember { Animatable(if (alreadyShown) 0f else 22f) }
    LaunchedEffect(index, animateOnceKey) {
        if (alreadyShown) {
            alpha.snapTo(1f)
            offsetY.snapTo(0f)
            return@LaunchedEffect
        }
        delay((index.coerceAtMost(8) * 32L))
        launch { alpha.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
        launch {
            offsetY.animateTo(
                0f,
                spring(dampingRatio = 0.72f, stiffness = 420f)
            )
        }
        if (animateOnceKey != null) {
            animatedEntranceKeys.add(animateOnceKey)
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        }
    ) {
        content()
    }
}

/**
 * Vibrant rounded icon badge giving every Settings row, Menu item, and Doc card rich visual identity.
 */
@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    backgroundColor: Color = tint.copy(alpha = 0.14f),
    badgeSize: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    cornerRadius: Dp = 11.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Official Mobcob monogram emblem rendered inside a vibrant rounded gradient badge.
 */
@Composable
fun MobcobLogoBadge(
    badgeSize: Dp = 32.dp,
    cornerRadius: Dp = 10.dp,
    startColor: Color = MaterialTheme.colorScheme.primary,
    endColor: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .border(1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_mobcob_logo),
            contentDescription = "Mobcob logo",
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(contrastOn(startColor)),
            modifier = Modifier.size(badgeSize * 0.68f)
        )
    }
}

/**
 * Tactile 48.dp+ IconButton with underdamped spring squash/pop and optional kick rotation or nudge.
 */
@Composable
fun SpringIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pressedScale: Float = 0.80f,
    kickRotation: Float = 0f,
    kickTranslationX: Float = 0f,
    kickTranslationY: Float = 0f,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val kick = remember { Animatable(0f) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.44f, stiffness = 600f),
        label = "spring_btn_scale"
    )

    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                kick.snapTo(0f)
                kick.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 520f))
                kick.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 420f))
            }
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            rotationZ = kick.value * kickRotation
            translationX = kick.value * kickTranslationX
            translationY = kick.value * kickTranslationY
        }
    ) {
        content()
    }
}

/**
 * Refresh icon that smoothly spins 360° on tap and pulses cleanly while loading.
 */
@Composable
fun AnimatedRefreshButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val spinAnim = remember { Animatable(0f) }
    val infinite = rememberInfiniteTransition(label = "refresh_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stop_pulse"
    )
    SpringIconButton(
        onClick = {
            scope.launch {
                spinAnim.snapTo(0f)
                spinAnim.animateTo(
                    targetValue = 360f,
                    animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
                )
            }
            onClick()
        },
        modifier = modifier
    ) {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = {
                (scaleIn(spring(dampingRatio = 0.56f, stiffness = 460f)) + fadeIn(tween(150)))
                    .togetherWith(scaleOut(tween(110)) + fadeOut(tween(110)))
            },
            label = "refresh_stop_morph"
        ) { loading ->
            Icon(
                imageVector = if (loading) Icons.Rounded.Stop else Icons.Outlined.Refresh,
                contentDescription = if (loading) "Stop loading" else "Reload page",
                tint = if (loading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(19.dp)
                    .graphicsLayer {
                        val s = if (loading) pulse else 1f
                        scaleX = s
                        scaleY = s
                        rotationZ = if (loading) 0f else spinAnim.value
                    }
            )
        }
    }
}

/**
 * Bookmark icon that pops, rotates slightly, and morphs color with spring physics.
 */
@Composable
fun AnimatedBookmarkButton(
    isBookmarked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val popScale by animateFloatAsState(
        targetValue = if (isBookmarked) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 500f),
        label = "bookmark_pop"
    )
    val tint by animateColorAsState(
        targetValue = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "bookmark_tint"
    )
    SpringIconButton(onClick = onClick, kickRotation = if (isBookmarked) -14f else 16f, modifier = modifier) {
        AnimatedContent(
            targetState = isBookmarked,
            transitionSpec = {
                (scaleIn(spring(dampingRatio = 0.5f, stiffness = 520f)) + fadeIn()) togetherWith
                    (scaleOut() + fadeOut())
            },
            label = "bookmark_morph"
        ) { saved ->
            Icon(
                imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = if (saved) "Remove bookmark" else "Bookmark page",
                tint = tint,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { scaleX = popScale; scaleY = popScale }
            )
        }
    }
}

/**
 * Home button with gentle lift-and-settle spring feedback and vibrant active pill state.
 */
@Composable
fun AnimatedHomeButton(
    isHome: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (isHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(240),
        label = "home_tint"
    )
    SpringIconButton(onClick = onClick, kickTranslationY = -8f, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (isHome) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = isHome,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.5f)) + fadeIn()) togetherWith (scaleOut() + fadeOut())
                },
                label = "home_icon_morph"
            ) { active ->
                Icon(
                    imageVector = if (active) Icons.Rounded.Home else Icons.Outlined.Home,
                    contentDescription = "Home",
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Share & Download animated helper icon buttons with directional spring launches.
 */
@Composable
fun AnimatedShareIconButton(
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    SpringIconButton(
        onClick = onClick,
        kickTranslationX = 6f,
        kickTranslationY = -8f,
        kickRotation = -12f,
        modifier = modifier
    ) {
        Icon(Icons.Outlined.Share, contentDescription = "Share", tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun AnimatedDownloadIconButton(
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    SpringIconButton(
        onClick = onClick,
        kickTranslationY = 9f,
        modifier = modifier
    ) {
        Icon(Icons.Outlined.CloudDownload, contentDescription = "Download", tint = tint, modifier = Modifier.size(21.dp))
    }
}

@Composable
fun AnimatedMenuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SpringIconButton(
        onClick = onClick,
        kickRotation = 90f,
        modifier = modifier
    ) {
        Icon(Icons.Outlined.MoreVert, contentDescription = "Menu", modifier = Modifier.size(20.dp))
    }
}

/**
 * Animated tab count badge that bounces smoothly when tab count changes.
 */
@Composable
fun AnimatedTabBadge(
    count: Int,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isPrivate) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurface
    val fill = if (isPrivate) Color(0xFF8B5CF6).copy(alpha = 0.16f) else Color.Transparent
    SpringIconButton(onClick = onClick, kickRotation = 12f, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(21.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(fill)
                .border(width = 1.65.dp, color = accent, shape = RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = count,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.45f, stiffness = 540f)) + fadeIn()) togetherWith
                        (scaleOut() + fadeOut())
                },
                label = "tab_badge_count"
            ) { value ->
                Text(
                    text = if (value > 99) "∞" else value.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
            }
        }
    }
}

/**
 * Lively animated audio equalizer bars used in the Page Audio Player and Reader View.
 */
@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "eq")
    val b1 by infinite.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by infinite.animateFloat(
        initialValue = 0.9f, targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by infinite.animateFloat(
        initialValue = 0.35f, targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(490, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3"
    )
    val heights = if (isPlaying) listOf(b1, b2, b3, b1 * 0.8f) else listOf(0.28f, 0.45f, 0.35f, 0.25f)

    Row(
        modifier = modifier.height(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((18f * frac).dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(color)
            )
        }
    }
}

/**
 * Real favicon loader backed by DuckDuckGo's icon API (https://icons.duckduckgo.com/ip3/<host>.ico),
 * with crisp Canvas fallback while loading or offline.
 */
@Composable
fun SearchEngineLogo(
    engine: SearchEngine,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val bgBrush = when (engine) {
        SearchEngine.GOOGLE -> Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9)))
        SearchEngine.DUCKDUCKGO -> Brush.linearGradient(listOf(Color(0xFFDE5833), Color(0xFFC2410C)))
        SearchEngine.BRAVE -> Brush.linearGradient(listOf(Color(0xFFFB542B), Color(0xFFD92D20)))
        SearchEngine.STARTPAGE -> Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF2563EB)))
        SearchEngine.BING -> Brush.linearGradient(listOf(Color(0xFF00809D), Color(0xFF0284C7)))
        SearchEngine.CUSTOM -> Brush.linearGradient(listOf(Color(0xFF0F766E), Color(0xFF14B8A6)))
    }
    val realFaviconHost = when (engine) {
        SearchEngine.DUCKDUCKGO -> "duckduckgo.com"
        SearchEngine.GOOGLE -> "www.google.com"
        SearchEngine.BRAVE -> "search.brave.com"
        SearchEngine.STARTPAGE -> "www.startpage.com"
        SearchEngine.BING -> "www.bing.com"
        SearchEngine.CUSTOM -> null
    }
    val corner = (size.value * 0.30f).dp.coerceIn(7.dp, 12.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(bgBrush)
            .border(
                width = if (engine == SearchEngine.GOOGLE) 1.dp else 0.dp,
                color = Color(0xFFE2E8F0),
                shape = RoundedCornerShape(corner)
            ),
        contentAlignment = Alignment.Center
    ) {
        val fallback: @Composable () -> Unit = {
            SearchEngineFallbackVector(engine = engine, size = size * 0.62f)
        }
        if (realFaviconHost != null) {
            SubcomposeAsyncImage(
                model = "https://icons.duckduckgo.com/ip3/$realFaviconHost.ico",
                contentDescription = engine.label,
                contentScale = ContentScale.Crop,
                loading = { fallback() },
                error = { fallback() },
                modifier = Modifier
                    .size(size * 0.78f)
                    .clip(RoundedCornerShape((corner.value * 0.7f).dp.coerceAtLeast(4.dp)))
            )
        } else {
            fallback()
        }
    }
}

@Composable
private fun SearchEngineFallbackVector(
    engine: SearchEngine,
    size: Dp
) {
    Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            when (engine) {
                SearchEngine.GOOGLE -> {
                    val stroke = Stroke(width = w * 0.22f, cap = StrokeCap.Butt)
                    val inset = w * 0.14f
                    val arcSize = Size(w - inset * 2, h - inset * 2)
                    val topLeft = Offset(inset, inset)
                    drawArc(Color(0xFFEA4335), 215f, 95f, false, topLeft, arcSize, style = stroke)
                    drawArc(Color(0xFFFBBC05), 145f, 70f, false, topLeft, arcSize, style = stroke)
                    drawArc(Color(0xFF34A853), 45f, 100f, false, topLeft, arcSize, style = stroke)
                    drawArc(Color(0xFF4285F4), -10f, 55f, false, topLeft, arcSize, style = stroke)
                    drawLine(Color(0xFF4285F4), Offset(cx, cy), Offset(w * 0.88f, cy), strokeWidth = w * 0.2f)
                }
                SearchEngine.DUCKDUCKGO -> {
                    drawCircle(Color.White, radius = w * 0.42f, center = Offset(cx, cy * 0.94f))
                    drawOval(
                        color = Color(0xFFF59E0B),
                        topLeft = Offset(cx + w * 0.02f, cy * 0.92f),
                        size = Size(w * 0.36f, h * 0.18f)
                    )
                    drawCircle(Color(0xFF0F172A), radius = w * 0.07f, center = Offset(cx + w * 0.05f, cy * 0.78f))
                    drawRoundRect(
                        color = Color(0xFF10B981),
                        topLeft = Offset(cx - w * 0.22f, h * 0.74f),
                        size = Size(w * 0.44f, h * 0.18f),
                        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                    )
                }
                SearchEngine.BRAVE -> {
                    val shield = Path().apply {
                        moveTo(cx, h * 0.06f)
                        lineTo(w * 0.88f, h * 0.26f)
                        lineTo(w * 0.76f, h * 0.76f)
                        lineTo(cx, h * 0.96f)
                        lineTo(w * 0.24f, h * 0.76f)
                        lineTo(w * 0.12f, h * 0.26f)
                        close()
                    }
                    drawPath(shield, Color.White)
                    val inner = Path().apply {
                        moveTo(cx, h * 0.26f)
                        lineTo(w * 0.68f, h * 0.42f)
                        lineTo(cx, h * 0.74f)
                        lineTo(w * 0.32f, h * 0.42f)
                        close()
                    }
                    drawPath(inner, Color(0xFFFB542B))
                }
                SearchEngine.STARTPAGE -> {
                    drawCircle(Color.White, radius = w * 0.32f, center = Offset(cx * 0.88f, cy * 0.88f), style = Stroke(width = w * 0.16f))
                    drawLine(Color(0xFF67E8F9), Offset(cx * 1.18f, cy * 1.18f), Offset(w * 0.9f, h * 0.9f), strokeWidth = w * 0.17f, cap = StrokeCap.Round)
                    drawCircle(Color(0xFFFDE047), radius = w * 0.1f, center = Offset(w * 0.78f, h * 0.24f))
                }
                SearchEngine.BING -> {
                    val bPath = Path().apply {
                        moveTo(w * 0.26f, h * 0.08f)
                        lineTo(w * 0.48f, h * 0.22f)
                        lineTo(w * 0.48f, h * 0.62f)
                        lineTo(w * 0.82f, h * 0.48f)
                        lineTo(w * 0.66f, h * 0.78f)
                        lineTo(w * 0.26f, h * 0.92f)
                        close()
                    }
                    drawPath(bPath, Color.White)
                }
                SearchEngine.CUSTOM -> {
                    drawCircle(Color.White, radius = w * 0.24f, center = Offset(cx, cy), style = Stroke(width = w * 0.12f))
                    for (i in 0 until 6) {
                        val angle = Math.toRadians((i * 60).toDouble())
                        val sx = cx + (kotlin.math.cos(angle) * w * 0.28f).toFloat()
                        val sy = cy + (kotlin.math.sin(angle) * h * 0.28f).toFloat()
                        val ex = cx + (kotlin.math.cos(angle) * w * 0.44f).toFloat()
                        val ey = cy + (kotlin.math.sin(angle) * h * 0.44f).toFloat()
                        drawLine(Color.White, Offset(sx, sy), Offset(ex, ey), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
                    }
                }
            }
        }
    }

/**
 * Smooth animated download status icon: gently bobs with a glowing progress ring while downloading,
 * then springs cleanly to a checkmark when complete or a crisp download glyph when idle.
 */
@Composable
fun AnimatedDownloadStatusIcon(
    isDownloading: Boolean,
    isComplete: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(size + 8.dp), contentAlignment = Alignment.Center) {
        if (isDownloading) {
            val inf = rememberInfiniteTransition(label = "dl_icon_anim")
            val bobY by inf.animateFloat(
                initialValue = -2.5f,
                targetValue = 2.5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(520, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dl_bob_y"
            )
            val spin by inf.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1150, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "dl_ring_spin"
            )
            Canvas(modifier = Modifier.size(size + 8.dp)) {
                val stroke = 2.dp.toPx()
                drawArc(
                    color = tint.copy(alpha = 0.22f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = tint,
                    startAngle = spin,
                    sweepAngle = 110f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = "Downloading",
                tint = tint,
                modifier = Modifier
                    .size(size * 0.78f)
                    .graphicsLayer { translationY = bobY * density }
            )
        } else {
            AnimatedContent(
                targetState = isComplete,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.56f, stiffness = 420f)) + fadeIn())
                        .togetherWith(scaleOut(tween(110)) + fadeOut(tween(110)))
                },
                label = "dl_complete_morph"
            ) { done ->
                Icon(
                    imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.Download,
                    contentDescription = if (done) "Download complete" else "Download",
                    tint = tint,
                    modifier = Modifier.size(size)
                )
            }
        }
    }
}

/**
 * Floating animated Audio Read-Aloud & WAV Download mini-player bar.
 */
@Composable
fun PageAudioBar(
    state: PageAudioState,
    onTogglePlay: () -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onDownloadAudio: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Space.sm, vertical = Space.xs)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Space.md, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        AnimatedEqualizerBars(isPlaying = state.isSpeaking)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { "Page Audio" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            state.isLoading -> "Reading page content…"
                            state.isSavingAudio -> "Rendering WAV audio file…"
                            state.statusNote.isNotBlank() -> state.statusNote
                            state.isSpeaking -> "Playing audio · ${state.speed}×"
                            else -> "Ready to listen or save as audio"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SpringIconButton(
                    onClick = onTogglePlay,
                    enabled = !state.isLoading && state.text.isNotBlank(),
                    modifier = Modifier.testTag("audio_bar_play_toggle")
                ) {
                    Icon(
                        imageVector = if (state.isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isSpeaking) "Stop audio" else "Play audio",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                SpringIconButton(
                    onClick = onDownloadAudio,
                    enabled = !state.isLoading && !state.isSavingAudio && state.text.isNotBlank(),
                    kickTranslationY = 8f,
                    modifier = Modifier.testTag("audio_bar_download")
                ) {
                    AnimatedDownloadStatusIcon(
                        isDownloading = state.isSavingAudio,
                        tint = if (state.isSavingAudio) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        size = 20.dp
                    )
                }
                SpringIconButton(onClick = onClose, modifier = Modifier.testTag("audio_bar_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close audio player")
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                listOf(0.8f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                    val label = if (spd == 1.0f) "1×" else "${spd}×"
                    FilterChip(
                        selected = kotlin.math.abs(state.speed - spd) < 0.05f,
                        onClick = { onChangeSpeed(spd) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}
