package com.universalremote.global.core.ir

/**
 * Supported Infrared (IR) modulation protocols with standard carrier frequencies.
 */
enum class IrProtocol(val defaultFrequencyHz: Int) {
    NEC(38_000),
    NEC_EXT(38_000),
    SAMSUNG32(38_000),
    RC5(36_000),
    RC6(36_000),
    SONY_SIRC_12(40_000),
    SONY_SIRC_15(40_000),
    SONY_SIRC_20(40_000),
    PANASONIC_KASEIKYO(37_000),
    JVC(38_000),
    PRONTO_HEX(38_000),
    RAW(38_000);

    companion object {
        fun fromNameOrNull(name: String): IrProtocol? =
            entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    }
}
