package com.fiyatgor.mobile.data

import android.content.Context
import android.content.SharedPreferences
import com.fiyatgor.mobile.data.models.ParamEntry

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var serverIp: String
        get() = prefs.getString(KEY_IP, DEFAULT_IP) ?: DEFAULT_IP
        set(value) = prefs.edit().putString(KEY_IP, value).apply()

    var serverPort: String
        get() = prefs.getString(KEY_PORT, DEFAULT_PORT) ?: DEFAULT_PORT
        set(value) = prefs.edit().putString(KEY_PORT, value).apply()

    var licenseKey: String
        get() = prefs.getString(KEY_LICENSE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LICENSE, value).apply()

    var extraParams: List<ParamEntry>
        get() {
            val json = prefs.getString(KEY_EXTRA_PARAMS, "[]") ?: "[]"
            return ExtraParamsStorage.fromJson(json)
        }
        set(value) {
            prefs.edit()
                .putString(KEY_EXTRA_PARAMS, ExtraParamsStorage.toJson(value))
                .commit()
        }

    var cachedLogoPath: String?
        get() = prefs.getString(KEY_CACHED_LOGO, null)
        set(value) = prefs.edit().putString(KEY_CACHED_LOGO, value).apply()

    var kioskEnabled: Boolean
        get() = prefs.getBoolean(KEY_KIOSK, false)
        set(value) = prefs.edit().putBoolean(KEY_KIOSK, value).apply()

    fun baseUrl(): String = "http://$serverIp:$serverPort/"

    var appMode: AppMode
        get() = AppMode.fromKey(prefs.getString(KEY_MODE, null))
        set(value) = prefs.edit().putString(KEY_MODE, value.key).apply()

    fun priceQueryParams(barcode: String): Map<String, String> =
        PriceQueryBuilder.build(barcode, extraParams, appMode)

    /** Sprint 2.7 ekstra parametreleri — barkodsuz endpoint'ler (media manifest vb.) için. */
    fun extraQueryParams(): Map<String, String> =
        PriceQueryBuilder.buildExtraOnly(extraParams)

    companion object {
        private const val PREFS_NAME = "fiyatgor_prefs"
        private const val KEY_IP = "server_ip"
        private const val KEY_PORT = "server_port"
        private const val KEY_LICENSE = "license_key"
        private const val KEY_EXTRA_PARAMS = "extra_params"
        private const val KEY_CACHED_LOGO = "cached_logo_path"
        private const val KEY_KIOSK = "kiosk_enabled"
        private const val KEY_MODE = "app_mode"

        const val DEFAULT_IP = "192.168.2.100"
        const val DEFAULT_PORT = "5080"
    }
}
