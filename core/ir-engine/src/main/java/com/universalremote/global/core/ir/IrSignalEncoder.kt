package com.universalremote.global.core.ir

import kotlin.math.roundToInt

/**
 * Pure-Kotlin IR protocol timing encoder producing microsecond mark/space arrays
 * compatible with Android ConsumerIrManager.
 */
object IrSignalEncoder {

    fun encode(spec: IrCommandSpec): IrSignal {
        val freq = spec.frequencyOverrideHz ?: spec.protocol.defaultFrequencyHz
        return when (spec.protocol) {
            IrProtocol.NEC -> encodeNec(spec.address, spec.command, extendedAddress = false, freq)
            IrProtocol.NEC_EXT -> encodeNec(spec.address, spec.command, extendedAddress = true, freq)
            IrProtocol.SAMSUNG32 -> encodeSamsung32(spec.address, spec.command, freq)
            IrProtocol.SONY_SIRC_12 -> encodeSonySirc(spec.address, spec.command, totalBits = 12, freq)
            IrProtocol.SONY_SIRC_15 -> encodeSonySirc(spec.address, spec.command, totalBits = 15, freq)
            IrProtocol.SONY_SIRC_20 -> encodeSonySirc(spec.address, spec.command, totalBits = 20, freq)
            IrProtocol.RC5 -> encodeRc5(spec.address, spec.command, spec.toggleBit, freq)
            IrProtocol.RC6 -> encodeRc6Mode0(spec.address, spec.command, spec.toggleBit, freq)
            IrProtocol.JVC -> encodeJvc(spec.address, spec.command, freq)
            IrProtocol.PANASONIC_KASEIKYO -> encodePanasonic(spec.address, spec.subDevice, spec.command, freq)
            IrProtocol.PRONTO_HEX -> decodeProntoHex(
                requireNotNull(spec.prontoHex) { "prontoHex is required for PRONTO_HEX protocol" }
            )
            IrProtocol.RAW -> IrSignal(
                carrierFrequencyHz = freq,
                patternMicros = requireNotNull(spec.rawPatternMicros) { "rawPatternMicros is required for RAW protocol" }
            )
        }
    }

    /**
     * NEC / NEC Extended (38 kHz, LSB first):
     * Leader: 9000us mark, 4500us space.
     * Bit 0: 562us mark, 562us space. Bit 1: 562us mark, 1687us space.
     * Stop bit: 562us mark.
     */
    private fun encodeNec(address: Int, command: Int, extendedAddress: Boolean, freqHz: Int): IrSignal {
        val pattern = ArrayList<Int>(68)
        pattern.add(9000)
        pattern.add(4500)

        val addrLow = address and 0xFF
        val addrHigh = if (extendedAddress) (address shr 8) and 0xFF else addrLow.inv() and 0xFF
        val cmdLow = command and 0xFF
        val cmdInv = cmdLow.inv() and 0xFF

        appendPulseDistanceByteLsb(pattern, addrLow, mark = 562, zeroSpace = 562, oneSpace = 1687)
        appendPulseDistanceByteLsb(pattern, addrHigh, mark = 562, zeroSpace = 562, oneSpace = 1687)
        appendPulseDistanceByteLsb(pattern, cmdLow, mark = 562, zeroSpace = 562, oneSpace = 1687)
        appendPulseDistanceByteLsb(pattern, cmdInv, mark = 562, zeroSpace = 562, oneSpace = 1687)
        pattern.add(562) // Stop bit

        return IrSignal(freqHz, pattern.toIntArray())
    }

    /**
     * Samsung32 (38 kHz, LSB first):
     * Leader: 4500us mark, 4500us space.
     * Frame: 8-bit addr, 8-bit addr (or high byte if 16-bit), 8-bit cmd, 8-bit ~cmd.
     */
    private fun encodeSamsung32(address: Int, command: Int, freqHz: Int): IrSignal {
        val pattern = ArrayList<Int>(68)
        pattern.add(4500)
        pattern.add(4500)

        val addrLow = address and 0xFF
        val addrHigh = if (address > 0xFF) (address shr 8) and 0xFF else addrLow
        val cmdLow = command and 0xFF
        val cmdInv = cmdLow.inv() and 0xFF

        appendPulseDistanceByteLsb(pattern, addrLow, mark = 560, zeroSpace = 560, oneSpace = 1690)
        appendPulseDistanceByteLsb(pattern, addrHigh, mark = 560, zeroSpace = 560, oneSpace = 1690)
        appendPulseDistanceByteLsb(pattern, cmdLow, mark = 560, zeroSpace = 560, oneSpace = 1690)
        appendPulseDistanceByteLsb(pattern, cmdInv, mark = 560, zeroSpace = 560, oneSpace = 1690)
        pattern.add(560)

        return IrSignal(freqHz, pattern.toIntArray())
    }

