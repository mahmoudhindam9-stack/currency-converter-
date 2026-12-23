package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import java.math.BigDecimal
import java.math.RoundingMode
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

data class FetchedEgpRate(
    val rateText: String,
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

    suspend fun fetchUsdToEgpRate(): Result<FetchedEgpRate> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        // Primary keyless live source
        runCatching {
            val response = primaryService.getLatestUsdRates()
            val egp = response.rates?.get("EGP")
                ?: error("EGP rate missing from primary response")
            require(egp > 0.0 && egp.isFinite()) { "Invalid EGP rate: $egp" }
            FetchedEgpRate(
                rateText = formatRate(egp),
                fetchedAtEpochMs = nowMs
            )
        }.recoverCatching {
            // Fallback keyless CDN source
            val fallback = fallbackService.getLatestUsdRates()
            val egp = fallback.usd?.get("egp")
                ?: error("EGP rate missing from fallback response")
            require(egp > 0.0 && egp.isFinite()) { "Invalid fallback EGP rate: $egp" }
            FetchedEgpRate(
                rateText = formatRate(egp),
                fetchedAtEpochMs = nowMs
            )
        }
    }

    private fun formatRate(value: Double): String {
        return BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }
}
