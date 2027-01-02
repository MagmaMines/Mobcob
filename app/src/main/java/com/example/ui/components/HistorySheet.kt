package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.HistoryEntity
import com.example.engine.BrowserWorkerPool
import com.example.engine.UrlHelper
import com.example.ui.theme.Space
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.sin

private val DECOY_HISTORY = listOf(
    HistoryEntity(id = -1, title = "How to make own car", url = "https://www.google.com/search?q=how+to+make+own+car", visitedAt = System.currentTimeMillis() - 1_200_000L),
    HistoryEntity(id = -2, title = "Best sourdough bread recipe at home", url = "https://www.google.com/search?q=best+sourdough+bread+recipe", visitedAt = System.currentTimeMillis() - 4_500_000L),
    HistoryEntity(id = -3, title = "Weather forecast this week", url = "https://www.google.com/search?q=weather+forecast", visitedAt = System.currentTimeMillis() - 9_800_000L),
    HistoryEntity(id = -4, title = "Learn basic guitar chords", url = "https://www.google.com/search?q=learn+guitar+chords", visitedAt = System.currentTimeMillis() - 92_000_000L),
    HistoryEntity(id = -5, title = "Solar System — Wikipedia", url = "https://en.wikipedia.org/wiki/Solar_System", visitedAt = System.currentTimeMillis() - 110_000_000L)
)

private enum class WipeRange(val label: String, val hoursBack: Int?) {
    ALL("All time", null),
    DAY("24 hours", 24),
    HOUR("Last hour", 1)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(
    history: List<HistoryEntity>,
    historyLockEnabled: Boolean,
    isVaultUnlocked: Boolean,
    onUnlockAttempt: (pin: String, onResult: (Boolean) -> Unit) -> Unit,
    onLockVault: () -> Unit,
    onSetupVaultPin: (String) -> Unit,
    onResetVault: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearHistory: (hoursBack: Int?) -> Unit,
    onDismiss: () -> Unit,
    isEncryptedAtRest: Boolean = true,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedRange by remember { mutableStateOf(WipeRange.ALL) }
    var showPinDialog by remember { mutableStateOf(false) }

    // Animated One-Click Wipe State
    val wipeProgress = remember { Animatable(0f) }
    var isWiping by remember { mutableStateOf(false) }

    // History always shows real entries by default unless user explicitly enabled a 4-digit PIN lock
    val showingDecoy = historyLockEnabled && !isVaultUnlocked
    val activeSource = if (showingDecoy) DECOY_HISTORY else history

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val todayStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val yesterdayStart = todayStart - 86_400_000L

    val grouped = remember(activeSource, searchQuery) {
        val q = searchQuery.trim().lowercase()
        activeSource.filter {
            q.isEmpty() || it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
        }.groupBy { entry ->
            when {
                entry.visitedAt >= todayStart -> "Today"
                entry.visitedAt >= yesterdayStart -> "Yesterday"
                else -> "Earlier"
            }
        }
    }

    fun triggerAnimatedWipe(range: WipeRange) {
        if (isWiping || history.isEmpty() || showingDecoy) return
        isWiping = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            wipeProgress.snapTo(0f)
            wipeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
            onClearHistory(range.hoursBack)
            wipeProgress.snapTo(0f)
            isWiping = false
        }
    }

