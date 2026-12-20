package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ParcelDao {

    @Transaction
    @Query("SELECT * FROM parcels ORDER BY isDelivered ASC, createdAtEpochMs DESC")
    fun observeAllParcelsWithEvents(): Flow<List<ParcelWithEvents>>

    @Transaction
    @Query("SELECT * FROM parcels WHERE trackingId = :trackingId")
    fun observeParcelWithEvents(trackingId: String): Flow<ParcelWithEvents?>

    @Query("SELECT * FROM parcels ORDER BY isDelivered ASC, createdAtEpochMs DESC")
    suspend fun getAllParcels(): List<TrackedParcelEntity>

    @Query("SELECT * FROM parcels WHERE isDelivered = 0 ORDER BY createdAtEpochMs DESC")
    suspend fun getActiveParcels(): List<TrackedParcelEntity>

    @Query("SELECT * FROM parcels WHERE isDelivered = 0 AND mailType = 'INTERNATIONAL' ORDER BY createdAtEpochMs DESC")
    suspend fun getActiveInternationalParcels(): List<TrackedParcelEntity>

    @Query("SELECT COUNT(*) FROM parcels WHERE isDelivered = 0")
    suspend fun getActiveParcelCount(): Int

    @Query("SELECT COUNT(*) FROM parcels WHERE isDelivered = 0 AND mailType = 'INTERNATIONAL'")
    suspend fun getActiveInternationalParcelCount(): Int

    @Query("SELECT COUNT(*) FROM parcels WHERE isDelivered = 0")
    fun observeActiveParcelCount(): Flow<Int>

    @Query("SELECT * FROM parcels WHERE trackingId = :trackingId LIMIT 1")
    suspend fun getParcelById(trackingId: String): TrackedParcelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParcel(parcel: TrackedParcelEntity)

    @Update
    suspend fun updateParcel(parcel: TrackedParcelEntity)

    @Query("DELETE FROM parcels WHERE trackingId = :trackingId")
    suspend fun deleteParcelById(trackingId: String)

    @Query("DELETE FROM parcels")
    suspend fun deleteAllParcels()

    @Query("SELECT eventHash FROM parcel_events WHERE trackingId = :trackingId")
    suspend fun getEventHashesForParcel(trackingId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEventsIgnore(events: List<ParcelEventEntity>)

    @Query("UPDATE parcel_events SET sortOrder = :sortOrder WHERE trackingId = :trackingId AND eventHash = :eventHash")
    suspend fun updateEventSortOrder(trackingId: String, eventHash: String, sortOrder: Int)

    @Query("SELECT * FROM parcel_events WHERE trackingId = :trackingId ORDER BY eventEpochMs DESC, sortOrder ASC")
    suspend fun getEventsForParcel(trackingId: String): List<ParcelEventEntity>

    @Query("DELETE FROM parcel_events WHERE trackingId = :trackingId")
    suspend fun deleteEventsForParcel(trackingId: String)
}
