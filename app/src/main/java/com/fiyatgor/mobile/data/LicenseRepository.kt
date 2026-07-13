package com.fiyatgor.mobile.data

import android.content.Context
import com.fiyatgor.mobile.data.models.LicenseResult

class LicenseRepository(private val context: Context) {

    private val licensePrefs = LicensePreferences(context)

    fun storeLicenseKey(key: String) {
        licensePrefs.licenseKey = key
    }

    fun currentLicenseKey(): String = licensePrefs.licenseKey

    suspend fun validate(): LicenseResult = LicenseValidator.validate(context)
}