    /**
     * Sony SIRC 12/15/20-bit (40 kHz, LSB first, pulse-width modulation).
     * Sony receivers require 3 consecutive frames separated by a 45ms frame period.
     */
    private fun encodeSonySirc(address: Int, command: Int, totalBits: Int, freqHz: Int): IrSignal {
        val addrBits = totalBits - 7
        val singleFrame = ArrayList<Int>((totalBits + 1) * 2)
        singleFrame.add(2400)
        singleFrame.add(600)

        for (i in 0 until 7) {
            val bit = (command shr i) and 1
            singleFrame.add(if (bit == 1) 1200 else 600)
            singleFrame.add(600)
        }
        for (i in 0 until addrBits) {
            val bit = (address shr i) and 1
            singleFrame.add(if (bit == 1) 1200 else 600)
            singleFrame.add(600)
        }

        val frameDuration = singleFrame.sum()
        val gap = (45_000 - frameDuration).coerceAtLeast(10_000)

        val fullPattern = ArrayList<Int>(singleFrame.size * 3)
        repeat(3) { idx ->
            fullPattern.addAll(singleFrame)
            if (idx < 2) {
                // Replace trailing 600us space with inter-frame gap
                fullPattern[fullPattern.lastIndex] = gap
            }
        }
        return IrSignal(freqHz, fullPattern.toIntArray())
    }

    /**
     * Philips RC5 (36 kHz, Manchester Bi-Phase, MSB first, 14 bits total).
     * Half-bit unit = 889us.
     * Bit 1 = Space -> Mark; Bit 0 = Mark -> Space.
     */
    private fun encodeRc5(address: Int, command: Int, toggle: Boolean, freqHz: Int): IrSignal {
        val unit = 889
        val s1 = 1
        val s2 = if ((command and 0x40) != 0) 0 else 1 // RC5X extended field bit (inverted)
        val t = if (toggle) 1 else 0
        val bits = IntArray(14)
        bits[0] = s1
        bits[1] = s2
        bits[2] = t
        for (i in 0 until 5) bits[3 + i] = (address shr (4 - i)) and 1
        for (i in 0 until 6) bits[8 + i] = (command shr (5 - i)) and 1

        val halfBits = ArrayList<Boolean>(28) // true = Mark, false = Space
        for (bit in bits) {
            if (bit == 1) {
                halfBits.add(false)
                halfBits.add(true)
            } else {
                halfBits.add(true)
                halfBits.add(false)
            }
        }
        // Trim leading space since IR transmitter always starts on a mark
        if (halfBits.isNotEmpty() && !halfBits.first()) {
            halfBits.removeAt(0)
        }
        return IrSignal(freqHz, compressHalfBits(halfBits, unit))
    }

    /**
     * Philips RC6 Mode 0 (36 kHz, Manchester Bi-Phase, MSB first).
     * Leader: 2666us mark, 889us space. Half-bit unit = 444us.
     * Bit 1 = Mark -> Space; Bit 0 = Space -> Mark. Trailer bit is double width (889us).
     */
    private fun encodeRc6Mode0(address: Int, command: Int, toggle: Boolean, freqHz: Int): IrSignal {
        val unit = 444
        val halfBits = ArrayList<Boolean>(64)
        // Leader: 6T mark, 2T space
        repeat(6) { halfBits.add(true) }
        repeat(2) { halfBits.add(false) }

        fun addRc6Bit(bit: Int, doubleWidth: Boolean = false) {
            val count = if (doubleWidth) 2 else 1
            if (bit == 1) {
                repeat(count) { halfBits.add(true) }
                repeat(count) { halfBits.add(false) }
            } else {
                repeat(count) { halfBits.add(false) }
                repeat(count) { halfBits.add(true) }
            }
        }

        // Start bit (1), Mode 0 (0, 0, 0), Trailer/Toggle (double width)
        addRc6Bit(1)
        addRc6Bit(0)
        addRc6Bit(0)
        addRc6Bit(0)
        addRc6Bit(if (toggle) 1 else 0, doubleWidth = true)

        for (i in 7 downTo 0) addRc6Bit((address shr i) and 1)
        for (i in 7 downTo 0) addRc6Bit((command shr i) and 1)

        return IrSignal(freqHz, compressHalfBits(halfBits, unit))
    }

