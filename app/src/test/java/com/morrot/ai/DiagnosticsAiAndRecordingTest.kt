package com.morrot.ai

import com.morrot.ai.ai.AiDiagnosticRequest
import com.morrot.ai.ai.OfflineAiMechanicProvider
import com.morrot.ai.ai.UrgencyLevel
import com.morrot.ai.diagnostics.DiagnosticRuleEngine
import com.morrot.ai.diagnostics.FindingStatus
import com.morrot.ai.diagnostics.OfflineDtcCatalog
import com.morrot.ai.obd.DataQuality
import com.morrot.ai.obd.DiagnosticTroubleCode
import com.morrot.ai.obd.DtcCategory
import com.morrot.ai.obd.SensorReading
import com.morrot.ai.recording.ReportExporter
import com.morrot.ai.recording.RollingEventBuffer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsAiAndRecordingTest {

    private fun reading(pid: Int, value: Double) = SensorReading(
        pid = pid,
        nameTh = "PID $pid",
        nameEn = "PID $pid",
        value = value,
        unit = "",
        quality = DataQuality.VALID
    )

    @Test
    fun `rule engine returns insufficient data when samples below threshold`() {
        val engine = DiagnosticRuleEngine()
        val findings = engine.analyze(listOf(mapOf(0x0C to reading(0x0C, 800.0))))
        assertEquals(1, findings.size)
        assertEquals(FindingStatus.INSUFFICIENT_DATA, findings.first().status)
    }

    @Test
    fun `rule engine detects overheat and lean fuel trim`() {
        val engine = DiagnosticRuleEngine()
        val window = List(6) {
            mapOf(
                0x0C to reading(0x0C, 850.0),
                0x0D to reading(0x0D, 0.0),
                0x05 to reading(0x05, 112.0),
                0x06 to reading(0x06, 14.0),
                0x07 to reading(0x07, 18.0)
            )
        }
        val findings = engine.analyze(window)
        val coolant = findings.first { it.ruleId == "RULE_COOLANT" }
        val trim = findings.first { it.ruleId == "RULE_FUEL_TRIM" }
        assertEquals(FindingStatus.CRITICAL, coolant.status)
        assertEquals(FindingStatus.WARNING, trim.status)
    }

    @Test
    fun `offline DTC catalog handles unknown codes without fabrication`() {
        val unknown = OfflineDtcCatalog.describeOrUnknown("P1999")
        assertTrue(unknown.titleTh.contains("P1999"))
        assertTrue(unknown.titleEn.contains("uncatalogued", ignoreCase = true))
    }

    @Test
    fun `offline AI mechanic returns validated Thai explanation`() = runTest {
        val ai = OfflineAiMechanicProvider()
        val res = ai.explain(
            AiDiagnosticRequest(
                vehicleLabel = "Toyota Altis 2020",
                dtcCodes = listOf(DiagnosticTroubleCode("P0217", DtcCategory.STORED, true)),
                freezeFrameSummary = "Coolant=112C",
                sensorSummaries = listOf("Coolant Temp: 112.0 °C"),
                localFindings = emptyList(),
                userSymptoms = "ไฟเตือนความร้อนขึ้น"
            )
        )
        assertTrue(res.isSuccess)
        val resp = res.getOrThrow()
        assertEquals(UrgencyLevel.CRITICAL, resp.urgency)
        assertTrue(resp.isOfflineOrMock)
        assertTrue(resp.summaryTh.contains("P0217"))
    }

    @Test
    fun `rolling event buffer preserves 30s pre and post DTC samples and exports CSV and JSON`() {
        val buffer = RollingEventBuffer(windowMs = 30_000L, maxSamples = 100)
        buffer.recordSample(10_000L, mapOf(0x0C to reading(0x0C, 800.0)))
        buffer.recordSample(20_000L, mapOf(0x0C to reading(0x0C, 900.0)))
        buffer.onNewDtcObserved("P0300", observedAtMs = 25_000L)
        buffer.recordSample(35_000L, mapOf(0x0C to reading(0x0C, 1100.0)))
        buffer.recordSample(60_000L, mapOf(0x0C to reading(0x0C, 850.0)))

        val events = buffer.snapshotCompletedEvents()
        assertEquals(1, events.size)
        assertEquals(2, events[0].preEventSamples.size)
        assertEquals(1, events[0].postEventSamples.size)

        val csv = ReportExporter.toCsv(events[0].preEventSamples, listOf(0x0C))
        assertTrue(csv.contains("pid_0x0C"))

        val json = ReportExporter.toDiagnosticJson(
            vehicleLabel = "Demo Car",
            isDemoMode = true,
            dtcs = listOf(DiagnosticTroubleCode("P0300", DtcCategory.STORED, true)),
            findings = emptyList(),
            latestReadings = mapOf(0x0C to reading(0x0C, 850.0))
        )
        assertTrue(json.contains("P0300"))
        assertTrue(json.contains("\"isSimulatedDemo\": true"))
    }
}
