package com.cryptotracker.data

data class CoinPrice(
    val id: String,
    val name: String,
    val symbol: String,
    val currentPrice: Double,
    val change24h: Double? = null
)