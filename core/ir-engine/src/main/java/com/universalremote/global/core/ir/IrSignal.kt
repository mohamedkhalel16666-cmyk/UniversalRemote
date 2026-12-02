package com.universalremote.global.core.ir

/**
 * Encoded IR signal ready for Android ConsumerIrManager.transmit().
 *
 * @property carrierFrequencyHz Carrier frequency in Hz (typically 36000..40000 Hz).
 * @property patternMicros Alternating mark/space durations in microseconds.
 */
data class IrSignal(
    val carrierFrequencyHz: Int,
    val patternMicros: IntArray
) {
    init {
        require(carrierFrequencyHz in 20_000..60_000) {
            "Carrier frequency out of safe consumer IR range: $carrierFrequencyHz Hz"
        }
        require(patternMicros.isNotEmpty()) {
            "IR timing pattern cannot be empty"
        }
        require(patternMicros.all { it > 0 }) {
            "All IR timing intervals must be positive microseconds"
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IrSignal) return false
        return carrierFrequencyHz == other.carrierFrequencyHz &&
            patternMicros.contentEquals(other.patternMicros)
    }

    override fun hashCode(): Int {
        var result = carrierFrequencyHz
        result = 31 * result + patternMicros.contentHashCode()
        return result
    }
}

/**
 * High-level IR command specification stored in the database and passed to IrSignalEncoder.
 */
data class IrCommandSpec(
    val protocol: IrProtocol,
    val address: Int = 0,
    val command: Int = 0,
    val subDevice: Int = 0,
    val frequencyOverrideHz: Int? = null,
    val prontoHex: String? = null,
    val rawPatternMicros: IntArray? = null,
    val toggleBit: Boolean = false
)
