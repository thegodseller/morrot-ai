package com.morrot.ai.connection

import kotlinx.coroutines.delay
import kotlin.math.sin

enum class DemoScenario(val labelTh: String, val labelEn: String) {
    NORMAL_WARM("เครื่องยนต์อุ่นปกติ", "Normal Warm Engine"),
    COLD_START("สตาร์ทเครื่องเย็น", "Cold Start"),
    LOW_VOLTAGE("แรงดันไฟต่ำ / ชาร์จผิดปกติ", "Low Voltage"),
    HIGH_COOLANT_TEMP("ความร้อนน้ำหล่อเย็นสูง", "High Coolant Temp"),
    LEAN_MIXTURE("ส่วนผสมบาง (Lean Mixture)", "Lean Mixture"),
    STORED_DTC("พบโค้ดปัญหาค้าง (Stored DTC)", "Stored DTC"),
    PENDING_DTC("พบโค้ดรอดำเนินการ (Pending DTC)", "Pending DTC"),
    UNSUPPORTED_PID("PID ที่รถไม่รองรับ", "Unsupported PID"),
    ADAPTER_DISCONNECT("จำลองสายหลุดกะทันหัน", "Adapter Disconnect"),
    MALFORMED_ECU_RESPONSE("ข้อมูล ECU ผิดรูปแบบ", "Malformed ECU Response")
}

