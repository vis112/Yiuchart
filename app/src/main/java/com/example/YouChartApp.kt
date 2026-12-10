package com.example

import android.app.Application
import com.example.data.local.SettingsDataStore
import com.example.data.local.YouChartDatabase
import com.example.data.network.ExchangeApiClient
import com.example.data.repository.AlertsAndDrawingsRepository
import com.example.data.repository.MarketRepository
import com.example.data.repository.WatchlistRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class YouChartApp : Application() {
    val database by lazy { YouChartDatabase.getInstance(this) }
    val settingsDataStore by lazy { SettingsDataStore(this) }
    val apiClient by lazy { ExchangeApiClient() }
    val marketRepository by lazy { MarketRepository(apiClient) }
    val watchlistRepository by lazy { WatchlistRepository(database.watchlistDao()) }
    val alertsAndDrawingsRepository by lazy {
        AlertsAndDrawingsRepository(database.alertDao(), database.drawingDao())
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            watchlistRepository.ensureSeeded()
            marketRepository.startCoreFeedPolling()
        }
    }
}
