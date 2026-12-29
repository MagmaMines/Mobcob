package com.example.ui.components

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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Underdamped tactile spring press modifier providing smooth Apple-like physics
 * on cards, buttons, pills, and shortcut tiles.
 */
fun Modifier.bouncePress(
    pressedScale: Float = 0.94f,
    enableHaptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = 520f
        ),
        label = "bounce_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            onClick = {
                if (enableHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
}

/**
 * Animated security lock icon: starts slightly open/neutral when switching pages
 * and springs smoothly into a locked emerald-green badge once TLS/HTTPS is verified.
 */
@Composable
fun AnimatedSecurityLock(
    isSecure: Boolean,
    isOffline: Boolean,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp
) {
    val secureGreen = if (isPrivate) Color(0xFFA78BFA) else Color(0xFF10B981)
    val warnAmber = Color(0xFFF59E0B)
    var settled by remember(isSecure, isOffline) { mutableStateOf(false) }

    LaunchedEffect(isSecure, isOffline) {
        settled = false
        if (isSecure) {
            delay(140)
            settled = true
        }
    }

    val tint by animateColorAsState(
        targetValue = when {
            isOffline -> MaterialTheme.colorScheme.secondary
            isSecure && settled -> secureGreen
            isSecure -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> warnAmber
        },
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "lock_tint"
    )

    val popScale by animateFloatAsState(
        targetValue = if (isSecure && settled) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = 0.48f,
            stiffness = 460f
        ),
        label = "lock_pop"
    )

    val rotation by animateFloatAsState(
        targetValue = if (isSecure && settled) 0f else if (isSecure) -14f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "lock_tilt"
    )

    val icon = when {
        isOffline -> Icons.Rounded.OfflinePin
        isSecure && settled -> Icons.Rounded.Lock
        isSecure -> Icons.Rounded.LockOpen
        else -> Icons.Rounded.LockOpen
    }

    Icon(
        imageVector = icon,
        contentDescription = when {
            isOffline -> "Offline saved page"
            isSecure -> "Secure encrypted connection"
            else -> "Connection not encrypted"
        },
        tint = tint,
        modifier = modifier
            .size(iconSize)
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
                rotationZ = rotation
            }
    )
}

/**
 * Clean, icon-only loading transition when switching into Private Browsing.
 * Zero text — smooth glowing arc spinner around a spring-scaled lock/shield emblem.
 */
@Composable
fun PrivateTransitionOverlay(
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val p = progress.value
    val overlayAlpha = when {
        p < 0.18f -> (p / 0.18f)
        p > 0.78f -> ((1f - p) / 0.22f).coerceIn(0f, 1f)
        else -> 1f
    }.coerceIn(0f, 1f)

    val badgeScale by animateFloatAsState(
        targetValue = if (p > 0.1f) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "private_badge_scale"
    )
    val spinDeg = p * 360f * 1.15f
    val ringSweep = 80f + sin((p * PI).toDouble()).toFloat() * 160f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha }
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2E1A5C),
                        Color(0xFF140B29),
                        Color(0xFF07060F)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .graphicsLayer {
                    scaleX = badgeScale
                    scaleY = badgeScale
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 4.dp.toPx()
                val inset = strokeW / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                // Soft ambient halo
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color(0xFF8B5CF6).copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    ),
                    radius = size.minDimension * 0.58f
                )

                // Subtle track ring
                drawArc(
                    color = Color(0xFFC4B5FD).copy(alpha = 0.18f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Luminous rotating arc spinner
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color(0xFF8B5CF6),
                            Color(0xFF6EE7B7),
                            Color(0xFFC4B5FD),
                            Color(0xFF8B5CF6)
                        )
                    ),
                    startAngle = spinDeg - 90f,
                    sweepAngle = ringSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF1F133D).copy(alpha = 0.92f),
                shadowElevation = 14.dp,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Private mode",
                        tint = Color(0xFFDDD6FE),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }
    }
}

/**
 * Smooth wave & bubble "Wash" sweep transition triggered when switching browser
 * accounts/profiles or burning a session.
 */
