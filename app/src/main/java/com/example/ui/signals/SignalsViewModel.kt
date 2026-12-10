package com.example.ui.signals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.ExchangeCatalogData
import com.example.data.repository.MarketRepository
import com.example.data.repository.WatchlistRepository
import com.example.data.repository.toFallbackInstrument
import com.example.domain.IndicatorEngine
import com.example.model.MarketInstrument
import com.example.model.SignalBias
import com.example.model.TechnicalSignal
import com.example.model.Timeframe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SignalsTab(val label: String) {
    OVERVIEW("Overview"),
    SIGNALS("Signals")
}

data class SignalsUiState(
    val activeTab: SignalsTab = SignalsTab.OVERVIEW,
    val timeframe: Timeframe = Timeframe.TF_1H,
    val loading: Boolean = false,
    val signals: List<TechnicalSignal> = emptyList(),
    val updatedAt: Long? = null
)

class SignalsViewModel(
    private val marketRepo: MarketRepository,
    private val watchlistRepo: WatchlistRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignalsUiState())
    val uiState: StateFlow<SignalsUiState> = _uiState.asStateFlow()

    init {
        scanSignals()
    }

    fun setTab(tab: SignalsTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setTimeframe(tf: Timeframe) {
        _uiState.update { it.copy(timeframe = tf) }
        scanSignals()
    }

    fun scanSignals() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val tf = _uiState.value.timeframe
            val watchlists = watchlistRepo.watchlists.first()
            val activeItems = watchlists.firstOrNull { it.isActive }?.items
                ?: watchlists.firstOrNull()?.items.orEmpty()

            val instrumentsMap = marketRepo.instruments.value
            val targets = if (activeItems.isNotEmpty()) {
                activeItems.take(8).map { ent ->
                    instrumentsMap[ent.instrumentKey] ?: ent.toFallbackInstrument()
                }
            } else {
                ExchangeCatalogData.defaultInstruments.take(6)
            }

            val computed = mutableListOf<TechnicalSignal>()
            for (inst in targets) {
                val res = marketRepo.fetchCandles(inst, tf, 120)
                val sig = IndicatorEngine.analyzeSignal(inst, res.candles, res.isSimulated)
                if (sig != null) computed.add(sig)
            }

            // Sort most decisive signals first
            val ordered = computed.sortedByDescending {
                (if (it.bias != SignalBias.NEUTRAL) 100 else 0) + it.confidence
            }

            _uiState.update {
                it.copy(
                    loading = false,
                    signals = ordered,
                    updatedAt = System.currentTimeMillis()
                )
            }
        }
    }

    class Factory(
        private val marketRepo: MarketRepository,
        private val watchlistRepo: WatchlistRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SignalsViewModel(marketRepo, watchlistRepo) as T
        }
    }
}
