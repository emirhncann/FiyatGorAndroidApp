package com.fiyatgor.mobile.data

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Retrofit requires a fixed base URL at construction time, but the server IP/port are
 * user-editable at runtime (settings screen). Rather than rebuilding Retrofit on every
 * call, this interceptor rewrites the host/port of each outgoing request from the
 * SharedPreferences-backed values, so the Retrofit base URL is just a placeholder.
 */
class DynamicBaseUrlInterceptor(private val prefs: PreferencesManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val port = prefs.serverPort.toIntOrNull() ?: PreferencesManager.DEFAULT_PORT.toInt()
        val newUrl = original.url.newBuilder()
            .scheme("http")
            .host(prefs.serverIp)
            .port(port)
            .build()
        val newRequest = original.newBuilder().url(newUrl).build()
        return chain.proceed(newRequest)
    }
}
