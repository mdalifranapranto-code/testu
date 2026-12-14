package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.example.data.local.db.FocusGuardDatabase
import com.example.data.local.prefs.FocusGuardPreferences
import com.example.data.repository.FocusGuardRepository

class FocusGuardApplication : Application() {

    lateinit var database: FocusGuardDatabase
        private set

    lateinit var preferences: FocusGuardPreferences
        private set

    lateinit var repository: FocusGuardRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = FocusGuardDatabase.getInstance(this)
        preferences = FocusGuardPreferences(this)
        repository = FocusGuardRepository(
            context = this,
            managedAppDao = database.managedAppDao(),
            appSessionDao = database.appSessionDao(),
            emergencyAccessLogDao = database.emergencyAccessLogDao(),
            preferences = preferences
        )
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            getString(R.string.notification_channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_monitor_desc)
            setShowBadge(false)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            getString(R.string.notification_channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.notification_channel_alerts_desc)
            enableVibration(true)
        }

        manager.createNotificationChannel(monitorChannel)
        manager.createNotificationChannel(alertsChannel)
    }

    companion object {
        const val CHANNEL_MONITOR = "focusguard_monitor"
        const val CHANNEL_ALERTS = "focusguard_alerts"
    }
}
