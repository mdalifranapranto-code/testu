package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.system.UsageStatsHelper
import com.example.ui.components.AdminPinSetupDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SuccessMintSoft
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberSoft
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onSaveAdminPin: suspend (currentPin: String?, newPin: String) -> Boolean,
    onSelectBreakDuration: (Int) -> Unit,
    onRefreshPermissions: () -> Unit
) {
    val context = LocalContext.current
    var showPinDialog by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { onRefreshPermissions() }
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Guard Settings", style = MaterialTheme.typography.headlineMedium)
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Emergency Admin PIN", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    if (uiState.settings.hasAdminPin) {
                                        "PIN configured and securely salted/hashed locally."
                                    } else {
                                        "No PIN set yet. Create one to enable 5-minute emergency access."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = if (uiState.settings.hasAdminPin) "Configured" else "Not Set",
                                containerColor = if (uiState.settings.hasAdminPin) SuccessMintSoft else WarningAmberSoft,
                                contentColor = if (uiState.settings.hasAdminPin) SuccessMint else WarningAmber
                            )
                        }
                        Button(
                            onClick = { showPinDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("configure_admin_pin_button")
                        ) {
                            Text(if (uiState.settings.hasAdminPin) "Change Admin PIN" else "Create Admin PIN")
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Mandatory Break Duration", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "How long a controlled app stays locked after its timer expires (default: 5 minutes).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(1, 3, 5, 10, 15).forEach { mins ->
                                FilterChip(
                                    selected = uiState.settings.defaultBreakMinutes == mins,
                                    onClick = { onSelectBreakDuration(mins) },
                                    label = { Text("$mins min") },
                                    modifier = Modifier.testTag("break_duration_chip_$mins"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Android Permissions", style = MaterialTheme.typography.titleLarge)

                        PermissionRow(
                            icon = Icons.Rounded.QueryStats,
                            title = "Usage Access (UsageStatsManager)",
                            status = uiState.permissionStatus.hasUsageStats,
                            tag = "settings_usage_access_btn",
                            onClick = { UsageStatsHelper.openUsageAccessSettings(context) }
                        )
                        PermissionRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "Accessibility Service",
                            status = uiState.permissionStatus.isAccessibilityEnabled,
                            tag = "settings_accessibility_btn",
                            onClick = { UsageStatsHelper.openAccessibilitySettings(context) }
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            PermissionRow(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "Session & Timeout Alerts",
                                status = uiState.permissionStatus.hasNotificationPermission,
                                tag = "settings_notifications_btn",
                                onClick = {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            )
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text("Privacy, Safety & Platform Notes", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            "• Essential Safety: Emergency calls, phone dialers, Android Settings, and launchers are never blocked.\n" +
                                "• Explicit Consent: Accessibility and Usage Access are always enabled manually by you in Android Settings.\n" +
                                "• Reboot Resilient: Active timers and break periods persist locally in Room and DataStore across restarts.\n" +
                                "• Honest Scope: FocusGuard provides strong mindful friction, though users with device-level Settings access can disable Accessibility services.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showPinDialog) {
        AdminPinSetupDialog(
            hasExistingPin = uiState.settings.hasAdminPin,
            onSavePin = onSaveAdminPin,
            onDismiss = { showPinDialog = false }
        )
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    status: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (status) SuccessMint else MaterialTheme.colorScheme.primary
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        if (status) {
            StatusPill(
                label = "Enabled",
                containerColor = SuccessMintSoft,
                contentColor = SuccessMint
            )
        } else {
            Button(
                onClick = onClick,
                modifier = Modifier.testTag(tag)
            ) {
                Text("Grant")
            }
        }
    }
}
