package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "watchlists")
data class WatchlistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val isActive: Boolean = false
)

@Entity(tableName = "watchlist_items")
data class WatchlistItemEntity(
    @PrimaryKey val id: String, // "${watchlistId}__${instrumentKey}"
    val watchlistId: String,
    val instrumentKey: String,
    val symbol: String,
    val nativeSymbol: String,
    val base: String,
    val quote: String?,
    val name: String,
    val sourceId: String,
    val productId: String,
    val categoryName: String,
    val refPrice: Double,
    val decimals: Int?,
    val addedAt: Long
)

@Entity(tableName = "price_alerts")
data class PriceAlertEntity(
    @PrimaryKey val id: String,
    val instrumentKey: String,
    val symbolLabel: String,
    val conditionId: String,
    val price: Double,
    val triggerModeId: String,
    val active: Boolean,
    val message: String,
    val decimals: Int,
    val lastEvaluatedPrice: Double?,
    val createdAt: Long,
    val triggeredCount: Int,
    val lastTriggeredAt: Long?
)

@Entity(tableName = "alert_history")
data class AlertHistoryEntity(
    @PrimaryKey val id: String,
    val alertId: String,
    val instrumentKey: String,
    val symbolLabel: String,
    val conditionId: String,
    val targetPrice: Double,
    val hitPrice: Double,
    val message: String,
    val decimals: Int,
    val triggeredAt: Long
)

@Entity(tableName = "chart_drawings")
data class ChartDrawingEntity(
    @PrimaryKey val id: String,
    val instrumentKey: String,
    val toolId: String,
    val pointsJson: String,
    val colorHex: Long,
    val strokeWidth: Float
)

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM watchlists ORDER BY createdAt ASC")
    fun observeWatchlists(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM watchlists")
    suspend fun getWatchlistsOnce(): List<WatchlistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlist(entity: WatchlistEntity)

    @Query("UPDATE watchlists SET isActive = (id = :activeId)")
    suspend fun setActiveWatchlist(activeId: String)

    @Query("UPDATE watchlists SET name = :name WHERE id = :id")
    suspend fun renameWatchlist(id: String, name: String)

    @Query("DELETE FROM watchlists WHERE id = :id")
    suspend fun deleteWatchlist(id: String)

    @Query("SELECT * FROM watchlist_items ORDER BY addedAt ASC")
    fun observeAllItems(): Flow<List<WatchlistItemEntity>>

    @Query("SELECT * FROM watchlist_items ORDER BY addedAt ASC")
    suspend fun getAllItemsOnce(): List<WatchlistItemEntity>

    @Query("SELECT * FROM watchlist_items WHERE watchlistId = :watchlistId")
    suspend fun getItemsByWatchlistOnce(watchlistId: String): List<WatchlistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: WatchlistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<WatchlistItemEntity>)

    @Query("DELETE FROM watchlist_items WHERE watchlistId = :watchlistId AND instrumentKey = :instrumentKey")
    suspend fun deleteItem(watchlistId: String, instrumentKey: String)

    @Query("DELETE FROM watchlist_items WHERE watchlistId = :watchlistId")
    suspend fun deleteItemsByWatchlist(watchlistId: String)
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM price_alerts ORDER BY createdAt DESC")
    fun observeAlerts(): Flow<List<PriceAlertEntity>>

    @Query("SELECT * FROM price_alerts WHERE active = 1")
    suspend fun getActiveAlertsOnce(): List<PriceAlertEntity>

    @Query("SELECT * FROM price_alerts ORDER BY createdAt DESC")
    suspend fun getAllAlertsOnce(): List<PriceAlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(alert: PriceAlertEntity)

    @Query("DELETE FROM price_alerts WHERE id = :id")
    suspend fun deleteAlert(id: String)

    @Query("SELECT * FROM alert_history ORDER BY triggeredAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<AlertHistoryEntity>>

    @Query("SELECT * FROM alert_history ORDER BY triggeredAt DESC LIMIT 100")
    suspend fun getAllHistoryOnce(): List<AlertHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: AlertHistoryEntity)

    @Query("DELETE FROM alert_history")
    suspend fun clearHistory()
}

@Dao
interface DrawingDao {
    @Query("SELECT * FROM chart_drawings WHERE instrumentKey = :instrumentKey")
    fun observeDrawings(instrumentKey: String): Flow<List<ChartDrawingEntity>>

    @Query("SELECT * FROM chart_drawings")
    suspend fun getAllDrawingsOnce(): List<ChartDrawingEntity>

    @Query("SELECT * FROM chart_drawings WHERE instrumentKey = :instrumentKey")
    suspend fun getDrawingsByInstrumentOnce(instrumentKey: String): List<ChartDrawingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrawing(drawing: ChartDrawingEntity)

    @Query("DELETE FROM chart_drawings WHERE id = :id")
    suspend fun deleteDrawing(id: String)

    @Query("DELETE FROM chart_drawings WHERE instrumentKey = :instrumentKey")
    suspend fun clearDrawings(instrumentKey: String)
}

@Database(
    entities = [
        WatchlistEntity::class,
        WatchlistItemEntity::class,
        PriceAlertEntity::class,
        AlertHistoryEntity::class,
        ChartDrawingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class YouChartDatabase : RoomDatabase() {
    abstract fun watchlistDao(): WatchlistDao
    abstract fun alertDao(): AlertDao
    abstract fun drawingDao(): DrawingDao

    companion object {
        @Volatile
        private var INSTANCE: YouChartDatabase? = null

        fun getInstance(context: Context): YouChartDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YouChartDatabase::class.java,
                    "youchart.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
