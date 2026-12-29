package com.fiyatgor.mobile.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fiyatgor.mobile.data.MediaSyncManager
import timber.log.Timber

class MediaSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            MediaSyncManager.get(applicationContext).sync()
            Result.success()
        } catch (e: Exception) {
            Timber.w(e, "MediaSyncWorker başarısız")
            Result.retry()
        }
    }
}
