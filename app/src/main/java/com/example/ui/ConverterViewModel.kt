package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ExchangeRateRepository
import com.example.data.RatePreferencesRepository
import com.example.domain.CurrencyCatalog
import com.example.domain.CurrencyMath
import com.example.domain.RateMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConverterUiState(
    val activeCodes: List<String> = CurrencyCatalog.DEFAULT_ACTIVE_CODES,
    val amounts: Map<String, String> = emptyMap(),
    val modes: Map<String, RateMode> = mapOf(
        "USD" to RateMode.AUTO,
        "SSP" to RateMode.MANUAL,
        "EGP" to RateMode.AUTO
    ),
    val manualRatesPerUsd: Map<String, String> = emptyMap(),
    val liveRatesPerUsd: Map<String, String> = mapOf("USD" to "1"),
    val isRefreshing: Boolean = false,
    val lastFetchFailed: Boolean = false,
    val activeSourceCode: String? = null,
    val showAddDialog: Boolean = false,
    val editingRateCode: String? = null
) {
    val baseCode: String
        get() = if ("USD" in activeCodes) "USD" else activeCodes.firstOrNull() ?: "USD"

    val nonBaseCodes: List<String>
        get() = activeCodes.filter { it != baseCode }

    val canRemoveCurrency: Boolean
        get() = activeCodes.size > 2

    val hasAnyAmount: Boolean
        get() = amounts.values.any { it.isNotEmpty() }

    val effectiveRatesPerUsd: Map<String, String>
        get() {
            val map = LinkedHashMap<String, String>(activeCodes.size + 1)
            map["USD"] = "1"
            for (code in activeCodes) {
                if (code == "USD") continue
                val mode = modes[code] ?: RateMode.AUTO
                val rate = if (mode == RateMode.MANUAL) {
                    manualRatesPerUsd[code].orEmpty()
                } else {
                    liveRatesPerUsd[code].orEmpty()
                }
                if (rate.isNotEmpty()) {
                    map[code] = rate
                }
            }
            return map
        }

    fun modeFor(code: String): RateMode = modes[code] ?: RateMode.AUTO

    fun displayRelativeRate(code: String): String {
        if (code == baseCode) return "1"
        return CurrencyMath.relativeRate(baseCode, code, effectiveRatesPerUsd)
    }

    fun liveRelativeRate(code: String): String {
        if (code == baseCode) return "1"
        val baseRate = if (baseCode == "USD") "1" else effectiveRatesPerUsd[baseCode].orEmpty()
        val combined = HashMap<String, String>(liveRatesPerUsd)
        if (baseRate.isNotEmpty()) combined[baseCode] = baseRate
        return CurrencyMath.relativeRate(baseCode, code, combined)
    }
}

data class RemovedCurrencySnapshot(
    val code: String,
    val index: Int
)

