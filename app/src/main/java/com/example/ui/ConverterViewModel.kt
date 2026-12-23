package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ExchangeRateRepository
import com.example.data.RatePreferencesRepository
import com.example.domain.CurrencyMath
import com.example.domain.CurrencyType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface RateFetchStatus {
    data object Idle : RateFetchStatus
    data object Loading : RateFetchStatus
    data class AutoSuccess(val formattedTime: String) : RateFetchStatus
    data object ManualOverride : RateFetchStatus
    data class Error(val hasCachedRate: Boolean) : RateFetchStatus
}

data class ConverterUiState(
    val egpRateText: String = "",
    val sspRateText: String = "",
    val egpIsManual: Boolean = false,
    val rateFetchStatus: RateFetchStatus = RateFetchStatus.Idle,
    val usdText: String = "",
    val sspText: String = "",
    val egpText: String = "",
    val activeCurrency: CurrencyType? = null
) {
    val hasAnyAmount: Boolean
        get() = usdText.isNotEmpty() || sspText.isNotEmpty() || egpText.isNotEmpty()

    val hasValidSspRate: Boolean
        get() = CurrencyMath.parsePositiveDecimal(sspRateText) != null

    val hasValidEgpRate: Boolean
        get() = CurrencyMath.parsePositiveDecimal(egpRateText) != null
}

class ConverterViewModel(
    private val rateRepository: ExchangeRateRepository,
    private val prefsRepository: RatePreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConverterUiState())
    val uiState: StateFlow<ConverterUiState> = _uiState.asStateFlow()

    init {
        loadSavedAndRefresh()
    }

    private fun loadSavedAndRefresh() {
        viewModelScope.launch {
            val saved = prefsRepository.loadSavedRates()
            val initialStatus = when {
                saved.egpIsManual -> RateFetchStatus.ManualOverride
                saved.egpLastUpdatedEpochMs > 0L -> RateFetchStatus.AutoSuccess(
                    formatTimestamp(saved.egpLastUpdatedEpochMs)
                )
                else -> RateFetchStatus.Idle
            }

            _uiState.update {
                it.copy(
                    egpRateText = saved.egpRateText,
                    sspRateText = saved.sspRateText,
                    egpIsManual = saved.egpIsManual,
                    rateFetchStatus = initialStatus
                )
            }

            // Always auto-fetch live USD -> EGP on launch unless the user manually overrode it
            if (!saved.egpIsManual) {
                fetchLiveEgpRate(forceSwitchToAuto = true)
            }
        }
    }

    fun onRefreshEgpRateClicked() {
        fetchLiveEgpRate(forceSwitchToAuto = true)
    }

    private fun fetchLiveEgpRate(forceSwitchToAuto: Boolean) {
        if (_uiState.value.rateFetchStatus is RateFetchStatus.Loading) return

        viewModelScope.launch {
            _uiState.update { it.copy(rateFetchStatus = RateFetchStatus.Loading) }

            val result = rateRepository.fetchUsdToEgpRate()
            result.onSuccess { fetched ->
                val isManual = if (forceSwitchToAuto) false else _uiState.value.egpIsManual
                prefsRepository.saveEgpRate(
                    rateText = fetched.rateText,
                    isManual = isManual,
                    updatedEpochMs = fetched.fetchedAtEpochMs
                )
                _uiState.update { current ->
                    val updated = current.copy(
                        egpRateText = fetched.rateText,
                        egpIsManual = isManual,
                        rateFetchStatus = RateFetchStatus.AutoSuccess(
                            formatTimestamp(fetched.fetchedAtEpochMs)
                        )
                    )
                    recalculateFromActive(updated)
                }
            }.onFailure {
                _uiState.update { current ->
                    current.copy(
                        rateFetchStatus = RateFetchStatus.Error(
                            hasCachedRate = CurrencyMath.parsePositiveDecimal(current.egpRateText) != null
                        )
                    )
                }
            }
        }
    }

    fun onEgpRateChanged(raw: String) {
        val sanitized = CurrencyMath.sanitizeNumericInput(raw, maxFractionDigits = 4)
        val nowMs = System.currentTimeMillis()
        _uiState.update { current ->
            val updated = current.copy(
                egpRateText = sanitized,
                egpIsManual = true,
                rateFetchStatus = RateFetchStatus.ManualOverride
            )
            recalculateFromActive(updated)
        }
        viewModelScope.launch {
            prefsRepository.saveEgpRate(
                rateText = sanitized,
                isManual = true,
                updatedEpochMs = nowMs
            )
        }
    }

    fun onSspRateChanged(raw: String) {
        val sanitized = CurrencyMath.sanitizeNumericInput(raw, maxFractionDigits = 4)
        _uiState.update { current ->
            val updated = current.copy(sspRateText = sanitized)
            recalculateFromActive(updated)
        }
        viewModelScope.launch {
            prefsRepository.saveSspRate(sanitized)
        }
    }

    fun onAmountChanged(currency: CurrencyType, raw: String) {
        val sanitized = CurrencyMath.sanitizeNumericInput(raw, maxFractionDigits = 6)
        _uiState.update { current ->
            if (sanitized.isEmpty()) {
                current.copy(
                    usdText = "",
                    sspText = "",
                    egpText = "",
                    activeCurrency = currency
                )
            } else {
                val converted = CurrencyMath.convertFrom(
                    source = currency,
                    sourceRawText = sanitized,
                    egpRateText = current.egpRateText,
                    sspRateText = current.sspRateText
                )
                current.copy(
                    usdText = converted.usd,
                    sspText = converted.ssp,
                    egpText = converted.egp,
                    activeCurrency = currency
                )
            }
        }
    }

    fun onAmountFocused(currency: CurrencyType) {
        _uiState.update { it.copy(activeCurrency = currency) }
    }

    fun clearAllAmounts() {
        _uiState.update {
            it.copy(
                usdText = "",
                sspText = "",
                egpText = "",
                activeCurrency = null
            )
        }
    }

    private fun recalculateFromActive(state: ConverterUiState): ConverterUiState {
        val active = state.activeCurrency ?: return state
        val sourceText = when (active) {
            CurrencyType.USD -> state.usdText
            CurrencyType.SSP -> state.sspText
            CurrencyType.EGP -> state.egpText
        }
        if (sourceText.isEmpty()) {
            return state.copy(usdText = "", sspText = "", egpText = "")
        }
        val converted = CurrencyMath.convertFrom(
            source = active,
            sourceRawText = sourceText,
            egpRateText = state.egpRateText,
            sspRateText = state.sspRateText
        )
        return state.copy(
            usdText = converted.usd,
            sspText = converted.ssp,
            egpText = converted.egp
        )
    }

    private fun formatTimestamp(epochMs: Long): String {
        val formatter = SimpleDateFormat("HH:mm", Locale.US)
        return formatter.format(Date(epochMs))
    }

    class Factory(
        private val rateRepository: ExchangeRateRepository,
        private val prefsRepository: RatePreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ConverterViewModel(rateRepository, prefsRepository) as T
        }
    }
}
