package com.cryptotracker.data

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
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
        @Query("sparkline") sparkline: Boolean = true,
        @Query("price_change_percentage") priceChange: String = "24h",
        @Query("ids") ids: String? = null
    ): Response<List<MarketCoin>>

    @GET("search")
    suspend fun search(@Query("query") query: String): Response<SearchResponse>

    @GET("search/trending")
    suspend fun getTrending(): Response<TrendingResponse>

    @GET("coins/{id}")
    suspend fun getCoin(@Path("id") id: String): Response<CoinDetailResponse>

    @GET("coins/{id}/market_chart")
    suspend fun getMarketChart(
        @Path("id") id: String,
        @Query("vs_currency") vsCurrency: String = "usd",
        @Query("days") days: Int = 1
    ): Response<MarketChartResponse>

    @GET("coins/{id}/ohlc")
    suspend fun getOhlc(
        @Path("id") id: String,
        @Query("vs_currency") vsCurrency: String = "usd",
        @Query("days") days: Int = 1
    ): Response<List<List<Double>>>
}

data class CoinResponse(val usd: Double?, val usd_24h_change: Double?)

data class MarketCoin(
    val id: String = "",
    val symbol: String = "",
    val name: String = "",
    val image: String? = null,
    val current_price: Double? = null,
    val price_change_percentage_24h: Double? = null,
    val market_cap: Double? = null,
    val total_volume: Double? = null,
    val market_cap_rank: Int? = null,
    val sparkline_in_7d: Sparkline? = null
)

data class Sparkline(val price: List<Double> = emptyList())

data class SearchResponse(val coins: List<SearchItem> = emptyList())

data class SearchItem(
    val id: String = "",
    val name: String = "",
    val symbol: String = "",
    val market_cap_rank: Int? = null,
    val thumb: String? = null
)

data class TrendingResponse(val coins: List<TrendingItem> = emptyList())

data class TrendingItem(val item: TrendingItemData = TrendingItemData())

data class TrendingItemData(
    val id: String = "",
    val name: String = "",
    val symbol: String = "",
    val market_cap_rank: Int? = null,
    val data: TrendingMarketData = TrendingMarketData()
)

data class TrendingMarketData(
    val price: Double? = null,
    val price_change_percentage_24h: Map<String, Double>? = null
)

data class CoinDetailResponse(
    val id: String = "",
    val name: String = "",
    val symbol: String = "",
    val description: Description = Description(),
    val market_data: MarketData = MarketData()
)

data class Description(val en: String? = null)

data class MarketData(
    val current_price: Map<String, Double>? = null,
    val price_change_percentage_24h: Double? = null,
    val price_change_percentage_7d: Double? = null,
    val price_change_percentage_30d: Double? = null,
    val high_24h: Map<String, Double>? = null,
    val low_24h: Map<String, Double>? = null,
    val market_cap: Map<String, Double>? = null,
    val total_volume: Map<String, Double>? = null,
    val circulating_supply: Double? = null,
    val ath: Map<String, Double>? = null
)

data class MarketChartResponse(val prices: List<List<Double>> = emptyList())
