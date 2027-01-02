package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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

private data class HudKeySpec(
    val id: String,
    val label: String,
    val key: String,
    val code: String,
    val keyCode: Int,
    val isMouse: Boolean = false,
    val mouseButton: Int = 0,
    val xFrac: Float = 0.5f,
    val yFrac: Float = 0.5f
)

private val AVAILABLE_KEYS = listOf(
    HudKeySpec("KeyW", "W", "w", "KeyW", 87),
    HudKeySpec("KeyA", "A", "a", "KeyA", 65),
    HudKeySpec("KeyS", "S", "s", "KeyS", 83),
    HudKeySpec("KeyD", "D", "d", "KeyD", 68),
    HudKeySpec("ArrowUp", "↑", "ArrowUp", "ArrowUp", 38),
    HudKeySpec("ArrowLeft", "←", "ArrowLeft", "ArrowLeft", 37),
    HudKeySpec("ArrowDown", "↓", "ArrowDown", "ArrowDown", 40),
    HudKeySpec("ArrowRight", "→", "ArrowRight", "ArrowRight", 39),
    HudKeySpec("Space", "JUMP", " ", "Space", 32),
    HudKeySpec("ShiftLeft", "SHIFT", "Shift", "ShiftLeft", 16),
    HudKeySpec("ControlLeft", "CTRL", "Control", "ControlLeft", 17),
    HudKeySpec("AltLeft", "ALT", "Alt", "AltLeft", 18),
    HudKeySpec("KeyE", "E", "e", "KeyE", 69),
    HudKeySpec("KeyF", "F", "f", "KeyF", 70),
    HudKeySpec("KeyQ", "Q", "q", "KeyQ", 81),
    HudKeySpec("KeyR", "R", "r", "KeyR", 82),
    HudKeySpec("KeyZ", "Z", "z", "KeyZ", 90),
    HudKeySpec("KeyX", "X", "x", "KeyX", 88),
    HudKeySpec("KeyC", "C", "c", "KeyC", 67),
    HudKeySpec("Tab", "TAB", "Tab", "Tab", 9),
    HudKeySpec("Escape", "ESC", "Escape", "Escape", 27),
    HudKeySpec("Enter", "ENT", "Enter", "Enter", 13),
    HudKeySpec("Digit1", "1", "1", "Digit1", 49),
    HudKeySpec("Digit2", "2", "2", "Digit2", 50),
    HudKeySpec("Digit3", "3", "3", "Digit3", 51),
    HudKeySpec("LMB", "L-CLK", "", "LMB", 0, isMouse = true, mouseButton = 0),
    HudKeySpec("RMB", "R-CLK", "", "RMB", 0, isMouse = true, mouseButton = 2)
)

private fun presetWasd(): List<HudKeySpec> = listOf(
    HudKeySpec("KeyW", "W", "w", "KeyW", 87, xFrac = 0.14f, yFrac = 0.62f),
    HudKeySpec("KeyA", "A", "a", "KeyA", 65, xFrac = 0.06f, yFrac = 0.77f),
    HudKeySpec("KeyS", "S", "s", "KeyS", 83, xFrac = 0.14f, yFrac = 0.77f),
    HudKeySpec("KeyD", "D", "d", "KeyD", 68, xFrac = 0.22f, yFrac = 0.77f),
    HudKeySpec("ShiftLeft", "SHIFT", "Shift", "ShiftLeft", 16, xFrac = 0.06f, yFrac = 0.62f),
    HudKeySpec("Space", "JUMP", " ", "Space", 32, xFrac = 0.80f, yFrac = 0.77f),
    HudKeySpec("KeyE", "E", "e", "KeyE", 69, xFrac = 0.80f, yFrac = 0.62f),
    HudKeySpec("LMB", "FIRE", "", "LMB", 0, isMouse = true, mouseButton = 0, xFrac = 0.68f, yFrac = 0.77f),
    HudKeySpec("RMB", "AIM", "", "RMB", 0, isMouse = true, mouseButton = 2, xFrac = 0.68f, yFrac = 0.62f)
)

