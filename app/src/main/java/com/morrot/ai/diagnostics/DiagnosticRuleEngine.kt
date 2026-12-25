package com.morrot.ai.diagnostics

import com.morrot.ai.obd.DataQuality
import com.morrot.ai.obd.SensorReading
import kotlin.math.abs

enum class DrivingContext(val labelTh: String, val labelEn: String) {
    ENGINE_OFF("ดับเครื่องยนต์ (เปิดสวิตช์)", "Engine Off (Key On)"),
    COLD_START("สตาร์ทเครื่องเย็น", "Cold Start"),
    WARM_IDLE("เดินเบาเครื่องอุ่น", "Warm Idle"),
    CRUISE("ขับขี่คงที่", "Cruise"),
    ACCELERATION("เร่งความเร็ว", "Acceleration"),
    DECELERATION("ชะลอ/ถอนคันเร่ง", "Deceleration")
}

enum class FindingStatus(val labelTh: String, val labelEn: String) {
    NORMAL("ปกติ", "Normal"),
    CAUTION("เฝ้าระวัง", "Caution"),
    WARNING("ผิดปกติ", "Warning"),
    CRITICAL("วิกฤต", "Critical"),
    INSUFFICIENT_DATA("ข้อมูลไม่เพียงพอ", "Insufficient Data")
}

data class DiagnosticThresholds(
    val minSamplesRequired: Int = 5,
    val coolantOverheatC: Double = 105.0,
    val coolantCautionC: Double = 99.0,
    val leanTrimPercent: Double = 10.0,
    val richTrimPercent: Double = -10.0,
    val lowChargingVoltageV: Double = 13.0,
    val highChargingVoltageV: Double = 15.0,
    val lowKeyOffVoltageV: Double = 12.1,
    val idleRpmSpreadThreshold: Double = 180.0
)

data class DiagnosticFinding(
    val ruleId: String,
    val titleTh: String,
    val titleEn: String,
    val status: FindingStatus,
    val confidence: Double,
    val requiredSignals: List<String>,
    val context: DrivingContext,
    val supportingEvidenceTh: List<String>,
    val supportingEvidenceEn: List<String>,
    val recommendedVerificationTh: List<String>,
    val recommendedVerificationEn: List<String>,
    val limitationsTh: String,
    val limitationsEn: String
)

/**
 * Explainable rule-based diagnostic engine (100% offline, no arbitrary health percentage).
 * Requires multiple samples (default >= 5) to avoid diagnosing from a single transient spike.
 */
