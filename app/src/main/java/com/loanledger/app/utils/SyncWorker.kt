package com.loanledger.app.utils

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class SyncWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val syncManager = SyncManager(applicationContext)
        return try {
            syncManager.syncPendingData()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
