package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.AlertHistoryEntity
import com.example.data.local.ChartDrawingEntity
import com.example.data.local.ChartJsonCodecs
import com.example.data.local.PriceAlertEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.WatchlistEntity
import com.example.data.local.WatchlistItemEntity
import com.example.data.local.WorkspacePreferences
import com.example.data.local.YouChartDatabase
import com.example.data.repository.PineScriptRepository
import com.example.model.AppThemeMode
import com.example.model.ChartSettings
import com.example.model.ChartType
import com.example.model.CrosshairMode
import com.example.model.DrawingTool
import com.example.model.IndicatorConfig
import com.example.model.IndicatorType
import com.example.model.LayoutPreset
import com.example.model.PineScriptRecord
import com.example.model.TimeframeSpec
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

private const val SYNC_TAG = "UserSync"

/**
 * Coordinates private per-user Firestore persistence, conflict-safe guest-to-account migration,
 * and real-time multi-device sync for watchlists, workspace preferences, drawings, indicators,
 * price alerts, and alert history.
 */
class UserSyncRepository(
    private val db: FirebaseFirestore,
    private val database: YouChartDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val pineScriptRepository: PineScriptRepository? = null,
    private val auth: FirebaseAuth = Firebase.auth,
    private val onSyncStatus: (SyncStatus) -> Unit = {}
) {
    constructor(
        context: Context,
        database: YouChartDatabase,
        settingsDataStore: SettingsDataStore,
        pineScriptRepository: PineScriptRepository? = null,
        onSyncStatus: (SyncStatus) -> Unit = {}
    ) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        database = database,
        settingsDataStore = settingsDataStore,
        pineScriptRepository = pineScriptRepository,
        auth = Firebase.auth,
        onSyncStatus = onSyncStatus
    )

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val listeners = mutableListOf<ListenerRegistration>()
    private var syncedUid: String? = null
    private val isApplyingRemote = AtomicBoolean(false)

    // Tracks known existing remote doc IDs so updates preserve immutable createdAt
    private val knownRemoteWatchlists: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val knownRemoteItems: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val knownRemoteAlerts: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val knownRemoteHistory: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val knownRemoteDrawings: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val knownRemoteScripts: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    @Volatile
    private var remoteProfileExists: Boolean = false
    @Volatile
    private var remotePrefsExist: Boolean = false

    // Local echo suppression timestamps for preferences
    @Volatile
    private var lastAppliedRemotePrefsMs: Long = 0L

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun activeUidOrNull(): String? {
        val uid = auth.currentUser?.uid
        return if (!uid.isNullOrBlank() && uid == syncedUid) uid else null
    }

    fun startSyncForUser(user: FirebaseUser) {
        val uid = user.uid
        if (uid.isBlank()) return
        syncScope.launch {
            syncMutex.withLock {
                if (syncedUid == uid && listeners.isNotEmpty()) return@withLock
                clearListenersLocked()
                syncedUid = uid
                resetRemoteSets()
                onSyncStatus(SyncStatus.Syncing)
                try {
                    upsertUserProfile(user)
                    migrateAndMergeAll(uid)
                    if (auth.currentUser?.uid != uid || syncedUid != uid) return@withLock
                    attachListenersLocked(uid)
                    onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(SYNC_TAG, "Initial sync error: ${e.message}", e)
                    onSyncStatus(
                        if (isNetworkUnavailableError(e)) SyncStatus.Offline
                        else SyncStatus.Error(friendlyFirestoreMessage(e))
                    )
                    if (auth.currentUser?.uid == uid && syncedUid == uid) {
                        attachListenersLocked(uid)
                    }
                }
            }
        }
    }

    fun triggerManualSync() {
        val user = auth.currentUser ?: return
        syncScope.launch {
            syncMutex.withLock {
                if (auth.currentUser?.uid != user.uid) return@withLock
                onSyncStatus(SyncStatus.Syncing)
                try {
                    upsertUserProfile(user)
                    migrateAndMergeAll(user.uid)
                    if (listeners.isEmpty()) attachListenersLocked(user.uid)
                    onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(SYNC_TAG, "Manual sync failed: ${e.message}", e)
                    onSyncStatus(
                        if (isNetworkUnavailableError(e)) SyncStatus.Offline
                        else SyncStatus.Error(friendlyFirestoreMessage(e))
                    )
                }
            }
        }
    }

    suspend fun stopSync() {
        syncMutex.withLock {
            clearListenersLocked()
            syncedUid = null
            resetRemoteSets()
        }
    }

    private fun clearListenersLocked() {
        listeners.forEach { reg ->
            try {
                reg.remove()
            } catch (_: Exception) {
            }
        }
        listeners.clear()
    }

    private fun resetRemoteSets() {
        knownRemoteWatchlists.clear()
        knownRemoteItems.clear()
        knownRemoteAlerts.clear()
        knownRemoteHistory.clear()
        knownRemoteDrawings.clear()
        knownRemoteScripts.clear()
        remoteProfileExists = false
        remotePrefsExist = false
    }

    private suspend fun upsertUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = requireUserId()
        check(uid == user.uid) { "Signed-in user mismatch." }
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            remoteProfileExists = snap.exists()
            val fields = buildMap<String, Any> {
                user.displayName?.takeIf { it.isNotBlank() }?.let { put("displayName", it.take(120)) }
                user.email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(200)) }
                user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it.take(1000)) }
            }
            if (!snap.exists()) {
                val createPayload = fields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
                remoteProfileExists = true
            } else {
                val updatePayload = fields + mapOf("updatedAt" to FieldValue.serverTimestamp())
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (remoteProfileExists) OperationType.UPDATE else OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun migrateAndMergeAll(uid: String) {
        val localTimestamps = settingsDataStore.getEntityTimestampsOnce()
        val updatedTimestamps = localTimestamps.toMutableMap()
        val lastSyncedUid = settingsDataStore.getLastSyncedUidOnce()
        val watchlistUserEdited = settingsDataStore.hasWatchlistUserEditsOnce()
        val isSwitchingFromDifferentAccount = !lastSyncedUid.isNullOrBlank() && lastSyncedUid != uid

        // 1. Workspace Preferences
        mergePreferences(uid, isSwitchingFromDifferentAccount)

        // 2. Watchlists + Watchlist Items (handles default seed deduplication)
        mergeWatchlistsAndItems(
            uid = uid,
            localTimestamps = localTimestamps,
            updatedTimestamps = updatedTimestamps,
            watchlistUserEdited = watchlistUserEdited,
            isSwitchingAccount = isSwitchingFromDifferentAccount
        )

        // 3. Alerts
        mergeAlerts(uid, localTimestamps, updatedTimestamps)

        // 4. Alert History (immutable)
        mergeAlertHistory(uid)

        // 5. Chart Drawings
        mergeDrawings(uid, localTimestamps, updatedTimestamps)

        // 6. Saved Pine Scripts
        mergePineScripts(uid, localTimestamps, updatedTimestamps)

        settingsDataStore.saveEntityTimestamps(updatedTimestamps)
        settingsDataStore.setLastSyncedUid(uid)
        if (lastSyncedUid != uid) {
            settingsDataStore.markWatchlistUserEdited(true)
        }
    }

    private suspend fun mergePreferences(uid: String, isSwitchingAccount: Boolean) {
        val prefsRef = db.collection("users").document(uid).collection("workspace").document("preferences")
        val snap = try {
            prefsRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, prefsRef.path)
            throw e
        }
        remotePrefsExist = snap.exists()
        val localPrefs = settingsDataStore.getCurrentPreferencesOnce()
        val localUpdatedMs = settingsDataStore.getPrefsUpdatedAtMsOnce()

        if (!snap.exists()) {
            // Brand-new cloud account: migrate local guest preferences
            val ts = if (localUpdatedMs > 0L) localUpdatedMs else System.currentTimeMillis()
            pushPreferencesInternal(uid, localPrefs, ts, forceCreate = true)
            settingsDataStore.setPrefsUpdatedAtMs(ts)
            return
        }

        val remoteData = snap.data ?: return
        val remoteUpdatedMs = (remoteData["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
        val shouldPullRemote = isSwitchingAccount || localUpdatedMs == 0L || remoteUpdatedMs >= localUpdatedMs
        if (shouldPullRemote) {
            val parsed = parseWorkspacePreferences(remoteData)
            lastAppliedRemotePrefsMs = remoteUpdatedMs
            isApplyingRemote.set(true)
            try {
                settingsDataStore.applyRemotePreferences(parsed, remoteUpdatedMs)
            } finally {
                isApplyingRemote.set(false)
            }
        } else {
            // Local guest edits are newer than remote -> push without losing them
            pushPreferencesInternal(uid, localPrefs, localUpdatedMs, forceCreate = false)
        }
    }

    private suspend fun mergeWatchlistsAndItems(
        uid: String,
        localTimestamps: Map<String, Long>,
        updatedTimestamps: MutableMap<String, Long>,
        watchlistUserEdited: Boolean,
        isSwitchingAccount: Boolean
    ) {
        val wlDao = database.watchlistDao()
        val wlCol = db.collection("users").document(uid).collection("watchlists")
        val itemCol = db.collection("users").document(uid).collection("watchlistItems")

        val remoteWlSnap = try {
            wlCol.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, wlCol.path)
            throw e
        }
        val remoteItemSnap = try {
            itemCol.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, itemCol.path)
            throw e
        }

        val remoteWatchlists = remoteWlSnap.documents.mapNotNull { doc ->
            knownRemoteWatchlists.add(doc.id)
            doc.data?.let { data -> doc.id to data }
        }.toMap()

        val remoteItems = remoteItemSnap.documents.mapNotNull { doc ->
            knownRemoteItems.add(doc.id)
            doc.data?.let { data -> doc.id to data }
        }.toMap()

        val localWatchlists = wlDao.getWatchlistsOnce()
        val localItems = wlDao.getAllItemsOnce()

        val remoteHasWatchlists = remoteWatchlists.isNotEmpty()
        val localIsOnlyUntouchedSeed = !watchlistUserEdited &&
            localWatchlists.size == 1 &&
            localWatchlists.first().id == "wl_default"

        val remoteNamesLower = remoteWatchlists.values
            .mapNotNull { (it["name"] as? String)?.trim()?.lowercase() }
            .toSet()

        // Push local-only or newer watchlists (unless local is just untouched seed and cloud already has data)
        if (!remoteHasWatchlists || (!localIsOnlyUntouchedSeed && !isSwitchingAccount)) {
            for (localWl in localWatchlists) {
                val safeId = safeDocId(localWl.id, "wl")
                val remoteData = remoteWatchlists[safeId]
                val localTs = localTimestamps["wl:$safeId"] ?: localWl.createdAt
                if (remoteData == null) {
                    val isDefaultDup = localWl.id == "wl_default" &&
                        localIsOnlyUntouchedSeed &&
                        remoteNamesLower.contains(localWl.name.trim().lowercase())
                    if (!isDefaultDup) {
                        pushWatchlistInternal(uid, localWl, localTs, forceCreate = true)
                        updatedTimestamps["wl:$safeId"] = localTs
                    }
                } else {
                    val remoteTs = (remoteData["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                    if (localTs > remoteTs) {
                        pushWatchlistInternal(uid, localWl, localTs, forceCreate = false)
                        updatedTimestamps["wl:$safeId"] = localTs
                    }
                }
            }
        }

        // Pull remote watchlists into local DB when missing locally or newer
        val localWlById = localWatchlists.associateBy { safeDocId(it.id, "wl") }
        val remoteWlEntitiesToUpsert = mutableListOf<WatchlistEntity>()
        for ((docId, data) in remoteWatchlists) {
            val remoteTs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
            val localWl = localWlById[docId]
            val localTs = localTimestamps["wl:$docId"] ?: localWl?.createdAt ?: 0L
            if (localWl == null || isSwitchingAccount || localIsOnlyUntouchedSeed || remoteTs >= localTs) {
                val entity = WatchlistEntity(
                    id = docId,
                    name = (data["name"] as? String)?.take(40) ?: "My Watchlist",
                    createdAt = (data["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                    isActive = (data["active"] as? Boolean) ?: false
                )
                remoteWlEntitiesToUpsert.add(entity)
                updatedTimestamps["wl:$docId"] = remoteTs
            }
        }

        isApplyingRemote.set(true)
        try {
            if (isSwitchingAccount) {
                // Replace local watchlists cleanly with the newly signed-in account's watchlists
                val remoteIds = remoteWatchlists.keys
                for (oldWl in localWatchlists) {
                    if (safeDocId(oldWl.id, "wl") !in remoteIds) {
                        wlDao.deleteItemsByWatchlist(oldWl.id)
                        wlDao.deleteWatchlist(oldWl.id)
                    }
                }
            } else if (localIsOnlyUntouchedSeed && remoteHasWatchlists && "wl_default" !in remoteWatchlists.keys) {
                // Drop untouched seeded default list so cloud user's watchlists aren't duplicated
                wlDao.deleteItemsByWatchlist("wl_default")
                wlDao.deleteWatchlist("wl_default")
            }
            for (entity in remoteWlEntitiesToUpsert) {
                wlDao.upsertWatchlist(entity)
            }
            // Ensure exactly one active watchlist if any exist
            val afterWls = wlDao.getWatchlistsOnce()
            if (afterWls.isNotEmpty() && afterWls.none { it.isActive }) {
                wlDao.setActiveWatchlist(afterWls.first().id)
            }
        } finally {
            isApplyingRemote.set(false)
        }

        // Merge watchlist items
        val skipDefaultSeedItems = remoteHasWatchlists && (localIsOnlyUntouchedSeed || isSwitchingAccount)
        val localItemMap = localItems.associateBy { safeDocId("${it.watchlistId}__${it.instrumentKey}", "item") }

        if (!skipDefaultSeedItems) {
            for (localItem in localItems) {
                val safeId = safeDocId("${localItem.watchlistId}__${localItem.instrumentKey}", "item")
                val remoteData = remoteItems[safeId]
                val localTs = localTimestamps["item:$safeId"] ?: localItem.addedAt
                if (remoteData == null) {
                    pushWatchlistItemInternal(uid, localItem, localTs, forceCreate = true)
                    updatedTimestamps["item:$safeId"] = localTs
                } else {
                    val remoteTs = (remoteData["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                    if (localTs > remoteTs) {
                        pushWatchlistItemInternal(uid, localItem, localTs, forceCreate = false)
                        updatedTimestamps["item:$safeId"] = localTs
                    }
                }
            }
        }

        val itemsToUpsert = mutableListOf<WatchlistItemEntity>()
        for ((docId, data) in remoteItems) {
            val remoteTs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
            val localItem = localItemMap[docId]
            val localTs = localTimestamps["item:$docId"] ?: localItem?.addedAt ?: 0L
            if (localItem == null || skipDefaultSeedItems || remoteTs >= localTs) {
                parseWatchlistItem(data)?.let {
                    itemsToUpsert.add(it)
                    updatedTimestamps["item:$docId"] = remoteTs
                }
            }
        }

        isApplyingRemote.set(true)
        try {
            if (skipDefaultSeedItems) {
                val remoteKeys = remoteItems.keys
                for (oldItem in localItems) {
                    val oldId = safeDocId("${oldItem.watchlistId}__${oldItem.instrumentKey}", "item")
                    if (oldId !in remoteKeys) {
                        wlDao.deleteItem(oldItem.watchlistId, oldItem.instrumentKey)
                    }
                }
            }
            if (itemsToUpsert.isNotEmpty()) {
                wlDao.upsertItems(itemsToUpsert)
            }
        } finally {
            isApplyingRemote.set(false)
        }
    }

    private suspend fun mergeAlerts(
        uid: String,
        localTimestamps: Map<String, Long>,
        updatedTimestamps: MutableMap<String, Long>
    ) {
        val alertDao = database.alertDao()
        val col = db.collection("users").document(uid).collection("alerts")
        val snap = try {
            col.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, col.path)
            throw e
        }

        val remoteMap = snap.documents.mapNotNull { doc ->
            knownRemoteAlerts.add(doc.id)
            doc.data?.let { doc.id to it }
        }.toMap()

        val localAlerts = alertDao.getAllAlertsOnce()
        val localById = localAlerts.associateBy { safeDocId(it.id, "al") }

        for (local in localAlerts) {
            val safeId = safeDocId(local.id, "al")
            val remote = remoteMap[safeId]
            val localTs = localTimestamps["al:$safeId"] ?: (local.lastTriggeredAt ?: local.createdAt)
            if (remote == null) {
                pushAlertInternal(uid, local, localTs, forceCreate = true)
                updatedTimestamps["al:$safeId"] = localTs
            } else {
                val remoteTs = (remote["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                if (localTs > remoteTs) {
                    pushAlertInternal(uid, local, localTs, forceCreate = false)
                    updatedTimestamps["al:$safeId"] = localTs
                }
            }
        }

        isApplyingRemote.set(true)
        try {
            for ((docId, data) in remoteMap) {
                val remoteTs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                val local = localById[docId]
                val localTs = localTimestamps["al:$docId"] ?: (local?.lastTriggeredAt ?: local?.createdAt ?: 0L)
                if (local == null || remoteTs >= localTs) {
                    parsePriceAlert(docId, data)?.let {
                        alertDao.upsertAlert(it)
                        updatedTimestamps["al:$docId"] = remoteTs
                    }
                }
            }
        } finally {
            isApplyingRemote.set(false)
        }
    }

    private suspend fun mergeAlertHistory(uid: String) {
        val alertDao = database.alertDao()
        val col = db.collection("users").document(uid).collection("alertHistory")
        val snap = try {
            col.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, col.path)
            throw e
        }

        val remoteMap = snap.documents.mapNotNull { doc ->
            knownRemoteHistory.add(doc.id)
            doc.data?.let { doc.id to it }
        }.toMap()

        val localHistory = alertDao.getAllHistoryOnce()
        for (entry in localHistory) {
            val safeId = safeDocId(entry.id, "ah")
            if (safeId !in remoteMap) {
                pushAlertHistoryInternal(uid, entry)
            }
        }

        isApplyingRemote.set(true)
        try {
            for ((docId, data) in remoteMap) {
                parseAlertHistory(docId, data)?.let { alertDao.insertHistory(it) }
            }
        } finally {
            isApplyingRemote.set(false)
        }
    }

    private suspend fun mergeDrawings(
        uid: String,
        localTimestamps: Map<String, Long>,
        updatedTimestamps: MutableMap<String, Long>
    ) {
        val drawingDao = database.drawingDao()
        val col = db.collection("users").document(uid).collection("drawings")
        val snap = try {
            col.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, col.path)
            throw e
        }

        val remoteMap = snap.documents.mapNotNull { doc ->
            knownRemoteDrawings.add(doc.id)
            doc.data?.let { doc.id to it }
        }.toMap()

        val localDrawings = drawingDao.getAllDrawingsOnce()
        val localById = localDrawings.associateBy { safeDocId(it.id, "dr") }

        for (local in localDrawings) {
            val safeId = safeDocId(local.id, "dr")
            val remote = remoteMap[safeId]
            val localTs = localTimestamps["dr:$safeId"] ?: System.currentTimeMillis()
            if (remote == null) {
                pushDrawingInternal(uid, local, localTs, forceCreate = true)
                updatedTimestamps["dr:$safeId"] = localTs
            } else {
                val remoteTs = (remote["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                if (localTs > remoteTs) {
                    pushDrawingInternal(uid, local, localTs, forceCreate = false)
                    updatedTimestamps["dr:$safeId"] = localTs
                }
            }
        }

        isApplyingRemote.set(true)
        try {
            for ((docId, data) in remoteMap) {
                val remoteTs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                val local = localById[docId]
                val localTs = localTimestamps["dr:$docId"] ?: 0L
                if (local == null || remoteTs >= localTs) {
                    parseDrawing(docId, data)?.let {
                        drawingDao.upsertDrawing(it)
                        updatedTimestamps["dr:$docId"] = remoteTs
                    }
                }
            }
        } finally {
            isApplyingRemote.set(false)
        }
    }

    private suspend fun mergePineScripts(
        uid: String,
        localTimestamps: Map<String, Long>,
        updatedTimestamps: MutableMap<String, Long>
    ) {
        val repo = pineScriptRepository ?: return
        val col = db.collection("users").document(uid).collection("pineScripts")
        val snap = try {
            col.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, col.path)
            throw e
        }

        val remoteMap = snap.documents.mapNotNull { doc ->
            knownRemoteScripts.add(doc.id)
            doc.data?.let { doc.id to it }
        }.toMap()

        val localScripts = repo.getAllScriptsOnce()
        val localById = localScripts.associateBy { safeDocId(it.id, "ps") }

        for (local in localScripts) {
            val safeId = safeDocId(local.id, "ps")
            val remote = remoteMap[safeId]
            val localTs = maxOf(local.updatedAtMs, localTimestamps["ps:$safeId"] ?: 0L)
            if (remote == null) {
                pushPineScriptInternal(uid, local, localTs, forceCreate = true)
                updatedTimestamps["ps:$safeId"] = localTs
            } else {
                val remoteTs = (remote["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                if (localTs > remoteTs) {
                    pushPineScriptInternal(uid, local, localTs, forceCreate = false)
                    updatedTimestamps["ps:$safeId"] = localTs
                }
            }
        }

        isApplyingRemote.set(true)
        try {
            for ((docId, data) in remoteMap) {
                val remoteTs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                val local = localById[docId]
                val localTs = maxOf(local?.updatedAtMs ?: 0L, localTimestamps["ps:$docId"] ?: 0L)
                if (local == null || remoteTs >= localTs) {
                    parsePineScript(docId, data)?.let {
                        repo.upsertFromRemote(it)
                        updatedTimestamps["ps:$docId"] = remoteTs
                    }
                }
            }
        } finally {
            isApplyingRemote.set(false)
        }
    }

    private fun attachListenersLocked(uid: String) {
        val userDoc = db.collection("users").document(uid)

        // Preferences live listener
        val prefsPath = "users/$uid/workspace/preferences"
        listeners.add(
            userDoc.collection("workspace").document("preferences")
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        if (auth.currentUser?.uid == uid) {
                            handleFirestoreError(error, OperationType.GET, prefsPath)
                            onSyncStatus(
                                if (isNetworkUnavailableError(error)) SyncStatus.Offline
                                else SyncStatus.Error(friendlyFirestoreMessage(error))
                            )
                        }
                        return@addSnapshotListener
                    }
                    if (snap == null || !snap.exists() || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                    remotePrefsExist = true
                    val data = snap.data ?: return@addSnapshotListener
                    val remoteTs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L
                    syncScope.launch {
                        val localTs = settingsDataStore.getPrefsUpdatedAtMsOnce()
                        if (remoteTs > localTs && remoteTs != lastAppliedRemotePrefsMs) {
                            lastAppliedRemotePrefsMs = remoteTs
                            val parsed = parseWorkspacePreferences(data)
                            isApplyingRemote.set(true)
                            try {
                                settingsDataStore.applyRemotePreferences(parsed, remoteTs)
                                onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
                            } finally {
                                isApplyingRemote.set(false)
                            }
                        }
                    }
                }
        )

        // Watchlists live listener
        val wlPath = "users/$uid/watchlists"
        listeners.add(
            userDoc.collection("watchlists").addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, wlPath)
                    }
                    return@addSnapshotListener
                }
                if (snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                syncScope.launch {
                    val wlDao = database.watchlistDao()
                    isApplyingRemote.set(true)
                    try {
                        for (change in snap.documentChanges) {
                            val doc = change.document
                            when (change.type) {
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    knownRemoteWatchlists.add(doc.id)
                                    val data = doc.data
                                    val entity = WatchlistEntity(
                                        id = doc.id,
                                        name = (data["name"] as? String)?.take(40) ?: "My Watchlist",
                                        createdAt = (data["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                        isActive = (data["active"] as? Boolean) ?: false
                                    )
                                    wlDao.upsertWatchlist(entity)
                                }
                                DocumentChange.Type.REMOVED -> {
                                    knownRemoteWatchlists.remove(doc.id)
                                    wlDao.deleteItemsByWatchlist(doc.id)
                                    wlDao.deleteWatchlist(doc.id)
                                }
                            }
                        }
                    } finally {
                        isApplyingRemote.set(false)
                    }
                }
            }
        )

        // Watchlist items live listener
        val itemPath = "users/$uid/watchlistItems"
        listeners.add(
            userDoc.collection("watchlistItems").addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, itemPath)
                    }
                    return@addSnapshotListener
                }
                if (snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                syncScope.launch {
                    val wlDao = database.watchlistDao()
                    isApplyingRemote.set(true)
                    try {
                        for (change in snap.documentChanges) {
                            val doc = change.document
                            val data = doc.data
                            when (change.type) {
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    knownRemoteItems.add(doc.id)
                                    parseWatchlistItem(data)?.let { wlDao.upsertItem(it) }
                                }
                                DocumentChange.Type.REMOVED -> {
                                    knownRemoteItems.remove(doc.id)
                                    val wlId = data["watchlistId"] as? String
                                    val key = data["instrumentKey"] as? String
                                    if (!wlId.isNullOrBlank() && !key.isNullOrBlank()) {
                                        wlDao.deleteItem(wlId, key)
                                    }
                                }
                            }
                        }
                    } finally {
                        isApplyingRemote.set(false)
                    }
                }
            }
        )

        // Alerts live listener
        val alertPath = "users/$uid/alerts"
        listeners.add(
            userDoc.collection("alerts").addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, alertPath)
                    }
                    return@addSnapshotListener
                }
                if (snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                syncScope.launch {
                    val alertDao = database.alertDao()
                    isApplyingRemote.set(true)
                    try {
                        for (change in snap.documentChanges) {
                            val doc = change.document
                            when (change.type) {
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    knownRemoteAlerts.add(doc.id)
                                    parsePriceAlert(doc.id, doc.data)?.let { alertDao.upsertAlert(it) }
                                }
                                DocumentChange.Type.REMOVED -> {
                                    knownRemoteAlerts.remove(doc.id)
                                    alertDao.deleteAlert(doc.id)
                                }
                            }
                        }
                    } finally {
                        isApplyingRemote.set(false)
                    }
                }
            }
        )

        // Drawings live listener
        val drawingPath = "users/$uid/drawings"
        listeners.add(
            userDoc.collection("drawings").addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, drawingPath)
                    }
                    return@addSnapshotListener
                }
                if (snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                syncScope.launch {
                    val drawingDao = database.drawingDao()
                    isApplyingRemote.set(true)
                    try {
                        for (change in snap.documentChanges) {
                            val doc = change.document
                            when (change.type) {
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    knownRemoteDrawings.add(doc.id)
                                    parseDrawing(doc.id, doc.data)?.let { drawingDao.upsertDrawing(it) }
                                }
                                DocumentChange.Type.REMOVED -> {
                                    knownRemoteDrawings.remove(doc.id)
                                    drawingDao.deleteDrawing(doc.id)
                                }
                            }
                        }
                    } finally {
                        isApplyingRemote.set(false)
                    }
                }
            }
        )

        // Pine Scripts live listener
        val scriptRepo = pineScriptRepository
        if (scriptRepo != null) {
            val scriptPath = "users/$uid/pineScripts"
            listeners.add(
                userDoc.collection("pineScripts").addSnapshotListener { snap, error ->
                    if (error != null) {
                        if (auth.currentUser?.uid == uid) {
                            handleFirestoreError(error, OperationType.LIST, scriptPath)
                        }
                        return@addSnapshotListener
                    }
                    if (snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                    syncScope.launch {
                        isApplyingRemote.set(true)
                        try {
                            for (change in snap.documentChanges) {
                                val doc = change.document
                                when (change.type) {
                                    DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                        knownRemoteScripts.add(doc.id)
                                        parsePineScript(doc.id, doc.data)?.let {
                                            scriptRepo.upsertFromRemote(it)
                                        }
                                    }
                                    DocumentChange.Type.REMOVED -> {
                                        knownRemoteScripts.remove(doc.id)
                                        scriptRepo.deleteFromRemote(doc.id)
                                    }
                                }
                            }
                        } finally {
                            isApplyingRemote.set(false)
                        }
                    }
                }
            )
        }
    }

    // --- Public Local-Change Push Hooks (no-op for guests or when applying remote snapshots) ---

    fun onPreferencesChanged(prefs: WorkspacePreferences, updatedAtMs: Long) {
        if (isApplyingRemote.get()) return
        val uid = activeUidOrNull() ?: return
        syncScope.launch {
            pushPreferencesInternal(uid, prefs, updatedAtMs, forceCreate = !remotePrefsExist)
        }
    }

    fun onWatchlistUpserted(entity: WatchlistEntity) {
        if (isApplyingRemote.get()) return
        val now = System.currentTimeMillis()
        syncScope.launch {
            settingsDataStore.markWatchlistUserEdited(true)
            val safeId = safeDocId(entity.id, "wl")
            settingsDataStore.setEntityTimestamp("wl:$safeId", now)
            val uid = activeUidOrNull() ?: return@launch
            pushWatchlistInternal(uid, entity, now, forceCreate = safeId !in knownRemoteWatchlists)
        }
    }

    fun onWatchlistDeleted(watchlistId: String) {
        if (isApplyingRemote.get()) return
        val uid = activeUidOrNull() ?: return
        val safeId = safeDocId(watchlistId, "wl")
        syncScope.launch {
            val docRef = db.collection("users").document(uid).collection("watchlists").document(safeId)
            try {
                docRef.delete().await()
                knownRemoteWatchlists.remove(safeId)
                onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            }
        }
    }

    fun onWatchlistItemsUpserted(items: List<WatchlistItemEntity>) {
        if (isApplyingRemote.get() || items.isEmpty()) return
        val now = System.currentTimeMillis()
        syncScope.launch {
            settingsDataStore.markWatchlistUserEdited(true)
            val uid = activeUidOrNull()
            items.forEachIndexed { idx, item ->
                val ts = now + idx
                val safeId = safeDocId("${item.watchlistId}__${item.instrumentKey}", "item")
                settingsDataStore.setEntityTimestamp("item:$safeId", ts)
                if (uid != null) {
                    pushWatchlistItemInternal(uid, item, ts, forceCreate = safeId !in knownRemoteItems)
                }
            }
        }
    }

    fun onWatchlistItemDeleted(watchlistId: String, instrumentKey: String) {
        if (isApplyingRemote.get()) return
        syncScope.launch {
            settingsDataStore.markWatchlistUserEdited(true)
            val uid = activeUidOrNull() ?: return@launch
            val safeId = safeDocId("${watchlistId}__${instrumentKey}", "item")
            val docRef = db.collection("users").document(uid).collection("watchlistItems").document(safeId)
            try {
                docRef.delete().await()
                knownRemoteItems.remove(safeId)
                onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            }
        }
    }

    fun onWatchlistItemsCleared(watchlistId: String, items: List<WatchlistItemEntity>) {
        if (isApplyingRemote.get()) return
        items.forEach { onWatchlistItemDeleted(watchlistId, it.instrumentKey) }
    }

    fun onAlertUpserted(entity: PriceAlertEntity) {
        if (isApplyingRemote.get()) return
        val now = System.currentTimeMillis()
        syncScope.launch {
            val safeId = safeDocId(entity.id, "al")
            settingsDataStore.setEntityTimestamp("al:$safeId", now)
            val uid = activeUidOrNull() ?: return@launch
            pushAlertInternal(uid, entity, now, forceCreate = safeId !in knownRemoteAlerts)
        }
    }

    fun onAlertDeleted(alertId: String) {
        if (isApplyingRemote.get()) return
        val uid = activeUidOrNull() ?: return
        val safeId = safeDocId(alertId, "al")
        syncScope.launch {
            val docRef = db.collection("users").document(uid).collection("alerts").document(safeId)
            try {
                docRef.delete().await()
                knownRemoteAlerts.remove(safeId)
                onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            }
        }
    }

    fun onAlertHistoryAdded(entry: AlertHistoryEntity) {
        if (isApplyingRemote.get()) return
        val uid = activeUidOrNull() ?: return
        syncScope.launch {
            pushAlertHistoryInternal(uid, entry)
        }
    }

    fun onAlertHistoryCleared(entries: List<AlertHistoryEntity>) {
        if (isApplyingRemote.get() || entries.isEmpty()) return
        val uid = activeUidOrNull() ?: return
        syncScope.launch {
            for (entry in entries) {
                val safeId = safeDocId(entry.id, "ah")
                val docRef = db.collection("users").document(uid).collection("alertHistory").document(safeId)
                try {
                    docRef.delete().await()
                    knownRemoteHistory.remove(safeId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.DELETE, docRef.path)
                }
            }
            onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
        }
    }

    fun onDrawingUpserted(entity: ChartDrawingEntity) {
        if (isApplyingRemote.get()) return
        val now = System.currentTimeMillis()
        syncScope.launch {
            val safeId = safeDocId(entity.id, "dr")
            settingsDataStore.setEntityTimestamp("dr:$safeId", now)
            val uid = activeUidOrNull() ?: return@launch
            pushDrawingInternal(uid, entity, now, forceCreate = safeId !in knownRemoteDrawings)
        }
    }

    fun onDrawingDeleted(drawingId: String) {
        if (isApplyingRemote.get()) return
        val uid = activeUidOrNull() ?: return
        val safeId = safeDocId(drawingId, "dr")
        syncScope.launch {
            val docRef = db.collection("users").document(uid).collection("drawings").document(safeId)
            try {
                docRef.delete().await()
                knownRemoteDrawings.remove(safeId)
                onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            }
        }
    }

    fun onDrawingsCleared(drawings: List<ChartDrawingEntity>) {
        if (isApplyingRemote.get() || drawings.isEmpty()) return
        drawings.forEach { onDrawingDeleted(it.id) }
    }

    fun onPineScriptUpserted(record: PineScriptRecord) {
        if (isApplyingRemote.get()) return
        val now = record.updatedAtMs.coerceAtLeast(System.currentTimeMillis())
        syncScope.launch {
            val safeId = safeDocId(record.id, "ps")
            settingsDataStore.setEntityTimestamp("ps:$safeId", now)
            val uid = activeUidOrNull() ?: return@launch
            pushPineScriptInternal(uid, record, now, forceCreate = safeId !in knownRemoteScripts)
        }
    }

    fun onPineScriptDeleted(scriptId: String) {
        if (isApplyingRemote.get()) return
        val uid = activeUidOrNull() ?: return
        val safeId = safeDocId(scriptId, "ps")
        syncScope.launch {
            val docRef = db.collection("users").document(uid).collection("pineScripts").document(safeId)
            try {
                docRef.delete().await()
                knownRemoteScripts.remove(safeId)
                onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            }
        }
    }

    // --- Internal Firestore Write Builders (strictly match firestore.rules) ---

    private suspend fun pushPreferencesInternal(
        uid: String,
        prefs: WorkspacePreferences,
        clientUpdatedAtMs: Long,
        forceCreate: Boolean
    ): Result<Unit> {
        val docRef = db.collection("users").document(uid).collection("workspace").document("preferences")
        return try {
            requireUserId()
            val payload = encodeWorkspacePreferences(prefs, clientUpdatedAtMs)
            if (forceCreate || !remotePrefsExist) {
                docRef.set(payload + mapOf("createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())).await()
                remotePrefsExist = true
            } else {
                docRef.update(payload + mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            }
            onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (forceCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            Result.failure(e)
        }
    }

    private suspend fun pushWatchlistInternal(
        uid: String,
        entity: WatchlistEntity,
        clientUpdatedAtMs: Long,
        forceCreate: Boolean
    ): Result<Unit> {
        val safeId = safeDocId(entity.id, "wl")
        val docRef = db.collection("users").document(uid).collection("watchlists").document(safeId)
        return try {
            requireUserId()
            val fields = mapOf(
                "name" to entity.name.trim().ifEmpty { "Watchlist" }.take(40),
                "createdAtMs" to entity.createdAt.coerceAtLeast(0L),
                "active" to entity.isActive,
                "clientUpdatedAtMs" to clientUpdatedAtMs.coerceAtLeast(0L)
            )
            if (forceCreate || safeId !in knownRemoteWatchlists) {
                docRef.set(fields + mapOf("createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())).await()
                knownRemoteWatchlists.add(safeId)
            } else {
                docRef.update(fields + mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            }
            onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (forceCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            Result.failure(e)
        }
    }

    private suspend fun pushWatchlistItemInternal(
        uid: String,
        item: WatchlistItemEntity,
        clientUpdatedAtMs: Long,
        forceCreate: Boolean
    ): Result<Unit> {
        val safeId = safeDocId("${item.watchlistId}__${item.instrumentKey}", "item")
        val docRef = db.collection("users").document(uid).collection("watchlistItems").document(safeId)
        return try {
            requireUserId()
            val fields = buildMap<String, Any> {
                put("watchlistId", safeDocId(item.watchlistId, "wl").take(128))
                put("instrumentKey", item.instrumentKey.take(160))
                put("symbol", item.symbol.take(48))
                put("nativeSymbol", item.nativeSymbol.take(64))
                put("base", item.base.take(32))
                item.quote?.takeIf { it.isNotBlank() }?.let { put("quote", it.take(32)) }
                put("name", item.name.take(160))
                put("sourceId", item.sourceId.take(40))
                put("productId", item.productId.take(40))
                put("categoryName", item.categoryName.take(40))
                put("refPrice", if (item.refPrice.isFinite()) item.refPrice else 0.0)
                item.decimals?.let { put("decimals", it.coerceIn(0, 12).toLong()) }
                put("addedAt", item.addedAt.coerceAtLeast(0L))
                put("clientUpdatedAtMs", clientUpdatedAtMs.coerceAtLeast(0L))
            }
            if (forceCreate || safeId !in knownRemoteItems) {
                docRef.set(fields + mapOf("createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())).await()
                knownRemoteItems.add(safeId)
            } else {
                docRef.update(fields + mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            }
            onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (forceCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            Result.failure(e)
        }
    }

    private suspend fun pushAlertInternal(
        uid: String,
        entity: PriceAlertEntity,
        clientUpdatedAtMs: Long,
        forceCreate: Boolean
    ): Result<Unit> {
        val safeId = safeDocId(entity.id, "al")
        val docRef = db.collection("users").document(uid).collection("alerts").document(safeId)
        return try {
            requireUserId()
            val fields = buildMap<String, Any> {
                put("instrumentKey", entity.instrumentKey.take(160))
                put("symbolLabel", entity.symbolLabel.take(64))
                put("conditionId", entity.conditionId.take(40))
                put("price", if (entity.price.isFinite()) entity.price else 0.0)
                put("triggerModeId", entity.triggerModeId.take(40))
                put("active", entity.active)
                put("message", entity.message.take(300))
                put("decimals", entity.decimals.coerceIn(0, 12).toLong())
                entity.lastEvaluatedPrice?.takeIf { it.isFinite() }?.let { put("lastEvaluatedPrice", it) }
                put("createdAtMs", entity.createdAt.coerceAtLeast(0L))
                put("triggeredCount", entity.triggeredCount.coerceAtLeast(0).toLong())
                entity.lastTriggeredAt?.takeIf { it >= 0L }?.let { put("lastTriggeredAt", it) }
                put("clientUpdatedAtMs", clientUpdatedAtMs.coerceAtLeast(0L))
            }
            if (forceCreate || safeId !in knownRemoteAlerts) {
                docRef.set(fields + mapOf("createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())).await()
                knownRemoteAlerts.add(safeId)
            } else {
                docRef.update(fields + mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            }
            onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (forceCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            Result.failure(e)
        }
    }

    private suspend fun pushAlertHistoryInternal(uid: String, entry: AlertHistoryEntity): Result<Unit> {
        val safeId = safeDocId(entry.id, "ah")
        if (safeId in knownRemoteHistory) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("alertHistory").document(safeId)
        return try {
            requireUserId()
            val payload = mapOf(
                "alertId" to safeDocId(entry.alertId, "al").take(128),
                "instrumentKey" to entry.instrumentKey.take(160),
                "symbolLabel" to entry.symbolLabel.take(64),
                "conditionId" to entry.conditionId.take(40),
                "targetPrice" to if (entry.targetPrice.isFinite()) entry.targetPrice else 0.0,
                "hitPrice" to if (entry.hitPrice.isFinite()) entry.hitPrice else 0.0,
                "message" to entry.message.take(300),
                "decimals" to entry.decimals.coerceIn(0, 12).toLong(),
                "triggeredAt" to entry.triggeredAt.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            knownRemoteHistory.add(safeId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun pushDrawingInternal(
        uid: String,
        entity: ChartDrawingEntity,
        clientUpdatedAtMs: Long,
        forceCreate: Boolean
    ): Result<Unit> {
        val safeId = safeDocId(entity.id, "dr")
        val docRef = db.collection("users").document(uid).collection("drawings").document(safeId)
        return try {
            requireUserId()
            val fields = encodeDrawingFields(entity, clientUpdatedAtMs)
            if (forceCreate || safeId !in knownRemoteDrawings) {
                docRef.set(fields + mapOf("createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())).await()
                knownRemoteDrawings.add(safeId)
            } else {
                docRef.update(fields + mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            }
            onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (forceCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            Result.failure(e)
        }
    }

    private suspend fun pushPineScriptInternal(
        uid: String,
        record: PineScriptRecord,
        clientUpdatedAtMs: Long,
        forceCreate: Boolean
    ): Result<Unit> {
        val safeId = safeDocId(record.id, "ps")
        val docRef = db.collection("users").document(uid).collection("pineScripts").document(safeId)
        return try {
            requireUserId()
            val fields = mapOf(
                "name" to record.name.trim().ifBlank { "Untitled Script" }.take(60),
                "code" to record.code.take(PineScriptRepository.MAX_SCRIPT_CODE_CHARS),
                "overlay" to record.overlay,
                "strategy" to record.isStrategy,
                "description" to record.description.trim().take(200),
                "clientUpdatedAtMs" to clientUpdatedAtMs.coerceAtLeast(0L)
            )
            if (forceCreate || safeId !in knownRemoteScripts) {
                docRef.set(
                    fields + mapOf(
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                knownRemoteScripts.add(safeId)
            } else {
                docRef.update(
                    fields + mapOf("updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            onSyncStatus(SyncStatus.Synced(System.currentTimeMillis()))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (forceCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            onSyncStatus(if (isNetworkUnavailableError(e)) SyncStatus.Offline else SyncStatus.Error(friendlyFirestoreMessage(e)))
            Result.failure(e)
        }
    }

    // --- Encoders / Decoders ---

    private fun encodeWorkspacePreferences(prefs: WorkspacePreferences, clientUpdatedAtMs: Long): Map<String, Any> {
        val s = prefs.settings
        val settingsMap = mapOf(
            "crosshairMode" to s.crosshairMode.id,
            "showGrid" to s.showGrid,
            "gridShowHorizontal" to s.gridShowHorizontal,
            "gridShowVertical" to s.gridShowVertical,
            "gridDashed" to s.gridDashed,
            "gridAlpha" to s.gridAlpha.toDouble(),
            "gridColorHex" to s.gridColorHex,
            "showVolume" to s.showVolume,
            "logScale" to s.logScale,
            "autoScale" to s.autoScale,
            "layoutPreset" to s.layoutPreset.id,
            "syncSymbol" to s.syncSymbol,
            "syncTimeframe" to s.syncTimeframe,
            "magnetMode" to s.magnetMode,
            "stayInDrawingMode" to s.stayInDrawingMode,
            "drawingsLocked" to s.drawingsLocked,
            "drawingsHidden" to s.drawingsHidden,
            "showLeftRail" to s.showLeftRail,
            "showCountdown" to s.showCountdown,
            "drawingColorHex" to s.drawingColorHex,
            "bullCandleColorHex" to s.bullCandleColorHex,
            "bearCandleColorHex" to s.bearCandleColorHex,
            "themeMode" to s.themeMode.id,
            "textScale" to s.textScale.coerceIn(0.8f, 1.35f).toDouble()
        )
        val indicatorsList = prefs.indicators.take(60).map { jsonObjectToMap(ChartJsonCodecs.encodeIndicatorConfig(it)) }
        val indicatorDefaultsMap = prefs.indicatorDefaults.entries.take(80).associate { (k, v) ->
            k.id to jsonObjectToMap(ChartJsonCodecs.encodeIndicatorConfig(v))
        }
        val drawingDefaultsMap = prefs.drawingToolDefaults.entries.take(80).associate { (k, v) ->
            k.id to jsonObjectToMap(ChartJsonCodecs.encodeDrawingTemplate(v))
        }
        return mapOf(
            "activeInstrumentKey" to prefs.activeInstrumentKey.ifBlank { "binance:spot:BTCUSDT" }.take(160),
            "secondaryInstrumentKey" to prefs.secondaryInstrumentKey.ifBlank { "binance:spot:ETHUSDT" }.take(160),
            "paneInstrumentKeys" to prefs.paneInstrumentKeys.take(8),
            "paneTimeframeIds" to prefs.paneTimeframeIds.take(8),
            "timeframeId" to prefs.timeframe.id.ifBlank { "1h" }.take(32),
            "customTimeframeIds" to prefs.customTimeframes.map { it.id }.distinct().take(40),
            "pinnedTimeframeIds" to prefs.pinnedTimeframes.distinct().take(40),
            "favoriteTools" to prefs.favoriteTools.distinct().take(60),
            "chartTypeId" to prefs.chartType.id.take(40),
            "settings" to settingsMap,
            "indicators" to indicatorsList,
            "indicatorDefaults" to indicatorDefaultsMap,
            "drawingToolDefaults" to drawingDefaultsMap,
            "clientUpdatedAtMs" to clientUpdatedAtMs.coerceAtLeast(0L)
        )
    }

    private fun parseWorkspacePreferences(data: Map<String, Any>): WorkspacePreferences {
        val defaults = WorkspacePreferences()
        val paneKeys = (data["paneInstrumentKeys"] as? List<*>)
            ?.mapNotNull { it as? String }?.takeIf { it.size >= 4 }
            ?: defaults.paneInstrumentKeys
        val paneTfs = (data["paneTimeframeIds"] as? List<*>)
            ?.mapNotNull { it as? String }?.takeIf { it.size >= 4 }
            ?: defaults.paneTimeframeIds
        val customTfs = (data["customTimeframeIds"] as? List<*>)
            ?.mapNotNull { (it as? String)?.takeIf(String::isNotBlank)?.let(TimeframeSpec::fromId) }
            ?: defaults.customTimeframes
        val pinnedTfs = (data["pinnedTimeframeIds"] as? List<*>)
            ?.mapNotNull { it as? String }?.takeIf { it.isNotEmpty() }
            ?: defaults.pinnedTimeframes
        val favTools = (data["favoriteTools"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?: defaults.favoriteTools
        val sMap = data["settings"] as? Map<*, *> ?: emptyMap<String, Any>()
        val settings = ChartSettings(
            crosshairMode = CrosshairMode.fromId(sMap["crosshairMode"] as? String ?: CrosshairMode.FULL.id),
            showGrid = sMap["showGrid"] as? Boolean ?: true,
            gridShowHorizontal = sMap["gridShowHorizontal"] as? Boolean ?: true,
            gridShowVertical = sMap["gridShowVertical"] as? Boolean ?: true,
            gridDashed = sMap["gridDashed"] as? Boolean ?: false,
            gridAlpha = (sMap["gridAlpha"] as? Number)?.toFloat() ?: 0.20f,
            gridColorHex = (sMap["gridColorHex"] as? Number)?.toLong() ?: 0L,
            showVolume = sMap["showVolume"] as? Boolean ?: false,
            logScale = sMap["logScale"] as? Boolean ?: false,
            autoScale = sMap["autoScale"] as? Boolean ?: true,
            layoutPreset = LayoutPreset.fromId(sMap["layoutPreset"] as? String ?: LayoutPreset.SINGLE.id),
            syncSymbol = sMap["syncSymbol"] as? Boolean ?: false,
            syncTimeframe = sMap["syncTimeframe"] as? Boolean ?: true,
            magnetMode = sMap["magnetMode"] as? Boolean ?: false,
            stayInDrawingMode = sMap["stayInDrawingMode"] as? Boolean ?: false,
            drawingsLocked = sMap["drawingsLocked"] as? Boolean ?: false,
            drawingsHidden = sMap["drawingsHidden"] as? Boolean ?: false,
            showLeftRail = sMap["showLeftRail"] as? Boolean ?: true,
            showCountdown = sMap["showCountdown"] as? Boolean ?: true,
            drawingColorHex = (sMap["drawingColorHex"] as? Number)?.toLong() ?: 0xFF2962FFL,
            bullCandleColorHex = (sMap["bullCandleColorHex"] as? Number)?.toLong() ?: 0xFF089981L,
            bearCandleColorHex = (sMap["bearCandleColorHex"] as? Number)?.toLong() ?: 0xFFF23645L,
            themeMode = AppThemeMode.fromId(sMap["themeMode"] as? String ?: AppThemeMode.DARK.id),
            textScale = ((sMap["textScale"] as? Number)?.toFloat() ?: 1.0f).coerceIn(0.8f, 1.35f)
        )
        val indicators = (data["indicators"] as? List<*>)?.mapNotNull { entry ->
            (entry as? Map<*, *>)?.let { ChartJsonCodecs.parseIndicatorConfig(mapToJsonObject(it)) }
        } ?: emptyList()
        val indicatorDefaults = buildMap<IndicatorType, IndicatorConfig> {
            (data["indicatorDefaults"] as? Map<*, *>)?.forEach { (_, v) ->
                (v as? Map<*, *>)?.let { map ->
                    ChartJsonCodecs.parseIndicatorConfig(mapToJsonObject(map))?.let { cfg ->
                        put(cfg.type, cfg)
                    }
                }
            }
        }
        val drawingDefaults = buildMap<DrawingTool, com.example.model.ChartDrawing> {
            (data["drawingToolDefaults"] as? Map<*, *>)?.forEach { (_, v) ->
                (v as? Map<*, *>)?.let { map ->
                    ChartJsonCodecs.parseDrawingTemplate(mapToJsonObject(map))?.let { tpl ->
                        put(tpl.tool, tpl)
                    }
                }
            }
        }
        return WorkspacePreferences(
            activeInstrumentKey = data["activeInstrumentKey"] as? String ?: paneKeys[0],
            secondaryInstrumentKey = data["secondaryInstrumentKey"] as? String ?: paneKeys[1],
            paneInstrumentKeys = paneKeys,
            paneTimeframeIds = paneTfs,
            timeframe = TimeframeSpec.fromId(data["timeframeId"] as? String ?: defaults.timeframe.id),
            customTimeframes = customTfs,
            pinnedTimeframes = pinnedTfs,
            favoriteTools = favTools,
            chartType = ChartType.fromId(data["chartTypeId"] as? String ?: defaults.chartType.id),
            settings = settings,
            indicators = indicators,
            indicatorDefaults = indicatorDefaults,
            drawingToolDefaults = drawingDefaults
        )
    }

    private fun parseWatchlistItem(data: Map<String, Any>): WatchlistItemEntity? {
        val wlId = data["watchlistId"] as? String ?: return null
        val instKey = data["instrumentKey"] as? String ?: return null
        return WatchlistItemEntity(
            id = "${wlId}__${instKey}",
            watchlistId = wlId,
            instrumentKey = instKey,
            symbol = data["symbol"] as? String ?: instKey.substringAfterLast(':'),
            nativeSymbol = data["nativeSymbol"] as? String ?: instKey.substringAfterLast(':'),
            base = data["base"] as? String ?: "",
            quote = data["quote"] as? String,
            name = data["name"] as? String ?: "",
            sourceId = data["sourceId"] as? String ?: "binance",
            productId = data["productId"] as? String ?: "spot",
            categoryName = data["categoryName"] as? String ?: "CRYPTO",
            refPrice = (data["refPrice"] as? Number)?.toDouble() ?: 0.0,
            decimals = (data["decimals"] as? Number)?.toInt(),
            addedAt = (data["addedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private fun parsePriceAlert(docId: String, data: Map<String, Any>): PriceAlertEntity? {
        val instKey = data["instrumentKey"] as? String ?: return null
        return PriceAlertEntity(
            id = docId,
            instrumentKey = instKey,
            symbolLabel = data["symbolLabel"] as? String ?: instKey.substringAfterLast(':'),
            conditionId = data["conditionId"] as? String ?: "above",
            price = (data["price"] as? Number)?.toDouble() ?: return null,
            triggerModeId = data["triggerModeId"] as? String ?: "once",
            active = data["active"] as? Boolean ?: true,
            message = data["message"] as? String ?: "",
            decimals = ((data["decimals"] as? Number)?.toInt() ?: 2).coerceIn(0, 12),
            lastEvaluatedPrice = (data["lastEvaluatedPrice"] as? Number)?.toDouble(),
            createdAt = (data["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            triggeredCount = ((data["triggeredCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            lastTriggeredAt = (data["lastTriggeredAt"] as? Number)?.toLong()
        )
    }

    private fun parseAlertHistory(docId: String, data: Map<String, Any>): AlertHistoryEntity? {
        val instKey = data["instrumentKey"] as? String ?: return null
        return AlertHistoryEntity(
            id = docId,
            alertId = data["alertId"] as? String ?: "",
            instrumentKey = instKey,
            symbolLabel = data["symbolLabel"] as? String ?: instKey.substringAfterLast(':'),
            conditionId = data["conditionId"] as? String ?: "above",
            targetPrice = (data["targetPrice"] as? Number)?.toDouble() ?: 0.0,
            hitPrice = (data["hitPrice"] as? Number)?.toDouble() ?: 0.0,
            message = data["message"] as? String ?: "",
            decimals = ((data["decimals"] as? Number)?.toInt() ?: 2).coerceIn(0, 12),
            triggeredAt = (data["triggeredAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private fun encodeDrawingFields(entity: ChartDrawingEntity, clientUpdatedAtMs: Long): Map<String, Any> {
        var lineStyleId = "solid"
        var fillAlpha = 0.14
        var showLabels = true
        var customText = ""
        var locked = false
        var extendLeft = false
        var extendRight = false
        var pointsList: List<Any> = emptyList()
        var fibConfigMap: Map<String, Any>? = null
        var positionConfigMap: Map<String, Any>? = null

        try {
            val trimmed = entity.pointsJson.trim()
            if (trimmed.startsWith("{")) {
                val root = JSONObject(trimmed)
                lineStyleId = root.optString("style", "solid").ifBlank { "solid" }.take(32)
                fillAlpha = root.optDouble("fillAlpha", 0.14).coerceIn(0.0, 1.0)
                showLabels = root.optBoolean("showLabels", true)
                customText = root.optString("customText", "").take(1000)
                locked = root.optBoolean("locked", false)
                extendLeft = root.optBoolean("extendLeft", false)
                extendRight = root.optBoolean("extendRight", false)
                root.optJSONArray("pts")?.let { arr -> pointsList = jsonArrayToList(arr).take(500) }
                root.optJSONObject("fibConfig")?.let { fibConfigMap = jsonObjectToMap(it) }
                root.optJSONObject("positionConfig")?.let { positionConfigMap = jsonObjectToMap(it) }
            } else {
                pointsList = jsonArrayToList(JSONArray(trimmed)).take(500)
            }
        } catch (_: Exception) {
        }

        return buildMap {
            put("instrumentKey", entity.instrumentKey.take(160))
            put("toolId", entity.toolId.ifBlank { "trendline" }.take(40))
            put("colorHex", entity.colorHex)
            put("strokeWidth", entity.strokeWidth.toDouble().coerceIn(0.0, 30.0))
            put("lineStyleId", lineStyleId)
            put("fillAlpha", fillAlpha)
            put("showLabels", showLabels)
            put("customText", customText)
            put("locked", locked)
            put("extendLeft", extendLeft)
            put("extendRight", extendRight)
            put("points", pointsList)
            fibConfigMap?.let { put("fibConfig", it) }
            positionConfigMap?.let { put("positionConfig", it) }
            put("clientUpdatedAtMs", clientUpdatedAtMs.coerceAtLeast(0L))
        }
    }

    private fun parseDrawing(docId: String, data: Map<String, Any>): ChartDrawingEntity? {
        val instKey = data["instrumentKey"] as? String ?: return null
        val toolId = data["toolId"] as? String ?: "trendline"
        val ptsArr = JSONArray()
        (data["points"] as? List<*>)?.forEach { p ->
            (p as? Map<*, *>)?.let { ptsArr.put(mapToJsonObject(it)) }
        }
        val root = JSONObject().apply {
            put("pts", ptsArr)
            put("style", data["lineStyleId"] as? String ?: "solid")
            put("fillAlpha", (data["fillAlpha"] as? Number)?.toDouble() ?: 0.14)
            put("showLabels", data["showLabels"] as? Boolean ?: true)
            put("customText", data["customText"] as? String ?: "")
            put("locked", data["locked"] as? Boolean ?: false)
            put("extendLeft", data["extendLeft"] as? Boolean ?: false)
            put("extendRight", data["extendRight"] as? Boolean ?: false)
            (data["fibConfig"] as? Map<*, *>)?.let { put("fibConfig", mapToJsonObject(it)) }
            (data["positionConfig"] as? Map<*, *>)?.let { put("positionConfig", mapToJsonObject(it)) }
        }
        return ChartDrawingEntity(
            id = docId,
            instrumentKey = instKey,
            toolId = toolId,
            pointsJson = root.toString(),
            colorHex = (data["colorHex"] as? Number)?.toLong() ?: 0xFF2962FFL,
            strokeWidth = (data["strokeWidth"] as? Number)?.toFloat() ?: 1.5f
        )
    }

    private fun parsePineScript(docId: String, data: Map<String, Any>): PineScriptRecord? {
        val name = (data["name"] as? String)?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return PineScriptRecord(
            id = docId,
            name = name.take(60),
            code = (data["code"] as? String)?.take(PineScriptRepository.MAX_SCRIPT_CODE_CHARS) ?: "",
            overlay = (data["overlay"] as? Boolean) ?: true,
            isStrategy = (data["strategy"] as? Boolean) ?: false,
            description = (data["description"] as? String)?.take(200) ?: "",
            updatedAtMs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }
}
