package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Experimental (Beta) laptop-style virtual trackpad and desktop keyboard overlay.
 * Dispatches real DOM pointer/mouse/wheel/keyboard events into the active GeckoView page.
 * Can be minimized to a floating bottom-right chip or terminated cleanly with "End Session".
 */
@Composable
fun DesktopInputOverlay(
    panelOpen: Boolean,
    onTogglePanel: (Boolean) -> Unit,
    onEndSession: () -> Unit,
    onSendInput: (JSONObject) -> Unit,
    modifier: Modifier = Modifier
) {
    var cursorX by remember { mutableFloatStateOf(0.5f) }
    var cursorY by remember { mutableFloatStateOf(0.45f) }
    var ctrlActive by remember { mutableStateOf(false) }
    var altActive by remember { mutableStateOf(false) }
    var shiftActive by remember { mutableStateOf(false) }
    var showFnRow by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }

    fun sendMove(nx: Float, ny: Float) {
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "move")
            put("x", nx.toDouble())
            put("y", ny.toDouble())
        })
    }

    fun sendClick(button: Int) {
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "click")
            put("x", cursorX.toDouble())
            put("y", cursorY.toDouble())
            put("button", button)
        })
    }

    fun sendScroll(dy: Float) {
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "scroll")
            put("x", cursorX.toDouble())
            put("y", cursorY.toDouble())
            put("dx", 0)
            put("dy", dy.roundToInt())
        })
    }

    fun sendKey(key: String, code: String = key, keyCode: Int = 0) {
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "key")
            put("key", key)
            put("code", code)
            put("keyCode", keyCode)
            put("ctrl", ctrlActive)
            put("alt", altActive)
            put("shift", shiftActive)
            put("meta", false)
        })
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
    ) {
        // Subtle live mouse pointer dot across the page while the Beta panel is open
        if (panelOpen && viewportSize.width > 10 && viewportSize.height > 10) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (cursorX * viewportSize.width).roundToInt() - 10,
                            (cursorY * viewportSize.height).roundToInt() - 10
                        )
                    }
                    .size(20.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .align(Alignment.Center)
                        .background(Color.White, CircleShape)
                )
            }
        }

        if (!panelOpen) {
            // Minimized floating bottom-right chip to jump back into Desktop Controls (Beta)
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 14.dp)
                    .minimumInteractiveComponentSize()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(99.dp))
                    .clip(RoundedCornerShape(99.dp))
                    .clickable { onTogglePanel(true) }
                    .testTag("desktop_input_reopen_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Outlined.Keyboard,
                        contentDescription = "Open desktop controls",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Keys",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "BETA",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                    .testTag("desktop_input_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header row: Beta label, Minimize, End Session
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Mouse,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Desktop Mouse & Keys",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "BETA",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onTogglePanel(false) }
                                .testTag("desktop_input_hide")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.KeyboardHide, contentDescription = "Hide panel", modifier = Modifier.size(15.dp))
                                Text("Hide", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onEndSession)
                                .testTag("desktop_input_end_session")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.PowerSettingsNew,
                                    contentDescription = "End desktop controls session",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    "End Session",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    // Laptop-style Trackpad + Mouse Buttons + Vertical Scroll Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { sendClick(0) },
                                        onLongPress = { sendClick(2) }
                                    )
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        val dx = drag.x / (size.width.coerceAtLeast(1) * 0.72f)
                                        val dy = drag.y / (size.height.coerceAtLeast(1) * 1.45f)
                                        cursorX = (cursorX + dx).coerceIn(0.01f, 0.99f)
                                        cursorY = (cursorY + dy).coerceIn(0.01f, 0.99f)
                                        sendMove(cursorX, cursorY)
                                    }
                                }
                                .testTag("desktop_trackpad"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Drag to move pointer · Tap to click · Hold for right-click",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                        }

                        // Right-edge scroll wheel column
                        Column(
                            modifier = Modifier
                                .width(48.dp)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        sendScroll(-drag.y * 2.5f)
                                    }
                                },
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Scroll up", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("SCRL", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Scroll down", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    // Left / Right mouse buttons + modifier keys
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KeyCap("L-Click") { sendClick(0) }
                        KeyCap("R-Click") { sendClick(2) }
                        KeyCap("Esc") { sendKey("Escape", "Escape", 27) }
                        KeyCap("Tab") { sendKey("Tab", "Tab", 9) }
                        KeyCap("Ctrl", active = ctrlActive) { ctrlActive = !ctrlActive }
                        KeyCap("Alt", active = altActive) { altActive = !altActive }
                        KeyCap("Shift", active = shiftActive) { shiftActive = !shiftActive }
                        KeyCap("Fn", active = showFnRow) { showFnRow = !showFnRow }
                    }

                    // Optional F1-F12 row
                    if (showFnRow) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (i in 1..12) {
                                KeyCap("F$i") { sendKey("F$i", "F$i", 111 + i) }
                            }
                        }
                    }

                    // Arrow keys + WASD quick cluster + Space / Bksp / Enter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KeyCap("←") { sendKey("ArrowLeft", "ArrowLeft", 37) }
                        KeyCap("↑") { sendKey("ArrowUp", "ArrowUp", 38) }
                        KeyCap("↓") { sendKey("ArrowDown", "ArrowDown", 40) }
                        KeyCap("→") { sendKey("ArrowRight", "ArrowRight", 39) }
                        Spacer(modifier = Modifier.width(4.dp))
                        KeyCap("W") { sendKey(if (shiftActive) "W" else "w", "KeyW", 87) }
                        KeyCap("A") { sendKey(if (shiftActive) "A" else "a", "KeyA", 65) }
                        KeyCap("S") { sendKey(if (shiftActive) "S" else "s", "KeyS", 83) }
                        KeyCap("D") { sendKey(if (shiftActive) "D" else "d", "KeyD", 68) }
                        Spacer(modifier = Modifier.width(4.dp))
                        KeyCap("Space", minWidthDp = 70) { sendKey(" ", "Space", 32) }
                        IconKeyCap(Icons.AutoMirrored.Rounded.Backspace, "Backspace") {
                            sendKey("Backspace", "Backspace", 8)
                        }
                        IconKeyCap(Icons.AutoMirrored.Rounded.KeyboardReturn, "Enter") {
                            sendKey("Enter", "Enter", 13)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyCap(
    label: String,
    active: Boolean = false,
    minWidthDp: Int = 44,
    onClick: () -> Unit
) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .border(
                1.dp,
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(10.dp)
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .background(Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun IconKeyCap(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}
