package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PageErrorKind
import com.example.data.PageErrorState
import com.example.engine.UrlHelper
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.Space
import com.example.ui.theme.WarningAmber
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AnimatedErrorPage(
    error: PageErrorState,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
    onOpenOffline: () -> Unit,
    onUpgradeHttps: (String) -> Unit,
    onAllowHttpOnce: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "error_motion")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val accentColor = when (error.kind) {
        PageErrorKind.HTTPS_BLOCKED -> WarningAmber
        PageErrorKind.OFFLINE -> MaterialTheme.colorScheme.secondary
        PageErrorKind.RENDERER_CRASH -> SecureGreen
        PageErrorKind.NOT_FOUND_404 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    val titleText = when (error.kind) {
        PageErrorKind.NOT_FOUND_404 -> "Page Not Found"
        PageErrorKind.OFFLINE -> "You're Offline"
        PageErrorKind.HTTPS_BLOCKED -> "HTTP Connection Blocked"
        PageErrorKind.RENDERER_CRASH -> "Tab Recovered Safely"
        else -> "Unable to Load Page"
    }

    val badgeLabel = when (error.kind) {
        PageErrorKind.NOT_FOUND_404 -> "404"
        PageErrorKind.OFFLINE -> "OFFLINE"
        PageErrorKind.HTTPS_BLOCKED -> "HTTPS"
        PageErrorKind.RENDERER_CRASH -> "GUARD"
        else -> "ERROR"
    }

    val subtitleText = when (error.kind) {
        PageErrorKind.NOT_FOUND_404 ->
            "The address you opened doesn't exist or may have moved to a new location."
        PageErrorKind.OFFLINE ->
            "Check your network connection or read pages saved in your Offline Archive."
        PageErrorKind.HTTPS_BLOCKED ->
            "Mobcob blocks unencrypted HTTP sites by default to keep your session private. Localhost addresses remain allowed."
        PageErrorKind.RENDERER_CRASH ->
            "The page renderer ran out of memory and was safely restarted without affecting the rest of your browser."
        else -> error.message.ifBlank { "A temporary connection issue prevented this page from rendering." }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Space.lg),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                // Animated geometric orbit canvas
                Box(
                    modifier = Modifier.size(164.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerR = size.minDimension * 0.44f
                        val innerR = size.minDimension * 0.30f * pulse

                        // Soft radar halo
                        drawCircle(
                            color = accentColor.copy(alpha = 0.08f),
                            radius = outerR * pulse,
                            center = center
                        )
                        // Outer precision ring
                        drawCircle(
                            color = accentColor.copy(alpha = 0.25f),
                            radius = outerR,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        // Rotating arc
                        drawArc(
                            color = accentColor,
                            startAngle = orbitAngle,
                            sweepAngle = 78f,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                            topLeft = Offset(center.x - outerR, center.y - outerR),
                            size = androidx.compose.ui.geometry.Size(outerR * 2f, outerR * 2f)
                        )
                        // Orbiting beacon dot
                        val rad = Math.toRadians((orbitAngle + 78f).toDouble())
                        val dotX = center.x + (outerR * cos(rad)).toFloat()
                        val dotY = center.y + (outerR * sin(rad)).toFloat()
                        drawCircle(
                            color = accentColor,
                            radius = 6.dp.toPx(),
                            center = Offset(dotX, dotY)
                        )
                        // Secondary counter-orbit dot
                        val rad2 = Math.toRadians((-orbitAngle * 1.4).toDouble())
                        val dot2X = center.x + (innerR * cos(rad2)).toFloat()
                        val dot2Y = center.y + (innerR * sin(rad2)).toFloat()
                        drawCircle(
                            color = accentColor.copy(alpha = 0.6f),
                            radius = 3.5.dp.toPx(),
                            center = Offset(dot2X, dot2Y)
                        )
                        // Core surface circle
                        drawCircle(
                            color = accentColor.copy(alpha = 0.14f),
                            radius = size.minDimension * 0.26f,
                            center = center
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        when (error.kind) {
                            PageErrorKind.NOT_FOUND_404 -> Text(
                                text = "404",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = accentColor
                            )
                            PageErrorKind.OFFLINE -> Icon(
                                Icons.Outlined.CloudOff,
                                contentDescription = "Offline",
                                tint = accentColor,
                                modifier = Modifier.size(34.dp)
                            )
                            PageErrorKind.HTTPS_BLOCKED -> Icon(
                                Icons.Outlined.GppMaybe,
                                contentDescription = "HTTPS blocked",
                                tint = accentColor,
                                modifier = Modifier.size(34.dp)
                            )
                            PageErrorKind.RENDERER_CRASH -> Icon(
                                Icons.Outlined.Shield,
                                contentDescription = "Recovered",
                                tint = accentColor,
                                modifier = Modifier.size(34.dp)
                            )
                            else -> Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = accentColor
                            )
                        }
                    }
                }

                Text(
                    text = titleText,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (error.failedUrl.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = UrlHelper.displayHost(error.failedUrl),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Space.sm))

                when (error.kind) {
                    PageErrorKind.HTTPS_BLOCKED -> {
                        Button(
                            onClick = { onUpgradeHttps(UrlHelper.upgradeToHttps(error.failedUrl)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("error_upgrade_https")
                        ) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Try Secure HTTPS")
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onGoHome,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Go Back")
                            }
                            TextButton(
                                onClick = { onAllowHttpOnce(error.failedUrl) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Allow Once", color = WarningAmber)
                            }
                        }
                    }

                    PageErrorKind.OFFLINE -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onRetry,
                                enabled = !error.isRetrying,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("error_retry_button")
                            ) {
                                if (error.isRetrying) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("Retrying…")
                                } else {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Retry")
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenOffline,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Offline Pages")
                            }
                        }
                    }

                    else -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onRetry,
                                enabled = !error.isRetrying,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("error_retry_button")
                            ) {
                                if (error.isRetrying) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("Reloading…")
                                } else {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Reload")
                                }
                            }
                            OutlinedButton(
                                onClick = onGoHome,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Home")
                            }
                        }
                    }
                }
            }
        }
    }
}
