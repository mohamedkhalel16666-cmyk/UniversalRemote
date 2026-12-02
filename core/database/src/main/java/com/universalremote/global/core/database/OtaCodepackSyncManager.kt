package com.universalremote.global.core.database

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest

@Serializable
data class CodepackManifest(
    val schemaVersion: Int,
    val codepackVersion: String,
    val releasedAtIso: String,
    val packs: List<CodepackEntry>
)

@Serializable
data class CodepackEntry(
    val packId: String,
    val url: String,
    val sha256: String,
    val brandCount: Int,
    val profileCount: Int
)

@Serializable
data class CodepackPayload(
    val schemaVersion: Int,
    val packId: String,
    val version: String,
    val updatedAtIso: String,
    val brands: List<BrandDto>,
    val profiles: List<DeviceProfileDto>
)

@Serializable
data class BrandDto(
    val brandId: String,
    val nameEn: String,
    val nameAr: String,
    val categories: List<String>,
    val regionTag: String = "GLOBAL"
)

@Serializable
data class DeviceProfileDto(
    val profileId: String,
    val brandId: String,
    val deviceCategory: String,
    val modelNumber: String,
    val transportType: String,
    val protocol: String,
    val carrierFrequencyHz: Int? = null,
    val source: String,
    val verificationLevel: String,
    val compatibleModels: List<String>,
    val priorityRank: Int = 100,
    val updatedAtIso: String,
    val keys: List<KeyCodeDto>
)

@Serializable
data class KeyCodeDto(
    val remoteKey: String,
    val protocolOverride: String? = null,
    val addressHex: String? = null,
    val commandHex: String? = null,
    val subDeviceHex: String? = null,
    val prontoHex: String? = null,
    val rawPatternCsv: String? = null,
    val networkCommand: String? = null
)

sealed interface SyncResult {
    data class Success(val brandsImported: Int, val profilesImported: Int, val version: String) : SyncResult
    data class VerificationFailed(val packId: String) : SyncResult
    data class Error(val message: String, val cause: Throwable? = null) : SyncResult
}

/**
 * Handles Offline Seed Loading (from APK assets) AND Online OTA Database Updates
 * with SHA-256 integrity checks so new brands/models can be added without updating the APK.
 */
class OtaCodepackSyncManager(
    private val context: Context,
    private val database: UniversalRemoteDatabase,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun importBundledSeed(assetPath: String = "codepacks/core_verified_codepack_v1.json"): SyncResult =
        withContext(Dispatchers.IO) {
            try {
                val rawJson = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                val payload = json.decodeFromString<CodepackPayload>(rawJson)
                persistPayload(payload)
                SyncResult.Success(payload.brands.size, payload.profiles.size, payload.version)
            } catch (e: Exception) {
                SyncResult.Error("Failed to import bundled seed: ${e.message}", e)
            }
        }

    suspend fun syncFromManifestUrl(manifestUrl: String): SyncResult = withContext(Dispatchers.IO) {
        try {
            val manifestBody = fetchHttpsString(manifestUrl)
            val manifest = json.decodeFromString<CodepackManifest>(manifestBody)
            var totalBrands = 0
            var totalProfiles = 0

            for (entry in manifest.packs) {
                val packRaw = fetchHttpsString(entry.url)
                if (!sha256Hex(packRaw).equals(entry.sha256, ignoreCase = true)) {
                    return@withContext SyncResult.VerificationFailed(entry.packId)
                }
                val payload = json.decodeFromString<CodepackPayload>(packRaw)
                persistPayload(payload)
                totalBrands += payload.brands.size
                totalProfiles += payload.profiles.size
            }
            SyncResult.Success(totalBrands, totalProfiles, manifest.codepackVersion)
        } catch (e: Exception) {
            SyncResult.Error("OTA sync failed: ${e.message}", e)
        }
    }

    private suspend fun persistPayload(payload: CodepackPayload) {
        val brandEntities = payload.brands.map {
            BrandEntity(
                brandId = it.brandId,
                nameEn = it.nameEn,
                nameAr = it.nameAr,
                categoriesCsv = it.categories.joinToString(","),
                regionTag = it.regionTag
            )
        }
        val profileEntities = payload.profiles.map {
            DeviceProfileEntity(
                profileId = it.profileId,
                brandId = it.brandId,
                deviceCategory = it.deviceCategory,
                modelNumber = it.modelNumber,
                transportType = it.transportType,
                protocol = it.protocol,
                carrierFrequencyHz = it.carrierFrequencyHz,
                source = it.source,
                verificationLevel = it.verificationLevel,
                compatibleModelsCsv = it.compatibleModels.joinToString(","),
                priorityRank = it.priorityRank,
                updatedAtIso = it.updatedAtIso
            )
        }
        val keyEntities = payload.profiles.flatMap { profile ->
            profile.keys.map { key ->
                KeyCodeEntity(
                    profileId = profile.profileId,
                    remoteKey = key.remoteKey,
                    protocolOverride = key.protocolOverride,
                    addressHex = key.addressHex,
                    commandHex = key.commandHex,
                    subDeviceHex = key.subDeviceHex,
                    prontoHex = key.prontoHex,
                    rawPatternCsv = key.rawPatternCsv,
                    networkCommand = key.networkCommand
                )
            }
        }

        database.brandDao().upsertAll(brandEntities)
        database.deviceProfileDao().upsertProfiles(profileEntities)
        database.deviceProfileDao().upsertKeyCodes(keyEntities)
    }

    private fun fetchHttpsString(url: String): String {
        require(url.startsWith("https://")) { "OTA updates must use HTTPS for integrity." }
        val request = Request.Builder().url(url).get().build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} fetching $url")
            return response.body?.string() ?: error("Empty response body from $url")
        }
    }

    private fun sha256Hex(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
