package com.morrot.ai.ai

import com.morrot.ai.diagnostics.DiagnosticFinding
import com.morrot.ai.diagnostics.DtcSeverity
import com.morrot.ai.diagnostics.OfflineDtcCatalog
import com.morrot.ai.obd.DiagnosticTroubleCode

enum class UrgencyLevel(val labelTh: String, val labelEn: String) {
    LOW("ขับต่อได้ — นัดตรวจเช็คตามสะดวก", "Low — Schedule Routine Check"),
    MODERATE("ควรนำรถเข้าตรวจเช็คเร็วๆ นี้", "Moderate — Inspect Soon"),
    HIGH("จำกัดการใช้งาน — รีบให้ช่างตรวจสอบ", "High — Limit Driving & Inspect"),
    CRITICAL("อันตราย — หยุดรถในที่ปลอดภัยทันที", "Critical — Stop Safely Immediately")
}

data class AiDiagnosticRequest(
    val vehicleLabel: String,
    val dtcCodes: List<DiagnosticTroubleCode>,
    val freezeFrameSummary: String,
    val sensorSummaries: List<String>,
    val localFindings: List<DiagnosticFinding>,
    val userSymptoms: String = "",
    val userConsentGranted: Boolean = false
)

data class AiDiagnosticResponse(
    val providerLabel: String,
    val isOfflineOrMock: Boolean,
    val summaryTh: String,
    val summaryEn: String,
    val rankedCausesTh: List<String>,
    val safeInspectionStepsTh: List<String>,
    val urgency: UrgencyLevel,
    val limitationsTh: String,
    val ownerQuestionsTh: List<String>
)

interface AiMechanicProvider {
    val providerName: String
    val requiresInternet: Boolean
    suspend fun explain(request: AiDiagnosticRequest): Result<AiDiagnosticResponse>
}

object AiResponseValidator {
    fun validate(response: AiDiagnosticResponse): Result<AiDiagnosticResponse> {
        if (response.summaryTh.isBlank() || response.safeInspectionStepsTh.isEmpty()) {
            return Result.failure(IllegalStateException("AI response missing required Thai summary or inspection steps"))
        }
        return Result.success(response)
    }
}

class OfflineAiMechanicProvider : AiMechanicProvider {
    override val providerName: String = "หมอรถ AI (ออฟไลน์)"
    override val requiresInternet: Boolean = false

    override suspend fun explain(request: AiDiagnosticRequest): Result<AiDiagnosticResponse> {
        val dtcEntries = request.dtcCodes.map { OfflineDtcCatalog.describeOrUnknown(it.code) }

        val maxSeverity = dtcEntries.maxOfOrNull { it.severity } ?: DtcSeverity.INFO
        val urgency = when (maxSeverity) {
            DtcSeverity.CRITICAL -> UrgencyLevel.CRITICAL
            DtcSeverity.HIGH -> UrgencyLevel.HIGH
            DtcSeverity.MODERATE -> UrgencyLevel.MODERATE
            else -> UrgencyLevel.LOW
        }

        val summaryTh = buildString {
            if (dtcEntries.isEmpty()) {
                append("ไม่พบโค้ดปัญหา (DTC) ในการสแกนครั้งนี้ สำหรับ ${request.vehicleLabel} ")
                val warnings = request.localFindings.filter { it.status.name in listOf("CAUTION", "WARNING", "CRITICAL") }
                if (warnings.isNotEmpty()) {
                    append("แต่ระบบวิเคราะห์กฎพบข้อสังเกต: ${warnings.joinToString(", ") { it.titleTh }}")
                } else {
                    append("ค่าเซนเซอร์หลักที่ตรวจวัดได้อยู่ในเกณฑ์ปกติ")
                }
            } else {
                append("พบ ${dtcEntries.size} โค้ดปัญหาใน ${request.vehicleLabel}: ")
                append(dtcEntries.joinToString("; ") { "${it.code} (${it.titleTh})" })
            }
            if (request.userSymptoms.isNotBlank()) {
                append("\nอาการที่ผู้ขับขี่แจ้ง: \"${request.userSymptoms.trim()}\"")
            }
        }

        val summaryEn = if (dtcEntries.isEmpty()) {
            "No DTCs detected for ${request.vehicleLabel}."
        } else {
            "Detected ${dtcEntries.size} DTC(s): ${dtcEntries.joinToString(", ") { "${it.code} (${it.titleEn})" }}."
        }

        val causes = dtcEntries.flatMap { it.possibleCausesTh }.distinct()
            .ifEmpty { listOf("ยังไม่พบสาเหตุความผิดปกติที่ชัดเจนจากข้อมูลปัจจุบัน") }

        val steps = dtcEntries.flatMap { it.recommendedChecksTh }.distinct()
            .ifEmpty { listOf("ตรวจสอบระดับน้ำหล่อเย็น น้ำมันเครื่อง และแรงดันแบตเตอรี่ตามระยะ") }

        val questions = listOf(
            "อาการนี้เกิดขึ้นตอนเครื่องเย็นหรือเครื่องร้อน?",
            "ไฟเตือนรูปเครื่องยนต์ (Check Engine) ติดค้างหรือกระพริบ?",
            "เพิ่งเติมน้ำมันหรือซ่อมบำรุงส่วนใดมาล่าสุดหรือไม่?"
        )

        val response = AiDiagnosticResponse(
            providerLabel = providerName,
            isOfflineOrMock = true,
            summaryTh = summaryTh,
            summaryEn = summaryEn,
            rankedCausesTh = causes,
            safeInspectionStepsTh = steps,
            urgency = urgency,
            limitationsTh = "คำอธิบายนี้สร้างแบบออฟไลน์จากฐานข้อมูล SAE J2012 และกฎวิเคราะห์ภายในเครื่อง โค้ด DTC บอกบริเวณที่ตรวจพบความผิดปกติ ไม่ได้ชี้ชัดว่าต้องเปลี่ยนอะไหล่ชิ้นใดทันที ควรให้ช่างตรวจยืนยันก่อนซ่อม",
            ownerQuestionsTh = questions
        )
        return AiResponseValidator.validate(response)
    }
}

class MockAiMechanicProvider : AiMechanicProvider {
    override val providerName: String = "Mock AI Mechanic (โหมดทดสอบ)"
    override val requiresInternet: Boolean = false

    private val offlineDelegate = OfflineAiMechanicProvider()

    override suspend fun explain(request: AiDiagnosticRequest): Result<AiDiagnosticResponse> {
        val base = offlineDelegate.explain(request).getOrElse { return Result.failure(it) }
        return AiResponseValidator.validate(
            base.copy(
                providerLabel = providerName,
                isOfflineOrMock = true,
                summaryTh = "[Mock AI Preview] ${base.summaryTh}"
            )
        )
    }
}
