package com.fiyatgor.mobile.data

import android.content.Context
import android.content.SharedPreferences

/** Lisans verileri ayrı bir SharedPreferences dosyasında tutulur (license_prefs). */
class LicensePreferences(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var licenseKey: String
        get() {
            var key = prefs.getString(KEY_LICENSE_KEY, "") ?: ""
            if (key.isEmpty()) {
                val legacy = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
                key = legacy.getString(LEGACY_KEY_LICENSE, "") ?: ""
                if (key.isNotEmpty()) {
                    prefs.edit().putString(KEY_LICENSE_KEY, key).apply()
                }
            }
            return key
        }
        set(value) = prefs.edit().putString(KEY_LICENSE_KEY, value).apply()

    var companyName: String
        get() = prefs.getString(KEY_COMPANY_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_COMPANY_NAME, value).apply()

    var expiresAt: String
        get() = prefs.getString(KEY_EXPIRES_AT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_EXPIRES_AT, value).apply()

    var lastValidatedAt: Long
        get() = prefs.getLong(KEY_LAST_VALIDATED_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_VALIDATED_AT, value).apply()

    var lastValidationSuccess: Boolean
        get() = prefs.getBoolean(KEY_LAST_VALIDATION_SUCCESS, false)
        set(value) = prefs.edit().putBoolean(KEY_LAST_VALIDATION_SUCCESS, value).apply()

    var lockReason: String?
        get() = prefs.getString(KEY_LOCK_REASON, null)
        set(value) = prefs.edit().putString(KEY_LOCK_REASON, value).apply()

    var forceLock: Boolean
        get() = prefs.getBoolean(KEY_FORCE_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_FORCE_LOCK, value).apply()

    companion object {
        const val PREFS_NAME = "license_prefs"
        private const val LEGACY_PREFS_NAME = "fiyatgor_prefs"
        private const val LEGACY_KEY_LICENSE = "license_key"

        private const val KEY_LICENSE_KEY = "license_key"
        private const val KEY_COMPANY_NAME = "company_name"
        private const val KEY_EXPIRES_AT = "expires_at"
        private const val KEY_LAST_VALIDATED_AT = "last_validated_at"
        private const val KEY_LAST_VALIDATION_SUCCESS = "last_validation_success"
        private const val KEY_LOCK_REASON = "lock_reason"
        private const val KEY_FORCE_LOCK = "force_lock"

        const val TWENTY_FOUR_HOURS_MS = 24L * 60 * 60 * 1000
        const val THREE_DAYS_MS = 3L * 24 * 60 * 60 * 1000
    }
}
