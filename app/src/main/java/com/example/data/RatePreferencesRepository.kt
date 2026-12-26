package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.CurrencyCatalog
import com.example.domain.RateMode
import kotlinx.coroutines.flow.first

private val Context.rateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fx_converter_prefs_v2"
)

data class SavedConverterState(
    val activeCodes: List<String>,
    val manualRatesPerUsd: Map<String, String>,
    val modes: Map<String, RateMode>,
    val cachedLiveRatesPerUsd: Map<String, String>,
    val lastUpdatedEpochMs: Long,
    val amounts: Map<String, String>,
    val activeSourceCode: String?,
    val widgetOpacity: Float
)

class RatePreferencesRepository(private val context: Context) {
    private object Keys {
        val ACTIVE_CODES = stringPreferencesKey("active_codes_csv")
        val MANUAL_RATES = stringPreferencesKey("manual_rates_kv")
        val RATE_MODES = stringPreferencesKey("rate_modes_kv")
        val LIVE_CACHE = stringPreferencesKey("live_rates_cache_kv")
        val LAST_UPDATED_MS = longPreferencesKey("last_updated_epoch_ms")
        val AMOUNTS = stringPreferencesKey("amounts_kv")
        val ACTIVE_SOURCE = stringPreferencesKey("active_source_code")
        val WIDGET_OPACITY = floatPreferencesKey("widget_opacity")
    }

    suspend fun loadState(): SavedConverterState {
        val prefs = context.rateDataStore.data.first()

        val activeCodes = prefs[Keys.ACTIVE_CODES]
            ?.split(',')
            ?.map { it.trim().uppercase() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.takeIf { it.size >= 2 }
            ?: CurrencyCatalog.DEFAULT_ACTIVE_CODES

        val manualRates = decodeMap(prefs[Keys.MANUAL_RATES].orEmpty())
        val rawModes = decodeMap(prefs[Keys.RATE_MODES].orEmpty())
        val cachedLive = decodeMap(prefs[Keys.LIVE_CACHE].orEmpty())
        val amounts = decodeMap(prefs[Keys.AMOUNTS].orEmpty())
        val activeSource = prefs[Keys.ACTIVE_SOURCE]?.takeIf { it.isNotBlank() && it in activeCodes }
        val opacity = (prefs[Keys.WIDGET_OPACITY] ?: 0.96f).coerceIn(0.10f, 1.0f)

        val modes = HashMap<String, RateMode>()
        for (code in activeCodes) {
            val savedMode = rawModes[code]
            modes[code] = when (savedMode) {
                RateMode.MANUAL.name -> RateMode.MANUAL
                RateMode.AUTO.name -> RateMode.AUTO
                else -> if (code == "SSP") RateMode.MANUAL else RateMode.AUTO
            }
        }
        for ((code, modeName) in rawModes) {
            if (code !in modes) {
                modes[code] = if (modeName == RateMode.MANUAL.name) RateMode.MANUAL else RateMode.AUTO
            }
        }

        return SavedConverterState(
            activeCodes = activeCodes,
            manualRatesPerUsd = manualRates,
            modes = modes,
            cachedLiveRatesPerUsd = cachedLive,
            lastUpdatedEpochMs = prefs[Keys.LAST_UPDATED_MS] ?: 0L,
            amounts = amounts,
            activeSourceCode = activeSource,
            widgetOpacity = opacity
        )
    }

    suspend fun saveActiveCodes(codes: List<String>) {
        context.rateDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_CODES] = codes.joinToString(",")
        }
    }

    suspend fun saveManualRates(manualRates: Map<String, String>) {
        context.rateDataStore.edit { prefs ->
            prefs[Keys.MANUAL_RATES] = encodeMap(manualRates)
        }
    }

    suspend fun saveModes(modes: Map<String, RateMode>) {
        context.rateDataStore.edit { prefs ->
            prefs[Keys.RATE_MODES] = encodeMap(modes.mapValues { it.value.name })
        }
    }

    suspend fun saveLiveRatesCache(rates: Map<String, String>, updatedEpochMs: Long) {
        context.rateDataStore.edit { prefs ->
            prefs[Keys.LIVE_CACHE] = encodeMap(rates)
            prefs[Keys.LAST_UPDATED_MS] = updatedEpochMs
        }
    }

    suspend fun saveAmounts(amounts: Map<String, String>, activeSourceCode: String?) {
        context.rateDataStore.edit { prefs ->
            prefs[Keys.AMOUNTS] = encodeMap(amounts)
            prefs[Keys.ACTIVE_SOURCE] = activeSourceCode.orEmpty()
        }
    }

    suspend fun saveWidgetOpacity(opacity: Float) {
        context.rateDataStore.edit { prefs ->
            prefs[Keys.WIDGET_OPACITY] = opacity.coerceIn(0.10f, 1.0f)
        }
    }

    fun effectiveRatesFor(state: SavedConverterState): Map<String, String> {
        val map = LinkedHashMap<String, String>(state.activeCodes.size + 1)
        map["USD"] = "1"
        for (code in state.activeCodes) {
            if (code == "USD") continue
            val mode = state.modes[code] ?: RateMode.AUTO
            val rate = if (mode == RateMode.MANUAL) {
                state.manualRatesPerUsd[code].orEmpty()
            } else {
                state.cachedLiveRatesPerUsd[code].orEmpty()
            }
            if (rate.isNotEmpty()) {
                map[code] = rate
            }
        }
        return map
    }

    private fun encodeMap(map: Map<String, String>): String {
        return map.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .joinToString(";") { "${it.key}=${it.value}" }
    }

    private fun decodeMap(encoded: String): Map<String, String> {
        if (encoded.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in encoded.split(';')) {
            val eq = pair.indexOf('=')
            if (eq > 0 && eq < pair.lastIndex) {
                val key = pair.substring(0, eq).trim().uppercase()
                val value = pair.substring(eq + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    result[key] = value
                }
            }
        }
        return result
    }
}
