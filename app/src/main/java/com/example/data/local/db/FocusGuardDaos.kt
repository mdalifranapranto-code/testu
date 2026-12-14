package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ManagedAppDao {
    @Query("SELECT * FROM managed_apps ORDER BY isRestricted DESC, appName ASC")
    fun observeAll(): Flow<List<ManagedAppEntity>>

    @Query("SELECT * FROM managed_apps")
    suspend fun getAllOnce(): List<ManagedAppEntity>

    @Query("SELECT * FROM managed_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): ManagedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(apps: List<ManagedAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ManagedAppEntity)

    @Query("UPDATE managed_apps SET isRestricted = :restricted, updatedAtEpochMs = :now WHERE packageName = :packageName AND isExcluded = 0 AND isSystemEssential = 0")
    suspend fun setRestricted(packageName: String, restricted: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE managed_apps SET isExcluded = :excluded, isRestricted = CASE WHEN :excluded = 1 THEN 0 ELSE isRestricted END, updatedAtEpochMs = :now WHERE packageName = :packageName")
    suspend fun setExcluded(packageName: String, excluded: Boolean, now: Long = System.currentTimeMillis())
}

@Dao
interface AppSessionDao {
    @Query("SELECT * FROM app_sessions")
    fun observeAll(): Flow<List<AppSessionEntity>>

    @Query("SELECT * FROM app_sessions")
    suspend fun getAllOnce(): List<AppSessionEntity>

    @Query("SELECT * FROM app_sessions WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): AppSessionEntity?

    @Query("SELECT * FROM app_sessions WHERE packageName = :packageName LIMIT 1")
    fun observeByPackage(packageName: String): Flow<AppSessionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: AppSessionEntity)

    @Query("DELETE FROM app_sessions WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}

@Dao
interface EmergencyAccessLogDao {
    @Query("SELECT * FROM emergency_access_logs ORDER BY timestampEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<EmergencyAccessLogEntity>>

    @Insert
    suspend fun insert(log: EmergencyAccessLogEntity)

    @Query("DELETE FROM emergency_access_logs")
    suspend fun clearAll()
}