class DiagnosticRuleEngine(
    private val thresholds: DiagnosticThresholds = DiagnosticThresholds()
) {

    fun inferContext(latest: Map<Int, SensorReading>): DrivingContext {
        val rpm = latest[0x0C]?.takeIf { it.quality == DataQuality.VALID }?.value
        val speed = latest[0x0D]?.takeIf { it.quality == DataQuality.VALID }?.value ?: 0.0
        val coolant = latest[0x05]?.takeIf { it.quality == DataQuality.VALID }?.value
        val throttle = latest[0x11]?.takeIf { it.quality == DataQuality.VALID }?.value ?: 0.0

        if (rpm == null || rpm < 100.0) return DrivingContext.ENGINE_OFF
        if (coolant != null && coolant < 65.0) return DrivingContext.COLD_START
        if (speed <= 2.0 && rpm < 1200.0) return DrivingContext.WARM_IDLE
        if (throttle > 45.0) return DrivingContext.ACCELERATION
        if (speed > 10.0 && throttle < 12.0) return DrivingContext.DECELERATION
        return DrivingContext.CRUISE
    }

    fun analyze(
        window: List<Map<Int, SensorReading>>,
        adapterVoltageSamples: List<Double> = emptyList()
    ): List<DiagnosticFinding> {
        if (window.size < thresholds.minSamplesRequired) {
            return listOf(
                DiagnosticFinding(
                    ruleId = "GLOBAL_SAMPLE_CHECK",
                    titleTh = "รอข้อมูลสะสมเพื่อวิเคราะห์",
                    titleEn = "Waiting for Sufficient Samples",
                    status = FindingStatus.INSUFFICIENT_DATA,
                    confidence = 0.0,
                    requiredSignals = listOf("อย่างน้อย ${thresholds.minSamplesRequired} รอบข้อมูล"),
                    context = inferContext(window.lastOrNull().orEmpty()),
                    supportingEvidenceTh = listOf("มีข้อมูลแล้ว ${window.size}/${thresholds.minSamplesRequired} รอบ (ป้องกันการวินิจฉัยผิดพลาดจากค่ากระโดดชั่วคราว)"),
                    supportingEvidenceEn = listOf("Collected ${window.size}/${thresholds.minSamplesRequired} samples"),
                    recommendedVerificationTh = listOf("เชื่อมต่อค้างไว้สักครู่เพื่อให้ระบบเก็บข้อมูลต่อเนื่อง"),
                    recommendedVerificationEn = listOf("Keep monitoring briefly to collect continuous samples"),
                    limitationsTh = "ยังไม่สามารถสรุปแนวโน้มได้จากตัวอย่างที่น้อยเกินไป",
                    limitationsEn = "Cannot conclude trends from too few samples"
                )
            )
        }

        val latest = window.last()
        val context = inferContext(latest)
        val findings = mutableListOf<DiagnosticFinding>()

        findings += evaluateCoolant(window, context)
        findings += evaluateFuelTrim(window, context)
        findings += evaluateVoltage(window, adapterVoltageSamples, context)
        findings += evaluateIdleStability(window, context)
        findings += evaluateO2Sensor(window, context)

        return findings
    }

    private fun evaluateCoolant(window: List<Map<Int, SensorReading>>, context: DrivingContext): DiagnosticFinding {
        val temps = window.mapNotNull { it[0x05]?.takeIf { r -> r.quality == DataQuality.VALID }?.value }
        if (temps.size < thresholds.minSamplesRequired) {
            return insufficientData("RULE_COOLANT", "ระบบระบายความร้อน", "Cooling System", listOf("ECT (PID 05)"), context)
        }
        val avg = temps.average()
        val max = temps.max()
        return when {
            max >= thresholds.coolantOverheatC -> DiagnosticFinding(
                ruleId = "RULE_COOLANT",
                titleTh = "อุณหภูมิน้ำหล่อเย็นสูงเกินเกณฑ์",
                titleEn = "Elevated Coolant Temperature",
                status = FindingStatus.CRITICAL,
                confidence = 0.90,
                requiredSignals = listOf("ECT (PID 05)"),
                context = context,
                supportingEvidenceTh = listOf("ค่าสูงสุด ${"%.1f".format(max)}°C (เฉลี่ย ${"%.1f".format(avg)}°C) เกินเกณฑ์ ${thresholds.coolantOverheatC}°C"),
                supportingEvidenceEn = listOf("Max ${"%.1f".format(max)}°C (avg ${"%.1f".format(avg)}°C) >= ${thresholds.coolantOverheatC}°C"),
                recommendedVerificationTh = listOf("ตรวจสอบพัดลมหม้อน้ำและระดับน้ำหล่อเย็นเมื่อเครื่องเย็น", "หากขึ้นสูงต่อเนื่องควรหยุดรถทันที"),
                recommendedVerificationEn = listOf("Check cooling fan and coolant level when cool", "Stop vehicle safely if temperature continues rising"),
                limitationsTh = "เกณฑ์พื้นฐาน ${thresholds.coolantOverheatC}°C อาจต่างกันตามสเปครถแต่ละรุ่น",
                limitationsEn = "Default ${thresholds.coolantOverheatC}°C threshold may vary by vehicle design"
            )
            max >= thresholds.coolantCautionC -> DiagnosticFinding(
                ruleId = "RULE_COOLANT",
                titleTh = "อุณหภูมิน้ำหล่อเย็นค่อนข้างสูง",
                titleEn = "Coolant Temperature Approaching High Threshold",
                status = FindingStatus.CAUTION,
                confidence = 0.72,
                requiredSignals = listOf("ECT (PID 05)"),
                context = context,
                supportingEvidenceTh = listOf("ค่าสูงสุด ${"%.1f".format(max)}°C (เกณฑ์เฝ้าระวัง ${thresholds.coolantCautionC}°C)"),
                supportingEvidenceEn = listOf("Max ${"%.1f".format(max)}°C (>= ${thresholds.coolantCautionC}°C caution)"),
                recommendedVerificationTh = listOf("สังเกตว่าพัดลมหม้อน้ำทำงานหรือไม่ขณะรถติด"),
                recommendedVerificationEn = listOf("Verify radiator fan engagement at idle"),
                limitationsTh = "บางรุ่นทำงานปกติที่ 100–103°C ภายใต้แรงดันระบบ",
                limitationsEn = "Some pressurized cooling systems operate normally around 100–103°C"
            )
            else -> DiagnosticFinding(
                ruleId = "RULE_COOLANT",
                titleTh = "ระบบระบายความร้อนปกติ",
                titleEn = "Cooling System Normal",
                status = FindingStatus.NORMAL,
                confidence = 0.85,
                requiredSignals = listOf("ECT (PID 05)"),
                context = context,
                supportingEvidenceTh = listOf("อุณหภูมิเฉลี่ย ${"%.1f".format(avg)}°C อยู่ในช่วงทำงานปกติ"),
                supportingEvidenceEn = listOf("Average coolant temperature ${"%.1f".format(avg)}°C within normal range"),
                recommendedVerificationTh = listOf("ตรวจระดับน้ำหล่อเย็นตามระยะบำรุงรักษา"),
                recommendedVerificationEn = listOf("Maintain routine coolant level checks"),
                limitationsTh = "วิเคราะห์จากค่าเซนเซอร์ ECT เพียงจุดเดียว",
                limitationsEn = "Based on single ECT sensor channel"
            )
        }
    }

    private fun evaluateFuelTrim(window: List<Map<Int, SensorReading>>, context: DrivingContext): DiagnosticFinding {
        val stft = window.mapNotNull { it[0x06]?.takeIf { r -> r.quality == DataQuality.VALID }?.value }
        val ltft = window.mapNotNull { it[0x07]?.takeIf { r -> r.quality == DataQuality.VALID }?.value }
        if (stft.size < thresholds.minSamplesRequired || ltft.size < thresholds.minSamplesRequired) {
            return insufficientData("RULE_FUEL_TRIM", "การชดเชยน้ำมัน (Fuel Trim)", "Fuel Trim Analysis", listOf("STFT B1 (06)", "LTFT B1 (07)"), context)
        }
        val avgStft = stft.average()
        val avgLtft = ltft.average()
        val combined = avgStft + avgLtft

        return when {
            combined >= thresholds.leanTrimPercent * 2 -> DiagnosticFinding(
                ruleId = "RULE_FUEL_TRIM",
                titleTh = "แนวโน้มส่วนผสมบาง (Lean Mixture)",
                titleEn = "Lean Fuel Trim Indication",
                status = FindingStatus.WARNING,
                confidence = 0.84,
                requiredSignals = listOf("STFT B1 (06)", "LTFT B1 (07)"),
                context = context,
                supportingEvidenceTh = listOf("STFT เฉลี่ย ${"%+.1f".format(avgStft)}%, LTFT เฉลี่ย ${"%+.1f".format(avgLtft)}% (รวม ${"%+.1f".format(combined)}%)"),
                supportingEvidenceEn = listOf("Avg STFT ${"%+.1f".format(avgStft)}%, Avg LTFT ${"%+.1f".format(avgLtft)}%"),
                recommendedVerificationTh = listOf("ตรวจท่อแวคคัม/ท่อไอดีรั่ว", "ตรวจสภาพเซนเซอร์ MAF และแรงดันน้ำมันเชื้อเพลิง"),
                recommendedVerificationEn = listOf("Inspect vacuum/intake leaks", "Check MAF sensor and fuel pressure"),
                limitationsTh = "ต้องเทียบค่าระหว่างเดินเบากับรอบสูงเพื่อแยกท่อรั่วออกจากปั๊มติ๊ก",
                limitationsEn = "Compare idle vs higher-RPM trims to distinguish vacuum leak from fuel delivery"
            )
            combined <= thresholds.richTrimPercent * 2 -> DiagnosticFinding(
                ruleId = "RULE_FUEL_TRIM",
                titleTh = "แนวโน้มส่วนผสมหนา (Rich Mixture)",
                titleEn = "Rich Fuel Trim Indication",
                status = FindingStatus.WARNING,
                confidence = 0.82,
                requiredSignals = listOf("STFT B1 (06)", "LTFT B1 (07)"),
                context = context,
                supportingEvidenceTh = listOf("STFT เฉลี่ย ${"%+.1f".format(avgStft)}%, LTFT เฉลี่ย ${"%+.1f".format(avgLtft)}%"),
                supportingEvidenceEn = listOf("Avg STFT ${"%+.1f".format(avgStft)}%, Avg LTFT ${"%+.1f".format(avgLtft)}%"),
                recommendedVerificationTh = listOf("ตรวจกรองอากาศอุดตันหรือหัวฉีดรั่ว"),
                recommendedVerificationEn = listOf("Inspect air filter restriction or leaking injectors"),
                limitationsTh = "ขณะเครื่องเย็น ECU อาจจ่ายน้ำมันหนาขึ้นตามปกติ",
                limitationsEn = "Cold-start enrichment can temporarily shift trims negative"
            )
            else -> DiagnosticFinding(
                ruleId = "RULE_FUEL_TRIM",
                titleTh = "การจ่ายน้ำมันสมดุลปกติ",
                titleEn = "Fuel Trim Balanced",
                status = FindingStatus.NORMAL,
                confidence = 0.86,
                requiredSignals = listOf("STFT B1 (06)", "LTFT B1 (07)"),
                context = context,
                supportingEvidenceTh = listOf("STFT ${"%+.1f".format(avgStft)}%, LTFT ${"%+.1f".format(avgLtft)}% อยู่ในเกณฑ์ ±10%"),
                supportingEvidenceEn = listOf("STFT ${"%+.1f".format(avgStft)}%, LTFT ${"%+.1f".format(avgLtft)}% within ±10%"),
                recommendedVerificationTh = listOf("ไม่พบความผิดปกติของการชดเชยน้ำมัน"),
                recommendedVerificationEn = listOf("No fuel trim abnormality observed"),
                limitationsTh = "ตรวจสอบเฉพาะแบงก์ 1 ตาม PID ที่รถรองรับ",
                limitationsEn = "Evaluated on Bank 1 based on supported PIDs"
            )
        }
    }

    private fun evaluateVoltage(
        window: List<Map<Int, SensorReading>>,
        adapterVoltages: List<Double>,
        context: DrivingContext
    ): DiagnosticFinding {
        val ecuVoltages = window.mapNotNull { it[0x42]?.takeIf { r -> r.quality == DataQuality.VALID }?.value }
        val series = if (ecuVoltages.size >= thresholds.minSamplesRequired) ecuVoltages else adapterVoltages
        val sourceLabel = if (ecuVoltages.size >= thresholds.minSamplesRequired) "ECU (PID 42)" else "Adapter (ATRV)"

        if (series.isEmpty()) {
            return insufficientData("RULE_VOLTAGE", "ระบบไฟและแบตเตอรี่", "Charging & Battery Voltage", listOf("ECU Voltage (42) หรือ ATRV"), context)
        }

        val avgV = series.average()
        val isEngineRunning = context != DrivingContext.ENGINE_OFF

        return when {
            isEngineRunning && avgV < thresholds.lowChargingVoltageV -> DiagnosticFinding(
                ruleId = "RULE_VOLTAGE",
                titleTh = "แรงดันไฟขณะเครื่องยนต์ทำงานต่ำ",
                titleEn = "Low Charging Voltage While Running",
                status = FindingStatus.WARNING,
                confidence = 0.85,
                requiredSignals = listOf(sourceLabel),
                context = context,
                supportingEvidenceTh = listOf("แรงดันเฉลี่ยจาก $sourceLabel อยู่ที่ ${"%.2f".format(avgV)}V (ต่ำกว่า ${thresholds.lowChargingVoltageV}V)"),
                supportingEvidenceEn = listOf("Average $sourceLabel voltage ${"%.2f".format(avgV)}V (< ${thresholds.lowChargingVoltageV}V)"),
                recommendedVerificationTh = listOf("ตรวจการทำงานของไดชาร์จ สายพาน และขั้วแบตเตอรี่"),
                recommendedVerificationEn = listOf("Inspect alternator output, drive belt, and battery terminals"),
                limitationsTh = "รถบางรุ่นที่มีระบบ Smart Charging อาจลดแรงดันชั่วคราวขณะวิ่งคงที่",
                limitationsEn = "Smart-charging alternators may momentarily lower voltage during cruise"
            )
            !isEngineRunning && avgV < thresholds.lowKeyOffVoltageV -> DiagnosticFinding(
                ruleId = "RULE_VOLTAGE",
                titleTh = "แรงดันแบตเตอรี่ขณะดับเครื่องต่ำ",
                titleEn = "Low Resting Battery Voltage",
                status = FindingStatus.CAUTION,
                confidence = 0.78,
                requiredSignals = listOf(sourceLabel),
                context = context,
                supportingEvidenceTh = listOf("แรงดันเฉลี่ย ${"%.2f".format(avgV)}V ขณะดับเครื่อง"),
                supportingEvidenceEn = listOf("Average ${"%.2f".format(avgV)}V with engine off"),
                recommendedVerificationTh = listOf("ทดสอบ CCA และสภาพแบตเตอรี่ด้วยเครื่องวัดเฉพาะทาง"),
                recommendedVerificationEn = listOf("Test battery CCA and SOH with a dedicated battery tester"),
                limitationsTh = "ไม่สามารถประเมินค่า CCA หรือความต้านทานภายในจากแรงดันอย่างเดียวได้",
                limitationsEn = "Voltage alone cannot determine battery CCA or internal resistance"
            )
            avgV > thresholds.highChargingVoltageV -> DiagnosticFinding(
                ruleId = "RULE_VOLTAGE",
                titleTh = "แรงดันชาร์จสูงเกินเกณฑ์ (Overcharging)",
                titleEn = "Excessive Charging Voltage",
                status = FindingStatus.CRITICAL,
                confidence = 0.88,
                requiredSignals = listOf(sourceLabel),
                context = context,
                supportingEvidenceTh = listOf("แรงดันเฉลี่ย ${"%.2f".format(avgV)}V สูงกว่า ${thresholds.highChargingVoltageV}V"),
                supportingEvidenceEn = listOf("Average ${"%.2f".format(avgV)}V > ${thresholds.highChargingVoltageV}V"),
                recommendedVerificationTh = listOf("ตรวจตัวคุมแรงดันไดชาร์จ (Voltage Regulator) ทันที"),
                recommendedVerificationEn = listOf("Inspect alternator voltage regulator immediately"),
                limitationsTh = "วัดจาก $sourceLabel",
                limitationsEn = "Measured via $sourceLabel"
            )
            else -> DiagnosticFinding(
                ruleId = "RULE_VOLTAGE",
                titleTh = "แรงดันระบบไฟปกติ",
                titleEn = "System Voltage Normal",
                status = FindingStatus.NORMAL,
                confidence = 0.85,
                requiredSignals = listOf(sourceLabel),
                context = context,
                supportingEvidenceTh = listOf("แรงดันเฉลี่ยจาก $sourceLabel: ${"%.2f".format(avgV)}V"),
                supportingEvidenceEn = listOf("Average $sourceLabel voltage: ${"%.2f".format(avgV)}V"),
                recommendedVerificationTh = listOf("ไม่พบความผิดปกติของแรงดันไฟ"),
                recommendedVerificationEn = listOf("Voltage within expected operating band"),
                limitationsTh = "แรงดันปกติไม่ได้ยืนยันค่า CCA ของแบตเตอรี่",
                limitationsEn = "Normal voltage does not guarantee battery CCA capacity"
            )
        }
    }

    private fun evaluateIdleStability(window: List<Map<Int, SensorReading>>, context: DrivingContext): DiagnosticFinding {
        if (context != DrivingContext.WARM_IDLE) {
            return insufficientData("RULE_IDLE", "ความนิ่งของรอบเดินเบา", "Idle Stability", listOf("RPM (0C) ขณะเดินเบาเครื่องอุ่น"), context)
        }
        val rpms = window.mapNotNull { it[0x0C]?.takeIf { r -> r.quality == DataQuality.VALID }?.value }
        if (rpms.size < thresholds.minSamplesRequired) {
            return insufficientData("RULE_IDLE", "ความนิ่งของรอบเดินเบา", "Idle Stability", listOf("RPM (0C)"), context)
        }
        val spread = (rpms.max() - rpms.min())
        return if (spread > thresholds.idleRpmSpreadThreshold) {
            DiagnosticFinding(
                ruleId = "RULE_IDLE",
                titleTh = "รอบเดินเบาแกว่งผิดปกติ",
                titleEn = "Unstable Idle RPM",
                status = FindingStatus.CAUTION,
                confidence = 0.74,
                requiredSignals = listOf("RPM (0C)", "Speed (0D)", "ECT (05)"),
                context = context,
                supportingEvidenceTh = listOf("รอบเดินเบาแกว่งช่วง ${"%.0f".format(rpms.min())}–${"%.0f".format(rpms.max())} RPM (ต่างกัน ${"%.0f".format(spread)} RPM)"),
                supportingEvidenceEn = listOf("Idle RPM spread ${"%.0f".format(spread)} RPM"),
                recommendedVerificationTh = listOf("ตรวจลิ้นปีกผีเสื้อสกปรก ท่อแวคคัม หรือระบบจุดระเบิด"),
                recommendedVerificationEn = listOf("Inspect throttle body cleanliness, vacuum leaks, or ignition"),
                limitationsTh = "การเปิด/ปิดคอมเพรสเซอร์แอร์อาจทำให้รอบกระดิกเล็กน้อย",
                limitationsEn = "A/C compressor cycling can cause brief idle RPM shifts"
            )
        } else {
            DiagnosticFinding(
                ruleId = "RULE_IDLE",
                titleTh = "รอบเดินเบานิ่งปกติ",
                titleEn = "Idle Stability Normal",
                status = FindingStatus.NORMAL,
                confidence = 0.80,
                requiredSignals = listOf("RPM (0C)"),
                context = context,
                supportingEvidenceTh = listOf("ช่วงรอบเดินเบา ${"%.0f".format(rpms.min())}–${"%.0f".format(rpms.max())} RPM"),
                supportingEvidenceEn = listOf("Idle RPM range ${"%.0f".format(rpms.min())}–${"%.0f".format(rpms.max())} RPM"),
                recommendedVerificationTh = listOf("ปกติ"),
                recommendedVerificationEn = listOf("Normal"),
                limitationsTh = "ประเมินจากช่วงเวลาที่จอดเดินเบา",
                limitationsEn = "Evaluated during warm idle samples"
            )
        }
    }

    private fun evaluateO2Sensor(window: List<Map<Int, SensorReading>>, context: DrivingContext): DiagnosticFinding {
        val o2 = window.mapNotNull { it[0x14]?.takeIf { r -> r.quality == DataQuality.VALID }?.value }
        if (o2.size < thresholds.minSamplesRequired) {
            return insufficientData("RULE_O2", "การทำงาน O2 เซนเซอร์ B1S1", "O2 Sensor B1S1", listOf("O2 B1S1 (PID 14)"), context)
        }
        val spread = o2.max() - o2.min()
        return if (context == DrivingContext.WARM_IDLE && spread < 0.15) {
            DiagnosticFinding(
                ruleId = "RULE_O2",
                titleTh = "สัญญาณ O2 เซนเซอร์ B1S1 แกว่งตัวน้อย",
                titleEn = "Low O2 Sensor B1S1 Oscillation",
                status = FindingStatus.CAUTION,
                confidence = 0.68,
                requiredSignals = listOf("O2 B1S1 (PID 14)"),
                context = context,
                supportingEvidenceTh = listOf("ช่วงแรงดัน ${"%.2f".format(o2.min())}V – ${"%.2f".format(o2.max())}V (สวิง ${"%.2f".format(spread)}V)"),
                supportingEvidenceEn = listOf("Voltage swing ${"%.2f".format(spread)}V"),
                recommendedVerificationTh = listOf("สังเกตกราฟ O2 ต่อเนื่อง 20-30 วินาที หรือเช็คโค้ด P0133/P0171"),
                recommendedVerificationEn = listOf("Observe O2 waveform over 20-30s"),
                limitationsTh = "รถที่ใช้ Wideband AFR sensor อาจไม่ได้รายงาน PID 14 แบบสวิง 0.1–0.9V",
                limitationsEn = "Wideband AFR sensors behave differently from narrowband O2 sensors"
            )
        } else {
            DiagnosticFinding(
                ruleId = "RULE_O2",
                titleTh = "O2 เซนเซอร์ B1S1 ตอบสนองปกติ",
                titleEn = "O2 Sensor B1S1 Active",
                status = FindingStatus.NORMAL,
                confidence = 0.78,
                requiredSignals = listOf("O2 B1S1 (PID 14)"),
                context = context,
                supportingEvidenceTh = listOf("แรงดันแกว่งช่วง ${"%.2f".format(o2.min())}V – ${"%.2f".format(o2.max())}V"),
                supportingEvidenceEn = listOf("Voltage range ${"%.2f".format(o2.min())}V – ${"%.2f".format(o2.max())}V"),
                recommendedVerificationTh = listOf("ปกติ"),
                recommendedVerificationEn = listOf("Normal"),
                limitationsTh = "ขึ้นอยู่กับอัตราการสุ่มอ่านของอะแดปเตอร์ OBD",
                limitationsEn = "Dependent on adapter polling rate"
            )
        }
    }

    private fun insufficientData(
        ruleId: String,
        titleTh: String,
        titleEn: String,
        required: List<String>,
        context: DrivingContext
    ) = DiagnosticFinding(
        ruleId = ruleId,
        titleTh = "$titleTh — ข้อมูลไม่เพียงพอ",
        titleEn = "$titleEn — Insufficient Data",
        status = FindingStatus.INSUFFICIENT_DATA,
        confidence = 0.0,
        requiredSignals = required,
        context = context,
        supportingEvidenceTh = listOf("รถยังไม่รองรับหรือยังไม่มีข้อมูลเพียงพอสำหรับ: ${required.joinToString(", ")}"),
        supportingEvidenceEn = listOf("Missing or insufficient samples for: ${required.joinToString(", ")}"),
        recommendedVerificationTh = listOf("ตรวจสอบว่า PID ที่เกี่ยวข้องรองรับบนรถคันนี้หรือไม่"),
        recommendedVerificationEn = listOf("Check whether required PIDs are supported by this vehicle"),
        limitationsTh = "ระบบจะไม่เดาผลเมื่อข้อมูลไม่ครบ",
        limitationsEn = "Engine refuses to guess when required signals are absent"
    )
}
