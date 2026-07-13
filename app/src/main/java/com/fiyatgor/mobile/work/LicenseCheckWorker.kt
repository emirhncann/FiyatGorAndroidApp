package com.fiyatgor.mobile.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fiyatgor.mobile.data.LicenseLockManager
import com.fiyatgor.mobile.data.LicenseValidator
import com.fiyatgor.mobile.data.models.LicenseResult

class LicenseCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return when (val result = LicenseValidator.validate(applicationContext)) {
            is LicenseResult.Valid, is LicenseResult.GraceValid -> Result.success()
            is LicenseResult.Invalid -> {
                LicenseLockManager.activateLock(applicationContext, result.reason)
                Result.success()
            }
            LicenseResult.NoLicense, LicenseResult.NetworkError -> {
                LicenseLockManager.activateLock(applicationContext, null)
                Result.success()
            }
        }
    }
}
