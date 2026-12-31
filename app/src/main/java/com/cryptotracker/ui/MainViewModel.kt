package com.cryptotracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cryptotracker.data.CoinPrice
import com.cryptotracker.data.CryptoRepository
import com.cryptotracker.data.db.PriceAlertEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val repository: CryptoRepository) : ViewModel() {

    private val _coins = MutableStateFlow<List<CoinPrice>>(emptyList())
    val coins: StateFlow<List<CoinPrice>> = _coins.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val alerts: StateFlow<List<PriceAlertEntity>> = repository.alerts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            repository.fetchTopCoins()
                .onSuccess { _coins.value = it }
                .onFailure { _error.value = it.message ?: "Failed to load prices" }
            _loading.value = false
        }
    }

    fun addAlert(coin: CoinPrice, threshold: Double, isAbove: Boolean) {
        viewModelScope.launch { repository.addAlert(coin, threshold, isAbove) }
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