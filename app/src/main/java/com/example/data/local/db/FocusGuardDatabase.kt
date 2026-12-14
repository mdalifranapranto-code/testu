package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ManagedAppEntity::class,
        AppSessionEntity::class,
        EmergencyAccessLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(FocusGuardConverters::class)
abstract class FocusGuardDatabase : RoomDatabase() {
    abstract fun managedAppDao(): ManagedAppDao
    abstract fun appSessionDao(): AppSessionDao
    abstract fun emergencyAccessLogDao(): EmergencyAccessLogDao

    companion object {
        @Volatile
        private var INSTANCE: FocusGuardDatabase? = null

        fun getInstance(context: Context): FocusGuardDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusGuardDatabase::class.java,
                    "focusguard.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
