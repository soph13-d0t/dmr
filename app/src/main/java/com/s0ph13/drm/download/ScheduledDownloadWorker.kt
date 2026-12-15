package com.s0ph13.drm.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.s0ph13.drm.App

class ScheduledDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1L)
        if (id <= 0L) return Result.failure()
        val app = applicationContext as? App ?: return Result.failure()
        app.engine.startScheduled(id)
        return Result.success()
    }

    companion object {
        const val KEY_ID = "download_id"
    }
}
