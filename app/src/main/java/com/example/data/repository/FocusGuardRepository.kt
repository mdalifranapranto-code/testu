package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.local.db.AppSessionDao
import com.example.data.local.db.AppSessionEntity
import com.example.data.local.db.EmergencyAccessLogDao
import com.example.data.local.db.EmergencyAccessLogEntity
import com.example.data.local.db.ManagedAppDao
import com.example.data.local.db.ManagedAppEntity
import com.example.data.local.db.SessionStatus
import com.example.data.local.prefs.FocusGuardPreferences
import com.example.data.local.prefs.GuardSettings
import com.example.security.PinHasher
import com.example.system.EssentialAppsCatalog
import com.example.system.UsageStatsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

data class ManagedAppWithSession(
    val app: ManagedAppEntity,
    val session: AppSessionEntity?
)

sealed class AccessDecision {
    data object Allow : AccessDecision()
    data class AllowActive(val remainingMs: Long, val endEpochMs: Long) : AccessDecision()
    data class AllowEmergency(val remainingMs: Long, val endEpochMs: Long) : AccessDecision()
    data class SelectDuration(val appName: String) : AccessDecision()
    data class BreakRequired(
        val appName: String,
        val remainingMs: Long,
        val breakEndEpochMs: Long,
        val expiredJustNow: Boolean
    ) : AccessDecision()
}

sealed class PinVerificationResult {
    data class Success(val emergencyEndEpochMs: Long, val durationMinutes: Int) : PinVerificationResult()
    data object NoPinConfigured : PinVerificationResult()
    data class InvalidPin(val attemptsUsed: Int) : PinVerificationResult()
    data class LockedOut(val remainingSeconds: Long) : PinVerificationResult()
}

