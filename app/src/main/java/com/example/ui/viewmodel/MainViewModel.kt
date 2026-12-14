package com.example.ui.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FocusGuardApplication
import com.example.data.local.db.AppSessionEntity
import com.example.data.local.db.EmergencyAccessLogEntity
import com.example.data.local.db.SessionStatus
import com.example.data.local.prefs.GuardSettings
import com.example.data.repository.ManagedAppWithSession
import com.example.data.repository.PinVerificationResult
import com.example.service.SessionMonitorService
import com.example.system.AppLauncherHelper
import com.example.system.UsageStatsHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppFilter(val label: String) {
    ALL("All"),
    CONTROLLED("Controlled"),
    ESSENTIAL("Essential")
}

data class PermissionStatus(
    val hasUsageStats: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val hasNotificationPermission: Boolean = true
) {
    val allCoreGranted: Boolean
        get() = hasUsageStats && isAccessibilityEnabled
}

data class MainUiState(
    val apps: List<ManagedAppWithSession> = emptyList(),
    val filteredApps: List<ManagedAppWithSession> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: AppFilter = AppFilter.ALL,
    val settings: GuardSettings = GuardSettings(),
    val emergencyLogs: List<EmergencyAccessLogEntity> = emptyList(),
    val permissionStatus: PermissionStatus = PermissionStatus(),
    val nowEpochMs: Long = System.currentTimeMillis(),
    val isSyncingApps: Boolean = false,
    val statusBannerMessage: String? = null
) {
    val controlledApps: List<ManagedAppWithSession>
        get() = apps.filter { it.app.isRestricted && !it.app.isExcluded }

    val activeOrEmergencySessions: List<AppSessionEntity>
        get() = apps.mapNotNull { it.session }.filter {
            (it.status == SessionStatus.ACTIVE && nowEpochMs < it.sessionEndEpochMs) ||
                (it.status == SessionStatus.EMERGENCY && nowEpochMs < it.emergencyEndEpochMs)
        }

    val breakSessions: List<AppSessionEntity>
        get() = apps.mapNotNull { it.session }.filter {
            it.status == SessionStatus.ON_BREAK && nowEpochMs < it.breakEndEpochMs
        }

    val totalUsageMinutesToday: Int
        get() = apps.sumOf { it.app.lastUsedMinutesToday }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = (application as FocusGuardApplication).repository

    private val searchQueryFlow = MutableStateFlow("")
    private val selectedFilterFlow = MutableStateFlow(AppFilter.ALL)
    private val permissionStatusFlow = MutableStateFlow(readPermissionStatus())
    private val nowEpochMsFlow = MutableStateFlow(System.currentTimeMillis())
    private val isSyncingFlow = MutableStateFlow(false)
    private val bannerMessageFlow = MutableStateFlow<String?>(null)

    private val baseDataFlow = combine(
        repository.managedAppsWithSessionsFlow,
        repository.settingsFlow,
        repository.emergencyLogsFlow
    ) { apps, settings, logs ->
        Triple(apps, settings, logs)
    }

    private val filterUiFlow = combine(
        searchQueryFlow,
        selectedFilterFlow,
        permissionStatusFlow,
        nowEpochMsFlow,
        isSyncingFlow
    ) { query, filter, perms, now, syncing ->
        FilterAndClock(query, filter, perms, now, syncing)
    }

    val uiState: StateFlow<MainUiState> = combine(
        baseDataFlow,
        filterUiFlow,
        bannerMessageFlow
    ) { (apps, settings, logs), filterClock, banner ->
        val query = filterClock.query.trim()
        val filtered = apps.filter { item ->
            val matchesQuery = query.isEmpty() ||
                item.app.appName.contains(query, ignoreCase = true) ||
                item.app.packageName.contains(query, ignoreCase = true)
            val matchesFilter = when (filterClock.filter) {
                AppFilter.ALL -> true
                AppFilter.CONTROLLED -> item.app.isRestricted && !item.app.isExcluded
                AppFilter.ESSENTIAL -> item.app.isExcluded || item.app.isSystemEssential
            }
            matchesQuery && matchesFilter
        }
        MainUiState(
            apps = apps,
            filteredApps = filtered,
            searchQuery = filterClock.query,
            selectedFilter = filterClock.filter,
            settings = settings,
            emergencyLogs = logs,
            permissionStatus = filterClock.perms,
            nowEpochMs = filterClock.now,
            isSyncingApps = filterClock.syncing,
            statusBannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MainUiState()
    )

    init {
        refreshAll()
        startClockTicker()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                nowEpochMsFlow.value = now
                repository.reconcileExpiredSessions(now)
                delay(1000L)
            }
        }
    }

    fun refreshAll() {
        permissionStatusFlow.value = readPermissionStatus()
        viewModelScope.launch {
            isSyncingFlow.value = true
            try {
                repository.syncInstalledApps()
                repository.reconcileExpiredSessions()
            } finally {
                isSyncingFlow.value = false
            }
        }
    }

    fun refreshPermissionsAndStats() {
        permissionStatusFlow.value = readPermissionStatus()
        viewModelScope.launch {
            repository.refreshUsageStats()
            repository.reconcileExpiredSessions()
        }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectFilter(filter: AppFilter) {
        selectedFilterFlow.value = filter
    }

    fun toggleAppRestricted(packageName: String, restricted: Boolean) {
        viewModelScope.launch {
            repository.setAppRestricted(packageName, restricted)
        }
    }

    fun toggleAppExcluded(packageName: String, excluded: Boolean) {
        viewModelScope.launch {
            repository.setAppExcluded(packageName, excluded)
        }
    }

    fun startTimedSessionAndLaunch(packageName: String, appName: String, durationMinutes: Int) {
        viewModelScope.launch {
            repository.startTimedSession(packageName, appName, durationMinutes)
            SessionMonitorService.start(appContext)
            val launched = AppLauncherHelper.launchApp(appContext, packageName)
            if (!launched) {
                bannerMessageFlow.value = "Timer started for $appName ($durationMinutes min)."
            }
        }
    }

    fun expireSessionNow(packageName: String) {
        viewModelScope.launch {
            repository.expireSessionToBreak(packageName)
            SessionMonitorService.start(appContext)
        }
    }

    suspend fun verifyPinAndGrantEmergency(
        packageName: String,
        appName: String,
        pin: String,
        reason: String
    ): PinVerificationResult {
        val result = repository.verifyPinAndGrantEmergencyAccess(packageName, appName, pin, reason)
        if (result is PinVerificationResult.Success) {
            SessionMonitorService.start(appContext)
        }
        return result
    }

    fun setProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setProtectionEnabled(enabled)
        }
    }

    fun setDefaultBreakMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.preferences.setDefaultBreakMinutes(minutes)
        }
    }

    suspend fun saveAdminPin(currentPin: String?, newPin: String): Boolean {
        return if (currentPin.isNullOrEmpty()) {
            repository.setAdminPin(newPin)
        } else {
            repository.updateAdminPin(currentPin, newPin)
        }
    }

    fun clearEmergencyLogs() {
        viewModelScope.launch {
            repository.clearEmergencyLogs()
        }
    }

    fun dismissBanner() {
        bannerMessageFlow.value = null
    }

    private fun readPermissionStatus(): PermissionStatus {
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return PermissionStatus(
            hasUsageStats = UsageStatsHelper.hasUsageStatsPermission(appContext),
            isAccessibilityEnabled = UsageStatsHelper.isAccessibilityServiceEnabled(appContext),
            hasNotificationPermission = hasNotif
        )
    }

    private data class FilterAndClock(
        val query: String,
        val filter: AppFilter,
        val perms: PermissionStatus,
        val now: Long,
        val syncing: Boolean
    )
}
