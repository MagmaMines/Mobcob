package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PendingAuthPrompt
import com.example.data.PendingChoicePrompt
import com.example.data.PendingColorPrompt
import com.example.data.PendingDateTimePrompt
import com.example.data.PendingPopupPrompt
import com.example.data.PendingUnsafeUrlPrompt
import com.example.data.UnsafeUrlDecision
import com.example.engine.RiskLevel
import com.example.ui.theme.Space
import com.example.ui.theme.WarningAmber

@Composable
fun UnsafeUrlPromptDialog(
    prompt: PendingUnsafeUrlPrompt,
    onDecision: (UnsafeUrlDecision) -> Unit
) {
    val accent = if (prompt.assessment.level == RiskLevel.DANGER) Color(0xFFDC2626) else Color(0xFFD97706)
    AlertDialog(
        onDismissRequest = { onDecision(UnsafeUrlDecision.CANCEL) },
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            IconBadge(
                icon = Icons.Outlined.WarningAmber,
                tint = accent,
                badgeSize = 48.dp,
                iconSize = 26.dp,
                cornerRadius = 14.dp
            )
        },
        title = {
            Text(
                text = prompt.assessment.summary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = prompt.url,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Text(
                    text = "You stay in control: open this link inside an isolated Mobcob Sandbox (stubbed location/Wi-Fi/network hints & quarantined downloads) or watch it directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                prompt.assessment.reasons.forEach { reason ->
                    Text(
                        text = "• $reason",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onDecision(UnsafeUrlDecision.OPEN_SANDBOX) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unsafe_url_sandbox_button")
                ) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Open in Sandbox", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDecision(UnsafeUrlDecision.CANCEL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("unsafe_url_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onDecision(UnsafeUrlDecision.OPEN_NORMALLY) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("unsafe_url_allow_button")
                    ) {
                        Text("Still Watch", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    )
}

@Composable
fun PopupPromptDialog(
    prompt: PendingPopupPrompt
) {
    val isRisky = prompt.assessment.level != RiskLevel.SAFE
    val accent = when (prompt.assessment.level) {
        RiskLevel.DANGER -> Color(0xFFDC2626)
        RiskLevel.CAUTION -> WarningAmber
        RiskLevel.SAFE -> MaterialTheme.colorScheme.primary
    }
    AlertDialog(
        onDismissRequest = { prompt.onDecision(false, false) },
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            IconBadge(Icons.Outlined.Layers, accent, badgeSize = 44.dp, iconSize = 24.dp, cornerRadius = 14.dp)
        },
        title = {
            Text(
                text = if (isRisky) "Pop-up Safety Check" else "Pop-up Window Requested",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${prompt.host} wants to open a pop-up window:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (prompt.url.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = prompt.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                prompt.assessment.reasons.forEach { reason ->
                    Text(
                        text = "• $reason",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent
                    )
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { prompt.onDecision(false, false) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("popup_block_button")
                ) {
                    Text("Block Pop-up", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { prompt.onDecision(true, true) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF059669),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).testTag("popup_sandbox_button")
                    ) {
                        Text("Sandbox", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { prompt.onDecision(true, false) },
                        modifier = Modifier.weight(1f).testTag("popup_allow_button")
                    ) {
                        Text("Open")
                    }
                }
            }
        }
    )
}

@Composable
fun ChoicePromptDialog(prompt: PendingChoicePrompt) {
    val selectedIds = remember(prompt) {
        mutableStateListOf<String>().apply {
            prompt.options.filter { it.selected && !it.isSeparator }.forEach { add(it.id) }
        }
    }
    AlertDialog(
        onDismissRequest = prompt.onCancel,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = { IconBadge(Icons.Outlined.List, MaterialTheme.colorScheme.primary) },
        title = { Text(prompt.title.ifBlank { "Choose option" }, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (prompt.message.isNotBlank()) {
                    Text(
                        text = prompt.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                prompt.options.forEach { opt ->
                    if (opt.isSeparator) {
                        androidx.compose.material3.HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    } else {
                        val checked = opt.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !opt.disabled) {
                                    if (prompt.multiple) {
                                        if (checked) selectedIds.remove(opt.id) else selectedIds.add(opt.id)
                                    } else {
                                        prompt.onConfirm(listOf(opt.id))
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (prompt.multiple) {
                                Checkbox(
                                    checked = checked,
                                    enabled = !opt.disabled,
                                    onCheckedChange = {
                                        if (it) {
                                            if (opt.id !in selectedIds) selectedIds.add(opt.id)
                                        } else {
                                            selectedIds.remove(opt.id)
                                        }
                                    }
                                )
                            } else {
                                RadioButton(
                                    selected = checked,
                                    enabled = !opt.disabled,
                                    onClick = { prompt.onConfirm(listOf(opt.id)) }
                                )
                            }
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (opt.disabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (prompt.multiple) {
                Button(onClick = { prompt.onConfirm(selectedIds.toList()) }) {
                    Text("Done", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = prompt.onCancel) { Text("Cancel") }
        }
    )
}

@Composable
fun DateTimePromptDialog(prompt: PendingDateTimePrompt) {
    var value by remember(prompt) { mutableStateOf(prompt.defaultValue) }
    val hint = prompt.inputHint.ifBlank {
        when {
            prompt.kindLabel.contains("time", ignoreCase = true) && !prompt.kindLabel.contains("date", ignoreCase = true) -> "HH:MM (24h)"
            prompt.kindLabel.contains("local", ignoreCase = true) -> "YYYY-MM-DDTHH:MM"
            prompt.kindLabel.contains("month", ignoreCase = true) -> "YYYY-MM"
            prompt.kindLabel.contains("week", ignoreCase = true) -> "YYYY-Www"
            else -> "YYYY-MM-DD"
        }
    }
    AlertDialog(
        onDismissRequest = prompt.onCancel,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = { IconBadge(Icons.Outlined.DateRange, MaterialTheme.colorScheme.primary) },
        title = { Text(prompt.title.ifBlank { prompt.kindLabel.ifBlank { "Enter date / time" } }) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(hint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { prompt.onConfirm(value.trim()) }) {
                Text("Set", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = prompt.onCancel) { Text("Cancel") }
        }
    )
}

@Composable
fun ColorPromptDialog(prompt: PendingColorPrompt) {
    var hex by remember(prompt) { mutableStateOf(prompt.defaultColorHex) }
    val presets = remember(prompt.predefined) {
        if (prompt.predefined.isNotEmpty()) prompt.predefined
        else listOf("#1D4ED8", "#059669", "#DC2626", "#D97706", "#7C3AED", "#EC4899", "#0F172A", "#FFFFFF")
    }
    val previewColor = remember(hex) {
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrElse { Color(0xFF1D4ED8) }
    }
    AlertDialog(
        onDismissRequest = prompt.onCancel,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = { IconBadge(Icons.Outlined.ColorLens, MaterialTheme.colorScheme.primary) },
        title = { Text(prompt.title.ifBlank { "Pick color" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { hex = it },
                        label = { Text("Hex (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.take(6).forEach { preset ->
                        val c = runCatching { Color(android.graphics.Color.parseColor(preset)) }
                            .getOrElse { Color(0xFF1D4ED8) }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { hex = preset },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { prompt.onConfirm(hex.trim().ifBlank { prompt.defaultColorHex }) }) {
                Text("Select", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = prompt.onCancel) { Text("Cancel") }
        }
    )
}

@Composable
fun HttpAuthPromptDialog(prompt: PendingAuthPrompt) {
    var username by remember(prompt) { mutableStateOf("") }
    var password by remember(prompt) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = prompt.onCancel,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = { IconBadge(Icons.Outlined.Lock, MaterialTheme.colorScheme.primary) },
        title = { Text(prompt.title.ifBlank { "Sign in required" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (prompt.message.isNotBlank()) {
                    Text(
                        text = prompt.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!prompt.passwordOnly) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { prompt.onConfirm(username, password) }) {
                Text("Sign in", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = prompt.onCancel) { Text("Cancel") }
        }
    )
}
