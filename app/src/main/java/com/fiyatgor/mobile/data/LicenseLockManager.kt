package com.fiyatgor.mobile.data

import android.content.Context
import com.fiyatgor.mobile.data.models.LicenseReasonMessages
import com.fiyatgor.mobile.data.models.LicenseResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** force_lock bayrağını UI katmanına StateFlow ile iletir. */
object LicenseLockManager {

    private val _forceLock = MutableStateFlow(false)
    val forceLock: StateFlow<Boolean> = _forceLock.asStateFlow()

    fun refreshFromPrefs(context: Context) {
        val prefs = LicensePreferences(context.applicationContext)
        _forceLock.value = prefs.forceLock
    }

    fun activateLock(context: Context, reason: String?) {
        val prefs = LicensePreferences(context.applicationContext)
        prefs.forceLock = true
        if (reason != null) {
            prefs.lockReason = reason
        }
        _forceLock.value = true
    }

    fun clearLock(context: Context) {
        val prefs = LicensePreferences(context.applicationContext)
        prefs.forceLock = false
        prefs.lockReason = null
        _forceLock.value = false
    }

    fun currentMessage(context: Context): String {
        val prefs = LicensePreferences(context.applicationContext)
        return when {
            prefs.licenseKey.isBlank() -> LicenseReasonMessages.messageFor(LicenseResult.NoLicense)
            prefs.lockReason != null -> LicenseReasonMessages.messageFor(prefs.lockReason)
            !prefs.lastValidationSuccess -> LicenseReasonMessages.messageFor("inactive")
            else -> LicenseReasonMessages.messageFor(LicenseResult.NetworkError)
        }
    }
}
