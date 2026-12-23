package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.rateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "currency_rate_preferences"
)

data class SavedRates(
    val egpRateText: String,
    val egpIsManual: Boolean,
    val egpLastUpdatedEpochMs: Long,
    val sspRateText: String
)

class RatePreferencesRepository(private val context: Context) {
    private object Keys {
        val EGP_RATE = stringPreferencesKey("egp_rate_text")
        val EGP_IS_MANUAL = booleanPreferencesKey("egp_is_manual")
        val EGP_UPDATED_MS = longPreferencesKey("egp_last_updated_epoch_ms")
        val SSP_RATE = stringPreferencesKey("ssp_rate_text")
    }

    suspend fun loadSavedRates(): SavedRates {
        val prefs = context.rateDataStore.data.first()
        return SavedRates(
            egpRateText = prefs[Keys.EGP_RATE] ?: "",
            egpIsManual = prefs[Keys.EGP_IS_MANUAL] ?: false,
            egpLastUpdatedEpochMs = prefs[Keys.EGP_UPDATED_MS] ?: 0L,
            sspRateText = prefs[Keys.SSP_RATE] ?: ""
        )
    }

    suspend fun saveEgpRate(rateText: String, isManual: Boolean, updatedEpochMs: Long) {
        context.rateDataStore.edit { prefs ->
            prefs[Keys.EGP_RATE] = rateText
            prefs[Keys.EGP_IS_MANUAL] = isManual
            prefs[Keys.EGP_UPDATED_MS] = updatedEpochMs
        }
    }

    suspend fun saveSspRate(rateText: String) {
        context.rateDataStore.edit { prefs ->
            prefs[Keys.SSP_RATE] = rateText
        }
    }
}
