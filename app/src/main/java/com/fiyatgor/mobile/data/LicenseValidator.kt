package com.fiyatgor.mobile.data

import android.content.Context
import android.provider.Settings
import com.fiyatgor.mobile.data.models.LicenseReasonMessages
import com.fiyatgor.mobile.data.models.LicenseResult
import com.fiyatgor.mobile.data.models.LicenseValidateRequest
import timber.log.Timber
import java.io.IOException
import java.net.SocketTimeoutException

object LicenseValidator {

    suspend fun validate(context: Context): LicenseResult {
        val appContext = context.applicationContext
        val prefs = LicensePreferences(appContext)
        val licenseKey = prefs.licenseKey

        if (licenseKey.isBlank()) {
            prefs.lastValidationSuccess = false
            LicenseLockManager.activateLock(appContext, null)
            return LicenseResult.NoLicense
        }

        val deviceId = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
            ?: ""

        return try {
            val response = CloudLicenseClient.validate(
                LicenseValidateRequest(licenseKey = licenseKey, deviceId = deviceId),
            )
            val now = System.currentTimeMillis()
            prefs.lastValidatedAt = now

            if (response.valid) {
                prefs.lastValidationSuccess = true
                prefs.lockReason = null
                prefs.companyName = response.companyName.orEmpty()
                prefs.expiresAt = response.expiresAt.orEmpty()
                LicenseLockManager.clearLock(appContext)
                Timber.i("License validation succeeded")
                LicenseResult.Valid
            } else {
                val reason = response.reason ?: "inactive"
                prefs.lastValidationSuccess = false
                prefs.lockReason = reason
                LicenseLockManager.activateLock(appContext, reason)
                Timber.w("License validation failed: $reason")
                LicenseResult.Invalid(reason)
            }
        } catch (e: SocketTimeoutException) {
            Timber.w(e, "License validation timed out")
            handleNetworkError(prefs, appContext)
        } catch (e: IOException) {
            Timber.w(e, "License validation network error")
            handleNetworkError(prefs, appContext)
        } catch (e: Exception) {
            Timber.e(e, "License validation unexpected error")
            handleNetworkError(prefs, appContext)
        }
    }

    suspend fun checkOnStartup(context: Context): LicenseResult {
        val appContext = context.applicationContext
        val prefs = LicensePreferences(appContext)

        if (prefs.forceLock) {
            return lockResultFromPrefs(prefs)
        }

        // Her uygulama açılışında lisans doğrulaması yapılır.
        return validate(appContext)
    }

    private fun handleNetworkError(prefs: LicensePreferences, context: Context): LicenseResult {
        val now = System.currentTimeMillis()
        val lastValidated = prefs.lastValidatedAt

        if (lastValidated > 0L &&
            now - lastValidated < LicensePreferences.THREE_DAYS_MS &&
            prefs.lastValidationSuccess
        ) {
            return LicenseResult.GraceValid
        }

        LicenseLockManager.activateLock(context, prefs.lockReason)
        return LicenseResult.NetworkError
    }

    private fun lockResultFromPrefs(prefs: LicensePreferences): LicenseResult {
        if (prefs.licenseKey.isBlank()) return LicenseResult.NoLicense
        if (prefs.lockReason != null) return LicenseResult.Invalid(prefs.lockReason!!)
        if (!prefs.lastValidationSuccess) return LicenseResult.NetworkError
        return LicenseResult.Invalid("inactive")
    }

    fun messageFor(result: LicenseResult): String = LicenseReasonMessages.messageFor(result)
}
