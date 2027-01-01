package com.cryptotracker.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val coinId: String,
    val name: String,
    val symbol: String,
    val image: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)