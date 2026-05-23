package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sensor_records")
data class SensorRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sessionName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val lightLevel: Float,
    val accelX: Float,
    val accelY: Float,
    val accelZ: Float,
    val aiAnalysis: String? = null,
    val notes: String = ""
)
