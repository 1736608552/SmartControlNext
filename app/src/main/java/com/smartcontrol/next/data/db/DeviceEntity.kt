package com.smartcontrol.next.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val mac: String,
    val name: String,
    val typeCode: Int,
    val room: String = "默认房间",
    val sortOrder: Int = 0,
    val isDemo: Boolean = false
)