class FocusGuardRepository(
    private val context: Context,
    private val managedAppDao: ManagedAppDao,
    private val appSessionDao: AppSessionDao,
    private val emergencyAccessLogDao: EmergencyAccessLogDao,
    val preferences: FocusGuardPreferences
) {
    val managedAppsWithSessionsFlow: Flow<List<ManagedAppWithSession>> =
        combine(managedAppDao.observeAll(), appSessionDao.observeAll()) { apps, sessions ->
            val sessionMap = sessions.associateBy { it.packageName }
            apps.map { app -> ManagedAppWithSession(app = app, session = sessionMap[app.packageName]) }
        }

    val activeAndBreakSessionsFlow: Flow<List<AppSessionEntity>> = appSessionDao.observeAll()
    val emergencyLogsFlow: Flow<List<EmergencyAccessLogEntity>> = emergencyAccessLogDao.observeAll()
    val settingsFlow: Flow<GuardSettings> = preferences.settingsFlow

    fun observeSession(packageName: String): Flow<AppSessionEntity?> =
        appSessionDao.observeByPackage(packageName)

    suspend fun syncInstalledApps() = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val existingMap = managedAppDao.getAllOnce().associateBy { it.packageName }
        val usageMap = UsageStatsHelper.getTodayUsageMinutesByPackage(context)
        val now = System.currentTimeMillis()

        val synced = resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg
                val existing = existingMap[pkg]
                val hardProtected = EssentialAppsCatalog.isHardProtected(context, pkg)
                val suggestedEssential = EssentialAppsCatalog.isSuggestedEssential(pkg)
                ManagedAppEntity(
                    packageName = pkg,
                    appName = label,
                    isRestricted = if (hardProtected || (existing?.isExcluded == true)) false else (existing?.isRestricted ?: false),
                    isExcluded = hardProtected || (existing?.isExcluded ?: suggestedEssential),
                    isSystemEssential = hardProtected,
                    lastUsedMinutesToday = usageMap[pkg] ?: existing?.lastUsedMinutesToday ?: 0,
                    updatedAtEpochMs = now
                )
            }
            .distinctBy { it.packageName }

        if (synced.isNotEmpty()) {
            managedAppDao.upsertAll(synced)
        }
    }

    suspend fun refreshUsageStats() = withContext(Dispatchers.IO) {
        val usageMap = UsageStatsHelper.getTodayUsageMinutesByPackage(context)
        if (usageMap.isEmpty()) return@withContext
        val existing = managedAppDao.getAllOnce()
        val updated = existing.mapNotNull { entity ->
            val minutes = usageMap[entity.packageName]
            if (minutes != null && minutes != entity.lastUsedMinutesToday) {
                entity.copy(lastUsedMinutesToday = minutes, updatedAtEpochMs = System.currentTimeMillis())
            } else {
                null
            }
        }
        if (updated.isNotEmpty()) {
            managedAppDao.upsertAll(updated)
        }
    }

    suspend fun setAppRestricted(packageName: String, restricted: Boolean) {
        if (EssentialAppsCatalog.isHardProtected(context, packageName)) return
        managedAppDao.setRestricted(packageName, restricted)
        if (!restricted) {
            appSessionDao.deleteByPackage(packageName)
        }
    }

    suspend fun setAppExcluded(packageName: String, excluded: Boolean) {
        if (EssentialAppsCatalog.isHardProtected(context, packageName) && !excluded) return
        managedAppDao.setExcluded(packageName, excluded)
        if (excluded) {
            appSessionDao.deleteByPackage(packageName)
        }
    }

    suspend fun evaluateAppAccess(packageName: String, now: Long = System.currentTimeMillis()): AccessDecision {
        if (EssentialAppsCatalog.isHardProtected(context, packageName)) {
            return AccessDecision.Allow
        }
        val settings = preferences.getSettingsOnce()
        if (!settings.isProtectionEnabled) {
            return AccessDecision.Allow
        }

        val app = managedAppDao.getByPackage(packageName) ?: return AccessDecision.Allow
        if (!app.isRestricted || app.isExcluded || app.isSystemEssential) {
            return AccessDecision.Allow
        }

        val session = appSessionDao.getByPackage(packageName)
            ?: return AccessDecision.SelectDuration(app.appName)

        return when (session.status) {
            SessionStatus.IDLE -> AccessDecision.SelectDuration(app.appName)

            SessionStatus.ACTIVE -> {
                if (now < session.sessionEndEpochMs) {
                    AccessDecision.AllowActive(
                        remainingMs = session.sessionEndEpochMs - now,
                        endEpochMs = session.sessionEndEpochMs
                    )
                } else {
                    val breakEnd = now + settings.defaultBreakMinutes * 60_000L
                    appSessionDao.upsert(
                        session.copy(
                            status = SessionStatus.ON_BREAK,
                            breakStartEpochMs = now,
                            breakEndEpochMs = breakEnd,
                            lastExpiredAtEpochMs = now
                        )
                    )
                    AccessDecision.BreakRequired(
                        appName = app.appName,
                        remainingMs = breakEnd - now,
                        breakEndEpochMs = breakEnd,
                        expiredJustNow = true
                    )
                }
            }

            SessionStatus.EMERGENCY -> {
                if (now < session.emergencyEndEpochMs) {
                    AccessDecision.AllowEmergency(
                        remainingMs = session.emergencyEndEpochMs - now,
                        endEpochMs = session.emergencyEndEpochMs
                    )
                } else {
                    val breakEnd = now + settings.defaultBreakMinutes * 60_000L
                    appSessionDao.upsert(
                        session.copy(
                            status = SessionStatus.ON_BREAK,
                            breakStartEpochMs = now,
                            breakEndEpochMs = breakEnd,
                            lastExpiredAtEpochMs = now
                        )
                    )
                    AccessDecision.BreakRequired(
                        appName = app.appName,
                        remainingMs = breakEnd - now,
                        breakEndEpochMs = breakEnd,
                        expiredJustNow = true
                    )
                }
            }

            SessionStatus.ON_BREAK -> {
                if (now < session.breakEndEpochMs) {
                    AccessDecision.BreakRequired(
                        appName = app.appName,
                        remainingMs = session.breakEndEpochMs - now,
                        breakEndEpochMs = session.breakEndEpochMs,
                        expiredJustNow = false
                    )
                } else {
                    appSessionDao.upsert(
                        session.copy(
                            status = SessionStatus.IDLE,
                            breakStartEpochMs = 0L,
                            breakEndEpochMs = 0L
                        )
                    )
                    AccessDecision.SelectDuration(app.appName)
                }
            }
        }
    }

    suspend fun startTimedSession(
        packageName: String,
        appName: String,
        durationMinutes: Int,
        now: Long = System.currentTimeMillis()
    ): AppSessionEntity {
        val safeMinutes = durationMinutes.coerceIn(1, 240)
        val sessionEnd = now + safeMinutes * 60_000L
        val session = AppSessionEntity(
            packageName = packageName,
            appName = appName,
            status = SessionStatus.ACTIVE,
            sessionStartEpochMs = now,
            sessionEndEpochMs = sessionEnd,
            grantedMinutes = safeMinutes,
            breakStartEpochMs = 0L,
            breakEndEpochMs = 0L,
            emergencyStartEpochMs = 0L,
            emergencyEndEpochMs = 0L
        )
        appSessionDao.upsert(session)
        return session
    }

    suspend fun expireSessionToBreak(
        packageName: String,
        now: Long = System.currentTimeMillis()
    ): AppSessionEntity? {
        val app = managedAppDao.getByPackage(packageName) ?: return null
        val settings = preferences.getSettingsOnce()
        val existing = appSessionDao.getByPackage(packageName)
        val breakEnd = now + settings.defaultBreakMinutes * 60_000L
        val updated = (existing ?: AppSessionEntity(packageName = packageName, appName = app.appName)).copy(
            status = SessionStatus.ON_BREAK,
            breakStartEpochMs = now,
            breakEndEpochMs = breakEnd,
            lastExpiredAtEpochMs = now
        )
        appSessionDao.upsert(updated)
        return updated
    }

    suspend fun reconcileExpiredSessions(now: Long = System.currentTimeMillis()): List<AppSessionEntity> {
        val settings = preferences.getSettingsOnce()
        val allSessions = appSessionDao.getAllOnce()
        val newlyExpired = mutableListOf<AppSessionEntity>()
        for (session in allSessions) {
            when (session.status) {
                SessionStatus.ACTIVE -> if (now >= session.sessionEndEpochMs) {
                    val breakEnd = now + settings.defaultBreakMinutes * 60_000L
                    val updated = session.copy(
                        status = SessionStatus.ON_BREAK,
                        breakStartEpochMs = now,
                        breakEndEpochMs = breakEnd,
                        lastExpiredAtEpochMs = now
                    )
                    appSessionDao.upsert(updated)
                    newlyExpired.add(updated)
                }

                SessionStatus.EMERGENCY -> if (now >= session.emergencyEndEpochMs) {
                    val breakEnd = now + settings.defaultBreakMinutes * 60_000L
                    val updated = session.copy(
                        status = SessionStatus.ON_BREAK,
                        breakStartEpochMs = now,
                        breakEndEpochMs = breakEnd,
                        lastExpiredAtEpochMs = now
                    )
                    appSessionDao.upsert(updated)
                    newlyExpired.add(updated)
                }

                SessionStatus.ON_BREAK -> if (now >= session.breakEndEpochMs) {
                    appSessionDao.upsert(
                        session.copy(
                            status = SessionStatus.IDLE,
                            breakStartEpochMs = 0L,
                            breakEndEpochMs = 0L
                        )
                    )
                }

                SessionStatus.IDLE -> Unit
            }
        }
        return newlyExpired
    }

    suspend fun getActiveOrEmergencySessions(): List<AppSessionEntity> {
        return appSessionDao.getAllOnce().filter {
            it.status == SessionStatus.ACTIVE || it.status == SessionStatus.EMERGENCY || it.status == SessionStatus.ON_BREAK
        }
    }

    suspend fun setAdminPin(newPin: String): Boolean {
        if (!PinHasher.isValidPinFormat(newPin)) return false
        val hash = PinHasher.hashPin(newPin)
        preferences.saveAdminPinHash(hash)
        return true
    }

    suspend fun updateAdminPin(currentPin: String, newPin: String): Boolean {
        val storedHash = preferences.getAdminPinHash()
        if (storedHash != null && !PinHasher.verifyPin(currentPin, storedHash)) {
            return false
        }
        return setAdminPin(newPin)
    }

    suspend fun verifyPinAndGrantEmergencyAccess(
        packageName: String,
        appName: String,
        pin: String,
        reason: String,
        now: Long = System.currentTimeMillis()
    ): PinVerificationResult {
        val settings = preferences.getSettingsOnce()
        if (!settings.hasAdminPin) {
            return PinVerificationResult.NoPinConfigured
        }
        if (now < settings.pinLockoutUntilEpochMs) {
            val remainingSec = ((settings.pinLockoutUntilEpochMs - now) / 1000L).coerceAtLeast(1L)
            return PinVerificationResult.LockedOut(remainingSec)
        }

        val storedHash = preferences.getAdminPinHash()
        val isMatch = PinHasher.verifyPin(pin, storedHash)
        val emergencyMinutes = settings.emergencyDurationMinutes

        if (!isMatch) {
            val attempts = preferences.recordFailedPinAttempt()
            emergencyAccessLogDao.insert(
                EmergencyAccessLogEntity(
                    packageName = packageName,
                    appName = appName,
                    timestampEpochMs = now,
                    durationMinutes = 0,
                    reason = reason.ifBlank { "Incorrect PIN attempt" },
                    granted = false
                )
            )
            return PinVerificationResult.InvalidPin(attempts)
        }

        preferences.resetPinAttempts()
        val emergencyEnd = now + emergencyMinutes * 60_000L
        val existing = appSessionDao.getByPackage(packageName)
        appSessionDao.upsert(
            (existing ?: AppSessionEntity(packageName = packageName, appName = appName)).copy(
                status = SessionStatus.EMERGENCY,
                emergencyStartEpochMs = now,
                emergencyEndEpochMs = emergencyEnd
            )
        )
        emergencyAccessLogDao.insert(
            EmergencyAccessLogEntity(
                packageName = packageName,
                appName = appName,
                timestampEpochMs = now,
                durationMinutes = emergencyMinutes,
                reason = reason.ifBlank { "Emergency access granted" },
                granted = true
            )
        )
        return PinVerificationResult.Success(emergencyEnd, emergencyMinutes)
    }

    suspend fun clearEmergencyLogs() {
        emergencyAccessLogDao.clearAll()
    }
}
