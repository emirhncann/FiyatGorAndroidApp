package com.fiyatgor.mobile

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.fiyatgor.mobile.data.LicenseLockManager
import com.fiyatgor.mobile.work.LicenseCheckWorker
import timber.log.Timber
import java.util.concurrent.TimeUnit

class FiyatgorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        LicenseLockManager.refreshFromPrefs(this)
        scheduleLicenseCheck()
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

    companion object {
        private const val LICENSE_CHECK_WORK_NAME = "license_check"
    }
}