    MobcobAmbientBackdrop(
        isPrivate = false,
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val subtitleText = when {
                    showingDecoy -> "Protected vault"
                    isEncryptedAtRest -> "${activeSource.size} visited · AES-256"
                    else -> "${activeSource.size} visited"
                }

                GlassSheetHeader(
                    title = stringResource(R.string.section_history),
                    subtitle = subtitleText,
                    icon = Icons.Outlined.History,
                    iconAccent = MaterialTheme.colorScheme.primary,
                    onClose = onDismiss,
                    modifier = Modifier.widthIn(max = 680.dp),
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SpringIconButton(
                                onClick = {
                                    if (historyLockEnabled && isVaultUnlocked) {
                                        onLockVault()
                                    } else {
                                        showPinDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("history_vault_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                        .border(
                                            width = 0.75.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (showingDecoy) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                        contentDescription = if (showingDecoy) "Unlock history" else "Optional 4-digit lock",
                                        tint = if (showingDecoy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (!showingDecoy && history.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .bouncePress(pressedScale = 0.90f, enableHaptic = true) {
                                            triggerAnimatedWipe(selectedRange)
                                        }
                                        .testTag("history_clear_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteSweep,
                                            contentDescription = "Wipe history",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Wipe",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                )

                // Floating glass search pill
                GlassSearchPill(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search visited sites",
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .padding(horizontal = Space.md)
                        .testTag("history_search_input")
                )

                // Privacy trust chip + timeframe pills for instant 1-click wiping
                if (!showingDecoy) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = Space.md, vertical = Space.sm),
                        horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isEncryptedAtRest) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color(0xFF059669).copy(alpha = 0.14f),
                                modifier = Modifier.border(
                                    width = 0.75.dp,
                                    color = Color(0xFF059669).copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(99.dp)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Shield,
                                        contentDescription = null,
                                        tint = Color(0xFF059669),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Encrypted",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFF059669)
                                    )
                                }
                            }
                        }

                        if (history.isNotEmpty()) {
                            WipeRange.entries.forEach { range ->
                                val selected = selectedRange == range
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(36.dp)
                                        .border(
                                            width = 0.75.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(99.dp)
                                        )
                                        .clip(RoundedCornerShape(99.dp))
                                        .bouncePress(pressedScale = 0.94f) { selectedRange = range }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = range.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(Space.sm))
                }

                if (grouped.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Space.item)
                        ) {
                            AnimatedBreathingBadge(
                                icon = Icons.Outlined.AutoAwesome,
                                accent = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Clean slate",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.empty_history),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    var visualRowIndex = 0
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.sm),
                        verticalArrangement = Arrangement.spacedBy(Space.sm)
                    ) {
                        grouped.forEach { (sectionTitle, entries) ->
                            item(key = "header_$sectionTitle") {
                                Text(
                                    text = sectionTitle,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = Space.sm, bottom = 2.dp, start = 4.dp)
                                )
                            }
                            itemsIndexed(entries, key = { _, e -> e.id }) { _, entry ->
                                val idx = visualRowIndex++
                                val staggerStart = (idx * 0.045f).coerceAtMost(0.55f)
                                val rowWipeT = if (isWiping) {
                                    ((wipeProgress.value - staggerStart) / 0.42f).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }

                                val rowScale by animateFloatAsState(
                                    targetValue = if (isWiping) (1f - rowWipeT * 0.14f) else 1f,
                                    animationSpec = spring(stiffness = 600f),
                                    label = "wipe_scale_${entry.id}"
                                )

                                val rowModifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        alpha = 1f - rowWipeT
                                        translationX = rowWipeT * 72f
                                        scaleX = rowScale
                                        scaleY = rowScale
                                    }

                                if (!showingDecoy) {
                                    val dismissState = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                                onDeleteItem(entry.id)
                                                true
                                            } else false
                                        }
                                    )
                                    SwipeToDismissBox(
                                        state = dismissState,
                                        enableDismissFromStartToEnd = false,
                                        backgroundContent = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(MaterialTheme.colorScheme.errorContainer)
                                                    .padding(horizontal = Space.md),
                                                contentAlignment = Alignment.CenterEnd
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete",
                                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                        },
                                        modifier = rowModifier
                                    ) {
                                        HistoryRowCard(
                                            entry = entry,
                                            timeLabel = timeFmt.format(Date(entry.visitedAt)),
                                            showDelete = true,
                                            onOpen = { onOpenUrl(entry.url) },
                                            onDelete = { onDeleteItem(entry.id) }
                                        )
                                    }
                                } else {
                                    Box(modifier = rowModifier) {
                                        HistoryRowCard(
                                            entry = entry,
                                            timeLabel = timeFmt.format(Date(entry.visitedAt)),
                                            showDelete = false,
                                            onOpen = { onOpenUrl(entry.url) },
                                            onDelete = {}
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dramatic Aurora Beam + Scatter Particle Wipe Curtain Overlay
            AnimatedVisibility(
                visible = isWiping,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(180))
            ) {
                val p = wipeProgress.value
                val primary = MaterialTheme.colorScheme.primary
                val errorAccent = MaterialTheme.colorScheme.error
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val beamY = size.height * p
                    val beamHeight = 84.dp.toPx()

                    // Sweeping luminous curtain
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                primary.copy(alpha = 0.22f * (1f - p * 0.4f)),
                                errorAccent.copy(alpha = 0.48f * (1f - p * 0.2f)),
                                Color.Transparent
                            ),
                            startY = beamY - beamHeight,
                            endY = beamY + beamHeight * 0.4f
                        ),
                        topLeft = Offset(0f, (beamY - beamHeight).coerceAtLeast(0f)),
                        size = androidx.compose.ui.geometry.Size(size.width, beamHeight * 1.4f)
                    )

