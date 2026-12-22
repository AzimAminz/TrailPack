package com.trailpack.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.repository.BookingRepository
import java.util.concurrent.TimeUnit

// Marks unpaid bookings as EXPIRED once their hold time is over.
// Availability already ignores expired holds the moment they run out, so this job
// only tidies up the status and history. It does not need the app to be open.
class HoldExpiryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        BookingRepository(AppDatabase.getDatabase(applicationContext)).expireOldHolds()
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "expire_holds"

        fun schedule(context: Context) {
            // 15 minutes is the shortest repeat WorkManager allows
            val request = PeriodicWorkRequestBuilder<HoldExpiryWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
