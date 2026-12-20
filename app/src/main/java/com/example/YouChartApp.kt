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
import com.google.firebase.FirebaseApp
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
    private val firebaseAvailable by lazy { FirebaseApp.getApps(this).isNotEmpty() }
    val authManager by lazy { AuthManager() }
    val userSyncRepository: UserSyncRepository? by lazy {
        if (!firebaseAvailable) {
            null
        } else {
            UserSyncRepository(
                context = this,
                database = database,
                settingsDataStore = settingsDataStore,
                pineScriptRepository = pineScriptRepository,
                onSyncStatus = { status -> authManager.updateSyncStatus(status) }
            )
        }
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val syncRepo = userSyncRepository
        if (syncRepo != null) {
            wireSyncHooks(syncRepo)
            authManager.startObserving(
                onUserSignedIn = { user -> syncRepo.startSyncForUser(user) },
                onUserSignedOut = {
                    appScope.launch { syncRepo.stopSync() }
                }
            )
        }
        appScope.launch {
            watchlistRepository.ensureSeeded()
            pineScriptRepository.ensureLoaded()
            marketRepository.startCoreFeedPolling()
        }
    }

    private fun wireSyncHooks(syncRepo: UserSyncRepository) {
        settingsDataStore.onLocalPreferencesChanged = { prefs, ts ->
            syncRepo.onPreferencesChanged(prefs, ts)
        }
        watchlistRepository.onWatchlistUpserted = { syncRepo.onWatchlistUpserted(it) }
        watchlistRepository.onWatchlistDeleted = { syncRepo.onWatchlistDeleted(it) }
        watchlistRepository.onItemsUpserted = { syncRepo.onWatchlistItemsUpserted(it) }
        watchlistRepository.onItemDeleted = { wlId, key -> syncRepo.onWatchlistItemDeleted(wlId, key) }
        watchlistRepository.onItemsCleared = { wlId, items -> syncRepo.onWatchlistItemsCleared(wlId, items) }
        alertsAndDrawingsRepository.onAlertUpserted = { syncRepo.onAlertUpserted(it) }
        alertsAndDrawingsRepository.onAlertDeleted = { syncRepo.onAlertDeleted(it) }
        alertsAndDrawingsRepository.onAlertHistoryAdded = { syncRepo.onAlertHistoryAdded(it) }
        alertsAndDrawingsRepository.onAlertHistoryCleared = { syncRepo.onAlertHistoryCleared(it) }
        alertsAndDrawingsRepository.onDrawingUpserted = { syncRepo.onDrawingUpserted(it) }
        alertsAndDrawingsRepository.onDrawingDeleted = { syncRepo.onDrawingDeleted(it) }
        alertsAndDrawingsRepository.onDrawingsCleared = { syncRepo.onDrawingsCleared(it) }
        pineScriptRepository.onScriptUpserted = { syncRepo.onPineScriptUpserted(it) }
        pineScriptRepository.onScriptDeleted = { syncRepo.onPineScriptDeleted(it) }
    }
}
