package com.example

import android.app.Application
import com.example.data.local.SettingsDataStore
import com.example.data.local.YouChartDatabase
import com.example.data.network.ExchangeApiClient
import com.example.data.remote.AuthManager
import com.example.data.remote.UserSyncRepository
import com.example.data.repository.AlertsAndDrawingsRepository
import com.example.data.repository.MarketRepository
import com.example.data.repository.PineScriptRepository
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
    val pineScriptRepository by lazy { PineScriptRepository(this) }
    val authManager by lazy { AuthManager() }
    val userSyncRepository by lazy {
        UserSyncRepository(
            context = this,
            database = database,
            settingsDataStore = settingsDataStore,
            pineScriptRepository = pineScriptRepository,
            onSyncStatus = { status -> authManager.updateSyncStatus(status) }
        )
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        wireSyncHooks()
        authManager.startObserving(
            onUserSignedIn = { user -> userSyncRepository.startSyncForUser(user) },
            onUserSignedOut = {
                appScope.launch { userSyncRepository.stopSync() }
            }
        )
        appScope.launch {
            watchlistRepository.ensureSeeded()
            pineScriptRepository.ensureLoaded()
            marketRepository.startCoreFeedPolling()
        }
    }

    private fun wireSyncHooks() {
        settingsDataStore.onLocalPreferencesChanged = { prefs, ts ->
            userSyncRepository.onPreferencesChanged(prefs, ts)
        }
        watchlistRepository.onWatchlistUpserted = { userSyncRepository.onWatchlistUpserted(it) }
        watchlistRepository.onWatchlistDeleted = { userSyncRepository.onWatchlistDeleted(it) }
        watchlistRepository.onItemsUpserted = { userSyncRepository.onWatchlistItemsUpserted(it) }
        watchlistRepository.onItemDeleted = { wlId, key -> userSyncRepository.onWatchlistItemDeleted(wlId, key) }
        watchlistRepository.onItemsCleared = { wlId, items -> userSyncRepository.onWatchlistItemsCleared(wlId, items) }
        alertsAndDrawingsRepository.onAlertUpserted = { userSyncRepository.onAlertUpserted(it) }
        alertsAndDrawingsRepository.onAlertDeleted = { userSyncRepository.onAlertDeleted(it) }
        alertsAndDrawingsRepository.onAlertHistoryAdded = { userSyncRepository.onAlertHistoryAdded(it) }
        alertsAndDrawingsRepository.onAlertHistoryCleared = { userSyncRepository.onAlertHistoryCleared(it) }
        alertsAndDrawingsRepository.onDrawingUpserted = { userSyncRepository.onDrawingUpserted(it) }
        alertsAndDrawingsRepository.onDrawingDeleted = { userSyncRepository.onDrawingDeleted(it) }
        alertsAndDrawingsRepository.onDrawingsCleared = { userSyncRepository.onDrawingsCleared(it) }
        pineScriptRepository.onScriptUpserted = { userSyncRepository.onPineScriptUpserted(it) }
        pineScriptRepository.onScriptDeleted = { userSyncRepository.onPineScriptDeleted(it) }
    }
}
