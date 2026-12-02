package com.universalremote.global.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BrandEntity::class,
        DeviceProfileEntity::class,
        KeyCodeEntity::class,
        SavedRemoteEntity::class,
        ConnectionHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class UniversalRemoteDatabase : RoomDatabase() {
    abstract fun brandDao(): BrandDao
    abstract fun deviceProfileDao(): DeviceProfileDao
    abstract fun savedRemoteDao(): SavedRemoteDao

    companion object {
        const val DB_NAME = "universal_remote_global.db"

        fun create(context: Context): UniversalRemoteDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                UniversalRemoteDatabase::class.java,
                DB_NAME
            ).build()
        }
    }
}
