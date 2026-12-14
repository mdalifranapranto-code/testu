package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.db.AppSessionEntity
import com.example.data.local.db.SessionStatus
import com.example.data.repository.ManagedAppWithSession
import com.example.data.repository.PinVerificationResult
import com.example.system.AppLauncherHelper
import com.example.system.UsageStatsHelper
import com.example.ui.components.AppIconAvatar
import com.example.ui.components.EmergencyPinVerificationDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TimerSelectionContent
import com.example.ui.components.formatCountdownMs
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.PinkAccent
import com.example.ui.theme.PinkSoft
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SuccessMintSoft
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberSoft
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onToggleProtection: (Boolean) -> Unit,
    onStartSession: (packageName: String, appName: String, minutes: Int) -> Unit,
    onVerifyEmergencyPin: suspend (packageName: String, appName: String, pin: String, reason: String) -> PinVerificationResult,
    onOpenAppsTab: () -> Unit,
    onOpenSettingsTab: () -> Unit
) {
    val context = LocalContext.current
    var timerTarget by remember { mutableStateOf<ManagedAppWithSession?>(null) }
    var emergencyTarget by remember { mutableStateOf<AppSessionEntity?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HeroProtectionBanner(
                    isProtectionEnabled = uiState.settings.isProtectionEnabled,
                    controlledCount = uiState.controlledApps.size,
                    totalMinutesToday = uiState.totalUsageMinutesToday,
                    onToggleProtection = onToggleProtection
                )
            }

            if (!uiState.permissionStatus.allCoreGranted) {
                item {
                    PermissionOnboardingCard(
                        hasUsageStats = uiState.permissionStatus.hasUsageStats,
                        isAccessibilityEnabled = uiState.permissionStatus.isAccessibilityEnabled,
                        onOpenUsageAccess = { UsageStatsHelper.openUsageAccessSettings(context) },
                        onOpenAccessibility = { UsageStatsHelper.openAccessibilitySettings(context) }
                    )
                }
            }

            if (!uiState.settings.hasAdminPin) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        tintColor = PinkSoft.copy(alpha = 0.72f),
                        onClick = onOpenSettingsTab
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = "Set Admin PIN",
                                tint = PinkAccent
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Create Your Emergency Admin PIN",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "Required to unlock 5-minute emergency access during breaks.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = "Set PIN",
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        }
                    }
                }
            }

            if (uiState.breakSessions.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Mandatory Breaks",
                        subtitle = "Locked until countdown finishes"
                    )
                }
                items(uiState.breakSessions, key = { "break_${it.packageName}" }) { session ->
                    BreakSessionCard(
                        session = session,
                        nowEpochMs = uiState.nowEpochMs,
                        onEmergencyUnlock = { emergencyTarget = session }
                    )
                }
            }

            if (uiState.activeOrEmergencySessions.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Active Sessions",
                        subtitle = "Apps open with an active timer"
                    )
                }
                items(uiState.activeOrEmergencySessions, key = { "active_${it.packageName}" }) { session ->
                    ActiveSessionCard(
                        session = session,
                        nowEpochMs = uiState.nowEpochMs,
                        onOpenApp = { AppLauncherHelper.launchApp(context, session.packageName) }
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Controlled Apps",
                    subtitle = if (uiState.controlledApps.isEmpty()) {
                        "Choose apps to manage with FocusGuard timers"
                    } else {
                        "Tap any app to start a timed session"
                    }
                )
            }

            if (uiState.controlledApps.isEmpty()) {
                item {
                    EmptyControlledAppsCard(onOpenAppsTab = onOpenAppsTab)
                }
            } else {
                items(uiState.controlledApps, key = { "ctrl_${it.app.packageName}" }) { item ->
                    ControlledAppQuickCard(
                        item = item,
                        nowEpochMs = uiState.nowEpochMs,
                        onClick = {
                            val session = item.session
                            if (session?.status == SessionStatus.ON_BREAK && uiState.nowEpochMs < session.breakEndEpochMs) {
                                emergencyTarget = session
                            } else if (session?.status == SessionStatus.ACTIVE && uiState.nowEpochMs < session.sessionEndEpochMs) {
                                AppLauncherHelper.launchApp(context, item.app.packageName)
                            } else {
                                timerTarget = item
                            }
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    timerTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { timerTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background
        ) {
            TimerSelectionContent(
                appName = target.app.appName,
                packageName = target.app.packageName,
                onStartSession = { minutes ->
                    onStartSession(target.app.packageName, target.app.appName, minutes)
                    timerTarget = null
                },
                onCancel = { timerTarget = null },
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    emergencyTarget?.let { session ->
        EmergencyPinVerificationDialog(
            appName = session.appName,
            hasAdminPin = uiState.settings.hasAdminPin,
            onVerifyPin = { pin, reason ->
                onVerifyEmergencyPin(session.packageName, session.appName, pin, reason)
            },
            onSuccess = {
                val pkg = session.packageName
                emergencyTarget = null
                AppLauncherHelper.launchApp(context, pkg)
            },
            onDismiss = { emergencyTarget = null }
        )
    }
}

@Composable
private fun HeroProtectionBanner(
    isProtectionEnabled: Boolean,
    controlledCount: Int,
    totalMinutesToday: Int,
    onToggleProtection: (Boolean) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_focus_hero),
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.32f),
                contentScale = ContentScale.Crop
            )
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "FocusGuard Shield",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Column {
                            Text(
                                text = "FocusGuard",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (isProtectionEnabled) "Active App Guard" else "Protection Paused",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = isProtectionEnabled,
                        onCheckedChange = onToggleProtection,
                        modifier = Modifier.testTag("master_protection_switch")
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        label = "Controlled",
                        value = "$controlledCount apps",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Today's Screen",
                        value = "${totalMinutesToday}m",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        tintColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun PermissionOnboardingCard(
    hasUsageStats: Boolean,
    isAccessibilityEnabled: Boolean,
    onOpenUsageAccess: () -> Unit,
    onOpenAccessibility: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Enable Local Guard Permissions",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "FocusGuard works 100% on-device. Grant these Android permissions manually to enable real-time app timers and automatic breaks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            PermissionActionRow(
                icon = Icons.Rounded.QueryStats,
                title = "Usage Access",
                description = "Reads daily app usage minutes & detects foreground apps.",
                granted = hasUsageStats,
                buttonTag = "grant_usage_access_button",
                onClick = onOpenUsageAccess
            )

            PermissionActionRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Guard",
                description = "Shows the timer before opening controlled apps & redirects home on timeout.",
                granted = isAccessibilityEnabled,
                buttonTag = "grant_accessibility_button",
                onClick = onOpenAccessibility
            )
        }
    }
}

@Composable
private fun PermissionActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    buttonTag: String,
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
            tint = if (granted) SuccessMint else MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "$title granted",
                tint = SuccessMint
            )
        } else {
            FilledTonalButton(
                onClick = onClick,
                modifier = Modifier.testTag(buttonTag)
            ) {
                Text("Enable")
            }
        }
    }
}

