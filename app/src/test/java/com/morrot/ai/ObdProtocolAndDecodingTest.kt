package com.morrot.ai

import com.morrot.ai.connection.DemoScenario
import com.morrot.ai.connection.DemoTransport
import com.morrot.ai.connection.Elm327ConnectionManager
import com.morrot.ai.obd.ClearDtcResult
import com.morrot.ai.obd.DataQuality
import com.morrot.ai.obd.DtcCategory
import com.morrot.ai.obd.DtcDecoder
import com.morrot.ai.obd.ObdProtocolEngine
import com.morrot.ai.obd.PidRegistry
import com.morrot.ai.obd.SupportedPidBitmap
import com.morrot.ai.obd.UnitConverter
import com.morrot.ai.obd.UnitSystem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdProtocolAndDecodingTest {

    @Test
    fun `supported PID bitmap decodes 0100 block accurately`() {
        // BE 3E B8 11 -> 1011 1110 | 0011 1110 | 1011 1000 | 0001 0001
        val pids = SupportedPidBitmap.decode(0x00, listOf(0xBE, 0x3E, 0xB8, 0x11))
        assertTrue(0x01 in pids)
        assertTrue(0x0C in pids)
        assertTrue(0x0D in pids)
        assertTrue(0x20 in pids)
        assertFalse(0x02 in pids)
        assertTrue(SupportedPidBitmap.hasNextBlock(0x00, pids))
    }

    @Test
    fun `PID decoders and unit conversions compute accurate physical values`() {
        val rpm = PidRegistry.get(0x0C)!!.decoder(listOf(0x0C, 0x80))!!
        assertEquals(800.0, rpm, 0.01)

        val coolant = PidRegistry.get(0x05)!!.decoder(listOf(0x82))!!
        assertEquals(90.0, coolant, 0.01)

        val (tempF, unitF) = UnitConverter.convert(coolant, "°C", UnitSystem.IMPERIAL)
        assertEquals(194.0, tempF, 0.01)
        assertEquals("°F", unitF)

        val voltage = PidRegistry.get(0x42)!!.decoder(listOf(0x36, 0x9C))!!
        assertEquals(13.98, voltage, 0.01)
    }

    @Test
    fun `DTC decoder handles Mode 03, 07, 0A and ignores 0000 padding`() {
        val dtcs = DtcDecoder.decodeLines(
            listOf("7E8 06 43 02 03 00 04 20", "7E9 04 43 00 00 00"),
            DtcCategory.STORED
        )
        assertEquals(2, dtcs.size)
        assertEquals("P0300", dtcs[0].code)
        assertEquals("P0420", dtcs[1].code)
        assertTrue(dtcs[0].isGeneric)
    }

    @Test
    fun `protocol engine discovers PIDs, reads VIN, freeze frame, and guards Mode 04 clear`() = runTest {
        val demo = DemoTransport(DemoScenario.STORED_DTC, simulatedLatencyMs = 0L)
        val mgr = Elm327ConnectionManager()
        mgr.connect(demo)
        val engine = ObdProtocolEngine(mgr)

        val supported = engine.discoverSupportedPids()
        assertTrue(0x0C in supported)
        assertTrue(0x05 in supported)

        // Unsupported PID should return UNSUPPORTED, never 0
        val unsupported = engine.readPid(0x5E)
        assertEquals(DataQuality.UNSUPPORTED, unsupported.quality)
        assertEquals(null, unsupported.value)

        val dtcsBefore = engine.readAllDtcs()
        assertTrue(dtcsBefore.any { it.code == "P0300" })

        val freeze = engine.readFreezeFrame("P0300")
        assertNotNull(freeze.readings[0x0C])

        val vin = engine.readVin()
        assertEquals("MR0DEMO2026THAI01", vin)

        // Guarded clear blocks when moving or unconfirmed
        val blockedUnconfirmed = engine.clearDtcsGuarded(vehicleSpeedKmh = 0.0, explicitUserConfirmed = false)
        assertTrue(blockedUnconfirmed is ClearDtcResult.Blocked)

        val blockedMoving = engine.clearDtcsGuarded(vehicleSpeedKmh = 25.0, explicitUserConfirmed = true)
        assertTrue(blockedMoving is ClearDtcResult.Blocked)

        val cleared = engine.clearDtcsGuarded(vehicleSpeedKmh = 0.0, explicitUserConfirmed = true)
        assertTrue(cleared is ClearDtcResult.Success)
    }
}
