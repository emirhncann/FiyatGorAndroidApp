package com.fiyatgor.mobile.data

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import okhttp3.OkHttpClient

/**
 * Coil ImageLoader with disk cache enabled so the customer logo (GET /api/logo) survives
 * offline restarts - the last successfully fetched logo is shown immediately while a fresh
 * copy is requested in the background.
 */
object ImageLoaderProvider {

    @Volatile
    private var imageLoader: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return imageLoader ?: synchronized(this) {
            imageLoader ?: build(context.applicationContext).also { imageLoader = it }
        }
    }

    private fun build(context: Context): ImageLoader {
        val okHttpClient: OkHttpClient = ApiClient.okHttpClient(context)
        return ImageLoader.Builder(context)
            .okHttpClient(okHttpClient)
            // Our API doesn't send Cache-Control headers; without this, Coil would treat
            // /api/logo as non-cacheable and never persist it for offline use.
            .respectCacheHeaders(false)
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("logo_image_cache"))
                    .maxSizePercent(0.02)
                    .build()
            }
            .build()
    }
}
