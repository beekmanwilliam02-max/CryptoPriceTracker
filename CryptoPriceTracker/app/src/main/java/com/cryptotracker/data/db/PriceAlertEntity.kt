package com.cryptotracker.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "price_alerts")
data class PriceAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val coinId: String,
    val coinName: String,
    val threshold: Double,
    val isAbove: Boolean,
    val isActive: Boolean = true,
    val triggeredAt: Long? = null
)