package com.cryptotracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cryptotracker.data.Candle
import com.cryptotracker.data.CoinDetail
import com.cryptotracker.data.CoinPrice
import com.cryptotracker.data.CryptoRepository
import com.cryptotracker.data.TrendingCoin
import com.cryptotracker.data.db.PriceAlertEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CoinDetailUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val coin: CoinDetail? = null,
    val prices: List<Double> = emptyList(),
    val candles: List<Candle> = emptyList(),
    val days: Int = 1
)

class MainViewModel(private val repository: CryptoRepository) : ViewModel() {

    private val _coins = MutableStateFlow<List<CoinPrice>>(emptyList())
    val coins: StateFlow<List<CoinPrice>> = _coins.asStateFlow()

    private val _trending = MutableStateFlow<List<TrendingCoin>>(emptyList())
    val trending: StateFlow<List<TrendingCoin>> = _trending.asStateFlow()

    private val _favoriteCoins = MutableStateFlow<List<CoinPrice>>(emptyList())
    val favoriteCoins: StateFlow<List<CoinPrice>> = _favoriteCoins.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = repository.favoriteIds
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<CoinPrice>>(emptyList())
    val searchResults: StateFlow<List<CoinPrice>> = _searchResults.asStateFlow()

    private val _detail = MutableStateFlow(CoinDetailUiState())
    val detail: StateFlow<CoinDetailUiState> = _detail.asStateFlow()

    val alerts: StateFlow<List<PriceAlertEntity>> = repository.alerts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private var currentCoinId: String? = null
    private var searchJob: Job? = null
    private var refreshJob: Job? = null

    init {
        refresh()
        observeFavorites()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _loading.value = true
            _error.value = null
            repository.fetchTopCoins(50)
                .onSuccess { _coins.value = it }
                .onFailure { _error.value = it.message ?: "Failed to load prices" }
            repository.fetchTrending().onSuccess { _trending.value = it }
            _loading.value = false
        }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            repository.favoriteIds.collectLatest { ids ->
                if (ids.isEmpty()) {
                    _favoriteCoins.value = emptyList()
                } else {
                    repository.fetchMarketsByIds(ids).onSuccess { _favoriteCoins.value = it }
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            return
        }
        searchJob = viewModelScope.launch {
            delay(350)
            repository.searchCoins(query).onSuccess { _searchResults.value = it }
        }
    }

    fun clearSearch() {
        onSearchQueryChange("")
    }

    fun toggleFavorite(coin: CoinPrice) {
        viewModelScope.launch {
            if (favoriteIds.value.contains(coin.id)) repository.removeFavorite(coin.id)
            else repository.addFavorite(coin)
        }
    }

    fun openCoin(id: String) {
        currentCoinId = id
        val days = _detail.value.days
        viewModelScope.launch {
            _detail.value = CoinDetailUiState(loading = true, days = days)
            val coin = repository.fetchCoinDetail(id)
            val chart = repository.fetchMarketChart(id, days)
            val ohlc = repository.fetchOhlc(id, days)
            _detail.value = CoinDetailUiState(
                loading = false,
                error = coin.exceptionOrNull()?.message,
                coin = coin.getOrNull(),
                prices = chart.getOrElse { emptyList() },
                candles = ohlc.getOrElse { emptyList() },
                days = days
            )
        }
    }

    fun changeDays(days: Int) {
        val id = currentCoinId ?: return
        viewModelScope.launch {
            _detail.value = _detail.value.copy(days = days, loading = true)
            val chart = repository.fetchMarketChart(id, days)
            val ohlc = repository.fetchOhlc(id, days)
            _detail.value = _detail.value.copy(
                loading = false,
                prices = chart.getOrElse { emptyList() },
                candles = ohlc.getOrElse { emptyList() },
                days = days
            )
        }
    }

    fun closeDetail() {
        currentCoinId = null
        _detail.value = CoinDetailUiState()
    }

    fun addAlert(coinId: String, coinName: String, threshold: Double, isAbove: Boolean) {
        viewModelScope.launch { repository.addAlert(coinId, coinName, threshold, isAbove) }
    }

    fun removeAlert(alert: PriceAlertEntity) {
        viewModelScope.launch { repository.removeAlert(alert) }
    }
}

class MainViewModelFactory(private val repository: CryptoRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        MainViewModel(repository) as T
}