@Composable
fun AccountWashOverlay(
    title: String,
    subtitle: String,
    accentColor: Color,
    onFinished: () -> Unit
) {
    val sweep = remember { Animatable(0f) }

    LaunchedEffect(title) {
        sweep.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val p = sweep.value
    val waveAlpha = when {
        p < 0.18f -> p / 0.18f
        p > 0.78f -> (1f - p) / 0.22f
        else -> 1f
    }.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = waveAlpha },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val crestY = h * (1.15f - p * 1.45f)

            val wavePath = Path().apply {
                moveTo(0f, h)
                lineTo(0f, crestY)
                val segments = 4
                val segW = w / segments
                for (i in 0 until segments) {
                    val x0 = i * segW
                    val midX = x0 + segW / 2f
                    val x1 = x0 + segW
                    val amp = sin((p * 6f + i * 1.2f).toDouble()).toFloat() * 26.dp.toPx()
                    quadraticTo(midX, crestY + amp, x1, crestY - amp * 0.4f)
                }
                lineTo(w, h)
                close()
            }

            drawPath(
                path = wavePath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.94f),
                        accentColor.copy(alpha = 0.88f),
                        Color(0xFF0F172A).copy(alpha = 0.92f)
                    )
                )
            )

            // Crisp floating rinse bubbles
            for (i in 0 until 22) {
                val bx = (w / 22f) * (i + 0.5f) + sin((p * 5f + i).toDouble()).toFloat() * 14.dp.toPx()
                val by = crestY + ((i % 5) * 48f).dp.toPx() - p * 40.dp.toPx()
                val br = (4f + (i % 4) * 3.5f).dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.38f),
                    radius = br,
                    center = Offset(bx, by)
                )
            }
        }

        Column(
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .graphicsLayer {
                    val textScale = 0.88f + 0.12f * kotlin.math.sin((p * PI).toFloat())
                    scaleX = textScale
                    scaleY = textScale
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Soft breathing circular icon badge for friendly empty states across every page.
 */
@Composable
fun AnimatedBreathingBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    containerSize: Dp = 78.dp,
    iconSize: Dp = 34.dp
) {
    val infinite = rememberInfiniteTransition(label = "breathing_badge")
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )
    Box(
        modifier = modifier.size(containerSize + 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(containerSize)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                    alpha = 0.24f
                }
                .background(accent, shape = androidx.compose.foundation.shape.CircleShape)
        )
        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = accent.copy(alpha = 0.14f),
            shadowElevation = 4.dp,
            modifier = Modifier.size(containerSize - 6.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

/**
 * Flowing luminous gradient progress bar for page loads inside the URL bar.
 */
@Composable
fun AnimatedShimmerProgress(
    progress: Float,
    isPrivate: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = if (isPrivate) Color(0xFF7C3AED) else MaterialTheme.colorScheme.primary
    val secondary = if (isPrivate) Color(0xFFC084FC) else MaterialTheme.colorScheme.secondary
    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "shimmer_progress"
    )
    val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer_slide")
    val shift by infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    Canvas(modifier = modifier.height(3.dp)) {
        val w = size.width
        val h = size.height
        val fillW = w * animProgress
        drawRect(color = primary.copy(alpha = 0.12f), size = Size(w, h))
        if (fillW > 2f) {
            val shimmerX = fillW * shift
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(primary, secondary, Color.White.copy(alpha = 0.72f), secondary, primary),
                    startX = shimmerX - fillW * 0.45f,
                    endX = shimmerX + fillW * 0.45f
                ),
                size = Size(fillW, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f)
            )
        }
    }
}

/**
 * Modern pill action button with luminous gradient fill and snappy spring bounce.
 */
@Composable
fun GradientActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    startColor: Color = MaterialTheme.colorScheme.primary,
    endColor: Color = MaterialTheme.colorScheme.secondary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp
) {
    val contentColor = com.example.ui.theme.contrastOn(startColor)
    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                shadowElevation = 8f
                shape = RoundedCornerShape(99.dp)
                clip = true
            }
            .background(
                brush = Brush.horizontalGradient(listOf(startColor, endColor)),
                shape = RoundedCornerShape(99.dp)
            )
            .bouncePress(pressedScale = 0.92f, enableHaptic = true, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

