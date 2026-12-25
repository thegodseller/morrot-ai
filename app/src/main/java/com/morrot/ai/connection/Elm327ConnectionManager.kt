package com.morrot.ai.connection

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class Elm327ConnectionManager(
    private val maxRetries: Int = 2,
    private val baseBackoffMs: Long = 250L,
    private val commandTimeoutMs: Long = 3_000L
) {
    private val commandMutex = Mutex()
    private var activeTransport: ObdTransport? = null
    private var activeProtocol: ObdProtocol = ObdProtocol.AUTO

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val latencyWindow = ArrayDeque<Long>(16)
    private var recentErrors = 0
    private var recentCommands = 0

    suspend fun connect(
        transport: ObdTransport,
        preferredProtocol: ObdProtocol = ObdProtocol.AUTO
    ): Result<AdapterInfo> {
        disconnect()
        activeTransport = transport
        activeProtocol = preferredProtocol
        latencyWindow.clear()
        recentErrors = 0
        recentCommands = 0

        _state.value = ConnectionState.Connecting(transport.transportType, transport.deviceName)

        return try {
            transport.connect()
            _state.value = ConnectionState.Initializing(
                stepDescriptionTh = "กำลังรีเซ็ตและตรวจสอบตัวแปลง ELM327...",
                stepDescriptionEn = "Resetting and probing ELM327 adapter..."
            )

            // ELM327 standard safe initialization sequence
            val resetResp = sendRawInternal(transport, "ATZ", timeoutMs = 4_000L)
            val firmware = when (resetResp) {
                is ElmResponse.Success -> resetResp.lines.firstOrNull { it.contains("ELM", true) || it.contains("OBD", true) || it.contains("ESP32", true) }
                    ?: resetResp.lines.lastOrNull() ?: "Unknown ELM327"
                else -> {
                    val ati = sendRawInternal(transport, "ATI", timeoutMs = 2_500L)
                    if (ati is ElmResponse.Success) ati.lines.firstOrNull() ?: "Unknown Adapter"
                    else "Unverified Adapter"
                }
            }

            sendRawInternal(transport, "ATE0") // Echo off
            sendRawInternal(transport, "ATL0") // Linefeeds off
            sendRawInternal(transport, "ATS0") // Spaces off for compact parsing
            sendRawInternal(transport, "ATH1") // Headers on for multi-ECU safety
            sendRawInternal(transport, "ATSP${preferredProtocol.atCode}")

            _state.value = ConnectionState.Initializing(
                stepDescriptionTh = "กำลังตรวจสอบแรงดันไฟและโปรโตคอลรถ...",
                stepDescriptionEn = "Checking supply voltage and vehicle protocol..."
            )

            val voltageResp = sendRawInternal(transport, "ATRV")
            val voltage = if (voltageResp is ElmResponse.Success) {
                parseVoltage(voltageResp.lines.firstOrNull().orEmpty())
            } else null

            val info = AdapterInfo(
                deviceName = transport.deviceName,
                transportType = transport.transportType,
                firmwareVersion = firmware.trim(),
                protocol = preferredProtocol,
                adapterSupplyVoltage = voltage,
                isSimulated = transport.transportType == TransportType.DEMO
            )

            _state.value = ConnectionState.Connected(
                adapterInfo = info,
                quality = ConnectionQuality.GOOD,
                avgLatencyMs = averageLatency()
            )
            Result.success(info)
        } catch (ce: CancellationException) {
            safeDisconnectQuietly(transport)
            _state.value = ConnectionState.Disconnected
            throw ce
        } catch (e: Exception) {
            safeDisconnectQuietly(transport)
            _state.value = ConnectionState.Error(
                messageTh = "เชื่อมต่อไม่สำเร็จ: ${e.message ?: "ไม่ทราบสาเหตุ"}",
                messageEn = "Connection failed: ${e.message ?: "Unknown error"}",
                recoverable = true
            )
            Result.failure(e)
        }
    }

    suspend fun executeCommand(
        command: String,
        timeoutMs: Long = commandTimeoutMs,
        allowRetry: Boolean = true
    ): ElmResponse {
        val transport = activeTransport
        if (transport == null || !transport.isConnected) {
            if (_state.value !is ConnectionState.Error) {
                _state.value = ConnectionState.Disconnected
            }
            return ElmResponse.UnableToConnect
        }

        return commandMutex.withLock {
            var attempt = 0
            var lastResponse: ElmResponse = ElmResponse.Malformed("", "No attempt made")
            val attemptsAllowed = if (allowRetry) maxRetries + 1 else 1

            while (attempt < attemptsAllowed) {
                if (attempt > 0) {
                    delay(baseBackoffMs * (1L shl (attempt - 1)))
                }
                attempt++

                val start = System.currentTimeMillis()
                try {
                    val raw = transport.sendAndReceive(command, timeoutMs)
                    val elapsed = System.currentTimeMillis() - start
                    recordLatency(elapsed)
                    recentCommands++

                    val parsed = Elm327ResponseParser.parse(raw, command)
                    lastResponse = parsed

                    when (parsed) {
                        is ElmResponse.Searching -> {
                            // ECU is still searching; brief pause before retry
                            delay(350L)
                            continue
                        }
                        is ElmResponse.BufferFull, is ElmResponse.Stopped -> {
                            recentErrors++
                            continue
                        }
                        is ElmResponse.Success,
                        is ElmResponse.NoData,
                        is ElmResponse.NegativeEcuResponse,
                        is ElmResponse.UnknownCommand,
                        is ElmResponse.UnableToConnect,
                        is ElmResponse.CanError -> {
                            if (parsed is ElmResponse.CanError) recentErrors++
                            updateQualityIfConnected()
                            return@withLock parsed
                        }
                        is ElmResponse.Malformed -> {
                            recentErrors++
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (te: TransportTimeoutException) {
                    recentErrors++
                    lastResponse = ElmResponse.Malformed("", "Timeout after ${timeoutMs}ms")
                } catch (de: TransportDisconnectedException) {
                    _state.value = ConnectionState.Error(
                        messageTh = "การเชื่อมต่อหลุด: ${de.message}",
                        messageEn = "Connection lost: ${de.message}",
                        recoverable = true
                    )
                    return@withLock ElmResponse.UnableToConnect
                } catch (e: Exception) {
                    recentErrors++
                    lastResponse = ElmResponse.Malformed("", e.message ?: "Transport error")
                }
            }
            updateQualityIfConnected()
            lastResponse
        }
    }

    suspend fun disconnect() {
        val transport = activeTransport
        activeTransport = null
        if (transport != null) {
            safeDisconnectQuietly(transport)
        }
        _state.value = ConnectionState.Disconnected
    }

    private suspend fun sendRawInternal(
        transport: ObdTransport,
        command: String,
        timeoutMs: Long = commandTimeoutMs
    ): ElmResponse {
        val raw = transport.sendAndReceive(command, timeoutMs)
        return Elm327ResponseParser.parse(raw, command)
    }

    private fun parseVoltage(text: String): Double? {
        val match = Regex("""(\d+(?:\.\d+)?)""").find(text) ?: return null
        return match.groupValues[1].toDoubleOrNull()
    }

    private fun recordLatency(ms: Long) {
        if (latencyWindow.size >= 16) latencyWindow.removeFirst()
        latencyWindow.addLast(ms)
    }

    private fun averageLatency(): Long {
        if (latencyWindow.isEmpty()) return 0L
        return latencyWindow.sum() / latencyWindow.size
    }

    private fun updateQualityIfConnected() {
        val current = _state.value as? ConnectionState.Connected ?: return
        val avg = averageLatency()
        val errorRatio = if (recentCommands == 0) 0.0 else recentErrors.toDouble() / recentCommands
        val quality = when {
            errorRatio > 0.25 || avg > 1500 -> ConnectionQuality.POOR
            errorRatio > 0.10 || avg > 700 -> ConnectionQuality.FAIR
            avg > 250 -> ConnectionQuality.GOOD
            else -> ConnectionQuality.EXCELLENT
        }
        _state.value = current.copy(quality = quality, avgLatencyMs = avg)
    }

    private suspend fun safeDisconnectQuietly(transport: ObdTransport) {
        try {
            transport.disconnect()
        } catch (_: Exception) {
        }
    }
}
