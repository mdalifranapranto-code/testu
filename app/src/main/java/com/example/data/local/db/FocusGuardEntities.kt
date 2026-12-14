package com.example.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class SessionStatus {
    IDLE,
    ACTIVE,
    ON_BREAK,
    EMERGENCY
}

@Entity(tableName = "managed_apps")
data class ManagedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isRestricted: Boolean = false,
    val isExcluded: Boolean = false,
    val isSystemEssential: Boolean = false,
    val lastUsedMinutesToday: Int = 0,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_sessions")
data class AppSessionEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val status: SessionStatus = SessionStatus.IDLE,
    val sessionStartEpochMs: Long = 0L,
    val sessionEndEpochMs: Long = 0L,
    val grantedMinutes: Int = 0,
    val breakStartEpochMs: Long = 0L,
    val breakEndEpochMs: Long = 0L,
    val emergencyStartEpochMs: Long = 0L,
    val emergencyEndEpochMs: Long = 0L,
    val lastExpiredAtEpochMs: Long = 0L
)

@Entity(tableName = "emergency_access_logs")
data class EmergencyAccessLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val timestampEpochMs: Long,
    val durationMinutes: Int,
    val reason: String,
    val granted: Boolean
)

class FocusGuardConverters {
    @TypeConverter
    fun fromSessionStatus(value: SessionStatus): String = value.name

    @TypeConverter
    fun toSessionStatus(value: String): SessionStatus =
        runCatching { SessionStatus.valueOf(value) }.getOrDefault(SessionStatus.IDLE)
}
