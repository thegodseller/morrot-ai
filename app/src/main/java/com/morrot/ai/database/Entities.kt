package com.morrot.ai.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vehicle_profiles")
data class VehicleProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nickname: String,
    val manufacturer: String,
    val model: String,
    val year: Int,
    val engineType: String,
    val fuelType: String,
    val odometerKm: Int,
    val vin: String? = null,
    val adapterAddress: String? = null,
    val isActive: Boolean = false
)

@Entity(tableName = "dtc_history")
data class DtcHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val code: String,
    val category: String,
    val isGeneric: Boolean,
    val firstSeenMs: Long,
    val lastSeenMs: Long,
    val clearedAtMs: Long? = null,
    val supportingSummary: String = ""
)

@Entity(tableName = "maintenance_items")
data class MaintenanceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val itemType: String,
    val title: String,
    val lastServiceDateMs: Long,
    val lastServiceOdometerKm: Int,
    val intervalKm: Int? = null,
    val intervalDays: Int? = null,
    val notes: String = ""
)

@Entity(tableName = "trip_sessions")
data class TripSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSec: Long,
    val avgSpeedKmh: Double?,
    val maxSpeedKmh: Double?,
    val sampleCount: Int,
    val dtcEventCount: Int,
    val exportSummaryJson: String = ""
)
