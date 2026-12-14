package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.db.EmergencyAccessLogEntity
import com.example.ui.components.AppIconAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerRose
import com.example.ui.theme.DangerRoseSoft
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SuccessMintSoft
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onClearEmergencyLogs: () -> Unit
) {
    val topUsedApps = remember(uiState.apps) {
        uiState.apps
            .filter { it.app.lastUsedMinutesToday > 0 }
            .sortedByDescending { it.app.lastUsedMinutesToday }
            .take(6)
    }
    val maxUsage = remember(topUsedApps) {
        (topUsedApps.maxOfOrNull { it.app.lastUsedMinutesToday } ?: 1).coerceAtLeast(1)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Usage & Emergency History", style = MaterialTheme.typography.headlineMedium)
            }

            item {
                SectionHeader(
                    title = "Today's Top App Usage",
                    subtitle = if (uiState.permissionStatus.hasUsageStats) {
                        "Collected locally from Android UsageStatsManager"
                    } else {
                        "Grant Usage Access in Settings to view daily usage"
                    }
                )
            }

            if (topUsedApps.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "No app usage recorded yet today, or Usage Access has not been granted.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(topUsedApps, key = { "usage_${it.app.packageName}" }) { item ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppIconAvatar(
                                packageName = item.app.packageName,
                                appName = item.app.appName,
                                size = 42.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        item.app.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "${item.app.lastUsedMinutesToday} min",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { item.app.lastUsedMinutesToday.toFloat() / maxUsage.toFloat() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Emergency Access Log",
                        subtitle = "All Admin PIN unlocks and failed attempts"
                    )
                    if (uiState.emergencyLogs.isNotEmpty()) {
                        IconButton(
                            onClick = onClearEmergencyLogs,
                            modifier = Modifier.testTag("clear_emergency_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear emergency history",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (uiState.emergencyLogs.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text("No Emergency Access Used", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Your focus sessions and breaks have stayed completely on track.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(uiState.emergencyLogs, key = { "log_${it.id}" }) { log ->
                    EmergencyLogCard(log = log)
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun EmergencyLogCard(log: EmergencyAccessLogEntity) {
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val timeString = remember(log.timestampEpochMs) { formatter.format(Date(log.timestampEpochMs)) }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emergency_log_card_${log.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconAvatar(packageName = log.packageName, appName = log.appName, size = 42.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(log.appName, style = MaterialTheme.typography.titleMedium)
                Text(
                    log.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    timeString,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = if (log.granted) "+${log.durationMinutes}m Granted" else "Denied",
                containerColor = if (log.granted) SuccessMintSoft else DangerRoseSoft,
                contentColor = if (log.granted) SuccessMint else DangerRose
            )
        }
    }
}