class ConverterViewModel(
    private val rateRepository: ExchangeRateRepository,
    private val prefsRepository: RatePreferencesRepository,
    private val onDataSynced: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConverterUiState())
    val uiState: StateFlow<ConverterUiState> = _uiState.asStateFlow()

    private var lastRemoved: RemovedCurrencySnapshot? = null

    init {
        loadSavedAndRefresh(fetchLive = true)
    }

    fun syncFromStorage() {
        loadSavedAndRefresh(fetchLive = false)
    }

    private fun loadSavedAndRefresh(fetchLive: Boolean) {
        viewModelScope.launch {
            val saved = prefsRepository.loadState()
            val liveMap = HashMap<String, String>(saved.cachedLiveRatesPerUsd)
            liveMap["USD"] = "1"

            _uiState.update { current ->
                recalculateFromActive(
                    current.copy(
                        activeCodes = saved.activeCodes,
                        manualRatesPerUsd = saved.manualRatesPerUsd,
                        modes = saved.modes,
                        liveRatesPerUsd = liveMap,
                        amounts = saved.amounts,
                        activeSourceCode = saved.activeSourceCode
                    )
                )
            }

            if (fetchLive) {
                fetchLiveRates()
            }
        }
    }

    fun onRefreshRatesClicked() {
        fetchLiveRates()
    }

    private fun fetchLiveRates() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, lastFetchFailed = false) }
            val result = rateRepository.fetchAllUsdRates()
            result.onSuccess { fetched ->
                prefsRepository.saveLiveRatesCache(fetched.ratesPerUsd, fetched.fetchedAtEpochMs)
                var latest: ConverterUiState? = null
                _uiState.update { current ->
                    recalculateFromActive(
                        current.copy(
                            liveRatesPerUsd = fetched.ratesPerUsd,
                            isRefreshing = false,
                            lastFetchFailed = false
                        )
                    ).also { latest = it }
                }
                latest?.let { prefsRepository.saveAmounts(it.amounts, it.activeSourceCode) }
                onDataSynced()
            }.onFailure {
                _uiState.update {
                    it.copy(isRefreshing = false, lastFetchFailed = true)
                }
            }
        }
    }

    fun onAmountChanged(code: String, raw: String) {
        val sanitized = CurrencyMath.sanitizeNumericInput(raw, maxFractionDigits = 6)
        var latest: ConverterUiState? = null
        _uiState.update { current ->
            val next = if (sanitized.isEmpty()) {
                current.copy(
                    amounts = current.activeCodes.associateWith { "" },
                    activeSourceCode = code
                )
            } else {
                val converted = CurrencyMath.convertAll(
                    sourceCode = code,
                    sourceRawText = sanitized,
                    activeCodes = current.activeCodes,
                    ratesPerUsd = current.effectiveRatesPerUsd
                )
                current.copy(
                    amounts = converted,
                    activeSourceCode = code
                )
            }
            latest = next
            next
        }
        viewModelScope.launch {
            latest?.let { prefsRepository.saveAmounts(it.amounts, it.activeSourceCode) }
            onDataSynced()
        }
    }

    fun onAmountFocused(code: String) {
        _uiState.update { it.copy(activeSourceCode = code) }
    }

    fun clearAllAmounts() {
        var latest: ConverterUiState? = null
        _uiState.update { current ->
            current.copy(
                amounts = current.activeCodes.associateWith { "" },
                activeSourceCode = null
            ).also { latest = it }
        }
        viewModelScope.launch {
            latest?.let { prefsRepository.saveAmounts(it.amounts, null) }
            onDataSynced()
        }
    }

    fun openAddCurrencyDialog() {
        _uiState.update { it.copy(showAddDialog = true) }
    }

    fun dismissAddCurrencyDialog() {
        _uiState.update { it.copy(showAddDialog = false) }
    }

    fun addCurrency(code: String) {
        val upper = code.uppercase()
        val current = _uiState.value
        if (upper in current.activeCodes) {
            _uiState.update { it.copy(showAddDialog = false) }
            return
        }

        val hasLive = current.liveRatesPerUsd[upper]?.isNotEmpty() == true
        val assignedMode = current.modes[upper] ?: if (hasLive) RateMode.AUTO else RateMode.MANUAL
        val updatedCodes = current.activeCodes + upper
        val updatedModes = current.modes + (upper to assignedMode)
        val shouldPromptRate = (assignedMode == RateMode.MANUAL && current.manualRatesPerUsd[upper].isNullOrEmpty()) ||
            (assignedMode == RateMode.AUTO && !hasLive)

        var latest: ConverterUiState? = null
        _uiState.update { state ->
            recalculateFromActive(
                state.copy(
                    activeCodes = updatedCodes,
                    modes = updatedModes,
                    showAddDialog = false,
                    editingRateCode = if (shouldPromptRate && upper != state.baseCode) upper else null
                )
            ).also { latest = it }
        }

        viewModelScope.launch {
            prefsRepository.saveActiveCodes(updatedCodes)
            prefsRepository.saveModes(updatedModes)
            latest?.let { prefsRepository.saveAmounts(it.amounts, it.activeSourceCode) }
            onDataSynced()
        }
    }

    fun removeCurrency(code: String): Boolean {
        val current = _uiState.value
        if (current.activeCodes.size <= 2) return false
        val index = current.activeCodes.indexOf(code)
        if (index < 0) return false

        lastRemoved = RemovedCurrencySnapshot(code = code, index = index)
        val updatedCodes = current.activeCodes.filterNot { it == code }
        val nextSource = if (current.activeSourceCode == code) null else current.activeSourceCode

        var latest: ConverterUiState? = null
        _uiState.update { state ->
            recalculateFromActive(
                state.copy(
                    activeCodes = updatedCodes,
                    activeSourceCode = nextSource,
                    editingRateCode = if (state.editingRateCode == code) null else state.editingRateCode
                )
            ).also { latest = it }
        }

        viewModelScope.launch {
            prefsRepository.saveActiveCodes(updatedCodes)
            latest?.let { prefsRepository.saveAmounts(it.amounts, it.activeSourceCode) }
            onDataSynced()
        }
        return true
    }

    fun undoLastRemove() {
        val snapshot = lastRemoved ?: return
        lastRemoved = null
        val current = _uiState.value
        if (snapshot.code in current.activeCodes) return

        val mutable = current.activeCodes.toMutableList()
        mutable.add(snapshot.index.coerceIn(0, mutable.size), snapshot.code)

        var latest: ConverterUiState? = null
        _uiState.update { state ->
            recalculateFromActive(state.copy(activeCodes = mutable)).also { latest = it }
        }
        viewModelScope.launch {
            prefsRepository.saveActiveCodes(mutable)
            latest?.let { prefsRepository.saveAmounts(it.amounts, it.activeSourceCode) }
            onDataSynced()
        }
    }

    fun openEditRateDialog(code: String) {
        if (code == _uiState.value.baseCode) return
        _uiState.update { it.copy(editingRateCode = code) }
    }

    fun dismissEditRateDialog() {
        _uiState.update { it.copy(editingRateCode = null) }
    }

    fun saveRateConfig(code: String, mode: RateMode, enteredRelativeRate: String) {
        val current = _uiState.value
        val updatedModes = current.modes + (code to mode)
        val updatedManualRates = if (mode == RateMode.MANUAL) {
            val usdRate = CurrencyMath.toUsdRate(
                baseCode = current.baseCode,
                enteredRateText = CurrencyMath.sanitizeNumericInput(enteredRelativeRate, maxFractionDigits = 6),
                ratesPerUsd = current.effectiveRatesPerUsd
            )
            if (usdRate.isNotEmpty()) {
                current.manualRatesPerUsd + (code to usdRate)
            } else {
                current.manualRatesPerUsd - code
            }
        } else {
            current.manualRatesPerUsd
        }

        var latest: ConverterUiState? = null
        _uiState.update { state ->
            recalculateFromActive(
                state.copy(
                    modes = updatedModes,
                    manualRatesPerUsd = updatedManualRates,
                    editingRateCode = null
                )
            ).also { latest = it }
        }

        viewModelScope.launch {
            prefsRepository.saveModes(updatedModes)
            prefsRepository.saveManualRates(updatedManualRates)
            latest?.let { prefsRepository.saveAmounts(it.amounts, it.activeSourceCode) }
            onDataSynced()
        }
    }

    private fun recalculateFromActive(state: ConverterUiState): ConverterUiState {
        val activeSource = state.activeSourceCode
        if (activeSource == null || activeSource !in state.activeCodes) {
            return state.copy(amounts = state.activeCodes.associateWith { "" })
        }
        val sourceText = state.amounts[activeSource].orEmpty()
        if (sourceText.isEmpty()) {
            return state.copy(amounts = state.activeCodes.associateWith { "" })
        }
        val converted = CurrencyMath.convertAll(
            sourceCode = activeSource,
            sourceRawText = sourceText,
            activeCodes = state.activeCodes,
            ratesPerUsd = state.effectiveRatesPerUsd
        )
        return state.copy(amounts = converted)
    }

    class Factory(
        private val rateRepository: ExchangeRateRepository,
        private val prefsRepository: RatePreferencesRepository,
        private val onDataSynced: () -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ConverterViewModel(rateRepository, prefsRepository, onDataSynced) as T
        }
    }
}