private fun presetArrows(): List<HudKeySpec> = listOf(
    HudKeySpec("ArrowUp", "↑", "ArrowUp", "ArrowUp", 38, xFrac = 0.14f, yFrac = 0.64f),
    HudKeySpec("ArrowLeft", "←", "ArrowLeft", "ArrowLeft", 37, xFrac = 0.06f, yFrac = 0.79f),
    HudKeySpec("ArrowDown", "↓", "ArrowDown", "ArrowDown", 40, xFrac = 0.14f, yFrac = 0.79f),
    HudKeySpec("ArrowRight", "→", "ArrowRight", "ArrowRight", 39, xFrac = 0.22f, yFrac = 0.79f),
    HudKeySpec("Space", "JUMP", " ", "Space", 32, xFrac = 0.80f, yFrac = 0.78f),
    HudKeySpec("KeyZ", "Z", "z", "KeyZ", 90, xFrac = 0.68f, yFrac = 0.78f),
    HudKeySpec("KeyX", "X", "x", "KeyX", 88, xFrac = 0.74f, yFrac = 0.63f)
)

private fun presetMinimal(): List<HudKeySpec> = listOf(
    HudKeySpec("Escape", "ESC", "Escape", "Escape", 27, xFrac = 0.06f, yFrac = 0.76f),
    HudKeySpec("Space", "SPACE", " ", "Space", 32, xFrac = 0.76f, yFrac = 0.76f),
    HudKeySpec("LMB", "L-CLK", "", "LMB", 0, isMouse = true, mouseButton = 0, xFrac = 0.56f, yFrac = 0.76f)
)

