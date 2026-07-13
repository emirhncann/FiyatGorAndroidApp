package com.fiyatgor.mobile.data

import android.content.Context
import com.fiyatgor.mobile.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Single OkHttpClient/Retrofit instance shared by the whole app (health polling, price
 * lookups and the Coil image loader all reuse the same client) so requests aren't
 * duplicated per screen. The actual host/port are resolved per-request by
 * [DynamicBaseUrlInterceptor], so this object never needs to be rebuilt when the user
 * changes IP/port in settings.
 */
object ApiClient {

    // Placeholder only - DynamicBaseUrlInterceptor rewrites host/port on every request.
    private const val PLACEHOLDER_BASE_URL = "http://localhost/api/"

    @Volatile
    private var okHttpClient: OkHttpClient? = null

    @Volatile
    private var apiService: ApiService? = null

    fun okHttpClient(context: Context): OkHttpClient {
        return okHttpClient ?: synchronized(this) {
            okHttpClient ?: buildOkHttpClient(context.applicationContext).also { okHttpClient = it }
        }
    }

    fun getInstance(context: Context): ApiService {
        return apiService ?: synchronized(this) {
            apiService ?: buildApiService(context.applicationContext).also { apiService = it }
        }
    }

    /** Absolute URL string for the current IP/port; only used as a Coil cache key, the actual
     *  host/port are still resolved by [DynamicBaseUrlInterceptor] on every request. */
    fun logoUrl(context: Context): String {
        val prefs = PreferencesManager(context.applicationContext)
        return "http://${prefs.serverIp}:${prefs.serverPort}/api/logo"
    }

    private fun buildOkHttpClient(context: Context): OkHttpClient {
        val prefs = PreferencesManager(context)

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        return OkHttpClient.Builder()
            .addInterceptor(DynamicBaseUrlInterceptor(prefs))
            .addInterceptor(RetryInterceptor())
            .addInterceptor(loggingInterceptor)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    private fun buildApiService(context: Context): ApiService {
        val retrofit = Retrofit.Builder()
            .baseUrl(PLACEHOLDER_BASE_URL)
            .client(okHttpClient(context))
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        return retrofit.create(ApiService::class.java)
    }
}
