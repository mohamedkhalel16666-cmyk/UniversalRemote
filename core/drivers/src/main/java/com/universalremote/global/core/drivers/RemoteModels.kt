package com.universalremote.global.core.drivers

enum class TransportType {
    IR,
    WIFI,
    BLUETOOTH_HID
}

enum class DeviceCategory {
    TV,
    DISPLAY_MONITOR,
    SATELLITE_RECEIVER,
    ANDROID_TV,
    IPTV_BOX
}

enum class VerificationLevel {
    VERIFIED,
    COMMUNITY_TESTED,
    PROTOCOL_FALLBACK
}

enum class RemoteKey {
    POWER, POWER_ON, POWER_OFF, INPUT_SOURCE,
    MUTE, VOL_UP, VOL_DOWN,
    CH_UP, CH_DOWN,
    NUM_0, NUM_1, NUM_2, NUM_3, NUM_4, NUM_5, NUM_6, NUM_7, NUM_8, NUM_9,
    DPAD_UP, DPAD_DOWN, DPAD_LEFT, DPAD_RIGHT, OK,
    MENU, HOME, BACK, EXIT, SETTINGS,
    PLAY, PAUSE, PLAY_PAUSE, STOP, REWIND, FAST_FORWARD, RECORD,
    // Satellite Receiver specific keys
    SAT, EPG, INFO, FAV, RECALL, AUDIO, SUBTITLE, TV_RADIO,
    RED, GREEN, YELLOW, BLUE
}

data class TargetDeviceEndpoint(
    val profileId: String,
    val transportType: TransportType,
    val protocolId: String,
    val hostAddress: String? = null,
    val port: Int? = null,
    val bluetoothAddress: String? = null,
    val authToken: String? = null
)

sealed interface DriverResult {
    data object Success : DriverResult
    data class PairingRequired(val instructions: String) : DriverResult
    data class HardwareUnavailable(val message: String) : DriverResult
    data class Error(val message: String, val cause: Throwable? = null) : DriverResult
}
