package com.universalremote.global.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "brands")
data class BrandEntity(
    @PrimaryKey val brandId: String,
    val nameEn: String,
    val nameAr: String,
    val categoriesCsv: String, // e.g., "TV,DISPLAY_MONITOR,ANDROID_TV"
    val regionTag: String = "GLOBAL"
)

@Entity(
    tableName = "device_profiles",
    foreignKeys = [
        ForeignKey(
            entity = BrandEntity::class,
            parentColumns = ["brandId"],
            childColumns = ["brandId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("brandId"), Index("deviceCategory"), Index("protocol")]
)
data class DeviceProfileEntity(
    @PrimaryKey val profileId: String,
    val brandId: String,
    val deviceCategory: String,       // TV, DISPLAY_MONITOR, SATELLITE_RECEIVER, ANDROID_TV, IPTV_BOX
    val modelNumber: String,          // e.g., "Universal Tizen / Legacy Series" or exact model
    val transportType: String,        // IR, WIFI, BLUETOOTH_HID
    val protocol: String,             // NEC, SAMSUNG32, SONY_SIRC_12, RC5, RC6, ENIGMA2_OPENWEBIF, etc.
    val carrierFrequencyHz: Int?,     // Nullable for Wi-Fi / BT profiles
    val source: String,               // e.g., "IRDB-Verified", "Official-ECP", "OpenWebif-Spec"
    val verificationLevel: String,    // VERIFIED, COMMUNITY_TESTED, PROTOCOL_FALLBACK
    val compatibleModelsCsv: String,  // Comma-separated compatible model families
    val priorityRank: Int = 100,      // Lower = tested earlier in Smart Device Finder
    val updatedAtIso: String
)

@Entity(
    tableName = "key_codes",
    primaryKeys = ["profileId", "remoteKey"],
    foreignKeys = [
        ForeignKey(
            entity = DeviceProfileEntity::class,
            parentColumns = ["profileId"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class KeyCodeEntity(
    val profileId: String,
    val remoteKey: String,            // Matches RemoteKey enum name
    val protocolOverride: String? = null,
    val addressHex: String? = null,   // e.g., "0x0707"
    val commandHex: String? = null,   // e.g., "0x02"
    val subDeviceHex: String? = null,
    val prontoHex: String? = null,
    val rawPatternCsv: String? = null,
    val networkCommand: String? = null
)

@Entity(
    tableName = "saved_remotes",
    indices = [Index("isFavorite"), Index("lastUsedAtEpochMs")]
)
data class SavedRemoteEntity(
    @PrimaryKey val savedRemoteId: String,
    val customName: String,
    val profileId: String,
    val brandName: String,
    val deviceCategory: String,
    val transportType: String,
    val hostIp: String? = null,
    val port: Int? = null,
    val bluetoothAddress: String? = null,
    val isFavorite: Boolean = false,
    val hapticEnabled: Boolean = true,
    val createdAtEpochMs: Long,
    val lastUsedAtEpochMs: Long
)

@Entity(
    tableName = "connection_history",
    indices = [Index("savedRemoteId"), Index("connectedAtEpochMs")]
)
data class ConnectionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val savedRemoteId: String,
    val deviceName: String,
    val transportType: String,
    val status: String,
    val connectedAtEpochMs: Long
)
