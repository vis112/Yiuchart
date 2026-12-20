package com.example.ui.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.WatchlistItemEntity
import com.example.data.network.ExchangeCatalogData
import com.example.data.repository.MarketRepository
import com.example.data.repository.WatchlistActionResult
import com.example.data.repository.WatchlistRepository
import com.example.data.repository.WatchlistWithItems
import com.example.data.repository.toFallbackInstrument
import com.example.model.FeedState
import com.example.model.FeedStatus
import com.example.model.MarketCategory
import com.example.model.MarketInstrument
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WatchlistSort(val label: String) {
    ADDED("Added order"),
    SYMBOL("Symbol A–Z"),
    PRICE("Highest price"),
    GAINERS("24h % Change")
}

data class WatchlistRow(
    val entity: WatchlistItemEntity,
    val instrument: MarketInstrument
)

data class WatchlistUiState(
    val lists: List<WatchlistWithItems> = emptyList(),
    val activeList: WatchlistWithItems? = null,
    val rows: List<WatchlistRow> = emptyList(),
    val categoryFilter: MarketCategory? = null,
    val sort: WatchlistSort = WatchlistSort.ADDED,
    val searchQuery: String = "",
    val refreshing: Boolean = false,
    val feedsUp: Int = 0,
    val feedsError: Int = 0,
    val feedsTotal: Int = 0,
    val undoItem: WatchlistItemEntity? = null
)

