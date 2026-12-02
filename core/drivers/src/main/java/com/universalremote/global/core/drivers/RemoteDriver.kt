package com.universalremote.global.core.drivers

import com.universalremote.global.core.ir.IrCommandSpec
import com.universalremote.global.core.ir.IrSignalEncoder
import com.universalremote.global.core.ir.IrTransmitResult
import com.universalremote.global.core.ir.IrTransmitter
import java.util.concurrent.ConcurrentHashMap

/**
 * Payload resolved from the database for a specific RemoteKey.
 */
data class KeyPayload(
    val key: RemoteKey,
    val irSpec: IrCommandSpec? = null,
    val networkCommand: String? = null,
    val hidUsageCode: Int? = null
)

/**
 * Extensible Plug-in / Driver interface.
 * New TV brands, Smart TV Wi-Fi protocols, or Bluetooth profiles can be added
 * by implementing RemoteDriver and registering it in DriverRegistry without touching UI code.
 */
interface RemoteDriver {
    val driverId: String
    val transportType: TransportType
    val supportedProtocolIds: Set<String>

    fun isAvailableOnDevice(): Boolean
    suspend fun connect(endpoint: TargetDeviceEndpoint): DriverResult
    suspend fun disconnect(endpoint: TargetDeviceEndpoint)
    suspend fun sendKey(endpoint: TargetDeviceEndpoint, payload: KeyPayload): DriverResult
}

/**
 * Central plug-in registry for all active control drivers (IR, Wi-Fi, Bluetooth).
 */
class DriverRegistry {
    private val driversById = ConcurrentHashMap<String, RemoteDriver>()

    fun register(driver: RemoteDriver) {
        driversById[driver.driverId] = driver
    }

    fun unregister(driverId: String) {
        driversById.remove(driverId)
    }

    fun resolve(transportType: TransportType, protocolId: String): RemoteDriver? {
        return driversById.values.firstOrNull { driver ->
            driver.transportType == transportType &&
                (driver.supportedProtocolIds.contains("*") ||
                    driver.supportedProtocolIds.any { it.equals(protocolId, ignoreCase = true) })
        }
    }

    fun listRegisteredDrivers(): List<RemoteDriver> = driversById.values.toList()
}

/**
 * Phase 1 Concrete Driver: Infrared (IR) Blaster Driver.
 */
class IrRemoteDriver(
    private val irTransmitter: IrTransmitter
) : RemoteDriver {
    override val driverId: String = "driver_ir_blaster"
    override val transportType: TransportType = TransportType.IR
    override val supportedProtocolIds: Set<String> = setOf("*")

    private var toggleState = false

    override fun isAvailableOnDevice(): Boolean = irTransmitter.hasIrEmitter()

    override suspend fun connect(endpoint: TargetDeviceEndpoint): DriverResult {
        return if (isAvailableOnDevice()) {
            DriverResult.Success
        } else {
            DriverResult.HardwareUnavailable("This Android device does not have a built-in IR Blaster.")
        }
    }

    override suspend fun disconnect(endpoint: TargetDeviceEndpoint) = Unit

    override suspend fun sendKey(endpoint: TargetDeviceEndpoint, payload: KeyPayload): DriverResult {
        if (!isAvailableOnDevice()) {
            return DriverResult.HardwareUnavailable("IR Blaster hardware not available on this phone.")
        }
        val irSpec = payload.irSpec
            ?: return DriverResult.Error("No IR code defined for key ${payload.key}")

        toggleState = !toggleState
        return try {
            val signal = IrSignalEncoder.encode(irSpec.copy(toggleBit = toggleState))
            when (val res = irTransmitter.transmit(signal)) {
                is IrTransmitResult.Success -> DriverResult.Success
                is IrTransmitResult.NoIrHardware -> DriverResult.HardwareUnavailable("IR Blaster not found.")
                is IrTransmitResult.UnsupportedFrequency -> DriverResult.Error(
                    "Phone IR hardware does not support ${res.requestedHz} Hz."
                )
                is IrTransmitResult.Failure -> DriverResult.Error(res.reason, res.cause)
            }
        } catch (e: Exception) {
            DriverResult.Error("Failed to encode IR signal: ${e.message}", e)
        }
    }
}
