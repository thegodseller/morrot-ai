package com.morrot.ai.connection

sealed interface ElmResponse {
    data class Success(val lines: List<String>, val raw: String) : ElmResponse
    data object NoData : ElmResponse
    data object Searching : ElmResponse
    data object Stopped : ElmResponse
    data object UnableToConnect : ElmResponse
    data object CanError : ElmResponse
    data object BufferFull : ElmResponse
    data object UnknownCommand : ElmResponse
    data class NegativeEcuResponse(val serviceId: String, val nrc: String, val raw: String) : ElmResponse
    data class Malformed(val raw: String, val reason: String) : ElmResponse
}

object Elm327ResponseParser {

    fun parse(rawInput: String, sentCommand: String = ""): ElmResponse {
        val cleaned = rawInput
            .replace("\r", "\n")
            .replace(">", "")
            .trim()

        if (cleaned.isEmpty()) {
            return ElmResponse.Malformed(rawInput, "Empty response")
        }

        val rawLines = cleaned.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { line ->
                sentCommand.isNotBlank() && line.equals(sentCommand.trim(), ignoreCase = true)
            }

        if (rawLines.isEmpty()) {
            return ElmResponse.Malformed(rawInput, "Only echo received")
        }

        val joinedUpper = rawLines.joinToString(" ").uppercase()

        return when {
            joinedUpper.contains("UNABLE TO CONNECT") -> ElmResponse.UnableToConnect
            joinedUpper.contains("CAN ERROR") -> ElmResponse.CanError
            joinedUpper.contains("BUFFER FULL") -> ElmResponse.BufferFull
            joinedUpper.contains("STOPPED") -> ElmResponse.Stopped
            joinedUpper.contains("NO DATA") -> ElmResponse.NoData
            joinedUpper == "?" || rawLines.any { it == "?" } -> ElmResponse.UnknownCommand
            rawLines.all { it.uppercase().startsWith("SEARCHING") } -> ElmResponse.Searching
            else -> {
                val filteredLines = rawLines.filterNot { it.uppercase().startsWith("SEARCHING") }
                if (filteredLines.isEmpty()) {
                    return ElmResponse.Searching
                }

                // Check for UDS/OBD negative response: 7F <SID> <NRC>
                for (line in filteredLines) {
                    val tokens = normalizeHexTokens(line)
                    val idx7f = tokens.indexOf("7F")
                    if (idx7f >= 0 && idx7f + 2 < tokens.size) {
                        return ElmResponse.NegativeEcuResponse(
                            serviceId = tokens[idx7f + 1],
                            nrc = tokens[idx7f + 2],
                            raw = rawInput
                        )
                    }
                }

                // For AT commands (non-hex text responses like "ELM327 v1.5", "OK", "12.6V", "AUTO, ISO...")
                if (sentCommand.trim().uppercase().startsWith("AT")) {
                    return ElmResponse.Success(filteredLines, rawInput)
                }

                // Validate OBD hex lines
                val validLines = filteredLines.filter { isPlausibleObdLine(it) }
                if (validLines.isEmpty()) {
                    ElmResponse.Malformed(rawInput, "No valid OBD hex frames found")
                } else {
                    ElmResponse.Success(validLines, rawInput)
                }
            }
        }
    }

    fun normalizeHexTokens(line: String): List<String> {
        val compact = line.trim().uppercase().replace(" ", "")
        // If line has a 3-char CAN header (e.g. "7E806410C...") or spaced tokens ("7E8 06 41 0C...")
        val spaced = line.trim().uppercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (spaced.size > 1 && spaced.all { it.matches(Regex("[0-9A-F]{2,8}")) }) {
            // Strip 11-bit/29-bit CAN header + PCI length byte if present
            val first = spaced.first()
            if ((first.length == 3 || first.length == 8) && spaced.size >= 3) {
                val withoutHeader = spaced.drop(1)
                // If next byte is PCI length (01..07) and matches remaining bytes
                val pci = withoutHeader.firstOrNull()?.toIntOrNull(16)
                if (pci != null && pci in 1..7 && withoutHeader.size - 1 >= pci) {
                    return withoutHeader.drop(1).take(pci)
                }
                return withoutHeader
            }
            return spaced
        }
        if (compact.length >= 4 && compact.matches(Regex("[0-9A-F]+"))) {
            // Check 3-char CAN header + 2-char PCI length (e.g. 7E804410C1AF8)
            if (compact.length >= 7 && compact.startsWith("7E")) {
                val pci = compact.substring(3, 5).toIntOrNull(16)
                val payload = compact.substring(5)
                if (pci != null && payload.length >= pci * 2) {
                    return payload.substring(0, pci * 2).chunked(2)
                }
            }
            if (compact.length % 2 == 0) {
                return compact.chunked(2)
            }
        }
        return emptyList()
    }

    private fun isPlausibleObdLine(line: String): Boolean {
        val tokens = normalizeHexTokens(line)
        if (tokens.isEmpty()) return false
        return tokens.all { it.length == 2 && it.all { ch -> ch in '0'..'9' || ch in 'A'..'F' } }
    }
}
