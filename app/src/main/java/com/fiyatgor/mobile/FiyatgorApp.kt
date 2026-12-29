package com.fiyatgor.mobile

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.fiyatgor.mobile.data.LicenseLockManager
import com.fiyatgor.mobile.data.MediaSyncManager
import com.fiyatgor.mobile.work.LicenseCheckWorker
import com.fiyatgor.mobile.work.MediaSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.TimeUnit

class FiyatgorApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        LicenseLockManager.refreshFromPrefs(this)
        // Cache'lenmiş playlist'i hemen hazırla (MediaSyncManager init).
        MediaSyncManager.get(this)
        scheduleLicenseCheck()
        scheduleMediaSync()
        // Açılışta arka planda senkronize et — barkod akışını bloklamaz.
        appScope.launch {
            MediaSyncManager.get(this@FiyatgorApp).sync()
        }
    }

    private fun scheduleLicenseCheck() {
        val request = PeriodicWorkRequestBuilder<LicenseCheckWorker>(24, TimeUnit.HOURS)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            LICENSE_CHECK_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private fun scheduleMediaSync() {
        // Lisanstan bağımsız: saatte bir medya senkronu.
        val periodic = PeriodicWorkRequestBuilder<MediaSyncWorker>(1, TimeUnit.HOURS)
            .build()
        val workManager = WorkManager.getInstance(this)
        // Eski 24 saatlik kaydı temizle (isim/interval değişti).
        workManager.cancelUniqueWork("media_sync")
        workManager.enqueueUniquePeriodicWork(
            MEDIA_SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodic,
        )
    }

    companion object {
        private const val LICENSE_CHECK_WORK_NAME = "license_check"
        private const val MEDIA_SYNC_WORK_NAME = "media_sync_work"
    }
}
