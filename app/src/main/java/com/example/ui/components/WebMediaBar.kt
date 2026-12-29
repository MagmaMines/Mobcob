package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WebMediaState
import com.example.ui.theme.Space
import com.example.ui.theme.contrastOn
import kotlin.math.abs

private fun formatMediaTime(seconds: Float): String {
    if (seconds <= 0f || seconds.isNaN() || seconds.isInfinite()) return "0:00"
    val total = seconds.toInt()
    val m = total / 60
    val s = total % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

/**
 * Chrome-style floating live Web Music / Media mini-player for active-tab HTML5 audio & video.
 */
@Composable
fun WebMediaBar(
    state: WebMediaState,
    onTogglePlay: () -> Unit,
    onSeekBy: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onCycleSpeed: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (state.durationSec > 1f) {
        (state.currentTimeSec / state.durationSec).coerceIn(0f, 1f)
    } else {
        0f
    }
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val playBg by animateColorAsState(
        targetValue = if (state.isPlaying) accent else MaterialTheme.colorScheme.primaryContainer,
        animationSpec = tween(220),
        label = "media_play_bg"
    )
    val playFg = contrastOn(playBg)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .padding(horizontal = Space.sm, vertical = Space.xs)
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.45f), secondary.copy(alpha = 0.35f))
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .testTag("web_media_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.durationSec > 1f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.14f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Animated media indicator / equalizer badge
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.18f), secondary.copy(alpha = 0.16f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isPlaying) {
                        AnimatedEqualizerBars(isPlaying = true, color = accent)
                    } else {
                        Icon(
                            imageVector = if (state.isVideo) Icons.Outlined.OndemandVideo else Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Title & artist / playback time
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { if (state.isVideo) "Playing video" else "Playing audio" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaText = buildString {
                        if (state.artist.isNotBlank()) append(state.artist)
                        if (state.durationSec > 1f) {
                            if (isNotEmpty()) append(" · ")
                            append(formatMediaTime(state.currentTimeSec))
                            append(" / ")
                            append(formatMediaTime(state.durationSec))
                        } else if (isEmpty()) {
                            append(if (state.isPlaying) "Active tab media" else "Paused")
                        }
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Speed pill
                val speedLabel = if (abs(state.playbackRate - 1f) < 0.05f) "1×" else "${String.format("%.2f", state.playbackRate).trimEnd('0').trimEnd('.')}×"
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(30.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .bouncePress(pressedScale = 0.90f, enableHaptic = true, onClick = onCycleSpeed)
                        .testTag("web_media_speed")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = speedLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                }

                // -10s
                SpringIconButton(
                    onClick = { onSeekBy(-10f) },
                    kickRotation = -22f,
                    modifier = Modifier.testTag("web_media_rewind")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "Back 10 seconds",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Play / Pause pill
                Surface(
                    shape = CircleShape,
                    color = playBg,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .bouncePress(pressedScale = 0.88f, enableHaptic = true, onClick = onTogglePlay)
                        .testTag("web_media_play_pause")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AnimatedContent(
                            targetState = state.isPlaying,
                            transitionSpec = {
                                (scaleIn(spring(dampingRatio = 0.5f)) + fadeIn()) togetherWith
                                    (scaleOut() + fadeOut())
                            },
                            label = "media_play_icon"
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playing) "Pause" else "Play",
                                tint = playFg,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // +10s
                SpringIconButton(
                    onClick = { onSeekBy(10f) },
                    kickRotation = 22f,
                    modifier = Modifier.testTag("web_media_forward")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "Forward 10 seconds",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Mute
                SpringIconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("web_media_mute")
                ) {
                    Icon(
                        imageVector = if (state.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (state.isMuted) "Unmute media" else "Mute media",
                        tint = if (state.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Close
                SpringIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("web_media_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hide media bar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
