package com.cryptotracker.data

import com.cryptotracker.data.db.AlertDao
import com.cryptotracker.data.db.FavoriteDao
import com.cryptotracker.data.db.FavoriteEntity
import com.cryptotracker.data.db.PriceAlertEntity
import kotlinx.coroutines.flow.Flow

class CryptoRepository(
    private val api: CryptoApi,
    private val alertDao: AlertDao,
    private val favoriteDao: FavoriteDao
) {
    val alerts: Flow<List<PriceAlertEntity>> = alertDao.getAllAlerts()
    val favorites: Flow<List<FavoriteEntity>> = favoriteDao.getAll()
    val favoriteIds: Flow<List<String>> = favoriteDao.getIds()

    suspend fun fetchTopCoins(perPage: Int = 50): Result<List<CoinPrice>> = runCatching {
        val response = api.getMarkets(perPage = perPage, sparkline = true)
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        response.body()!!.map { it.toCoinPrice() }
    }

    suspend fun fetchTrending(): Result<List<TrendingCoin>> = runCatching {
        val response = api.getTrending()
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        response.body()!!.coins.mapNotNull { t ->
            val i = t.item
            if (i.id.isBlank()) null else TrendingCoin(
                id = i.id,
                name = i.name,
                symbol = i.symbol.uppercase(),
                price = i.data.price,
                change24h = i.data.price_change_percentage_24h?.get("usd"),
                rank = i.market_cap_rank
            )
        }
    }

    suspend fun searchCoins(query: String): Result<List<CoinPrice>> = runCatching {
        val response = api.search(query)
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        val items = response.body()!!.coins.take(20)
        if (items.isEmpty()) return@runCatching emptyList()
        val ids = items.joinToString(",") { it.id }
        val markets = api.getMarkets(ids = ids, perPage = 250)
        val byId = (markets.body() ?: emptyList()).associateBy { it.id }
        items.map { s ->
            val m = byId[s.id]
            if (m != null) m.toCoinPrice() else CoinPrice(
                id = s.id,
                name = s.name,
                symbol = s.symbol.uppercase(),
                currentPrice = 0.0,
                change24h = null,
                rank = s.market_cap_rank
            )
        }
    }

    suspend fun fetchMarketsByIds(ids: List<String>): Result<List<CoinPrice>> = runCatching {
        if (ids.isEmpty()) return@runCatching emptyList()
        val response = api.getMarkets(ids = ids.joinToString(","), perPage = 250)
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        response.body()!!.map { it.toCoinPrice() }
    }

    suspend fun fetchCoinDetail(id: String): Result<CoinDetail> = runCatching {
        val response = api.getCoin(id)
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        val b = response.body()!!
        val md = b.market_data
        CoinDetail(
            id = b.id,
            name = b.name,
            symbol = b.symbol.uppercase(),
            currentPrice = md.current_price?.get("usd") ?: 0.0,
            change24h = md.price_change_percentage_24h,
            change7d = md.price_change_percentage_7d,
            change30d = md.price_change_percentage_30d,
            high24h = md.high_24h?.get("usd"),
            low24h = md.low_24h?.get("usd"),
            marketCap = md.market_cap?.get("usd"),
            volume24h = md.total_volume?.get("usd"),
            circulatingSupply = md.circulating_supply,
            ath = md.ath?.get("usd"),
            description = b.description.en?.let { cleanDescription(it) }
        )
    }

    suspend fun fetchMarketChart(id: String, days: Int): Result<List<Double>> = runCatching {
        val response = api.getMarketChart(id, days = days)
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        response.body()!!.prices.mapNotNull { row -> row.getOrNull(1) }
    }

    suspend fun fetchOhlc(id: String, days: Int): Result<List<Candle>> = runCatching {
        val response = api.getOhlc(id, days = days)
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        response.body()!!.mapNotNull { row ->
            if (row.size < 5) null else Candle(
                time = row[0].toLong(),
                open = row[1],
                high = row[2],
                low = row[3],
                close = row[4]
            )
        }
    }

    suspend fun fetchPrice(coinId: String): Result<Double> = runCatching {
        val response = api.getPrices(coinId)
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        response.body()!![coinId]?.usd ?: 0.0
    }

    suspend fun addFavorite(coin: CoinPrice) = favoriteDao.insert(
        FavoriteEntity(coin.id, coin.name, coin.symbol, coin.image)
    )

    suspend fun removeFavorite(coinId: String) = favoriteDao.delete(coinId)

    suspend fun addAlert(coinId: String, coinName: String, threshold: Double, isAbove: Boolean) {
        alertDao.insert(
            PriceAlertEntity(
                coinId = coinId,
                coinName = coinName,
                threshold = threshold,
                isAbove = isAbove
            )
        )
    }

    suspend fun removeAlert(alert: PriceAlertEntity) = alertDao.delete(alert)
    suspend fun toggleAlert(alert: PriceAlertEntity) = alertDao.update(alert.copy(isActive = !alert.isActive))

    private fun MarketCoin.toCoinPrice() = CoinPrice(
        id = id,
        name = name,
        symbol = symbol.uppercase(),
        currentPrice = current_price ?: 0.0,
        change24h = price_change_percentage_24h,
        marketCap = market_cap,
        volume24h = total_volume,
        rank = market_cap_rank,
        sparkline = sparkline_in_7d?.price ?: emptyList(),
        image = image
    )

    private fun cleanDescription(html: String): String =
        html.replace(Regex("<[^>]*>"), "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .trim()
}
