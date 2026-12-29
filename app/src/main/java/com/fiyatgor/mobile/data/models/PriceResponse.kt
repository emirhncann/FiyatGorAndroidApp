package com.fiyatgor.mobile.data.models

import com.google.gson.annotations.SerializedName

data class ExtraField(
    @SerializedName("label") val label: String,
    @SerializedName("value") val value: String,
)

data class PriceResponse(
    @SerializedName("found") val found: Boolean,
    @SerializedName("barcode") val barcode: String,
    @SerializedName("productName") val productName: String? = null,
    @SerializedName("price") val price: Double? = null,
    @SerializedName("point") val point: Double? = null,
    @SerializedName("customerCode") val customerCode: String? = null,
    @SerializedName("pointAmount") val pointAmount: Double? = null,
    @SerializedName("unit") val unit: String? = null,
    @SerializedName("extra") val extra: List<ExtraField>? = null,
    @SerializedName("productImage") val productImage: String? = null,
)
