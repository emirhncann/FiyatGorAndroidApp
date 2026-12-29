package com.fiyatgor.mobile.data

import android.content.Context
import com.fiyatgor.mobile.data.models.LocalMediaItem
import com.fiyatgor.mobile.data.models.MediaManifestItem
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Manifest'i çeker, `filesDir/media/` ile karşılaştırır, eksikleri indirir, fazlaları siler.
 * Playlist [StateFlow] ile UI'a iletilir; offline açılışta son bilinen liste cache'ten yüklenir.
 */
class MediaSyncManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = PreferencesManager(appContext)
    private val gson = Gson()
    private val mutex = Mutex()

    private val mediaPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _playlist = MutableStateFlow<List<LocalMediaItem>>(emptyList())
    val playlist: StateFlow<List<LocalMediaItem>> = _playlist.asStateFlow()

    private val mediaDir: File
        get() = File(appContext.filesDir, MEDIA_DIR).also { it.mkdirs() }

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(DynamicBaseUrlInterceptor(prefs))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    init {
        _playlist.value = loadCachedPlaylist()
    }

    suspend fun sync() = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val api = ApiClient.getInstance(appContext)
                val manifest = api.getMediaManifest(prefs.extraQueryParams())
                val remoteItems = manifest.items.mapNotNull { it.toResolved() }

                val desiredNames = remoteItems.map { it.fileName }.toSet()

                // Yerelde olup manifesto artık olmayanları sil.
                mediaDir.listFiles()?.forEach { file ->
                    if (!file.isFile) return@forEach
                    if (file.name.endsWith(TMP_SUFFIX)) {
                        file.delete()
                        return@forEach
                    }
                    if (file.name !in desiredNames) {
                        file.delete()
                        Timber.d("Media silindi (manifestte yok): %s", file.name)
                    }
                }

                // Eksikleri indir (arka planda; barkod akışını bloklamaz — ayrı coroutine'den çağrılır).
                for (item in remoteItems) {
                    val target = File(mediaDir, item.fileName)
                    if (target.exists() && target.length() > 0L) continue
                    try {
                        downloadFile(item.fileName, target)
                    } catch (e: Exception) {
                        Timber.w(e, "Medya indirilemedi: %s", item.fileName)
                    }
                }

                val ready = remoteItems.mapNotNull { item ->
                    val local = File(mediaDir, item.fileName)
                    if (!local.exists() || local.length() == 0L) return@mapNotNull null
                    LocalMediaItem(
                        type = item.type,
                        fileName = item.fileName,
                        localPath = local.absolutePath,
                        durationSeconds = item.durationSeconds,
                    )
                }

                saveCachedPlaylist(ready)
                _playlist.value = ready
                Timber.d("Media sync tamam: %d öğe", ready.size)
            } catch (e: Exception) {
                Timber.w(e, "Media sync başarısız — cache kullanılıyor")
                val cached = loadCachedPlaylist()
                if (cached.isNotEmpty()) {
                    _playlist.value = cached
                }
            }
        }
    }

    private fun downloadFile(fileName: String, target: File) {
        val tmp = File(mediaDir, "$fileName$TMP_SUFFIX")
        if (tmp.exists()) tmp.delete()

        val request = Request.Builder()
            .url("$DOWNLOAD_PLACEHOLDER_BASE${encodePathSegment(fileName)}")
            .get()
            .build()

        downloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} for $fileName")
            }
            val body = response.body ?: throw IOException("Boş gövde: $fileName")
            tmp.outputStream().use { output ->
                body.byteStream().use { input -> input.copyTo(output) }
            }
        }

        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        Timber.d("Medya indirildi: %s (%d bayt)", fileName, target.length())
    }

    private fun loadCachedPlaylist(): List<LocalMediaItem> {
        val json = mediaPrefs.getString(KEY_PLAYLIST, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<CachedMediaEntry>>() {}.type
            val entries: List<CachedMediaEntry> = gson.fromJson(json, type) ?: emptyList()
            entries.mapNotNull { entry ->
                val file = File(mediaDir, entry.fileName)
                if (!file.exists() || file.length() == 0L) return@mapNotNull null
                LocalMediaItem(
                    type = entry.type,
                    fileName = entry.fileName,
                    localPath = file.absolutePath,
                    durationSeconds = entry.durationSeconds.coerceAtLeast(1),
                )
            }
        } catch (e: Exception) {
            Timber.w(e, "Media playlist cache okunamadı")
            emptyList()
        }
    }

    private fun saveCachedPlaylist(items: List<LocalMediaItem>) {
        val entries = items.map {
            CachedMediaEntry(
                type = it.type,
                fileName = it.fileName,
                durationSeconds = it.durationSeconds,
            )
        }
        mediaPrefs.edit()
            .putString(KEY_PLAYLIST, gson.toJson(entries))
            .apply()
    }

    private data class ResolvedRemote(
        val type: String,
        val fileName: String,
        val durationSeconds: Int,
    )

    private data class CachedMediaEntry(
        val type: String,
        val fileName: String,
        val durationSeconds: Int,
    )

    private fun MediaManifestItem.toResolved(): ResolvedRemote? {
        val name = extractFileName(url) ?: return null
        if (!isSafeFileName(name)) return null
        val normalizedType = if (type.equals("video", ignoreCase = true)) "video" else "image"
        val duration = when {
            normalizedType == "video" -> durationSeconds ?: DEFAULT_IMAGE_DURATION_SEC
            else -> (durationSeconds ?: DEFAULT_IMAGE_DURATION_SEC).coerceAtLeast(1)
        }
        return ResolvedRemote(
            type = normalizedType,
            fileName = name,
            durationSeconds = duration,
        )
    }

    companion object {
        private const val PREFS_NAME = "media_prefs"
        private const val KEY_PLAYLIST = "playlist_json"
        private const val MEDIA_DIR = "media"
        private const val TMP_SUFFIX = ".tmp"
        private const val DEFAULT_IMAGE_DURATION_SEC = 8
        // DynamicBaseUrlInterceptor host/port'u yeniden yazar.
        private const val DOWNLOAD_PLACEHOLDER_BASE = "http://localhost/api/media/file/"

        @Volatile
        private var instance: MediaSyncManager? = null

        fun get(context: Context): MediaSyncManager {
            return instance ?: synchronized(this) {
                instance ?: MediaSyncManager(context.applicationContext).also { instance = it }
            }
        }

        fun extractFileName(url: String): String? {
            val path = url.substringBefore('?').trimEnd('/')
            val name = path.substringAfterLast('/').trim()
            return name.takeIf { it.isNotBlank() }
        }

        fun isSafeFileName(name: String): Boolean =
            name.isNotBlank() &&
                !name.contains("..") &&
                !name.contains('/') &&
                !name.contains('\\')

        private fun encodePathSegment(fileName: String): String =
            // GUID tabanlı güvenli dosya adları; sadece boşluk vb. için encode.
            fileName.replace(" ", "%20")
    }
}
