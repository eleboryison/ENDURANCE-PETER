package com.example.network

import com.squareup.moshi.JsonClass
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Url
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class ExchangeRateResponse(
    val result: String,
    val base_code: String,
    val rates: Map<String, Double>
)

@JsonClass(generateAdapter = true)
data class BinancePriceResponse(
    val symbol: String,
    val price: String
)

interface MarketApiService {
    @GET
    suspend fun getForexRates(@Url url: String = "https://open.er-api.com/v6/latest/USD"): ExchangeRateResponse

    @GET
    suspend fun getCryptoPrice(@Url url: String): BinancePriceResponse

    companion object {
        private val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        private val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        fun create(): MarketApiService {
            return Retrofit.Builder()
                .baseUrl("https://open.er-api.com/") // fallback base URL
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(MarketApiService::class.java)
        }
    }
}