class DemoTransport(
    initialScenario: DemoScenario = DemoScenario.NORMAL_WARM,
    private val simulatedLatencyMs: Long = 35L
) : ObdTransport {

    override val transportType: TransportType = TransportType.DEMO
    override val deviceName: String = "MorRot Demo ELM327 v2.3"

    @Volatile
    override var isConnected: Boolean = false
        private set

    @Volatile
    var scenario: DemoScenario = initialScenario

    private var tick = 0
    private var dtcsCleared = false

    override suspend fun connect() {
        delay(120L)
        tick = 0
        dtcsCleared = false
        isConnected = true
    }

    override suspend fun disconnect() {
        isConnected = false
    }

    override suspend fun sendAndReceive(command: String, timeoutMs: Long): String {
        if (!isConnected) throw TransportDisconnectedException("Demo adapter not connected")
        if (simulatedLatencyMs > 0) delay(simulatedLatencyMs)

        tick++
        val cmd = command.trim().uppercase().replace(" ", "")

        if (scenario == DemoScenario.ADAPTER_DISCONNECT && tick > 8) {
            isConnected = false
            throw TransportDisconnectedException("Simulated unexpected adapter disconnect")
        }

        if (scenario == DemoScenario.MALFORMED_ECU_RESPONSE && cmd.startsWith("01") && cmd != "0100" && cmd != "0120") {
            return "7E8 03 7F 01 12\r\n>"
        }

        return when {
            cmd == "ATZ" -> "ELM327 v2.3 (MorRot Demo)\r\n>"
            cmd == "ATI" -> "ELM327 v2.3\r\n>"
            cmd in listOf("ATE0", "ATL0", "ATS0", "ATH1") || cmd.startsWith("ATSP") -> "OK\r\n>"
            cmd == "ATDPN" -> "A6\r\n>"
            cmd == "ATRV" -> {
                val v = if (scenario == DemoScenario.LOW_VOLTAGE) "11.6V" else "14.1V"
                "$v\r\n>"
            }
            cmd == "0100" -> {
                // Supports PIDs: 01, 03, 04, 05, 06, 07, 0B, 0C, 0D, 0E, 0F, 10, 11, 14, 1C, 20
                "7E8 06 41 00 BE 3E B8 11\r\n>"
            }
            cmd == "0120" -> {
                if (scenario == DemoScenario.UNSUPPORTED_PID) {
                    "NO DATA\r\n>"
                } else {
                    // Supports PIDs: 21, 2F, 33, 40
                    "7E8 06 41 20 80 02 20 01\r\n>"
                }
            }
            cmd == "0140" -> {
                // Supports 42 (Control module voltage), 46 (Ambient temp), 49 (Accel pedal), 5C (Oil temp)
                "7E8 06 41 40 44 08 00 10\r\n>"
            }
            cmd == "0160" || cmd == "0180" -> "NO DATA\r\n>"
            cmd == "0101" -> {
                val mil = if (!dtcsCleared && (scenario == DemoScenario.STORED_DTC || scenario == DemoScenario.HIGH_COOLANT_TEMP || scenario == DemoScenario.LEAN_MIXTURE)) 0x81 else 0x00
                "7E8 06 41 01 ${hex2(mil)} 07 65 00\r\n>"
            }
            cmd == "0103" -> { // Fuel system status: 02 = closed loop
                val fs = if (scenario == DemoScenario.COLD_START) "01" else "02"
                "7E8 04 41 03 $fs 00\r\n>"
            }
            cmd == "0104" -> { // Engine load (%)
                val load = (30 + (sin(tick * 0.4) * 15).toInt()).coerceIn(12, 95)
                "7E8 03 41 04 ${hex2((load * 255) / 100)}\r\n>"
            }
            cmd == "0105" -> { // Coolant temp (C = A - 40)
                val tempC = when (scenario) {
                    DemoScenario.COLD_START -> (28 + tick).coerceAtMost(65)
                    DemoScenario.HIGH_COOLANT_TEMP -> 112
                    else -> 89
                }
                "7E8 03 41 05 ${hex2(tempC + 40)}\r\n>"
            }
            cmd == "0106" -> { // STFT Bank 1 (%) = (A - 128) * 100 / 128
                val stft = when (scenario) {
                    DemoScenario.LEAN_MIXTURE -> 14.0
                    DemoScenario.COLD_START -> -3.5
                    else -> 1.5
                }
                val a = ((stft * 128.0 / 100.0) + 128.0).toInt().coerceIn(0, 255)
                "7E8 03 41 06 ${hex2(a)}\r\n>"
            }
            cmd == "0107" -> { // LTFT Bank 1 (%)
                val ltft = if (scenario == DemoScenario.LEAN_MIXTURE) 18.0 else 2.3
                val a = ((ltft * 128.0 / 100.0) + 128.0).toInt().coerceIn(0, 255)
                "7E8 03 41 07 ${hex2(a)}\r\n>"
            }
            cmd == "010B" -> { // MAP (kPa)
                val map = if (scenario == DemoScenario.COLD_START) 42 else 34
                "7E8 03 41 0B ${hex2(map)}\r\n>"
            }
            cmd == "010C" -> { // RPM = (A*256 + B)/4
                val rpm = when (scenario) {
                    DemoScenario.COLD_START -> 1150
                    DemoScenario.NORMAL_WARM -> 780 + (sin(tick * 0.5) * 350).toInt().coerceAtLeast(0)
                    else -> 820 + (sin(tick * 0.3) * 180).toInt()
                }
                val raw = rpm * 4
                "7E8 04 41 0C ${hex2(raw shr 8)} ${hex2(raw and 0xFF)}\r\n>"
            }
            cmd == "010D" -> { // Speed km/h
                val speed = if (scenario == DemoScenario.NORMAL_WARM) (40 + (sin(tick * 0.25) * 25).toInt()).coerceAtLeast(0) else 0
                "7E8 03 41 0D ${hex2(speed)}\r\n>"
            }
            cmd == "010F" -> { // Intake air temp
                "7E8 03 41 0F ${hex2(36 + 40)}\r\n>"
            }
            cmd == "0110" -> { // MAF g/s = (256A + B)/100
                val mafRaw = 420 // 4.20 g/s
                "7E8 04 41 10 ${hex2(mafRaw shr 8)} ${hex2(mafRaw and 0xFF)}\r\n>"
            }
            cmd == "0111" -> { // Throttle %
                val thr = (16 + (sin(tick * 0.3) * 8).toInt()).coerceIn(5, 90)
                "7E8 03 41 11 ${hex2((thr * 255) / 100)}\r\n>"
            }
            cmd == "0114" -> { // O2 B1S1 voltage = A/200, STFT = (B-128)*100/128
                val o2a = if (tick % 2 == 0) 0x8E else 0x2A
                "7E8 04 41 14 ${hex2(o2a)} 80\r\n>"
            }
            cmd == "012F" -> { // Fuel level %
                "7E8 03 41 2F ${hex2((64 * 255) / 100)}\r\n>"
            }
            cmd == "0142" -> { // Control module voltage (mV) = 256A + B
                val mv = if (scenario == DemoScenario.LOW_VOLTAGE) 11520 else 13980
                "7E8 04 41 42 ${hex2(mv shr 8)} ${hex2(mv and 0xFF)}\r\n>"
            }
            cmd == "0146" -> { // Ambient temp
                "7E8 03 41 46 ${hex2(32 + 40)}\r\n>"
            }
            cmd == "015C" -> { // Oil temp
                "7E8 03 41 5C ${hex2(94 + 40)}\r\n>"
            }
            cmd == "03" -> { // Stored DTCs
                if (dtcsCleared) return "7E8 02 43 00\r\n>"
                when (scenario) {
                    DemoScenario.STORED_DTC -> "7E8 06 43 02 03 00 04 20\r\n>" // P0300, P0420
                    DemoScenario.HIGH_COOLANT_TEMP -> "7E8 04 43 01 02 17\r\n>" // P0217
                    DemoScenario.LEAN_MIXTURE -> "7E8 04 43 01 01 71\r\n>" // P0171
                    else -> "7E8 02 43 00\r\n>"
                }
            }
            cmd == "07" -> { // Pending DTCs
                if (dtcsCleared) return "7E8 02 47 00\r\n>"
                when (scenario) {
                    DemoScenario.PENDING_DTC -> "7E8 04 47 01 01 33\r\n>" // P0133
                    else -> "7E8 02 47 00\r\n>"
                }
            }
            cmd == "0A" -> { // Permanent DTCs
                if (scenario == DemoScenario.STORED_DTC) "7E8 04 4A 01 04 20\r\n>" else "7E8 02 4A 00\r\n>"
            }
            cmd.startsWith("02") -> { // Freeze frame
                when {
                    cmd == "020500" -> "7E8 04 42 05 00 84\r\n>" // 92C
                    cmd == "020C00" -> "7E8 05 42 0C 00 1A F8\r\n>" // 1726 RPM
                    cmd == "020D00" -> "7E8 04 42 0D 00 3C\r\n>" // 60 km/h
                    else -> "NO DATA\r\n>"
                }
            }
            cmd == "04" -> {
                dtcsCleared = true
                "7E8 01 44\r\n>"
            }
            cmd == "0902" -> { // Demo VIN: "MR0DEMO2026THAI01"
                "7E8 10 14 49 02 01 4D 52 30\r\n7E8 21 44 45 4D 4F 32 30 32\r\n7E8 22 36 54 48 41 49 30 31\r\n>"
            }
            else -> "NO DATA\r\n>"
        }
    }

    private fun hex2(v: Int): String = v.coerceIn(0, 255).toString(16).uppercase().padStart(2, '0')
}
