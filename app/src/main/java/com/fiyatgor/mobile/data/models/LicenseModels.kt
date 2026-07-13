package com.fiyatgor.mobile.data.models

import com.google.gson.annotations.SerializedName

data class LicenseValidateRequest(
    @SerializedName("licenseKey") val licenseKey: String,
    @SerializedName("deviceId") val deviceId: String,
)

data class LicenseValidateResponse(
    @SerializedName("valid") val valid: Boolean,
    @SerializedName("reason") val reason: String? = null,
    @SerializedName("companyName") val companyName: String? = null,
    @SerializedName("expiresAt") val expiresAt: String? = null,
    @SerializedName("message") val message: String? = null,
)

sealed class LicenseResult {
    data object Valid : LicenseResult()
    data object GraceValid : LicenseResult()
    data object NoLicense : LicenseResult()
    data class Invalid(val reason: String) : LicenseResult()
    data object NetworkError : LicenseResult()
}

object LicenseReasonMessages {
    fun messageFor(reason: String?): String = when (reason) {
        "not_found" -> "Geçersiz lisans anahtarı"
        "expired" -> "Lisans süresi doldu, bayinizle iletişime geçin"
        "not_started" -> "Lisans henüz başlamadı"
        "inactive" -> "Lisans pasif durumda"
        "used_by_another_device" -> "Bu lisans başka bir cihazda kullanılıyor, bayinizle iletişime geçin"
        else -> "Lisans doğrulanamadı, bayinizle iletişime geçin"
    }

    fun messageFor(result: LicenseResult): String = when (result) {
        is LicenseResult.Invalid -> messageFor(result.reason)
        LicenseResult.NoLicense -> "Lisans anahtarı girilmemiş. Ayarlardan lisans anahtarınızı girin."
        LicenseResult.NetworkError -> "İnternet bağlantısı yok ve lisans doğrulaması süresi doldu."
        LicenseResult.Valid, LicenseResult.GraceValid -> ""
    }
}
