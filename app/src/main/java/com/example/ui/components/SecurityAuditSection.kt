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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SecurityAuditEntity
import com.example.ui.theme.Space
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityAuditSection(
    audits: List<SecurityAuditEntity>,
    onOpenInSandbox: (SecurityAuditEntity) -> Unit,
    onOpenNormally: (SecurityAuditEntity) -> Unit,
    onDeleteAudit: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedAudit by remember { mutableStateOf<SecurityAuditEntity?>(null) }

    val filteredAudits = remember(audits, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) audits
        else audits.filter {
            it.url.lowercase().contains(q) ||
                it.host.lowercase().contains(q) ||
                it.reasons.lowercase().contains(q) ||
                it.sandboxActions.lowercase().contains(q)
        }
    }

    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    modifier = Modifier.weight(1f)
                ) {
                    IconBadge(Icons.Outlined.Security, Color(0xFFD97706), badgeSize = 32.dp, iconSize = 18.dp)
                    Column {
                        Text(
                            text = "Sandbox & Threat Audit (${audits.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap any URL to view what happened inside sandbox",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (audits.isNotEmpty()) {
                    Button(
                        onClick = onClearAll,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .testTag("audit_clean_all_button")
                    ) {
                        Text("Clean All", color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }

            GlassSearchPill(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Search audit URLs or blocked activity…",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_search_input")
            )

            if (filteredAudits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (audits.isEmpty()) {
                            "No suspicious URLs or sandboxed sessions recorded yet."
                        } else {
                            "No audit entries match \"$searchQuery\"."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Space.md)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredAudits.take(50).forEach { entry ->
                        val riskColor = when (entry.riskLevel) {
                            "DANGER" -> Color(0xFFDC2626)
                            "CAUTION" -> Color(0xFFD97706)
                            else -> Color(0xFF059669)
                        }
                        val statusColor = when (entry.status) {
                            "SANDBOXED" -> Color(0xFF0F766E)
                            "WATCHED_BY_USER" -> Color(0xFF2563EB)
                            else -> Color(0xFF475569)
                        }
                        val actionLines = remember(entry.sandboxActions) {
                            entry.sandboxActions.lines().filter { it.isNotBlank() }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(0.75.dp, riskColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .clickable { selectedAudit = entry }
                                .testTag("audit_item_${entry.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.riskLevel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier
                                                .background(riskColor, RoundedCornerShape(99.dp))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                        Text(
                                            text = entry.status.replace('_', ' '),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier
                                                .background(statusColor, RoundedCornerShape(99.dp))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                        Text(
                                            text = dateFormatter.format(Date(entry.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = entry.host.ifBlank { entry.url },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (actionLines.isNotEmpty()) {
                                        Text(
                                            text = "${actionLines.size} sandbox interception(s) logged — tap for report",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = riskColor
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteAudit(entry.id) },
                                    modifier = Modifier.testTag("audit_delete_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete audit entry",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedAudit?.let { audit ->
        val riskColor = when (audit.riskLevel) {
            "DANGER" -> Color(0xFFDC2626)
            "CAUTION" -> Color(0xFFD97706)
            else -> Color(0xFF059669)
        }
        val reasons = remember(audit.reasons) { audit.reasons.lines().filter { it.isNotBlank() } }
        val actions = remember(audit.sandboxActions) { audit.sandboxActions.lines().filter { it.isNotBlank() } }

        AlertDialog(
            onDismissRequest = { selectedAudit = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                IconBadge(Icons.Outlined.WarningAmber, riskColor, badgeSize = 46.dp, iconSize = 24.dp, cornerRadius = 14.dp)
            },
            title = {
                Text(
                    text = "Sandbox Audit Report",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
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
                        color = riskColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = audit.url,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = audit.summary,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (reasons.isNotEmpty()) {
                        Text("Why flagged:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        reasons.forEach { reason ->
                            Text("• $reason", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Text("What happened inside sandbox:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (actions.isEmpty()) {
                        Text(
                            "• Location, Wi-Fi/Connection APIs, WebRTC local IPs, clipboard reads, and auto-downloads were stubbed/blocked with zero persistent storage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        actions.forEach { act ->
                            Text("• $act", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            selectedAudit = null
                            onOpenInSandbox(audit)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF059669),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("audit_report_sandbox_button")
                    ) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Open in Sandbox", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = { selectedAudit = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Close")
                        }
                        OutlinedButton(
                            onClick = {
                                selectedAudit = null
                                onOpenNormally(audit)
                            },
                            modifier = Modifier.weight(1f).testTag("audit_report_watch_button")
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Still Watch")
                        }
                    }
                }
            }
        )
    }
}
