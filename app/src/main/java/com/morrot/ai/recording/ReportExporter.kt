package com.morrot.ai.recording

import com.morrot.ai.diagnostics.DiagnosticFinding
import com.morrot.ai.diagnostics.OfflineDtcCatalog
import com.morrot.ai.obd.DiagnosticTroubleCode
import com.morrot.ai.obd.SensorReading

object ReportExporter {

    fun toCsv(samples: List<TelemetrySample>, pidList: List<Int>): String {
        val header = buildString {
            append("timestamp_ms")
            for (pid in pidList) {
                append(",pid_0x").append(pid.toString(16).uppercase().padStart(2, '0'))
            }
        }
        val rows = samples.joinToString("\n") { s ->
            buildString {
                append(s.timestampMs)
                for (pid in pidList) {
                    append(",")
                    val v = s.readings[pid]
                    if (v != null) append("%.2f".format(v))
                }
            }
        }
        return if (rows.isEmpty()) header else "$header\n$rows"
    }

    fun toDiagnosticJson(
        vehicleLabel: String,
        isDemoMode: Boolean,
        dtcs: List<DiagnosticTroubleCode>,
        findings: List<DiagnosticFinding>,
        latestReadings: Map<Int, SensorReading>,
        generatedAtMs: Long = System.currentTimeMillis()
    ): String {
        val dtcJson = dtcs.joinToString(",\n") { d ->
            val info = OfflineDtcCatalog.describeOrUnknown(d.code)
            """    {
      "code": "${esc(d.code)}",
      "category": "${esc(d.category.name)}",
      "isGeneric": ${d.isGeneric},
      "observedDetectedAtMs": ${d.detectedAtMs},
      "titleTh": "${esc(info.titleTh)}",
      "titleEn": "${esc(info.titleEn)}"
    }"""
        }

        val findingsJson = findings.joinToString(",\n") { f ->
            """    {
      "ruleId": "${esc(f.ruleId)}",
      "status": "${esc(f.status.name)}",
      "confidence": ${f.confidence},
      "titleTh": "${esc(f.titleTh)}",
      "titleEn": "${esc(f.titleEn)}"
    }"""
        }

        val readingsJson = latestReadings.entries.joinToString(",\n") { (pid, r) ->
            val valPart = if (r.value != null) """, "value": ${r.value}""" else ""
            """    "0x${pid.toString(16).uppercase()}": { "nameEn": "${esc(r.nameEn)}", "quality": "${esc(r.quality.name)}"$valPart, "unit": "${esc(r.unit)}" }"""
        }

        return """{
  "app": "MorRot AI (หมอรถ AI)",
  "generatedAtMs": $generatedAtMs,
  "vehicle": "${esc(vehicleLabel)}",
  "isSimulatedDemo": $isDemoMode,
  "dtcs": [
$dtcJson
  ],
  "findings": [
$findingsJson
  ],
  "latestReadings": {
$readingsJson
  }
}"""
    }

    private fun esc(s: String): String = s
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
}
