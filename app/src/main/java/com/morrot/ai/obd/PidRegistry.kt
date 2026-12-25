package com.morrot.ai.obd

data class PidDefinition(
    val pid: Int,
    val nameTh: String,
    val nameEn: String,
    val metricUnit: String,
    val priority: PollingPriority,
    val minExpected: Double,
    val maxExpected: Double,
    val decoder: (List<Int>) -> Double?
)

object UnitConverter {
    fun convert(value: Double, metricUnit: String, unitSystem: UnitSystem): Pair<Double, String> {
        if (unitSystem == UnitSystem.METRIC) return value to metricUnit
        return when (metricUnit) {
            "°C" -> (value * 9.0 / 5.0 + 32.0) to "°F"
            "km/h" -> (value * 0.621371) to "mph"
            "kPa" -> (value * 0.145038) to "psi"
            "km" -> (value * 0.621371) to "mi"
            "L/h" -> (value * 0.264172) to "gal/h"
            else -> value to metricUnit
        }
    }
}

object PidRegistry {

    val definitions: Map<Int, PidDefinition> = listOf(
        PidDefinition(0x04, "ภาระเครื่องยนต์", "Engine Load", "%", PollingPriority.HIGH, 0.0, 100.0) { b ->
            b.getOrNull(0)?.let { it * 100.0 / 255.0 }
        },
        PidDefinition(0x05, "อุณหภูมิน้ำหล่อเย็น", "Coolant Temp", "°C", PollingPriority.NORMAL, -40.0, 215.0) { b ->
            b.getOrNull(0)?.let { it - 40.0 }
        },
        PidDefinition(0x06, "ชดเชยน้ำมันระยะสั้น B1", "STFT Bank 1", "%", PollingPriority.NORMAL, -100.0, 99.2) { b ->
            b.getOrNull(0)?.let { (it - 128) * 100.0 / 128.0 }
        },
        PidDefinition(0x07, "ชดเชยน้ำมันระยะยาว B1", "LTFT Bank 1", "%", PollingPriority.NORMAL, -100.0, 99.2) { b ->
            b.getOrNull(0)?.let { (it - 128) * 100.0 / 128.0 }
        },
        PidDefinition(0x08, "ชดเชยน้ำมันระยะสั้น B2", "STFT Bank 2", "%", PollingPriority.NORMAL, -100.0, 99.2) { b ->
            b.getOrNull(0)?.let { (it - 128) * 100.0 / 128.0 }
        },
        PidDefinition(0x09, "ชดเชยน้ำมันระยะยาว B2", "LTFT Bank 2", "%", PollingPriority.NORMAL, -100.0, 99.2) { b ->
            b.getOrNull(0)?.let { (it - 128) * 100.0 / 128.0 }
        },
        PidDefinition(0x0A, "แรงดันน้ำมันเชื้อเพลิง", "Fuel Pressure", "kPa", PollingPriority.NORMAL, 0.0, 765.0) { b ->
            b.getOrNull(0)?.let { it * 3.0 }
        },
        PidDefinition(0x0B, "แรงดันท่อร่วมไอดี (MAP)", "Intake MAP", "kPa", PollingPriority.NORMAL, 0.0, 255.0) { b ->
            b.getOrNull(0)?.toDouble()
        },
        PidDefinition(0x0C, "รอบเครื่องยนต์ (RPM)", "Engine RPM", "rpm", PollingPriority.HIGH, 0.0, 16383.75) { b ->
            if (b.size >= 2) ((b[0] * 256) + b[1]) / 4.0 else null
        },
        PidDefinition(0x0D, "ความเร็วรถ", "Vehicle Speed", "km/h", PollingPriority.HIGH, 0.0, 255.0) { b ->
            b.getOrNull(0)?.toDouble()
        },
        PidDefinition(0x0E, "องศาจุดระเบิดล่วงหน้า", "Timing Advance", "°", PollingPriority.LOW, -64.0, 63.5) { b ->
            b.getOrNull(0)?.let { it / 2.0 - 64.0 }
        },
        PidDefinition(0x0F, "อุณหภูมิอากาศไอดี (IAT)", "Intake Air Temp", "°C", PollingPriority.NORMAL, -40.0, 215.0) { b ->
            b.getOrNull(0)?.let { it - 40.0 }
        },
        PidDefinition(0x10, "อัตราไหลอากาศ (MAF)", "MAF Air Flow", "g/s", PollingPriority.NORMAL, 0.0, 655.35) { b ->
            if (b.size >= 2) ((b[0] * 256) + b[1]) / 100.0 else null
        },
        PidDefinition(0x11, "ตำแหน่งลิ้นปีกผีเสื้อ", "Throttle Position", "%", PollingPriority.HIGH, 0.0, 100.0) { b ->
            b.getOrNull(0)?.let { it * 100.0 / 255.0 }
        },
        PidDefinition(0x14, "แรงดัน O2 เซนเซอร์ B1S1", "O2 Sensor B1S1", "V", PollingPriority.NORMAL, 0.0, 1.275) { b ->
            b.getOrNull(0)?.let { it / 200.0 }
        },
        PidDefinition(0x15, "แรงดัน O2 เซนเซอร์ B1S2", "O2 Sensor B1S2", "V", PollingPriority.LOW, 0.0, 1.275) { b ->
            b.getOrNull(0)?.let { it / 200.0 }
        },
        PidDefinition(0x1F, "เวลาทำงานเครื่องยนต์", "Engine Run Time", "s", PollingPriority.LOW, 0.0, 65535.0) { b ->
            if (b.size >= 2) ((b[0] * 256) + b[1]).toDouble() else null
        },
        PidDefinition(0x21, "ระยะทางไฟ MIL ติด", "Distance w/ MIL", "km", PollingPriority.LOW, 0.0, 65535.0) { b ->
            if (b.size >= 2) ((b[0] * 256) + b[1]).toDouble() else null
        },
        PidDefinition(0x23, "แรงดันรางหัวฉีด", "Fuel Rail Pressure", "kPa", PollingPriority.NORMAL, 0.0, 655350.0) { b ->
            if (b.size >= 2) ((b[0] * 256) + b[1]) * 10.0 else null
        },
        PidDefinition(0x2F, "ระดับน้ำมันเชื้อเพลิง", "Fuel Tank Level", "%", PollingPriority.LOW, 0.0, 100.0) { b ->
            b.getOrNull(0)?.let { it * 100.0 / 255.0 }
        },
        PidDefinition(0x33, "ความดันบรรยากาศ", "Barometric Pressure", "kPa", PollingPriority.LOW, 0.0, 255.0) { b ->
            b.getOrNull(0)?.toDouble()
        },
        PidDefinition(0x42, "แรงดันไฟกล่อง ECU", "Control Module Voltage", "V", PollingPriority.LOW, 0.0, 65.535) { b ->
            if (b.size >= 2) ((b[0] * 256) + b[1]) / 1000.0 else null
        },
        PidDefinition(0x44, "อัตราส่วนอากาศ-น้ำมัน (Lambda)", "Commanded Equiv Ratio", "λ", PollingPriority.LOW, 0.0, 2.0) { b ->
            if (b.size >= 2) (2.0 / 65536.0) * ((b[0] * 256) + b[1]) else null
        },
        PidDefinition(0x46, "อุณหภูมิภายนอกรถ", "Ambient Air Temp", "°C", PollingPriority.LOW, -40.0, 215.0) { b ->
            b.getOrNull(0)?.let { it - 40.0 }
        },
        PidDefinition(0x49, "ตำแหน่งคันเร่ง D", "Accelerator Pedal D", "%", PollingPriority.HIGH, 0.0, 100.0) { b ->
            b.getOrNull(0)?.let { it * 100.0 / 255.0 }
        },
        PidDefinition(0x5C, "อุณหภูมิน้ำมันเครื่อง", "Engine Oil Temp", "°C", PollingPriority.LOW, -40.0, 210.0) { b ->
            b.getOrNull(0)?.let { it - 40.0 }
        },
        PidDefinition(0x5E, "อัตราสิ้นเปลืองน้ำมัน", "Engine Fuel Rate", "L/h", PollingPriority.LOW, 0.0, 3276.75) { b ->
            if (b.size >= 2) ((b[0] * 256) + b[1]) / 20.0 else null
        }
    ).associateBy { it.pid }

    fun get(pid: Int): PidDefinition? = definitions[pid]
}
