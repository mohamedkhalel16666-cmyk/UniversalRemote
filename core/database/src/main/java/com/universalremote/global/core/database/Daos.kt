package com.universalremote.global.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BrandDao {
    @Query("SELECT * FROM brands ORDER BY nameEn ASC")
    fun observeAllBrands(): Flow<List<BrandEntity>>

    @Query("SELECT * FROM brands WHERE categoriesCsv LIKE '%' || :category || '%' ORDER BY nameEn ASC")
    fun observeBrandsByCategory(category: String): Flow<List<BrandEntity>>

    @Query("SELECT * FROM brands WHERE nameEn LIKE '%' || :query || '%' OR nameAr LIKE '%' || :query || '%' ORDER BY nameEn ASC")
    suspend fun searchBrands(query: String): List<BrandEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(brands: List<BrandEntity>)
}

@Dao
interface DeviceProfileDao {
    @Query("SELECT * FROM device_profiles WHERE brandId = :brandId AND deviceCategory = :category ORDER BY priorityRank ASC")
    suspend fun getProfilesForFinder(brandId: String, category: String): List<DeviceProfileEntity>

    @Query("SELECT * FROM device_profiles WHERE protocol = :protocol AND deviceCategory = :category ORDER BY priorityRank ASC")
    suspend fun getFallbackProfilesByProtocol(protocol: String, category: String): List<DeviceProfileEntity>

    @Query("SELECT * FROM device_profiles WHERE modelNumber LIKE '%' || :query || '%' OR compatibleModelsCsv LIKE '%' || :query || '%' ORDER BY priorityRank ASC")
    suspend fun searchByModel(query: String): List<DeviceProfileEntity>

    @Query("SELECT * FROM key_codes WHERE profileId = :profileId")
    suspend fun getKeysForProfile(profileId: String): List<KeyCodeEntity>

    @Query("SELECT * FROM key_codes WHERE profileId = :profileId AND remoteKey = :remoteKey LIMIT 1")
    suspend fun getKey(profileId: String, remoteKey: String): KeyCodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(profiles: List<DeviceProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKeyCodes(keys: List<KeyCodeEntity>)
}

@Dao
interface SavedRemoteDao {
    @Query("SELECT * FROM saved_remotes ORDER BY isFavorite DESC, lastUsedAtEpochMs DESC")
    fun observeSavedRemotes(): Flow<List<SavedRemoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRemote(remote: SavedRemoteEntity)

    @Query("UPDATE saved_remotes SET isFavorite = :isFavorite WHERE savedRemoteId = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE saved_remotes SET lastUsedAtEpochMs = :timestamp WHERE savedRemoteId = :id")
    suspend fun touchLastUsed(id: String, timestamp: Long)

    @Query("DELETE FROM saved_remotes WHERE savedRemoteId = :id")
    suspend fun deleteRemote(id: String)

    @Insert
    suspend fun insertHistory(entry: ConnectionHistoryEntity)

    @Query("SELECT * FROM connection_history ORDER BY connectedAtEpochMs DESC LIMIT 50")
    fun observeRecentHistory(): Flow<List<ConnectionHistoryEntity>>
}
