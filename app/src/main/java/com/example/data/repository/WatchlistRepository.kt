package com.example.data.repository

import com.example.data.local.WatchlistDao
import com.example.data.local.WatchlistEntity
import com.example.data.local.WatchlistItemEntity
import com.example.data.network.ExchangeCatalogData
import com.example.model.ExchangeId
import com.example.model.MarketCategory
import com.example.model.MarketInstrument
import com.example.model.ProductType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

data class WatchlistWithItems(
    val id: String,
    val name: String,
    val createdAt: Long,
    val isActive: Boolean,
    val items: List<WatchlistItemEntity>
)

sealed class WatchlistActionResult {
    data object Ok : WatchlistActionResult()
    data class Error(val message: String) : WatchlistActionResult()
}

class WatchlistRepository(
    private val dao: WatchlistDao
) {
    val watchlists: Flow<List<WatchlistWithItems>> = combine(
        dao.observeWatchlists(),
        dao.observeAllItems()
    ) { lists, items ->
        val byList = items.groupBy { it.watchlistId }
        lists.map { wl ->
            WatchlistWithItems(
                id = wl.id,
                name = wl.name,
                createdAt = wl.createdAt,
                isActive = wl.isActive,
                items = byList[wl.id].orEmpty()
            )
        }
    }

    suspend fun ensureSeeded() {
        if (dao.getWatchlistsOnce().isNotEmpty()) return
        val wlId = "wl_default"
        val now = System.currentTimeMillis()
        dao.upsertWatchlist(WatchlistEntity(id = wlId, name = "My Watchlist", createdAt = now, isActive = true))
        val defaults = ExchangeCatalogData.defaultWatchlistKeys.mapIndexedNotNull { idx, key ->
            val inst = ExchangeCatalogData.defaultInstruments.find { it.key == key } ?: return@mapIndexedNotNull null
            inst.toEntity(wlId, now + idx)
        }
        dao.upsertItems(defaults)
    }

    suspend fun selectWatchlist(id: String) {
        dao.setActiveWatchlist(id)
    }

    suspend fun createWatchlist(rawName: String): WatchlistActionResult {
        val name = rawName.trim()
        if (name.isEmpty()) return WatchlistActionResult.Error("Enter a watchlist name.")
        if (name.length > 30) return WatchlistActionResult.Error("Keep name under 30 characters.")
        val existing = dao.getWatchlistsOnce()
        if (existing.any { it.name.equals(name, ignoreCase = true) }) {
            return WatchlistActionResult.Error("A watchlist named \"$name\" already exists.")
        }
        val id = "wl_${UUID.randomUUID().toString().take(8)}"
        dao.upsertWatchlist(WatchlistEntity(id = id, name = name, createdAt = System.currentTimeMillis(), isActive = false))
        dao.setActiveWatchlist(id)
        return WatchlistActionResult.Ok
    }

    suspend fun renameWatchlist(id: String, rawName: String): WatchlistActionResult {
        val name = rawName.trim()
        if (name.isEmpty()) return WatchlistActionResult.Error("Enter a watchlist name.")
        if (name.length > 30) return WatchlistActionResult.Error("Keep name under 30 characters.")
        val existing = dao.getWatchlistsOnce()
        if (existing.any { it.id != id && it.name.equals(name, ignoreCase = true) }) {
            return WatchlistActionResult.Error("A watchlist named \"$name\" already exists.")
        }
        dao.renameWatchlist(id, name)
        return WatchlistActionResult.Ok
    }

    suspend fun deleteWatchlist(id: String) {
        val all = dao.getWatchlistsOnce()
        dao.deleteItemsByWatchlist(id)
        dao.deleteWatchlist(id)
        val remaining = all.filter { it.id != id }
        if (remaining.isEmpty()) {
            val fallbackId = "wl_${UUID.randomUUID().toString().take(8)}"
            dao.upsertWatchlist(
                WatchlistEntity(
                    id = fallbackId,
                    name = "My Watchlist",
                    createdAt = System.currentTimeMillis(),
                    isActive = true
                )
            )
        } else if (all.find { it.id == id }?.isActive == true) {
            dao.setActiveWatchlist(remaining.first().id)
        }
    }

    suspend fun toggleInstrument(watchlistId: String, instrument: MarketInstrument, currentlyMember: Boolean) {
        if (currentlyMember) {
            dao.deleteItem(watchlistId, instrument.key)
        } else {
            dao.upsertItem(instrument.toEntity(watchlistId, System.currentTimeMillis()))
        }
    }

    suspend fun restoreItem(item: WatchlistItemEntity) {
        dao.upsertItem(item)
    }

    suspend fun removeItem(watchlistId: String, instrumentKey: String) {
        dao.deleteItem(watchlistId, instrumentKey)
    }

    private fun MarketInstrument.toEntity(watchlistId: String, addedAt: Long): WatchlistItemEntity {
        return WatchlistItemEntity(
            id = "${watchlistId}__${key}",
            watchlistId = watchlistId,
            instrumentKey = key,
            symbol = symbol,
            nativeSymbol = nativeSymbol,
            base = base,
            quote = quote,
            name = name,
            sourceId = source.id,
            productId = product.id,
            categoryName = category.name,
            refPrice = price ?: refPrice,
            decimals = decimals,
            addedAt = addedAt
        )
    }
}

fun WatchlistItemEntity.toFallbackInstrument(): MarketInstrument {
    val src = ExchangeId.entries.find { it.id == sourceId } ?: ExchangeId.BINANCE
    val prod = ProductType.entries.find { it.id == productId } ?: ProductType.SPOT
    val cat = MarketCategory.entries.find { it.name == categoryName } ?: MarketCategory.CRYPTO
    return MarketInstrument(
        key = instrumentKey,
        feedId = "${src.id}:${prod.id}",
        source = src,
        product = prod,
        category = cat,
        symbol = symbol,
        nativeSymbol = nativeSymbol,
        base = base,
        quote = quote,
        name = name,
        decimals = decimals,
        refPrice = refPrice
    )
}
