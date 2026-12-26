package com.example.data

import com.example.domain.CurrencyMath
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import java.math.BigDecimal
import java.util.concurrent.TimeUnit

data class OpenErApiResponse(
    val result: String? = null,
    val time_last_update_unix: Long? = null,
    val rates: Map<String, Double>? = null
)

data class FawazCurrencyResponse(
    val date: String? = null,
    val usd: Map<String, Double>? = null
)

interface PrimaryExchangeRateService {
    @GET("v6/latest/USD")
    suspend fun getLatestUsdRates(): OpenErApiResponse
}

interface FallbackExchangeRateService {
    @GET("npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json")
    suspend fun getLatestUsdRates(): FawazCurrencyResponse
}

data class FetchedRatesMap(
    val ratesPerUsd: Map<String, String>,
    val fetchedAtEpochMs: Long
)

class ExchangeRateRepository {
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val primaryService: PrimaryExchangeRateService by lazy {
        Retrofit.Builder()
            .baseUrl("https://open.er-api.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PrimaryExchangeRateService::class.java)
    }

    private val fallbackService: FallbackExchangeRateService by lazy {
        Retrofit.Builder()
            .baseUrl("https://cdn.jsdelivr.net/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(FallbackExchangeRateService::class.java)
    }

    suspend fun fetchAllUsdRates(): Result<FetchedRatesMap> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        runCatching {
            val response = primaryService.getLatestUsdRates()
            val rawRates = response.rates ?: error("Missing rates map from primary API")
            val cleaned = normalizeRates(rawRates)
            require(cleaned.isNotEmpty()) { "Empty rates map from primary API" }
            FetchedRatesMap(ratesPerUsd = cleaned, fetchedAtEpochMs = nowMs)
        }.recoverCatching {
            val fallback = fallbackService.getLatestUsdRates()
            val rawRates = fallback.usd ?: error("Missing rates map from fallback API")
            val cleaned = normalizeRates(rawRates)
            require(cleaned.isNotEmpty()) { "Empty rates map from fallback API" }
            FetchedRatesMap(ratesPerUsd = cleaned, fetchedAtEpochMs = nowMs)
        }
    }

    private fun normalizeRates(raw: Map<String, Double>): Map<String, String> {
        val out = LinkedHashMap<String, String>(raw.size + 1)
        out["USD"] = "1"
        for ((key, value) in raw) {
            if (value > 0.0 && value.isFinite()) {
                val code = key.uppercase()
                out[code] = CurrencyMath.formatRate(BigDecimal.valueOf(value), maxScale = 6)
            }
        }
        return out
    }
}
