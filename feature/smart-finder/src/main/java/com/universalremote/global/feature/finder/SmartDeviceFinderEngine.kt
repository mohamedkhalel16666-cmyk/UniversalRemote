package com.universalremote.global.feature.finder

import com.universalremote.global.core.database.DeviceProfileDao
import com.universalremote.global.core.database.DeviceProfileEntity
import com.universalremote.global.core.database.KeyCodeEntity
import com.universalremote.global.core.drivers.DriverRegistry
import com.universalremote.global.core.drivers.DriverResult
import com.universalremote.global.core.drivers.KeyPayload
import com.universalremote.global.core.drivers.RemoteKey
import com.universalremote.global.core.drivers.TargetDeviceEndpoint
import com.universalremote.global.core.drivers.TransportType
import com.universalremote.global.core.ir.IrCommandSpec
import com.universalremote.global.core.ir.IrProtocol

data class FinderCandidate(
    val profile: DeviceProfileEntity,
    val isProtocolFallbackSuggestion: Boolean
)

data class SmartFinderSession(
    val brandId: String,
    val category: String,
    val candidates: List<FinderCandidate>,
    val currentIndex: Int = 0
) {
    val currentCandidate: FinderCandidate? get() = candidates.getOrNull(currentIndex)
    val hasNext: Boolean get() = currentIndex + 1 < candidates.size
}

/**
 * Implements the 6-step Smart Device Finder workflow:
 * 1. User picks device category & brand (or model query).
 * 2. Loads verified brand profiles ordered by priorityRank.
 * 3. If exact model is not found, appends protocol-family fallback suggestions clearly marked
 *    as non-guaranteed (isProtocolFallbackSuggestion = true).
 * 4. Tests control codes sequentially (POWER / VOL_UP / MUTE) and awaits user confirmation.
 */
class SmartDeviceFinderEngine(
    private val profileDao: DeviceProfileDao,
    private val driverRegistry: DriverRegistry
) {

    suspend fun startSession(brandId: String, category: String): SmartFinderSession {
        val directProfiles = profileDao.getProfilesForFinder(brandId, category)
        val candidates = directProfiles.map {
            FinderCandidate(
                profile = it,
                isProtocolFallbackSuggestion = it.verificationLevel == "PROTOCOL_FALLBACK"
            )
        }.toMutableList()

        // If no direct profile exists for this brand/category, suggest protocol-family fallbacks honestly
        if (candidates.isEmpty()) {
            val defaultProtocol = if (category == "SATELLITE_RECEIVER") "NEC" else "NEC"
            val fallbacks = profileDao.getFallbackProfilesByProtocol(defaultProtocol, category)
            fallbacks.forEach { fb ->
                candidates.add(FinderCandidate(profile = fb, isProtocolFallbackSuggestion = true))
            }
        }

        return SmartFinderSession(brandId = brandId, category = category, candidates = candidates)
    }

    suspend fun testKeyOnCandidate(candidate: FinderCandidate, key: RemoteKey = RemoteKey.POWER): DriverResult {
        val profile = candidate.profile
        val transport = runCatching { TransportType.valueOf(profile.transportType) }.getOrDefault(TransportType.IR)
        val driver = driverRegistry.resolve(transport, profile.protocol)
            ?: return DriverResult.Error("No driver registered for ${profile.transportType}/${profile.protocol}")

        val keyEntity = profileDao.getKey(profile.profileId, key.name)
            ?: return DriverResult.Error("Key ${key.name} not found in profile ${profile.profileId}")

        val endpoint = TargetDeviceEndpoint(
            profileId = profile.profileId,
            transportType = transport,
            protocolId = profile.protocol
        )
        return driver.sendKey(endpoint, keyEntity.toKeyPayload(profile, key))
    }

    fun nextCandidate(session: SmartFinderSession): SmartFinderSession {
        return if (session.hasNext) session.copy(currentIndex = session.currentIndex + 1) else session
    }

    companion object {
        fun KeyCodeEntity.toKeyPayload(profile: DeviceProfileEntity, key: RemoteKey): KeyPayload {
            val protocol = IrProtocol.fromNameOrNull(protocolOverride ?: profile.protocol)
            val irSpec = if (protocol != null && (addressHex != null || prontoHex != null || rawPatternCsv != null)) {
                IrCommandSpec(
                    protocol = protocol,
                    address = parseHex(addressHex),
                    command = parseHex(commandHex),
                    subDevice = parseHex(subDeviceHex),
                    frequencyOverrideHz = profile.carrierFrequencyHz,
                    prontoHex = prontoHex,
                    rawPatternMicros = rawPatternCsv?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.toIntArray()
                )
            } else null

            return KeyPayload(
                key = key,
                irSpec = irSpec,
                networkCommand = networkCommand
            )
        }

        private fun parseHex(value: String?): Int {
            if (value.isNullOrBlank()) return 0
            return value.trim().removePrefix("0x").removePrefix("0X").toIntOrNull(16) ?: 0
        }
    }
}
