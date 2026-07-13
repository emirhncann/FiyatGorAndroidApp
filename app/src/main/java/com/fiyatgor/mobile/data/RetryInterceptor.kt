package com.fiyatgor.mobile.data

import okhttp3.Interceptor
import okhttp3.Response
import timber.log.Timber
import java.io.IOException

/**
 * Retries idempotent GET requests with exponential backoff when the server is briefly
 * unreachable. POST (e.g. license validation) is not retried to avoid duplicate side effects.
 */
class RetryInterceptor(
    private val maxRetries: Int = 3,
    private val initialBackoffMs: Long = 500,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        var attempt = 0
        var lastException: IOException? = null

        while (attempt <= maxRetries) {
            try {
                return chain.proceed(request)
            } catch (e: IOException) {
                lastException = e
                if (request.method != "GET" || attempt == maxRetries) {
                    throw e
                }
                val backoff = initialBackoffMs * (1L shl attempt)
                Timber.w("Request failed (attempt ${attempt + 1}/$maxRetries), retrying in ${backoff}ms: ${e.message}")
                Thread.sleep(backoff)
                attempt++
            }
        }
        throw lastException ?: IOException("Unknown network error")
    }
}
