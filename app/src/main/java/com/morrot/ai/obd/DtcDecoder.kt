package com.morrot.ai.obd

import com.morrot.ai.connection.Elm327ResponseParser

object DtcDecoder {

    private val systemPrefixes = charArrayOf('P', 'C', 'B', 'U')

    fun decodeLines(lines: List<String>, category: DtcCategory): List<DiagnosticTroubleCode> {
        val result = mutableListOf<DiagnosticTroubleCode>()
        val seen = mutableSetOf<String>()

        for (line in lines) {
            val ecuId = extractEcuId(line)
            val tokens = Elm327ResponseParser.normalizeHexTokens(line)
            if (tokens.isEmpty()) continue

            val bytes = tokens.mapNotNull { it.toIntOrNull(16) }
            val sidIndex = bytes.indexOf(category.responseSid)
            if (sidIndex < 0) continue

            val payload = bytes.drop(sidIndex + 1)
            if (payload.isEmpty()) continue

            // Standard CAN Mode 03/07/0A includes DTC count byte first when payload.size is odd (e.g., [count, b1, b2, ...])
            val dtcBytes = if (payload.size % 2 == 1) payload.drop(1) else payload

            var i = 0
            while (i + 1 < dtcBytes.size) {
                val b1 = dtcBytes[i]
                val b2 = dtcBytes[i + 1]
                i += 2
                if (b1 == 0 && b2 == 0) continue

                val code = decodePair(b1, b2)
                if (seen.add("$code@$ecuId")) {
                    val secondChar = code.getOrNull(1)
                    val isGeneric = secondChar == '0' || secondChar == '2'
                    result.add(
                        DiagnosticTroubleCode(
                            code = code,
                            category = category,
                            isGeneric = isGeneric,
                            ecuId = ecuId
                        )
                    )
                }
            }
        }
        return result
    }

    fun decodePair(b1: Int, b2: Int): String {
        val prefix = systemPrefixes[(b1 shr 6) and 0x03]
        val d1 = (b1 shr 4) and 0x03
        val d2 = b1 and 0x0F
        val d3 = (b2 shr 4) and 0x0F
        val d4 = b2 and 0x0F
        return "$prefix$d1${d2.toString(16).uppercase()}${d3.toString(16).uppercase()}${d4.toString(16).uppercase()}"
    }

    private fun extractEcuId(line: String): String? {
        val first = line.trim().split(Regex("\\s+")).firstOrNull() ?: return null
        return if ((first.length == 3 || first.length == 8) && first.matches(Regex("[0-9A-Fa-f]+"))) {
            first.uppercase()
        } else null
    }
}
