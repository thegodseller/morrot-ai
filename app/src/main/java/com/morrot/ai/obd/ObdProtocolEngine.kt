package com.morrot.ai.obd

import com.morrot.ai.connection.Elm327ConnectionManager
import com.morrot.ai.connection.Elm327ResponseParser
import com.morrot.ai.connection.ElmResponse

sealed interface ClearDtcResult {
    data object Success : ClearDtcResult
    data class Blocked(val reasonTh: String, val reasonEn: String) : ClearDtcResult
    data class Failed(val reasonTh: String, val reasonEn: String) : ClearDtcResult
}

class ObdProtocolEngine(
    private val connectionManager: Elm327ConnectionManager
) {
    private val supportedPids = linkedSetOf<Int>()

    fun getSupportedPids(): Set<Int> = supportedPids.toSet()

    suspend fun discoverSupportedPids(): Set<Int> {
        supportedPids.clear()
        val blocks = listOf(0x00, 0x20, 0x40, 0x60, 0x80, 0xA0, 0xC0)
        for (base in blocks) {
            val cmd = "01" + base.toString(16).uppercase().padStart(2, '0')
            when (val resp = connectionManager.executeCommand(cmd)) {
                is ElmResponse.Success -> {
                    val dataBytes = extractMode01Payload(resp.lines, base)
                    if (dataBytes.size >= 4) {
                        val decoded = SupportedPidBitmap.decode(base, dataBytes)
                        supportedPids.addAll(decoded)
                        if (!SupportedPidBitmap.hasNextBlock(base, decoded)) {
                            break
                        }
                    } else {
                        break
                    }
                }
                else -> break
            }
        }
        return supportedPids.toSet()
    }

    suspend fun readPid(pid: Int): SensorReading {
        val def = PidRegistry.get(pid)
        val nameTh = def?.nameTh ?: "PID 0x${pid.toString(16).uppercase()}"
        val nameEn = def?.nameEn ?: "PID 0x${pid.toString(16).uppercase()}"
        val unit = def?.metricUnit ?: ""

        if (supportedPids.isNotEmpty() && pid !in supportedPids) {
            return SensorReading(
                pid = pid,
                nameTh = nameTh,
                nameEn = nameEn,
                value = null,
                unit = unit,
                quality = DataQuality.UNSUPPORTED
            )
        }

        val cmd = "01" + pid.toString(16).uppercase().padStart(2, '0')
        return when (val resp = connectionManager.executeCommand(cmd)) {
            is ElmResponse.Success -> {
                val payload = extractMode01Payload(resp.lines, pid)
                val decoded = def?.decoder?.invoke(payload)
                if (decoded == null || decoded.isNaN() || decoded.isInfinite()) {
                    SensorReading(pid, nameTh, nameEn, null, unit, DataQuality.INVALID)
                } else {
                    SensorReading(pid, nameTh, nameEn, decoded, unit, DataQuality.VALID)
                }
            }
            is ElmResponse.NoData, is ElmResponse.NegativeEcuResponse -> {
                SensorReading(pid, nameTh, nameEn, null, unit, DataQuality.UNAVAILABLE)
            }
            else -> {
                SensorReading(pid, nameTh, nameEn, null, unit, DataQuality.INVALID)
            }
        }
    }

    suspend fun readDtcs(category: DtcCategory): List<DiagnosticTroubleCode> {
        return when (val resp = connectionManager.executeCommand(category.modeCommand)) {
            is ElmResponse.Success -> DtcDecoder.decodeLines(resp.lines, category)
            else -> emptyList()
        }
    }

    suspend fun readAllDtcs(): List<DiagnosticTroubleCode> {
        val all = mutableListOf<DiagnosticTroubleCode>()
        all += readDtcs(DtcCategory.STORED)
        all += readDtcs(DtcCategory.PENDING)
        all += readDtcs(DtcCategory.PERMANENT)
        return all
    }

    suspend fun readFreezeFrame(dtcCode: String? = null): FreezeFrameSnapshot {
        val freezePids = listOf(0x04, 0x05, 0x0B, 0x0C, 0x0D)
        val readings = linkedMapOf<Int, SensorReading>()
        for (pid in freezePids) {
            val cmd = "02" + pid.toString(16).uppercase().padStart(2, '0') + "00"
            val def = PidRegistry.get(pid) ?: continue
            when (val resp = connectionManager.executeCommand(cmd)) {
                is ElmResponse.Success -> {
                    val bytes = extractMode02Payload(resp.lines, pid)
                    val value = def.decoder(bytes)
                    if (value != null) {
                        readings[pid] = SensorReading(
                            pid = pid,
                            nameTh = def.nameTh,
                            nameEn = def.nameEn,
                            value = value,
                            unit = def.metricUnit,
                            quality = DataQuality.VALID
                        )
                    }
                }
                else -> Unit
            }
        }
        return FreezeFrameSnapshot(dtcCode = dtcCode, readings = readings)
    }

    suspend fun readVin(): String? {
        val resp = connectionManager.executeCommand("0902")
        if (resp !is ElmResponse.Success) return null
        val allBytes = mutableListOf<Int>()
        for (line in resp.lines) {
            val tokens = Elm327ResponseParser.normalizeHexTokens(line)
            val bytes = tokens.mapNotNull { it.toIntOrNull(16) }
            // Skip ISO-TP frame/header metadata and 49 02 01 prefix
            val idx49 = bytes.indexOf(0x49)
            if (idx49 >= 0 && idx49 + 2 < bytes.size && bytes[idx49 + 1] == 0x02) {
                allBytes.addAll(bytes.drop(idx49 + 3))
            } else if (bytes.isNotEmpty() && (bytes[0] and 0xF0) == 0x20) {
                allBytes.addAll(bytes.drop(1))
            }
        }
        val vin = allBytes
            .filter { it in 0x20..0x7E }
            .map { it.toChar() }
            .joinToString("")
            .trim()
        return vin.takeIf { it.length >= 11 }
    }

    suspend fun clearDtcsGuarded(
        vehicleSpeedKmh: Double?,
        explicitUserConfirmed: Boolean
    ): ClearDtcResult {
        if (!explicitUserConfirmed) {
            return ClearDtcResult.Blocked(
                reasonTh = "ต้องได้รับการยืนยันจากผู้ใช้ก่อนล้างโค้ดปัญหา",
                reasonEn = "Explicit user confirmation required before clearing DTCs"
            )
        }
        if (vehicleSpeedKmh != null && vehicleSpeedKmh > 1.0) {
            return ClearDtcResult.Blocked(
                reasonTh = "รถต้องจอดสนิท (0 กม./ชม.) ก่อนล้างโค้ดปัญหา",
                reasonEn = "Vehicle must be stationary (0 km/h) before clearing DTCs"
            )
        }
        return when (val resp = connectionManager.executeCommand("04", allowRetry = false)) {
            is ElmResponse.Success -> ClearDtcResult.Success
            is ElmResponse.NegativeEcuResponse -> ClearDtcResult.Failed(
                reasonTh = "กล่อง ECU ปฏิเสธการล้างโค้ด (NRC: ${resp.nrc})",
                reasonEn = "ECU rejected clear request (NRC: ${resp.nrc})"
            )
            else -> ClearDtcResult.Failed(
                reasonTh = "ไม่สามารถส่งคำสั่งล้างโค้ดไปยัง ECU ได้",
                reasonEn = "Failed to clear DTCs on ECU"
            )
        }
    }

    private fun extractMode01Payload(lines: List<String>, pid: Int): List<Int> {
        for (line in lines) {
            val tokens = Elm327ResponseParser.normalizeHexTokens(line)
            val bytes = tokens.mapNotNull { it.toIntOrNull(16) }
            val idx = bytes.indexOf(0x41)
            if (idx >= 0 && idx + 1 < bytes.size && bytes[idx + 1] == pid) {
                return bytes.drop(idx + 2)
            }
        }
        return emptyList()
    }

    private fun extractMode02Payload(lines: List<String>, pid: Int): List<Int> {
        for (line in lines) {
            val tokens = Elm327ResponseParser.normalizeHexTokens(line)
            val bytes = tokens.mapNotNull { it.toIntOrNull(16) }
            val idx = bytes.indexOf(0x42)
            if (idx >= 0 && idx + 2 < bytes.size && bytes[idx + 1] == pid) {
                return bytes.drop(idx + 3) // skip 42 <pid> <frame>
            }
        }
        return emptyList()
    }
}
