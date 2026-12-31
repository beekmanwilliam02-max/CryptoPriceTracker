package com.cryptotracker.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cryptotracker.AlertNotifier
import com.cryptotracker.data.CryptoApi
import com.cryptotracker.data.db.AppDatabase
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class PriceCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val alerts = db.alertDao().getActiveAlertsOnce()
        if (alerts.isEmpty()) return Result.success()

        val api = Retrofit.Builder()
            .baseUrl("https://api.coingecko.com/api/v3/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CryptoApi::class.java)

        return try {
            val ids = alerts.map { it.coinId }.distinct().joinToString(",")
            val response = api.getPrices(ids)
            check(response.isSuccessful && response.body() != null) { "API error" }

            val prices = response.body()!!
            for (alert in alerts) {
                val price = prices[alert.coinId]?.usd ?: continue
                val triggered = if (alert.isAbove) price >= alert.threshold else price <= alert.threshold
                if (triggered) {
                    AlertNotifier.showAlert(
                        applicationContext, alert.coinName,
                        alert.isAbove, price, alert.threshold
                    )
                    db.alertDao().deactivate(alert.id, System.currentTimeMillis())
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}