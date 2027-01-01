package com.cryptotracker.data

data class CoinPrice(
    val id: String,
    val name: String,
    val symbol: String,
    val currentPrice: Double,
    val change24h: Double? = null,
    val marketCap: Double? = null,
    val volume24h: Double? = null,
    val rank: Int? = null,
    val sparkline: List<Double> = emptyList(),
    val image: String? = null
)

data class CoinDetail(
    val id: String,
    val name: String,
    val symbol: String,
    val currentPrice: Double,
    val change24h: Double?,
    val change7d: Double?,
    val change30d: Double?,
    val high24h: Double?,
    val low24h: Double?,
    val marketCap: Double?,
    val volume24h: Double?,
    val circulatingSupply: Double?,
    val ath: Double?,
    val description: String?
)

data class Candle(
    val time: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double
)

data class TrendingCoin(
    val id: String,
    val name: String,
    val symbol: String,
    val price: Double?,
    val change24h: Double?,
    val rank: Int?
)
