package com.example.ui.components

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ReaderArticle
import java.util.Locale

private enum class ReaderPaper(val label: String, val bg: Color, val fg: Color, val muted: Color) {
    LIGHT("Light", Color(0xFFFAF9F7), Color(0xFF1E293B), Color(0xFF64748B)),
    SEPIA("Sepia", Color(0xFFF4ECD8), Color(0xFF3E2F1E), Color(0xFF7B6448)),
    DARK("Dark", Color(0xFF12161E), Color(0xFFE2E8F0), Color(0xFF94A3B8))
}

@Composable
fun ReaderModeSheet(
    article: ReaderArticle?,
    isLoading: Boolean,
    onDownloadAudio: (title: String, fullText: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    BackHandler(onBack = onDismiss)
    var paper by remember { mutableStateOf(ReaderPaper.SEPIA) }
    var fontSizeSp by remember { mutableFloatStateOf(17f) }
    var speechSpeed by remember { mutableFloatStateOf(1.0f) }
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember(context) {
        TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    val bgColor by animateColorAsState(paper.bg, tween(280), label = "reader_bg")
    val fgColor by animateColorAsState(paper.fg, tween(280), label = "reader_fg")
    val mutedColor by animateColorAsState(paper.muted, tween(280), label = "reader_muted")

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
        color = bgColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = fgColor.copy(alpha = 0.85f),
                    modifier = Modifier.padding(start = 8.dp).size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Reader View",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = fgColor,
                    modifier = Modifier.weight(1f)
                )
                if (article != null && article.paragraphs.isNotEmpty()) {
                    if (isSpeaking) {
                        AnimatedEqualizerBars(isPlaying = true, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                    }
                    SpringIconButton(
                        onClick = {
                            if (isSpeaking) {
                                tts.stop()
                                isSpeaking = false
                            } else if (ttsReady) {
                                tts.language = Locale.getDefault()
                                tts.setSpeechRate(speechSpeed)
                                val speech = (listOf(article.title) + article.paragraphs).joinToString(". ").take(3800)
                                tts.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "mobcob_reader")
                                isSpeaking = true
                            }
                        },
                        modifier = Modifier.testTag("reader_tts_button")
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                            contentDescription = if (isSpeaking) "Stop reading aloud" else "Listen to article",
                            tint = if (isSpeaking) MaterialTheme.colorScheme.primary else fgColor
                        )
                    }
                    SpringIconButton(
                        onClick = {
                            val fullText = (listOf(article.title) + article.paragraphs).joinToString(". ").take(3800)
                            onDownloadAudio(article.title, fullText)
                        },
                        kickTranslationY = 7f,
                        modifier = Modifier.testTag("reader_download_audio_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download article audio", tint = fgColor)
                    }
                }
                SpringIconButton(
                    onClick = { fontSizeSp = (fontSizeSp - 1.5f).coerceAtLeast(13f) },
                    modifier = Modifier.testTag("reader_font_smaller")
                ) {
                    Icon(Icons.Rounded.TextDecrease, contentDescription = "Smaller text", tint = fgColor)
                }
                SpringIconButton(
                    onClick = { fontSizeSp = (fontSizeSp + 1.5f).coerceAtMost(26f) },
                    modifier = Modifier.testTag("reader_font_larger")
                ) {
                    Icon(Icons.Rounded.TextIncrease, contentDescription = "Larger text", tint = fgColor)
                }
                SpringIconButton(
                    onClick = {
                        tts.stop()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("reader_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Reader View", tint = fgColor)
                }
            }

            // Paper theme + audio speed selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReaderPaper.entries.forEach { option ->
                    FilterChip(
                        selected = paper == option,
                        onClick = { paper = option },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("reader_theme_${option.name.lowercase()}")
                    )
                }
                if (article != null && article.paragraphs.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    listOf(0.8f to "0.8×", 1.0f to "1×", 1.25f to "1.25×", 1.5f to "1.5×").forEach { (speed, label) ->
                        FilterChip(
                            selected = speechSpeed == speed,
                            onClick = {
                                speechSpeed = speed
                                if (ttsReady) {
                                    tts.setSpeechRate(speed)
                                    if (isSpeaking) {
                                        val speech = (listOf(article.title) + article.paragraphs).joinToString(". ").take(3800)
                                        tts.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "mobcob_reader")
                                    }
                                }
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("reader_speed_${label.replace('.', '_')}")
                        )
                    }
                }
            }

            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text("Formatting article…", color = mutedColor)
                        }
                    }
                }
                article == null || article.paragraphs.isEmpty() -> {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No long-form article text detected on this page. Open an article or Wikipedia entry to read distraction-free.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = mutedColor
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Column {
                                Text(
                                    text = article.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 32.sp
                                    ),
                                    color = fgColor
                                )
                                if (article.byline.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = article.byline,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = mutedColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = mutedColor.copy(alpha = 0.25f),
                                    modifier = Modifier.fillMaxWidth().height(1.dp)
                                ) {}
                            }
                        }
                        items(article.paragraphs) { para ->
                            val isHeading = para.length < 75 && !para.endsWith(".")
                            Text(
                                text = para,
                                fontSize = if (isHeading) (fontSizeSp + 2f).sp else fontSizeSp.sp,
                                lineHeight = if (isHeading) (fontSizeSp + 10f).sp else (fontSizeSp * 1.62f).sp,
                                fontWeight = if (isHeading) FontWeight.SemiBold else FontWeight.Normal,
                                color = fgColor
                            )
                        }
                        item {
                            Spacer(Modifier.height(36.dp))
                        }
                    }
                }
            }
        }
    }
}
