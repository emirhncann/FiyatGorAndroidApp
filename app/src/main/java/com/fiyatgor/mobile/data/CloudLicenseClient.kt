package com.fiyatgor.mobile.data

import com.fiyatgor.mobile.BuildConfig
import com.fiyatgor.mobile.data.models.LicenseValidateRequest
import com.fiyatgor.mobile.data.models.LicenseValidateResponse
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

private interface CloudLicenseApi {
    @POST("validate.php")
    suspend fun validate(@Body request: LicenseValidateRequest): LicenseValidateResponse
}

/** Yerel mağaza sunucusundan bağımsız, sabit cloud lisans API istemcisi. */
object CloudLicenseClient {

    private const val BASE_URL = "https://fiyatgor.boluteknoloji.tr/api/"

    @Volatile
    private var api: CloudLicenseApi? = null

    suspend fun validate(request: LicenseValidateRequest): LicenseValidateResponse {
        return getApi().validate(request)
    }

    private fun getApi(): CloudLicenseApi {
        return api ?: synchronized(this) {
            api ?: buildApi().also { api = it }
        }
    }

    private fun buildApi(): CloudLicenseApi {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CloudLicenseApi::class.java)
    }
}
