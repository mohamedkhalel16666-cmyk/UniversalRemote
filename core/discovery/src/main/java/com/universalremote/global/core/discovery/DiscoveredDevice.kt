package com.universalremote.global.core.discovery

import com.universalremote.global.core.drivers.TransportType

data class DiscoveredDevice(
    val id: String,
    val displayName: String,
    val hostAddress: String,
    val port: Int,
    val transportType: TransportType,
    val detectedProtocolId: String,
    val manufacturerHint: String,
    val discoverySource: String // "mDNS", "SSDP", "BLUETOOTH"
)