                    // Crisp glowing erase line
                    drawLine(
                        color = Color.White.copy(alpha = 0.85f * (1f - p * 0.5f)),
                        start = Offset(0f, beamY),
                        end = Offset(size.width, beamY),
                        strokeWidth = 3.dp.toPx()
                    )

                    // Floating dissolve dust particles trailing the beam
                    for (i in 0 until 26) {
                        val frac = i / 25f
                        val px = frac * size.width + sin((p * 10f + i).toDouble()).toFloat() * 14.dp.toPx()
                        val py = beamY - ((i % 5) * 18.dp.toPx()) - (p * 24.dp.toPx())
                        val r = (2.5f + (i % 4) * 1.5f).dp.toPx()
                        drawCircle(
                            color = (if (i % 2 == 0) primary else errorAccent).copy(alpha = 0.65f * (1f - p)),
                            radius = r,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        var showForgotConfirm by remember { mutableStateOf(false) }

        if (showForgotConfirm) {
            AlertDialog(
                onDismissRequest = { showForgotConfirm = false },
                title = { Text("Reset history vault?") },
                text = { Text("If you forgot your 4-digit code, resetting clears your lock and existing history so you can start fresh.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onResetVault()
                            showForgotConfirm = false
                            showPinDialog = false
                        }
                    ) {
                        Text("Reset & Start Fresh", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showForgotConfirm = false }) { Text("Cancel") }
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = { showPinDialog = false },
                icon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                title = {
                    Text(if (historyLockEnabled) "Enter 4-digit code" else "Optional 4-digit lock")
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text(
                            text = if (historyLockEnabled) {
                                "Unlock your real history until Mobcob Browser closes."
                            } else {
                                "Leave unlocked to see your real history normally. Set a 4-digit code only if you want to hide history behind sample searches."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { pinInput = it; pinError = null } },
                            label = { Text("4-digit PIN") },
                            singleLine = true,
                            isError = pinError != null,
                            supportingText = pinError?.let { msg -> { Text(msg) } },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth().testTag("history_pin_input")
                        )
                        if (historyLockEnabled) {
                            TextButton(onClick = { showForgotConfirm = true }) {
                                Text("Forgot code?")
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (pinInput.length != 4) {
                                pinError = "Enter exactly 4 digits"
                                return@Button
                            }
                            if (historyLockEnabled) {
                                onUnlockAttempt(pinInput) { ok ->
                                    if (ok) showPinDialog = false else pinError = "Incorrect code"
                                }
                            } else {
                                onSetupVaultPin(pinInput)
                                showPinDialog = false
                            }
                        }
                    ) {
                        Text(if (historyLockEnabled) "Unlock" else "Enable Lock")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun HistoryRowCard(
    entry: HistoryEntity,
    timeLabel: String,
    showDelete: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val faviconUrl = BrowserWorkerPool.faviconUrlFor(entry.url)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Space.item, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.item)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (faviconUrl != null) {
                    SubcomposeAsyncImage(
                        model = faviconUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)),
                        error = {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    )
                } else {
                    Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title.ifBlank { UrlHelper.displayHost(entry.url) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = UrlHelper.displayHost(entry.url),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "· $timeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
            }
            if (showDelete) {
                SpringIconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete history entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
