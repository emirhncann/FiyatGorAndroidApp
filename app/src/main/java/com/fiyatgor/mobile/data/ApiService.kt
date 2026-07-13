package com.fiyatgor.mobile.data

import com.fiyatgor.mobile.data.models.HealthResponse
import com.fiyatgor.mobile.data.models.PriceResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.QueryMap

interface ApiService {

    @GET("price")
    suspend fun getPrice(@QueryMap params: Map<String, String>): PriceResponse

    @GET("logo")
    suspend fun getLogo(): Response<ResponseBody>

    @GET("health")
    suspend fun getHealth(): HealthResponse
}