@Composable
private fun ActiveSessionCard(
    session: AppSessionEntity,
    nowEpochMs: Long,
    onOpenApp: () -> Unit
) {
    val isEmergency = session.status == SessionStatus.EMERGENCY
    val startMs = if (isEmergency) session.emergencyStartEpochMs else session.sessionStartEpochMs
    val endMs = if (isEmergency) session.emergencyEndEpochMs else session.sessionEndEpochMs
    val remainingMs = (endMs - nowEpochMs).coerceAtLeast(0L)
    val totalMs = (endMs - startMs).coerceAtLeast(1L)
    val progress = (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconAvatar(packageName = session.packageName, appName = session.appName)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        session.appName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    StatusPill(
                        label = if (isEmergency) "Emergency Access" else "Timed Session",
                        containerColor = if (isEmergency) WarningAmberSoft else SuccessMintSoft,
                        contentColor = if (isEmergency) WarningAmber else SuccessMint
                    )
                }
                Text(
                    text = formatCountdownMs(remainingMs),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (isEmergency) WarningAmber else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FilledTonalButton(onClick = onOpenApp) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Open App")
                }
            }
        }
    }
}

@Composable
private fun BreakSessionCard(
    session: AppSessionEntity,
    nowEpochMs: Long,
    onEmergencyUnlock: () -> Unit
) {
    val remainingMs = (session.breakEndEpochMs - nowEpochMs).coerceAtLeast(0L)
    val totalMs = (session.breakEndEpochMs - session.breakStartEpochMs).coerceAtLeast(1L)
    val progress = (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        tintColor = PinkSoft.copy(alpha = 0.78f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconAvatar(packageName = session.packageName, appName = session.appName)
                Column(modifier = Modifier.weight(1f)) {
                    Text(session.appName, style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        label = "Mandatory Break",
                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.secondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassBottom,
                        contentDescription = "Break countdown",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formatCountdownMs(remainingMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onEmergencyUnlock,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.testTag("dashboard_emergency_unlock_${session.packageName}")
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Emergency Access (5m)")
                }
            }
        }
    }
}

@Composable
private fun ControlledAppQuickCard(
    item: ManagedAppWithSession,
    nowEpochMs: Long,
    onClick: () -> Unit
) {
    val session = item.session
    val statusLabel = when {
        session?.status == SessionStatus.ON_BREAK && nowEpochMs < session.breakEndEpochMs ->
            "Break • ${formatCountdownMs(session.breakEndEpochMs - nowEpochMs)}"
        session?.status == SessionStatus.ACTIVE && nowEpochMs < session.sessionEndEpochMs ->
            "Active • ${formatCountdownMs(session.sessionEndEpochMs - nowEpochMs)}"
        session?.status == SessionStatus.EMERGENCY && nowEpochMs < session.emergencyEndEpochMs ->
            "Emergency • ${formatCountdownMs(session.emergencyEndEpochMs - nowEpochMs)}"
        else -> "Start Timer"
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("controlled_app_card_${item.app.packageName}"),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconAvatar(packageName = item.app.packageName, appName = item.app.appName)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Used ${item.app.lastUsedMinutesToday} min today",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = statusLabel,
                containerColor = LavenderSoft,
                contentColor = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = "Select session timer",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun EmptyControlledAppsCard(onOpenAppsTab: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            )
            Text(
                text = "No Controlled Apps Yet",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Select social, video, or gaming apps in the Apps tab to enforce mindful timers and automatic breaks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onOpenAppsTab,
                modifier = Modifier.testTag("empty_select_apps_button")
            ) {
                Text("Choose Apps to Guard")
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        AnimatedVisibility(visible = subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
