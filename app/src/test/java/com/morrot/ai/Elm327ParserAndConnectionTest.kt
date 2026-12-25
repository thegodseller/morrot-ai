package com.morrot.ai

import com.morrot.ai.connection.ConnectionState
import com.morrot.ai.connection.DemoScenario
import com.morrot.ai.connection.DemoTransport
import com.morrot.ai.connection.Elm327ConnectionManager
import com.morrot.ai.connection.Elm327ResponseParser
import com.morrot.ai.connection.ElmResponse
import com.morrot.ai.connection.ObdTransport
import com.morrot.ai.connection.TransportTimeoutException
import com.morrot.ai.connection.TransportType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class Elm327ParserAndConnectionTest {

    @Test
    fun `parses standard ELM327 error tokens and negative ECU responses`() {
        assertEquals(ElmResponse.NoData, Elm327ResponseParser.parse("NO DATA\r\n>", "0105"))
        assertEquals(ElmResponse.Stopped, Elm327ResponseParser.parse("STOPPED\r>", "010C"))
        assertEquals(ElmResponse.Searching, Elm327ResponseParser.parse("SEARCHING...\r>", "0100"))
        assertEquals(ElmResponse.UnableToConnect, Elm327ResponseParser.parse("UNABLE TO CONNECT\r>", "0100"))
        assertEquals(ElmResponse.CanError, Elm327ResponseParser.parse("CAN ERROR\r>", "0100"))
        assertEquals(ElmResponse.BufferFull, Elm327ResponseParser.parse("BUFFER FULL\r>", "0100"))
        assertEquals(ElmResponse.UnknownCommand, Elm327ResponseParser.parse("?\r>", "ATXYZ"))

        val neg = Elm327ResponseParser.parse("7E8 03 7F 01 12\r>", "0199")
        assertTrue(neg is ElmResponse.NegativeEcuResponse)
        assertEquals("01", (neg as ElmResponse.NegativeEcuResponse).serviceId)
        assertEquals("12", neg.nrc)

        val malformed = Elm327ResponseParser.parse("GARBAGE_XYZ\r>", "010C")
        assertTrue(malformed is ElmResponse.Malformed)
    }

    @Test
    fun `parses multi-ECU CAN responses cleanly`() {
        val raw = "7E8 04 41 0C 0C 80\r\n7E9 04 41 0C 0C 84\r\n>"
        val parsed = Elm327ResponseParser.parse(raw, "010C")
        assertTrue(parsed is ElmResponse.Success)
        assertEquals(2, (parsed as ElmResponse.Success).lines.size)
    }

    @Test
    fun `command queue serializes concurrent requests without overlap`() = runTest {
        val inFlight = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)

        val transport = object : ObdTransport {
            override val transportType = TransportType.DEMO
            override val deviceName = "ConcurrencyTest"
            override var isConnected = false
            override suspend fun connect() { isConnected = true }
            override suspend fun disconnect() { isConnected = false }
            override suspend fun sendAndReceive(command: String, timeoutMs: Long): String {
                val cur = inFlight.incrementAndGet()
                maxConcurrent.updateAndGet { maxOf(it, cur) }
                delay(20)
                inFlight.decrementAndGet()
                return when (command) {
                    "ATZ" -> "ELM327 v2.3\r>"
                    "ATRV" -> "13.8V\r>"
                    "ATE0", "ATL0", "ATS0", "ATH1", "ATSP0" -> "OK\r>"
                    else -> "7E8 04 41 0C 0C 80\r>"
                }
            }
        }

        val mgr = Elm327ConnectionManager()
        mgr.connect(transport)
        assertTrue(mgr.state.value is ConnectionState.Connected)

        val jobs = (1..6).map {
            async { mgr.executeCommand("010C") }
        }
        jobs.awaitAll()
        assertEquals(1, maxConcurrent.get())
    }

    @Test
    fun `bounded retry recovers from transient timeout`() = runTest {
        var calls = 0
        val transport = object : ObdTransport {
            override val transportType = TransportType.DEMO
            override val deviceName = "RetryTest"
            override var isConnected = false
            override suspend fun connect() { isConnected = true }
            override suspend fun disconnect() { isConnected = false }
            override suspend fun sendAndReceive(command: String, timeoutMs: Long): String {
                if (command == "ATZ") return "ELM327 v2.3\r>"
                if (command == "ATRV") return "13.5V\r>"
                if (command.startsWith("AT")) return "OK\r>"
                calls++
                if (calls == 1) throw TransportTimeoutException("Timed out")
                return "7E8 03 41 05 7D\r>"
            }
        }

        val mgr = Elm327ConnectionManager(maxRetries = 2, baseBackoffMs = 10L)
        mgr.connect(transport)
        val resp = mgr.executeCommand("0105")
        assertTrue(resp is ElmResponse.Success)
        assertEquals(2, calls)
    }

    @Test
    fun `demo adapter disconnect transitions state to Error`() = runTest {
        val demo = DemoTransport(DemoScenario.ADAPTER_DISCONNECT, simulatedLatencyMs = 0L)
        val mgr = Elm327ConnectionManager()
        mgr.connect(demo)
        repeat(4) {
            mgr.executeCommand("010C")
        }
        assertTrue(mgr.state.value is ConnectionState.Error)
    }
}
