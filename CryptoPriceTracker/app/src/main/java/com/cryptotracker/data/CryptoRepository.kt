package com.cryptotracker.data

import com.cryptotracker.data.db.AlertDao
import com.cryptotracker.data.db.PriceAlertEntity
import kotlinx.coroutines.flow.Flow

class CryptoRepository(
    private val api: CryptoApi,
    private val alertDao: AlertDao
) {
    val alerts: Flow<List<PriceAlertEntity>> = alertDao.getAllAlerts()

    suspend fun fetchTopCoins(): Result<List<CoinPrice>> = runCatching {
        val response = api.getMarkets()
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        response.body()!!.map {
            CoinPrice(
                id = it.id,
                name = it.name,
                symbol = it.symbol.uppercase(),
                currentPrice = it.current_price ?: 0.0,
                change24h = it.price_change_percentage_24h
            )
        }
    }

    suspend fun fetchPrice(coinId: String): Result<Double> = runCatching {
        val response = api.getPrices(coinId)
        check(response.isSuccessful && response.body() != null) { "API error ${response.code()}" }
        response.body()!![coinId]?.usd ?: 0.0
    }

    suspend fun addAlert(coin: CoinPrice, threshold: Double, isAbove: Boolean) {
        alertDao.insert(
            PriceAlertEntity(
                coinId = coin.id,
                coinName = coin.name,
                threshold = threshold,
                isAbove = isAbove
            )
        )
    }

    suspend fun removeAlert(alert: PriceAlertEntity) = alertDao.delete(alert)
    suspend fun toggleAlert(alert: PriceAlertEntity) = alertDao.update(alert.copy(isActive = !alert.isActive))
}