class WatchlistViewModel(
    private val watchlistRepo: WatchlistRepository,
    private val marketRepo: MarketRepository
) : ViewModel() {

    private val categoryFilter = MutableStateFlow<MarketCategory?>(null)
    private val sortMode = MutableStateFlow(WatchlistSort.ADDED)
    private val searchQuery = MutableStateFlow("")
    private val undoItem = MutableStateFlow<WatchlistItemEntity?>(null)
    private val pendingReorder = MutableStateFlow<Pair<String, List<WatchlistItemEntity>>?>(null)

    val feeds: StateFlow<Map<String, FeedState>> = marketRepo.feeds
    val allInstruments: StateFlow<Map<String, MarketInstrument>> = marketRepo.instruments

    private val filterCombined = combine(categoryFilter, sortMode, searchQuery, undoItem, pendingReorder) { cat, srt, q, undo, reorder ->
        FilterParams(cat, srt, q, undo, reorder)
    }

    val uiState: StateFlow<WatchlistUiState> = combine(
        watchlistRepo.watchlists,
        marketRepo.instruments,
        marketRepo.feeds,
        marketRepo.refreshing,
        filterCombined
    ) { lists, instMap, feedMap, isRefreshing, filters ->
        val active = lists.firstOrNull { it.isActive } ?: lists.firstOrNull()
        val effectiveItems = if (active != null && filters.pendingReorder?.first == active.id) {
            filters.pendingReorder.second
        } else {
            active?.items.orEmpty()
        }
        val rawRows = effectiveItems.map { ent ->
            val live = instMap[ent.instrumentKey] ?: ent.toFallbackInstrument()
            WatchlistRow(ent, live)
        }

        val filtered = rawRows
            .filter { row ->
                (filters.category == null || row.instrument.category == filters.category) &&
                    (filters.query.isBlank() || ExchangeCatalogData.matchesQuery(row.instrument, filters.query))
            }
            .let { list ->
                when (filters.sort) {
                    WatchlistSort.ADDED -> list.sortedBy { it.entity.addedAt }
                    WatchlistSort.SYMBOL -> list.sortedBy { it.instrument.symbol }
                    WatchlistSort.PRICE -> list.sortedByDescending { it.instrument.price ?: it.instrument.refPrice }
                    WatchlistSort.GAINERS -> list.sortedByDescending { it.instrument.changePercent ?: Double.NEGATIVE_INFINITY }
                }
            }

        val up = feedMap.values.count { it.status == FeedStatus.OK }
        val err = feedMap.values.count { it.status == FeedStatus.ERROR }

        WatchlistUiState(
            lists = lists,
            activeList = active,
            rows = filtered,
            categoryFilter = filters.category,
            sort = filters.sort,
            searchQuery = filters.query,
            refreshing = isRefreshing,
            feedsUp = up,
            feedsError = err,
            feedsTotal = feedMap.size,
            undoItem = filters.undo
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WatchlistUiState())

    fun selectWatchlist(id: String) {
        viewModelScope.launch { watchlistRepo.selectWatchlist(id) }
    }

    fun setCategoryFilter(category: MarketCategory?) {
        categoryFilter.value = category
    }

    fun setSort(sort: WatchlistSort) {
        sortMode.value = sort
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun refreshNow() {
        marketRepo.refreshAllLoadedOrCore()
    }

    fun requestFeeds(feedIds: Collection<String>) {
        marketRepo.refreshFeeds(feedIds)
    }

    suspend fun createWatchlist(name: String): WatchlistActionResult {
        return watchlistRepo.createWatchlist(name)
    }

    suspend fun renameWatchlist(id: String, name: String): WatchlistActionResult {
        return watchlistRepo.renameWatchlist(id, name)
    }

    fun deleteWatchlist(id: String) {
        viewModelScope.launch { watchlistRepo.deleteWatchlist(id) }
    }

    fun toggleInstrumentInActiveList(instrument: MarketInstrument, currentlyMember: Boolean) {
        val activeId = uiState.value.activeList?.id ?: return
        marketRepo.rememberInstrument(instrument)
        viewModelScope.launch {
            watchlistRepo.toggleInstrument(activeId, instrument, currentlyMember)
        }
    }

    fun removeRow(row: WatchlistRow) {
        val activeId = uiState.value.activeList?.id ?: return
        undoItem.value = row.entity
        viewModelScope.launch {
            watchlistRepo.removeItem(activeId, row.entity.instrumentKey)
        }
    }

    fun undoRemove() {
        val item = undoItem.value ?: return
        undoItem.value = null
        viewModelScope.launch {
            watchlistRepo.restoreItem(item)
        }
    }

    fun dismissUndo() {
        undoItem.value = null
    }

    fun moveRow(instrumentKey: String, direction: Int) {
        if (direction == 0) return
        val state = uiState.value
        val active = state.activeList ?: return
        val currentRows = state.rows
        val visibleIdx = currentRows.indexOfFirst { it.entity.instrumentKey == instrumentKey }
        if (visibleIdx < 0) return
        val targetVisibleIdx = visibleIdx + if (direction < 0) -1 else 1
        if (targetVisibleIdx !in currentRows.indices) return

        val baseItems = if (pendingReorder.value?.first == active.id) {
            pendingReorder.value!!.second.sortedBy { it.addedAt }
        } else {
            active.items.sortedBy { it.addedAt }
        }
        val reordered = if (state.sort == WatchlistSort.ADDED) {
            val mutable = baseItems.toMutableList()
            val targetKey = currentRows[targetVisibleIdx].entity.instrumentKey
            val idxA = mutable.indexOfFirst { it.instrumentKey == instrumentKey }
            val idxB = mutable.indexOfFirst { it.instrumentKey == targetKey }
            if (idxA < 0 || idxB < 0) return
            val tmp = mutable[idxA]
            mutable[idxA] = mutable[idxB]
            mutable[idxB] = tmp
            mutable
        } else {
            val visibleOrdered = currentRows.map { it.entity }.toMutableList()
            val tmp = visibleOrdered[visibleIdx]
            visibleOrdered[visibleIdx] = visibleOrdered[targetVisibleIdx]
            visibleOrdered[targetVisibleIdx] = tmp
            val visibleIds = visibleOrdered.map { it.id }.toSet()
            visibleOrdered + baseItems.filter { it.id !in visibleIds }
        }

        val minAddedAt = baseItems.minOfOrNull { it.addedAt } ?: (System.currentTimeMillis() - reordered.size)
        val stamped = reordered.mapIndexed { idx, item ->
            item.copy(addedAt = minAddedAt + idx)
        }
        pendingReorder.value = active.id to stamped
        if (sortMode.value != WatchlistSort.ADDED) {
            sortMode.value = WatchlistSort.ADDED
        }
        viewModelScope.launch {
            watchlistRepo.reorderItems(stamped)
            if (pendingReorder.value?.second === stamped) {
                pendingReorder.value = null
            }
        }
    }

    private data class FilterParams(
        val category: MarketCategory?,
        val sort: WatchlistSort,
        val query: String,
        val undo: WatchlistItemEntity?,
        val pendingReorder: Pair<String, List<WatchlistItemEntity>>?
    )

    class Factory(
        private val watchlistRepo: WatchlistRepository,
        private val marketRepo: MarketRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WatchlistViewModel(watchlistRepo, marketRepo) as T
        }
    }
}
