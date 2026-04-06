package com.loanledger.app

import android.app.Application
import androidx.work.*
import com.loanledger.app.utils.SyncWorker
import java.util.concurrent.TimeUnit

class LoanLedgerApp : Application() {

    override fun onCreate() {
        super.onCreate()
        setupPeriodicSync()
    }

    private fun setupPeriodicSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "LoanLedgerSync",
            ExistingPeriodicWorkPolicy.KEEP,
            syncRequest
        )
    }
}
