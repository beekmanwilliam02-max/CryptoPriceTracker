package com.cryptotracker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {
    @Query("SELECT * FROM price_alerts ORDER BY coinName")
    fun getAllAlerts(): Flow<List<PriceAlertEntity>>

    @Query("SELECT * FROM price_alerts WHERE isActive = 1")
    suspend fun getActiveAlertsOnce(): List<PriceAlertEntity>

    @Insert
    suspend fun insert(alert: PriceAlertEntity): Long

    @Update
    suspend fun update(alert: PriceAlertEntity)

    @Delete
    suspend fun delete(alert: PriceAlertEntity)

    @Query("UPDATE price_alerts SET isActive = 0, triggeredAt = :ts WHERE id = :id")
    suspend fun deactivate(id: Long, ts: Long)
}