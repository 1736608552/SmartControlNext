package com.smartcontrol.next.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "power_samples",
    indices = [Index(value = ["mac", "timestampMs"])]
)
data class PowerSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mac: String,
    val timestampMs: Long,
    val powerWatts: Double
)
