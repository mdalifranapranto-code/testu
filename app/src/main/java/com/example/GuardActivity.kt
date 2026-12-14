package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.service.FocusAccessibilityService
import com.example.service.SessionMonitorService
import com.example.system.AppLauncherHelper
import com.example.ui.components.AppIconAvatar
import com.example.ui.components.CountdownRing
import com.example.ui.components.EmergencyPinVerificationDialog
import com.example.ui.components.GlassBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TimerSelectionContent
import com.example.ui.components.formatCountdownMs
import com.example.ui.theme.DangerRose
import com.example.ui.theme.DangerRoseSoft
import com.example.ui.theme.FocusGuardTheme
import com.example.ui.theme.PinkAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GuardActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_SELECT_DURATION
        val targetPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val targetAppName = intent.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { targetPackage }
        val breakEndEpochMs = intent.getLongExtra(EXTRA_BREAK_END_MS, 0L)
        val expiredJustNow = intent.getBooleanExtra(EXTRA_EXPIRED_JUST_NOW, false)

        if (targetPackage.isBlank()) {
            finish()
            return
        }

        val app = application as FocusGuardApplication

        setContent {
            FocusGuardTheme {
                val settings by app.repository.settingsFlow.collectAsState(
                    initial = com.example.data.local.prefs.GuardSettings()
                )
                val session by app.repository.observeSession(targetPackage).collectAsState(initial = null)
                val scope = rememberCoroutineScope()

                var activeMode by remember(mode) { mutableStateOf(mode) }
                var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                var showEmergencyDialog by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    while (isActive) {
                        nowEpochMs = System.currentTimeMillis()
                        delay(500L)
                    }
                }

                val effectiveBreakEnd = if (session != null && session!!.breakEndEpochMs > 0L) {
                    session!!.breakEndEpochMs
                } else {
                    breakEndEpochMs
                }

                LaunchedEffect(activeMode, nowEpochMs, effectiveBreakEnd) {
                    if (activeMode == MODE_BREAK && effectiveBreakEnd > 0L && nowEpochMs >= effectiveBreakEnd) {
                        app.repository.reconcileExpiredSessions(nowEpochMs)
                        activeMode = MODE_SELECT_DURATION
                    }
                }

                BackHandler {
                    exitToHome()
                }

                GlassBackground {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp),
                            cornerRadius = 30.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (activeMode == MODE_SELECT_DURATION) {
                                    TimerSelectionContent(
                                        appName = targetAppName,
                                        packageName = targetPackage,
                                        onStartSession = { minutes ->
                                            scope.launch {
                                                app.repository.startTimedSession(
                                                    packageName = targetPackage,
                                                    appName = targetAppName,
                                                    durationMinutes = minutes
                                                )
                                                SessionMonitorService.start(this@GuardActivity)
                                                AppLauncherHelper.launchApp(this@GuardActivity, targetPackage)
                                                finish()
                                            }
                                        },
                                        onCancel = { exitToHome() }
                                    )
                                } else {
                                    val remainingMs = (effectiveBreakEnd - nowEpochMs).coerceAtLeast(0L)
                                    val totalBreakMs = (settings.defaultBreakMinutes * 60_000L).coerceAtLeast(1L)
                                    val progress = (remainingMs.toFloat() / totalBreakMs.toFloat()).coerceIn(0f, 1f)

                                    BreakLockContent(
                                        appName = targetAppName,
                                        packageName = targetPackage,
                                        remainingMs = remainingMs,
                                        progress = progress,
                                        expiredJustNow = expiredJustNow,
                                        onEmergencyAccessClick = { showEmergencyDialog = true },
                                        onGoHomeClick = { exitToHome() }
                                    )
                                }
                            }
                        }
                    }
                }

                if (showEmergencyDialog) {
                    EmergencyPinVerificationDialog(
                        appName = targetAppName,
                        hasAdminPin = settings.hasAdminPin,
                        onVerifyPin = { pin, reason ->
                            app.repository.verifyPinAndGrantEmergencyAccess(
                                packageName = targetPackage,
                                appName = targetAppName,
                                pin = pin,
                                reason = reason
                            )
                        },
                        onSuccess = {
                            showEmergencyDialog = false
                            SessionMonitorService.start(this@GuardActivity)
                            AppLauncherHelper.launchApp(this@GuardActivity, targetPackage)
                            finish()
                        },
                        onDismiss = { showEmergencyDialog = false }
                    )
                }
            }
        }
    }

    private fun exitToHome() {
        val wentHome = FocusAccessibilityService.requestGoHome()
        if (!wentHome) {
            AppLauncherHelper.navigateToHomeScreen(this)
        }
        finish()
    }

    companion object {
        private const val EXTRA_MODE = "extra_mode"
        private const val EXTRA_PACKAGE_NAME = "extra_package_name"
        private const val EXTRA_APP_NAME = "extra_app_name"
        private const val EXTRA_BREAK_END_MS = "extra_break_end_ms"
        private const val EXTRA_EXPIRED_JUST_NOW = "extra_expired_just_now"

        const val MODE_SELECT_DURATION = "select_duration"
        const val MODE_BREAK = "break_required"

        fun createSelectDurationIntent(context: Context, packageName: String, appName: String): Intent {
            return Intent(context, GuardActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_MODE, MODE_SELECT_DURATION)
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_APP_NAME, appName)
            }
        }

        fun createBreakIntent(
            context: Context,
            packageName: String,
            appName: String,
            breakEndEpochMs: Long,
            expiredJustNow: Boolean
        ): Intent {
            return Intent(context, GuardActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_MODE, MODE_BREAK)
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_APP_NAME, appName)
                putExtra(EXTRA_BREAK_END_MS, breakEndEpochMs)
                putExtra(EXTRA_EXPIRED_JUST_NOW, expiredJustNow)
            }
        }
    }
}

@Composable
private fun BreakLockContent(
    appName: String,
    packageName: String,
    remainingMs: Long,
    progress: Float,
    expiredJustNow: Boolean,
    onEmergencyAccessClick: () -> Unit,
    onGoHomeClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AppIconAvatar(packageName = packageName, appName = appName, size = 60.dp)

        StatusPill(
            label = if (expiredJustNow) "Session Expired" else "Mandatory Break Active",
            containerColor = DangerRoseSoft,
            contentColor = DangerRose
        )

        Text(
            text = if (expiredJustNow) "Time's Up for $appName" else "$appName Is on a Break",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Step away for a short recharge. You can start a new session once the countdown finishes.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        CountdownRing(
            progress = progress,
            timeText = formatCountdownMs(remainingMs),
            subtitle = "Break remaining",
            accentColor = PinkAccent,
            secondaryAccent = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = onEmergencyAccessClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("guard_emergency_access_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Rounded.LockOpen, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Emergency Access (5 Min)")
        }

        OutlinedButton(
            onClick = onGoHomeClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("guard_go_home_button"),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Rounded.Home, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Return to Home Screen")
        }
    }
}
