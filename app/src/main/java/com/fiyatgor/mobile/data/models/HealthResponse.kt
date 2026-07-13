package com.fiyatgor.mobile.data.models

import com.google.gson.annotations.SerializedName

data class HealthResponse(
    @SerializedName("status") val status: String,
    @SerializedName("sqlConnected") val sqlConnected: Boolean,
)
