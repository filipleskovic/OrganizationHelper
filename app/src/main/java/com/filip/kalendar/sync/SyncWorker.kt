package com.filip.kalendar.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.filip.kalendar.KalendarApp
import java.util.concurrent.TimeUnit

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        when ((applicationContext as KalendarApp).syncEngine.sync()) {
            SyncOutcome.DONE -> Result.success()
            SyncOutcome.RETRY -> Result.retry()
            SyncOutcome.FAILED -> Result.failure()
        }
}

/** WorkManager pamti zahtjev i nakon gašenja aplikacije te ga izvrši čim se pojavi internet. */
class SyncScheduler(private val context: Context, private val account: AccountStore) {
    fun request() {
        if (account.email == null) return
        val work = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setInitialDelay(1, TimeUnit.SECONDS) // više brzih izmjena = jedno slanje
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // REPLACE: novi zahtjev mora krenuti ispočetka jer je tekući možda već pročitao stare podatke
        WorkManager.getInstance(context).enqueueUniqueWork("sync", ExistingWorkPolicy.REPLACE, work)
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork("sync")
    }
}
