package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface PijarApiService {
    @POST
    suspend fun login(
        @Url endpoint: String,
        @Body request: LoginRequest
    ): Response<LoginResponse>

    @GET
    suspend fun ping(
        @Url endpoint: String,
        @Query("database") database: String = "bddhrd"
    ): Response<ResponseBody>

    @POST("sync/bddhrd")
    suspend fun syncBatch(
        @Header("Authorization") bearerToken: String?,
        @Body request: SyncBatchRequest
    ): Response<SyncBatchResponse>
}

object ApiClientFactory {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    fun create(baseUrl: String): PijarApiService {
        val sanitized = baseUrl.trim().let {
            if (it.endsWith("/")) it else "$it/"
        }
        return Retrofit.Builder()
            .baseUrl(sanitized)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PijarApiService::class.java)
    }

    fun isValidBaseUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        return try {
            val parsed = java.net.URI(trimmed)
            val scheme = parsed.scheme?.lowercase()
            (scheme == "https" || scheme == "http") && !parsed.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }
}