    /**
     * JVC (38 kHz, LSB first): 8400/4200 leader, 8-bit address + 8-bit command.
     */
    private fun encodeJvc(address: Int, command: Int, freqHz: Int): IrSignal {
        val pattern = ArrayList<Int>(36)
        pattern.add(8400)
        pattern.add(4200)
        appendPulseDistanceByteLsb(pattern, address and 0xFF, mark = 525, zeroSpace = 525, oneSpace = 1575)
        appendPulseDistanceByteLsb(pattern, command and 0xFF, mark = 525, zeroSpace = 525, oneSpace = 1575)
        pattern.add(525)
        return IrSignal(freqHz, pattern.toIntArray())
    }

    /**
     * Panasonic / Kaseikyo 48-bit (37 kHz, LSB first).
     * OEM ID fixed for Panasonic: 0x02, 0x20.
     */
    private fun encodePanasonic(device: Int, subDevice: Int, function: Int, freqHz: Int): IrSignal {
        val pattern = ArrayList<Int>(100)
        pattern.add(3500)
        pattern.add(1750)

        val b0 = 0x02
        val b1 = 0x20
        val b2 = device and 0xFF
        val b3 = subDevice and 0xFF
        val b4 = function and 0xFF
        val b5 = (b2 xor b3 xor b4) and 0xFF

        for (byteVal in intArrayOf(b0, b1, b2, b3, b4, b5)) {
            appendPulseDistanceByteLsb(pattern, byteVal, mark = 432, zeroSpace = 432, oneSpace = 1296)
        }
        pattern.add(432)
        return IrSignal(freqHz, pattern.toIntArray())
    }

    /**
     * Decodes standard Pronto Hex (format 0000) into Carrier Frequency + Microseconds array.
     */
    fun decodeProntoHex(prontoHex: String): IrSignal {
        val tokens = prontoHex.trim().split(Regex("\s+")).map { it.toInt(16) }
        require(tokens.size >= 6 && tokens[0] == 0x0000) {
            "Invalid Pronto Hex string: must start with 0000 and contain burst pairs"
        }
        val freqDivisor = tokens[1]
        require(freqDivisor > 0) { "Invalid Pronto frequency divisor" }

        val periodMicros = freqDivisor * 0.241246
        val frequencyHz = (1_000_000.0 / periodMicros).roundToInt()
        val burstData = tokens.subList(4, tokens.size)
        val pattern = IntArray(burstData.size) { idx ->
            (burstData[idx] * periodMicros).roundToInt().coerceAtLeast(1)
        }
        return IrSignal(frequencyHz, pattern)
    }

    private fun appendPulseDistanceByteLsb(
        out: MutableList<Int>,
        byteVal: Int,
        mark: Int,
        zeroSpace: Int,
        oneSpace: Int
    ) {
        for (bitIdx in 0 until 8) {
            out.add(mark)
            val bit = (byteVal shr bitIdx) and 1
            out.add(if (bit == 1) oneSpace else zeroSpace)
        }
    }

    private fun compressHalfBits(halfBits: List<Boolean>, unitMicros: Int): IntArray {
        val result = ArrayList<Int>()
        if (halfBits.isEmpty()) return intArrayOf()
        var current = halfBits[0]
        var count = 1
        for (i in 1 until halfBits.size) {
            if (halfBits[i] == current) {
                count++
            } else {
                result.add(count * unitMicros)
                current = halfBits[i]
                count = 1
            }
        }
        result.add(count * unitMicros)
        return result.toIntArray()
    }
}
