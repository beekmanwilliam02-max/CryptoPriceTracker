package com.cryptotracker.data

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface CryptoApi {
    @GET("simple/price")
    suspend fun getPrices(
        @Query("ids") ids: String,
        @Query("vs_currencies") vsCurrencies: String = "usd",
        @Query("include_24hr_change") includeChange: Boolean = true
    ): Response<Map<String, CoinResponse>>

    @GET("coins/markets")
    suspend fun getMarkets(
        @Query("vs_currency") vsCurrency: String = "usd",
        @Query("order") order: String = "market_cap_desc",
        @Query("per_page") perPage: Int = 50,
        @Query("page") page: Int = 1,
        @Query("sparkline") sparkline: Boolean = false
    ): Response<List<MarketCoin>>
}

data class CoinResponse(val usd: Double?, val usd_24h_change: Double?)

data class MarketCoin(
    val id: String,
    val symbol: String,
    val name: String,
    val current_price: Double?,
    val price_change_percentage_24h: Double?
)