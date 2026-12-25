package com.morrot.ai.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicle_profiles ORDER BY isActive DESC, id DESC")
    fun observeAll(): Flow<List<VehicleProfileEntity>>

    @Query("SELECT * FROM vehicle_profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveVehicle(): VehicleProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vehicle: VehicleProfileEntity): Long

    @Update
    suspend fun update(vehicle: VehicleProfileEntity)

    @Query("UPDATE vehicle_profiles SET isActive = 0")
    suspend fun clearAllActive()

    @Query("UPDATE vehicle_profiles SET isActive = 1 WHERE id = :id")
    suspend fun setActive(id: Long)

    @Delete
    suspend fun delete(vehicle: VehicleProfileEntity)
}

@Dao
interface DtcHistoryDao {
    @Query("SELECT * FROM dtc_history WHERE vehicleId = :vehicleId ORDER BY lastSeenMs DESC")
    fun observeForVehicle(vehicleId: Long): Flow<List<DtcHistoryEntity>>

    @Query("SELECT * FROM dtc_history WHERE vehicleId = :vehicleId AND code = :code AND clearedAtMs IS NULL LIMIT 1")
    suspend fun findActiveCode(vehicleId: Long, code: String): DtcHistoryEntity?

    @Insert
    suspend fun insert(item: DtcHistoryEntity): Long

    @Update
    suspend fun update(item: DtcHistoryEntity)

    @Query("UPDATE dtc_history SET clearedAtMs = :clearedAtMs WHERE vehicleId = :vehicleId AND clearedAtMs IS NULL")
    suspend fun markAllCleared(vehicleId: Long, clearedAtMs: Long)
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_items WHERE vehicleId = :vehicleId ORDER BY lastServiceDateMs DESC")
    fun observeForVehicle(vehicleId: Long): Flow<List<MaintenanceItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MaintenanceItemEntity): Long

    @Delete
    suspend fun delete(item: MaintenanceItemEntity)
}

@Dao
interface TripSessionDao {
    @Query("SELECT * FROM trip_sessions ORDER BY startedAtMs DESC")
    fun observeAll(): Flow<List<TripSessionEntity>>

    @Insert
    suspend fun insert(session: TripSessionEntity): Long
}
