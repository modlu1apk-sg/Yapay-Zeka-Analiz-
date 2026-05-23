package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SensorDao {
    @Query("SELECT * FROM sensor_records ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<SensorRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: SensorRecord): Long

    @Query("DELETE FROM sensor_records WHERE id = :id")
    suspend fun deleteRecordById(id: Int)

    @Query("DELETE FROM sensor_records")
    suspend fun deleteAll()

    @Query("UPDATE sensor_records SET aiAnalysis = :analysis WHERE id = :id")
    suspend fun updateAiAnalysis(id: Int, analysis: String)
}
