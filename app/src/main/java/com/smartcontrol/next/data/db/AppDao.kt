package com.smartcontrol.next.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM devices ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<DeviceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: DeviceEntity)

    @Update
    suspend fun update(device: DeviceEntity)

    @Query("DELETE FROM devices WHERE mac = :mac")
    suspend fun deleteByMac(mac: String)
}

@Dao
interface PowerSampleDao {
    @Insert
    suspend fun insert(sample: PowerSampleEntity)

    @Query(
        "SELECT * FROM power_samples WHERE mac = :mac AND timestampMs >= :sinceMs ORDER BY timestampMs ASC"
    )
    fun observeSince(mac: String, sinceMs: Long): Flow<List<PowerSampleEntity>>

    @Query("DELETE FROM power_samples WHERE timestampMs < :beforeMs")
    suspend fun deleteOlderThan(beforeMs: Long)

    @Query("DELETE FROM power_samples WHERE mac = :mac")
    suspend fun deleteByMac(mac: String)
}
