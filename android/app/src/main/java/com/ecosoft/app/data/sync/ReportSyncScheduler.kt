package com.ecosoft.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Small seam so ViewModels can trigger sync without owning WorkManager. */
interface SyncTrigger {
    fun enqueue()
    /** Manual retry/app start: bypass a WorkManager backoff already scheduled. */
    fun forceRun()
}

/** Unique `report-sync` work with network constraint and exponential backoff. */
@Singleton
class ReportSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : SyncTrigger {
    override fun enqueue() {
        val request = OneTimeWorkRequestBuilder<ReportSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    override fun forceRun() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
        enqueue()
    }

    companion object {
        const val UNIQUE_NAME = "report-sync"
    }
}
