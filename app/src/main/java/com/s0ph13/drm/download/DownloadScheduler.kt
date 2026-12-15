package com.s0ph13.drm.download

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class DownloadScheduler(private val context: Context) {
    fun schedule(id: Long, at: Long) {
        val delay = (at - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<ScheduledDownloadWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ScheduledDownloadWorker.KEY_ID to id))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(workName(id), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(id: Long) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(workName(id)) }
    }

    private fun workName(id: Long) = "scheduled-download-$id"
}
