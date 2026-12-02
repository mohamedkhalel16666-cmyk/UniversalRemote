package com.universalremote.global.core.ir

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IrSignalEncoderTest {

    @Test
    fun encodeNec_lgPower_produces67IntervalsAt38kHz() {
        val signal = IrSignalEncoder.encode(
            IrCommandSpec(protocol = IrProtocol.NEC, address = 0x04, command = 0x08)
        )
        assertEquals(38_000, signal.carrierFrequencyHz)
        assertEquals(9000, signal.patternMicros[0])
        assertEquals(4500, signal.patternMicros[1])
        assertEquals(67, signal.patternMicros.size)
    }

    @Test
    fun encodeSamsung32_power_produces67IntervalsAt38kHz() {
        val signal = IrSignalEncoder.encode(
            IrCommandSpec(protocol = IrProtocol.SAMSUNG32, address = 0x0707, command = 0x02)
        )
        assertEquals(38_000, signal.carrierFrequencyHz)
        assertEquals(4500, signal.patternMicros[0])
        assertEquals(4500, signal.patternMicros[1])
        assertEquals(67, signal.patternMicros.size)
    }

    @Test
    fun encodeSonySirc12_power_repeatsThreeFramesAt40kHz() {
        val signal = IrSignalEncoder.encode(
            IrCommandSpec(protocol = IrProtocol.SONY_SIRC_12, address = 0x01, command = 0x15)
        )
        assertEquals(40_000, signal.carrierFrequencyHz)
        assertEquals(2400, signal.patternMicros[0])
        assertEquals((12 + 1) * 2 * 3, signal.patternMicros.size)
    }

    @Test
    fun encodeRc6_philipsPower_uses36kHz() {
        val signal = IrSignalEncoder.encode(
            IrCommandSpec(protocol = IrProtocol.RC6, address = 0x00, command = 0x0C, toggleBit = true)
        )
        assertEquals(36_000, signal.carrierFrequencyHz)
        assertTrue(signal.patternMicros[0] >= 2600)
    }
}