/**
 * Experimental (Beta) desktop mouse, holdable full keyboard, and customizable
 * full-screen game HUD ("My Keys" mode) with multi-touch press-and-hold support.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopInputOverlay(
    panelOpen: Boolean,
    onTogglePanel: (Boolean) -> Unit,
    onEndSession: () -> Unit,
    onSendInput: (JSONObject) -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = Trackpad, 1 = Full Keyboard, 2 = My Keys HUD (hides panel, floats chosen keys)
    var activeMode by remember { mutableIntStateOf(0) }
    var cursorX by remember { mutableFloatStateOf(0.5f) }
    var cursorY by remember { mutableFloatStateOf(0.45f) }
    var ctrlActive by remember { mutableStateOf(false) }
    var altActive by remember { mutableStateOf(false) }
    var shiftActive by remember { mutableStateOf(false) }
    var showFnRow by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }

    // Custom HUD ("My Keys") state
    val hudKeys = remember { mutableStateListOf<HudKeySpec>().apply { addAll(presetWasd()) } }
    var hudEditMode by remember { mutableStateOf(false) }
    var showKeyPicker by remember { mutableStateOf(false) }
    var hudButtonSizeDp by remember { mutableFloatStateOf(62f) }
    var hudOpacity by remember { mutableFloatStateOf(0.72f) }

    // Tracks visually pressed keys for instant tactile highlight
    val pressedState = remember { mutableStateMapOf<String, Boolean>() }

    fun sendReleaseAll() {
        pressedState.clear()
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "releaseAll")
        })
    }

    fun sendMove(nx: Float, ny: Float) {
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "move")
            put("x", nx.toDouble())
            put("y", ny.toDouble())
        })
    }

    fun sendMouseDown(button: Int) {
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "mouseDown")
            put("x", cursorX.toDouble())
            put("y", cursorY.toDouble())
            put("button", button)
        })
    }

    fun sendMouseUp(button: Int) {
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "mouseUp")
            put("x", cursorX.toDouble())
            put("y", cursorY.toDouble())
            put("button", button)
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

    fun sendKeyDown(key: String, code: String, keyCode: Int) {
        pressedState[code] = true
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "keyDown")
            put("key", key)
            put("code", code)
            put("keyCode", keyCode)
            put("ctrl", ctrlActive)
            put("alt", altActive)
            put("shift", shiftActive)
            put("meta", false)
        })
    }

    fun sendKeyUp(key: String, code: String, keyCode: Int) {
        pressedState[code] = false
        onSendInput(JSONObject().apply {
            put("type", "desktopInput")
            put("action", "keyUp")
            put("key", key)
            put("code", code)
            put("keyCode", keyCode)
            put("ctrl", ctrlActive)
            put("alt", altActive)
            put("shift", shiftActive)
            put("meta", false)
        })
    }

    DisposableEffect(Unit) {
        onDispose { sendReleaseAll() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
    ) {
        // Crosshair pointer dot while Trackpad or HUD cursor is active
        if (panelOpen && activeMode != 2 && viewportSize.width > 10 && viewportSize.height > 10) {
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
            // Minimized floating bottom-right chip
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
                        Icons.Outlined.SportsEsports,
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
        } else if (activeMode == 2) {
            // FULL-SCREEN "MY KEYS" HUD MODE — hides entire bottom panel so user sees 100% of the game!
            hudKeys.forEachIndexed { idx, spec ->
                val isDown = pressedState[spec.code] == true
                val pxX = (spec.xFrac * viewportSize.width).roundToInt().coerceIn(0, (viewportSize.width - 48).coerceAtLeast(0))
                val pxY = (spec.yFrac * viewportSize.height).roundToInt().coerceIn(0, (viewportSize.height - 48).coerceAtLeast(0))
                val btnDp = hudButtonSizeDp.dp

                Box(
                    modifier = Modifier
                        .offset { IntOffset(pxX, pxY) }
                        .alpha(if (hudEditMode) 0.96f else hudOpacity)
                ) {
                    Box(
                        modifier = Modifier
                            .size(btnDp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                when {
                                    isDown -> MaterialTheme.colorScheme.primary
                                    hudEditMode -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f)
                                }
                            )
                            .border(
                                width = if (isDown || hudEditMode) 2.dp else 1.25.dp,
                                color = if (isDown || hudEditMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .then(
                                if (hudEditMode) {
                                    Modifier.pointerInput(spec.id, viewportSize) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            val w = viewportSize.width.coerceAtLeast(1)
                                            val h = viewportSize.height.coerceAtLeast(1)
                                            val cur = hudKeys.getOrNull(idx) ?: return@detectDragGestures
                                            hudKeys[idx] = cur.copy(
                                                xFrac = (cur.xFrac + drag.x / w).coerceIn(0.01f, 0.90f),
                                                yFrac = (cur.yFrac + drag.y / h).coerceIn(0.06f, 0.88f)
                                            )
                                        }
                                    }
                                } else {
                                    Modifier.pointerInput(spec.id, spec.code, spec.isMouse) {
                                        awaitEachGesture {
                                            awaitFirstDown(requireUnconsumed = false)
                                            if (spec.isMouse) {
                                                pressedState[spec.code] = true
                                                sendMouseDown(spec.mouseButton)
                                            } else {
                                                sendKeyDown(spec.key, spec.code, spec.keyCode)
                                            }
                                            waitForUpOrCancellation()
                                            if (spec.isMouse) {
                                                pressedState[spec.code] = false
                                                sendMouseUp(spec.mouseButton)
                                            } else {
                                                sendKeyUp(spec.key, spec.code, spec.keyCode)
                                            }
                                        }
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = spec.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = (hudButtonSizeDp * 0.22f).coerceIn(11f, 18f).sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = when {
                                isDown -> MaterialTheme.colorScheme.onPrimary
                                hudEditMode -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                    }
                    if (hudEditMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 12.dp, y = (-12).dp)
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    sendReleaseAll()
                                    hudKeys.removeAll { it.id == spec.id }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove key", tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // Compact top-right HUD control bar (always accessible!)
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(99.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmallHudPill(
                        label = if (hudEditMode) "Done" else "Edit",
                        icon = if (hudEditMode) Icons.Rounded.Check else Icons.Rounded.Tune,
                        active = hudEditMode
                    ) {
                        hudEditMode = !hudEditMode
                        if (!hudEditMode) showKeyPicker = false
                    }
                    SmallHudPill(label = "Panel", icon = Icons.Outlined.Keyboard, active = false) {
                        sendReleaseAll()
                        hudEditMode = false
                        showKeyPicker = false
                        activeMode = 0
                    }
                    SmallHudPill(label = "End", icon = Icons.Rounded.PowerSettingsNew, active = false, isDanger = true) {
                        sendReleaseAll()
                        onEndSession()
                    }
                }
            }

            // Edit HUD bottom drawer: size slider, opacity slider, presets, + Key picker
            if (hudEditMode) {
                Surface(
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Drag keys anywhere on screen · tap × to remove",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HudActionChip("WASD Preset") {
                                hudKeys.clear(); hudKeys.addAll(presetWasd())
                            }
                            HudActionChip("Arrows Preset") {
                                hudKeys.clear(); hudKeys.addAll(presetArrows())
                            }
                            HudActionChip("Minimal") {
                                hudKeys.clear(); hudKeys.addAll(presetMinimal())
                            }
                            HudActionChip("+ Add Key", active = showKeyPicker) {
                                showKeyPicker = !showKeyPicker
                            }
                        }
                        if (showKeyPicker) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                AVAILABLE_KEYS.forEach { avail ->
                                    val already = hudKeys.any { it.id == avail.id }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (already) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .heightIn(min = 34.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (already) {
                                                    hudKeys.removeAll { it.id == avail.id }
                                                } else {
                                                    hudKeys.add(avail.copy(xFrac = 0.42f, yFrac = 0.36f))
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            if (!already) Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = avail.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (already) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Size", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                            Slider(
                                value = hudButtonSizeDp,
                                onValueChange = { hudButtonSizeDp = it },
                                valueRange = 44f..96f,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${hudButtonSizeDp.roundToInt()}dp", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Opacity", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                            Slider(
                                value = hudOpacity,
                                onValueChange = { hudOpacity = it },
                                valueRange = 0.25f..0.95f,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${(hudOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else {
            // TRACKPAD (0) OR FULL KEYBOARD (1) PANEL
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
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Header: Mode switcher + Minimize + End Session
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ModeTabChip("Pad", Icons.Outlined.Mouse, activeMode == 0) { activeMode = 0 }
                        ModeTabChip("Keys", Icons.Outlined.Keyboard, activeMode == 1) { activeMode = 1 }
                        ModeTabChip("My Keys", Icons.Outlined.SportsEsports, false) {
                            sendReleaseAll()
                            activeMode = 2
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    sendReleaseAll()
                                    onTogglePanel(false)
                                }
                                .testTag("desktop_input_hide")
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardHide,
                                contentDescription = "Hide panel",
                                modifier = Modifier.padding(8.dp).size(16.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    sendReleaseAll()
                                    onEndSession()
                                }
                                .testTag("desktop_input_end_session")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.PowerSettingsNew,
                                    contentDescription = "End session",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "End",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (activeMode == 0) {
                        // Trackpad + Scroll Wheel
                        Row(
                            modifier = Modifier.fillMaxWidth().height(96.dp),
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
                                    text = "Drag cursor · Tap click · Hold right-click",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .width(44.dp)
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
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Scroll up", modifier = Modifier.size(15.dp))
                                Text("SCR", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold))
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Scroll down", modifier = Modifier.size(15.dp))
                            }
                        }

                        // Holdable Mouse Buttons + Quick Modifiers
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            HoldMouseKey("L-Hold", active = pressedState["LMB"] == true, onDown = {
                                pressedState["LMB"] = true; sendMouseDown(0)
                            }, onUp = {
                                pressedState["LMB"] = false; sendMouseUp(0)
                            })
                            HoldMouseKey("R-Hold", active = pressedState["RMB"] == true, onDown = {
                                pressedState["RMB"] = true; sendMouseDown(2)
                            }, onUp = {
                                pressedState["RMB"] = false; sendMouseUp(2)
                            })
                            HoldKey("Esc", "Escape", "Escape", 27, pressedState["Escape"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("Tab", "Tab", "Tab", 9, pressedState["Tab"] == true, ::sendKeyDown, ::sendKeyUp)
                            ToggleKey("Ctrl", ctrlActive) { ctrlActive = !ctrlActive }
                            ToggleKey("Alt", altActive) { altActive = !altActive }
                            ToggleKey("Shift", shiftActive) { shiftActive = !shiftActive }
                        }

                        // Holdable Quick Game Cluster (WASD + Arrows + Space)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            HoldKey("W", if (shiftActive) "W" else "w", "KeyW", 87, pressedState["KeyW"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("A", if (shiftActive) "A" else "a", "KeyA", 65, pressedState["KeyA"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("S", if (shiftActive) "S" else "s", "KeyS", 83, pressedState["KeyS"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("D", if (shiftActive) "D" else "d", "KeyD", 68, pressedState["KeyD"] == true, ::sendKeyDown, ::sendKeyUp)
                            Spacer(modifier = Modifier.width(4.dp))
                            HoldKey("←", "ArrowLeft", "ArrowLeft", 37, pressedState["ArrowLeft"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("↑", "ArrowUp", "ArrowUp", 38, pressedState["ArrowUp"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("↓", "ArrowDown", "ArrowDown", 40, pressedState["ArrowDown"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("→", "ArrowRight", "ArrowRight", 39, pressedState["ArrowRight"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("SPACE", " ", "Space", 32, pressedState["Space"] == true, ::sendKeyDown, ::sendKeyUp, widthWeight = false)
                        }
                    } else {
                        // FULL COMPACT HOLDABLE DESKTOP KEYBOARD
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HoldKey("Esc", "Escape", "Escape", 27, pressedState["Escape"] == true, ::sendKeyDown, ::sendKeyUp)
                            ToggleKey("Fn", showFnRow) { showFnRow = !showFnRow }
                            ToggleKey("Ctrl", ctrlActive) { ctrlActive = !ctrlActive }
                            ToggleKey("Alt", altActive) { altActive = !altActive }
                            ToggleKey("Shift", shiftActive) { shiftActive = !shiftActive }
                            HoldKey("Tab", "Tab", "Tab", 9, pressedState["Tab"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("←", "ArrowLeft", "ArrowLeft", 37, pressedState["ArrowLeft"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("↑", "ArrowUp", "ArrowUp", 38, pressedState["ArrowUp"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("↓", "ArrowDown", "ArrowDown", 40, pressedState["ArrowDown"] == true, ::sendKeyDown, ::sendKeyUp)
                            HoldKey("→", "ArrowRight", "ArrowRight", 39, pressedState["ArrowRight"] == true, ::sendKeyDown, ::sendKeyUp)
                        }
                        if (showFnRow) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (i in 1..12) {
                                    HoldKey("F$i", "F$i", "F$i", 111 + i, pressedState["F$i"] == true, ::sendKeyDown, ::sendKeyUp)
                                }
                            }
                        }
                        // Number row
                        FullKeyRow("1234567890", shiftActive, pressedState, ::sendKeyDown, ::sendKeyUp)
                        // QWERTY rows
                        FullKeyRow("QWERTYUIOP", shiftActive, pressedState, ::sendKeyDown, ::sendKeyUp)
                        FullKeyRow("ASDFGHJKL", shiftActive, pressedState, ::sendKeyDown, ::sendKeyUp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            "ZXCVBNM".forEach { ch ->
                                val code = "Key$ch"
                                val k = if (shiftActive) ch.toString() else ch.lowercase()
                                Box(modifier = Modifier.weight(1f)) {
                                    HoldKey(
                                        label = if (shiftActive) ch.toString() else ch.lowercase(),
                                        key = k,
                                        code = code,
                                        keyCode = ch.code,
                                        active = pressedState[code] == true,
                                        onDown = ::sendKeyDown,
                                        onUp = ::sendKeyUp,
                                        fillWidth = true
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1.4f)) {
                                HoldKey("⌫", "Backspace", "Backspace", 8, pressedState["Backspace"] == true, ::sendKeyDown, ::sendKeyUp, fillWidth = true)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.weight(3f)) {
                                HoldKey("SPACE", " ", "Space", 32, pressedState["Space"] == true, ::sendKeyDown, ::sendKeyUp, fillWidth = true)
                            }
                            Box(modifier = Modifier.weight(1.4f)) {
                                HoldKey("ENTER", "Enter", "Enter", 13, pressedState["Enter"] == true, ::sendKeyDown, ::sendKeyUp, fillWidth = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullKeyRow(
    chars: String,
    shiftActive: Boolean,
    pressedState: Map<String, Boolean>,
    onDown: (String, String, Int) -> Unit,
    onUp: (String, String, Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        chars.forEach { ch ->
            val code = if (ch.isDigit()) "Digit$ch" else "Key$ch"
            val label = if (ch.isDigit()) ch.toString() else if (shiftActive) ch.toString() else ch.lowercase()
            Box(modifier = Modifier.weight(1f)) {
                HoldKey(label, label, code, ch.code, pressedState[code] == true, onDown, onUp, fillWidth = true)
            }
        }
    }
}

@Composable
private fun HoldKey(
    label: String,
    key: String,
    code: String,
    keyCode: Int,
    active: Boolean,
    onDown: (String, String, Int) -> Unit,
    onUp: (String, String, Int) -> Unit,
    fillWidth: Boolean = false,
    widthWeight: Boolean = true
) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .height(38.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(9.dp))
            .pointerInput(code, key, keyCode) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onDown(key, code, keyCode)
                    waitForUpOrCancellation()
                    onUp(key, code, keyCode)
                }
            }
            .padding(horizontal = if (fillWidth) 2.dp else 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = if (fillWidth) 11.sp else 12.sp),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun HoldMouseKey(
    label: String,
    active: Boolean,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(9.dp))
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onDown()
                    waitForUpOrCancellation()
                    onUp()
                }
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
    }
}

@Composable
private fun ToggleKey(label: String, active: Boolean, onClick: () -> Unit) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
    }
}

@Composable
private fun ModeTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun SmallHudPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        isDanger -> MaterialTheme.colorScheme.errorContainer
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val fg = when {
        isDanger -> MaterialTheme.colorScheme.onErrorContainer
        active -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(13.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = fg)
    }
}

@Composable
private fun HudActionChip(label: String, active: Boolean = false, onClick: () -> Unit) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = bg,
        modifier = Modifier
            .heightIn(min = 34.dp)
            .border(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(99.dp))
            .clip(RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
        }
    }
}
