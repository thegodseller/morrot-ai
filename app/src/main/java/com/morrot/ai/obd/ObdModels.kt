package com.morrot.ai.obd

enum class DataQuality {
    VALID,
    UNSUPPORTED,
    UNAVAILABLE,
    STALE,
    INVALID
}

enum class PollingPriority {
    HIGH,
    NORMAL,
    LOW
}

enum class UnitSystem {
    METRIC,
    IMPERIAL
}

data class SensorReading(
    val pid: Int,
    val nameTh: String,
    val nameEn: String,
    val value: Double?,
    val unit: String,
    val quality: DataQuality,
    val timestampMs: Long = System.currentTimeMillis(),
    val ecuId: String? = null,
    val min: Double? = null,
    val max: Double? = null,
    val avg: Double? = null
)

enum class DtcCategory(val modeCommand: String, val responseSid: Int, val labelTh: String, val labelEn: String) {
    STORED("03", 0x43, "โค้ดค้าง (Stored)", "Stored"),
    PENDING("07", 0x47, "รอดำเนินการ (Pending)", "Pending"),
    PERMANENT("0A", 0x4A, "ถาวร (Permanent)", "Permanent")
}

data class DiagnosticTroubleCode(
    val code: String,
    val category: DtcCategory,
    val isGeneric: Boolean,
    val ecuId: String? = null,
    val detectedAtMs: Long = System.currentTimeMillis()
)

data class FreezeFrameSnapshot(
    val dtcCode: String?,
    val readings: Map<Int, SensorReading>,
    val capturedAtMs: Long = System.currentTimeMillis()
)
