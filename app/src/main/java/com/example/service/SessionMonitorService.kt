package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.FocusGuardApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.db.AppSessionEntity
import com.example.data.local.db.SessionStatus
import com.example.system.AppLauncherHelper
import com.example.system.UsageStatsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SessionMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(MONITOR_NOTIFICATION_ID, buildMonitorNotification("FocusGuard protection is active"))
        if (monitorJob?.isActive != true) {
            startMonitoringLoop()
        }
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        val app = application as? FocusGuardApplication ?: run {
            stopSelf()
            return
        }
        monitorJob = serviceScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val newlyExpired = app.repository.reconcileExpiredSessions(now)
                for (expiredSession in newlyExpired) {
                    handleSessionExpired(expiredSession)
                }

                val ongoing = app.repository.getActiveOrEmergencySessions()
                if (ongoing.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                } else {
                    updateMonitorNotification(buildSummaryText(ongoing, now))
                }
                delay(1000L)
            }
        }
    }

    private fun handleSessionExpired(session: AppSessionEntity) {
        showExpiredNotification(session)

        val currentFg = FocusAccessibilityService.currentForegroundPackage
            ?: UsageStatsHelper.getCurrentForegroundPackageFromUsageStats(this)

        if (currentFg == session.packageName) {
            val wentHome = FocusAccessibilityService.requestGoHome()
            if (!wentHome) {
                AppLauncherHelper.navigateToHomeScreen(this)
            }
            AppLauncherHelper.openGuardBreakScreen(
                context = this,
                packageName = session.packageName,
                appName = session.appName,
                breakEndEpochMs = session.breakEndEpochMs,
                expiredJustNow = true
            )
        }
    }

    private fun buildSummaryText(sessions: List<AppSessionEntity>, now: Long): String {
        val active = sessions.firstOrNull {
            it.status == SessionStatus.ACTIVE || it.status == SessionStatus.EMERGENCY
        }
        if (active != null) {
            val end = if (active.status == SessionStatus.EMERGENCY) active.emergencyEndEpochMs else active.sessionEndEpochMs
            val sec = ((end - now) / 1000L).coerceAtLeast(0L)
            val prefix = if (active.status == SessionStatus.EMERGENCY) "Emergency" else "Session"
            return "${active.appName} • $prefix ${formatDuration(sec)} left"
        }
        val onBreak = sessions.firstOrNull { it.status == SessionStatus.ON_BREAK }
        if (onBreak != null) {
            val sec = ((onBreak.breakEndEpochMs - now) / 1000L).coerceAtLeast(0L)
            return "${onBreak.appName} • Break ${formatDuration(sec)} remaining"
        }
        return "Monitoring active FocusGuard timers"
    }

    private fun formatDuration(totalSeconds: Long): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return "%02d:%02d".format(m, s)
    }

    private fun updateMonitorNotification(text: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(MONITOR_NOTIFICATION_ID, buildMonitorNotification(text))
    }

    private fun buildMonitorNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, FocusGuardApplication.CHANNEL_MONITOR)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("FocusGuard Active")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun showExpiredNotification(session: AppSessionEntity) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            session.packageName.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, FocusGuardApplication.CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("${session.appName} session expired")
            .setContentText("Mandatory break started. Take a moment away from the screen.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        manager.notify(ALERT_NOTIFICATION_BASE_ID + (session.packageName.hashCode() and 0x0FFF), notification)
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val MONITOR_NOTIFICATION_ID = 1001
        private const val ALERT_NOTIFICATION_BASE_ID = 2000

        fun start(context: Context) {
            val intent = Intent(context, SessionMonitorService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }
}
