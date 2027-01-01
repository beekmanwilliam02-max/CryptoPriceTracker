package com.cryptotracker

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.cryptotracker.data.CryptoApi
import com.cryptotracker.data.CryptoRepository
import com.cryptotracker.data.db.AppDatabase
import com.cryptotracker.worker.PriceCheckWorker
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class CryptoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannel()
        schedulePriceChecks()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            AlertNotifier.CHANNEL_ID,
            "Price Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "Alerts when a coin crosses your price threshold" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun schedulePriceChecks() {
        val request = PeriodicWorkRequestBuilder<PriceCheckWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "price_check",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}

class AppContainer(context: Context) {
    private val db = AppDatabase.getInstance(context)
    val repository = CryptoRepository(createApi(), db.alertDao(), db.favoriteDao())

    private fun createApi(): CryptoApi = Retrofit.Builder()
        .baseUrl("https://api.coingecko.com/api/v3/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(CryptoApi::class.java)
}
