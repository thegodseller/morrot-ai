package com.morrot.ai.diagnostics

enum class DtcSeverity(val labelTh: String, val labelEn: String) {
    INFO("ข้อมูล", "Info"),
    LOW("ต่ำ", "Low"),
    MODERATE("ปานกลาง", "Moderate"),
    HIGH("สูง — ควรตรวจเช็คเร็ว", "High — Inspect Soon"),
    CRITICAL("วิกฤต — ควรหยุดขับตรวจเช็ค", "Critical — Stop & Inspect")
}

data class DtcCatalogEntry(
    val code: String,
    val titleTh: String,
    val titleEn: String,
    val possibleCausesTh: List<String>,
    val possibleCausesEn: List<String>,
    val recommendedChecksTh: List<String>,
    val recommendedChecksEn: List<String>,
    val severity: DtcSeverity
)

/**
 * Curated offline SAE J2012 generic DTC catalog (Thai + English).
 * Independent compilation from public SAE J2012 / ISO 15031-6 standard definitions.
 * Unknown codes are never fabricated.
 */
object OfflineDtcCatalog {

    private val entries: Map<String, DtcCatalogEntry> = listOf(
        DtcCatalogEntry(
            code = "P0101",
            titleTh = "สัญญาณเซนเซอร์วัดมวลอากาศ (MAF) ผิดช่วงการทำงาน",
            titleEn = "Mass or Volume Air Flow Sensor 'A' Circuit Range/Performance",
            possibleCausesTh = listOf("เซนเซอร์ MAF สกปรก", "ท่อยางไอดีรั่วหลัง MAF", "กรองอากาศอุดตัน", "ขั้วต่อหรือสายไฟ MAF หลวม"),
            possibleCausesEn = listOf("Dirty MAF sensor", "Intake air leak after MAF", "Clogged air filter", "Loose MAF connector or wiring"),
            recommendedChecksTh = listOf("ตรวจสภาพกรองอากาศและท่อยางไอดี", "ตรวจความแน่นของปลั๊ก MAF", "ดูค่า MAF เทียบกับรอบเครื่องยนต์"),
            recommendedChecksEn = listOf("Inspect air filter and intake boot", "Check MAF connector", "Compare MAF g/s against RPM"),
            severity = DtcSeverity.MODERATE
        ),
        DtcCatalogEntry(
            code = "P0115",
            titleTh = "วงจรเซนเซอร์อุณหภูมิน้ำหล่อเย็น (ECT) ผิดปกติ",
            titleEn = "Engine Coolant Temperature Sensor 1 Circuit",
            possibleCausesTh = listOf("เซนเซอร์ ECT เสื่อม", "สายไฟหรือปลั๊ก ECT ขาด/ช็อต", "น้ำหล่อเย็นต่ำกว่าปกติ"),
            possibleCausesEn = listOf("Faulty ECT sensor", "Open/shorted ECT wiring", "Low coolant level"),
            recommendedChecksTh = listOf("ตรวจระดับน้ำหล่อเย็นเมื่อเครื่องเย็น", "ดูค่า ECT ใน Live Data ว่าสมเหตุสมผลหรือไม่"),
            recommendedChecksEn = listOf("Check coolant level when cold", "Verify ECT reading plausibility in Live Data"),
            severity = DtcSeverity.MODERATE
        ),
        DtcCatalogEntry(
            code = "P0128",
            titleTh = "อุณหภูมิน้ำหล่อเย็นต่ำกว่าเกณฑ์ควบคุมของเทอร์โมสตัท",
            titleEn = "Coolant Thermostat (Coolant Temperature Below Thermostat Regulating Temperature)",
            possibleCausesTh = listOf("วาล์วน้ำ (Thermostat) ค้างเปิด", "เซนเซอร์ ECT อ่านค่าเพี้ยน"),
            possibleCausesEn = listOf("Thermostat stuck open", "Inaccurate ECT sensor"),
            recommendedChecksTh = listOf("สังเกตเวลาที่เครื่องยนต์อุ่นถึง 80-90°C", "ตรวจสอบวาล์วน้ำโดยช่าง"),
            recommendedChecksEn = listOf("Monitor warmup time to 80-90°C", "Have thermostat inspected"),
            severity = DtcSeverity.LOW
        ),
        DtcCatalogEntry(
            code = "P0133",
            titleTh = "เซนเซอร์ออกซิเจน (O2) ตัวที่ 1 แบงก์ 1 ตอบสนองช้า",
            titleEn = "O2 Sensor Circuit Slow Response (Bank 1 Sensor 1)",
            possibleCausesTh = listOf("O2 เซนเซอร์เสื่อมสภาพ", "ท่อไอเสียรั่วก่อนถึง O2 เซนเซอร์", "ส่วนผสมน้ำมันผิดปกติเรื้อรัง"),
            possibleCausesEn = listOf("Aging O2 sensor", "Exhaust leak upstream of sensor", "Chronic fuel trim issue"),
            recommendedChecksTh = listOf("สังเกตกราฟแรงดัน O2 B1S1 (ควรสลับ 0.1V–0.9V)", "ตรวจรอยรั่วท่อไอเสียช่วงต้น"),
            recommendedChecksEn = listOf("Observe O2 B1S1 voltage oscillation (0.1V–0.9V)", "Check upstream exhaust leaks"),
            severity = DtcSeverity.MODERATE
        ),
        DtcCatalogEntry(
            code = "P0171",
            titleTh = "ส่วนผสมอากาศกับน้ำมันบางเกินไป (แบงก์ 1)",
            titleEn = "System Too Lean (Bank 1)",
            possibleCausesTh = listOf("ท่อสุญญากาศ/ท่อไอดีรั่ว", "เซนเซอร์ MAF สกปรกหรืออ่านค่าต่ำ", "แรงดันปั๊มน้ำมันเชื้อเพลิงต่ำ", "หัวฉีดอุดตันบางส่วน"),
            possibleCausesEn = listOf("Vacuum or intake air leak", "Dirty/under-reading MAF sensor", "Low fuel pressure", "Partially clogged injectors"),
            recommendedChecksTh = listOf("ตรวจท่อแวคคัมและท่อไอดีหารอยแตก", "ดูค่า STFT และ LTFT (มักเกิน +10% ถึง +25%)", "ตรวจสภาพกรองเบนซินและแรงดันน้ำมัน"),
            recommendedChecksEn = listOf("Inspect vacuum hoses and intake ducts", "Check STFT and LTFT values", "Verify fuel pressure and filter"),
            severity = DtcSeverity.MODERATE
        ),
        DtcCatalogEntry(
            code = "P0172",
            titleTh = "ส่วนผสมอากาศกับน้ำมันหนาเกินไป (แบงก์ 1)",
            titleEn = "System Too Rich (Bank 1)",
            possibleCausesTh = listOf("กรองอากาศอุดตัน", "หัวฉีดรั่วหรือค้าง", "แรงดันน้ำมันเชื้อเพลิงสูงเกิน", "O2 เซนเซอร์อ่านค่าเพี้ยน"),
            possibleCausesEn = listOf("Clogged air filter", "Leaking fuel injector", "Excessive fuel pressure", "Skewed O2 sensor"),
            recommendedChecksTh = listOf("ตรวจกรองอากาศ", "ดูค่า STFT/LTFT (มักติดลบต่ำกว่า -10%)"),
            recommendedChecksEn = listOf("Check air filter", "Inspect STFT/LTFT negative values"),
            severity = DtcSeverity.MODERATE
        ),
        DtcCatalogEntry(
            code = "P0217",
            titleTh = "เครื่องยนต์มีอุณหภูมิน้ำหล่อเย็นสูงเกินกำหนด (Overheat)",
            titleEn = "Engine Coolant Over Temperature Condition",
            possibleCausesTh = listOf("น้ำหล่อเย็นแห้งหรือรั่ว", "พัดลมหม้อน้ำไม่ทำงาน", "วาล์วน้ำค้างปิด", "ปั๊มน้ำเสื่อมหรือหม้อน้ำตัน"),
            possibleCausesEn = listOf("Low coolant or leak", "Radiator cooling fan failure", "Thermostat stuck closed", "Water pump failure or clogged radiator"),
            recommendedChecksTh = listOf("หยุดรถในที่ปลอดภัยทันทีและดับเครื่อง", "ห้ามเปิดฝาหม้อน้ำขณะเครื่องร้อนจัด", "ตรวจพัดลมและรอยรั่วใต้ท้องรถเมื่อเครื่องเย็น"),
            recommendedChecksEn = listOf("Pull over safely and shut off engine", "Do NOT open radiator cap while hot", "Inspect cooling fan and leaks once cool"),
            severity = DtcSeverity.CRITICAL
        ),
        DtcCatalogEntry(
            code = "P0300",
            titleTh = "พบการจุดระเบิดผิดจังหวะแบบสุ่มหลายสูบ (Random Misfire)",
            titleEn = "Random/Multiple Cylinder Misfire Detected",
            possibleCausesTh = listOf("หัวเทียนเสื่อม", "คอยล์จุดระเบิดเสื่อม", "แรงดันน้ำมันต่ำหรือหัวฉีดสกปรก", "ท่อไอดีรั่วหรือกำลังอัดตก"),
            possibleCausesEn = listOf("Worn spark plugs", "Failing ignition coils", "Low fuel pressure or dirty injectors", "Vacuum leak or low compression"),
            recommendedChecksTh = listOf("สังเกตอาการเครื่องสั่นหรือไฟ Check Engine กระพริบ", "หากไฟกระพริบให้ลดความเร็วและเข้าศูนย์/อู่ทันที", "ตรวจสภาพหัวเทียนและคอยล์จุดระเบิด"),
            recommendedChecksEn = listOf("Check for rough idle or flashing MIL", "If MIL is flashing, reduce load immediately", "Inspect spark plugs and ignition coils"),
            severity = DtcSeverity.HIGH
        ),
        DtcCatalogEntry(
            code = "P0420",
            titleTh = "ประสิทธิภาพแคตตาไลติกคอนเวอร์เตอร์ต่ำกว่าเกณฑ์ (แบงก์ 1)",
            titleEn = "Catalyst System Efficiency Below Threshold (Bank 1)",
            possibleCausesTh = listOf("แคตตาไลติกคอนเวอร์เตอร์เสื่อม", "O2 เซนเซอร์หลังแคตเสื่อม", "ท่อไอเสียรั่ว", "เครื่องเคย Misfire หรือส่วนผสมหนาเป็นเวลานาน"),
            possibleCausesEn = listOf("Degraded catalytic converter", "Faulty downstream O2 sensor", "Exhaust leak", "Prior misfire or rich running"),
            recommendedChecksTh = listOf("เปรียบเทียบค่า O2 B1S1 กับ B1S2", "ตรวจรหัส Misfire หรือ Fuel Trim ที่เกิดร่วมกันก่อนเปลี่ยนแคต"),
            recommendedChecksEn = listOf("Compare O2 B1S1 vs B1S2", "Resolve any co-occurring misfire or fuel trim faults first"),
            severity = DtcSeverity.LOW
        ),
        DtcCatalogEntry(
            code = "P0562",
            titleTh = "แรงดันไฟระบบของรถต่ำกว่าปกติ",
            titleEn = "System Voltage Low",
            possibleCausesTh = listOf("แบตเตอรี่เสื่อมสภาพ", "ไดชาร์จ (Alternator) ชาร์จไฟไม่พอ", "ขั้วแบตเตอรี่หลวมหรือขึ้นขี้เกลือ", "สายพานไดชาร์จหย่อน"),
            possibleCausesEn = listOf("Weak/aging battery", "Failing alternator", "Loose or corroded battery terminals", "Slipping alternator belt"),
            recommendedChecksTh = listOf("ตรวจแรงดันขณะดับเครื่อง (~12.4–12.7V) และขณะติดเครื่อง (~13.5–14.5V)", "ตรวจความแน่นและคราบขี้เกลือที่ขั้วแบต"),
            recommendedChecksEn = listOf("Check voltage key-on engine-off (~12.4–12.7V) vs running (~13.5–14.5V)", "Inspect battery terminals and belt"),
            severity = DtcSeverity.HIGH
        ),
        DtcCatalogEntry(
            code = "U0100",
            titleTh = "ขาดการสื่อสารกับกล่องควบคุมเครื่องยนต์ (ECM/PCM)",
            titleEn = "Lost Communication With ECM/PCM 'A'",
            possibleCausesTh = listOf("สาย CAN Bus หรือปลั๊กหลวม", "ฟิวส์กล่อง ECU ขาด", "แรงดันไฟแบตเตอรี่ตกมาก"),
            possibleCausesEn = listOf("CAN bus wiring or connector issue", "Blown ECM fuse", "Severely low battery voltage"),
            recommendedChecksTh = listOf("ตรวจแรงดันแบตเตอรี่และฟิวส์หลัก", "ตรวจความแน่นของปลั๊ก OBD และสาย CAN"),
            recommendedChecksEn = listOf("Check battery voltage and main fuses", "Inspect OBD/ECU connectors"),
            severity = DtcSeverity.HIGH
        )
    ).associateBy { it.code }

    fun lookup(code: String): DtcCatalogEntry? = entries[code.trim().uppercase()]

    fun describeOrUnknown(code: String): DtcCatalogEntry {
        val normalized = code.trim().uppercase()
        return entries[normalized] ?: DtcCatalogEntry(
            code = normalized,
            titleTh = "รหัสเฉพาะผู้ผลิต หรือยังไม่มีคำอธิบายในฐานข้อมูลออฟไลน์ ($normalized)",
            titleEn = "Manufacturer-specific or uncatalogued code ($normalized)",
            possibleCausesTh = listOf("ต้องตรวจสอบคู่มือซ่อมเฉพาะรุ่นรถสำหรับรหัส $normalized"),
            possibleCausesEn = listOf("Consult vehicle OEM service manual for $normalized"),
            recommendedChecksTh = listOf("บันทึกค่า Freeze Frame และข้อมูลเซนเซอร์ประกอบ", "ปรึกษาช่างผู้เชี่ยวชาญเฉพาะยี่ห้อ"),
            recommendedChecksEn = listOf("Record Freeze Frame and supporting live data", "Consult brand-specific service documentation"),
            severity = DtcSeverity.MODERATE
        )
    }
}
