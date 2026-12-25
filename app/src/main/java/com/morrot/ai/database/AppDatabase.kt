package com.morrot.ai.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VehicleProfileEntity::class,
        DtcHistoryEntity::class,
        MaintenanceItemEntity::class,
        TripSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vehicleDao(): VehicleDao
    abstract fun dtcHistoryDao(): DtcHistoryDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun tripSessionDao(): TripSessionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "morrot_ai.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
