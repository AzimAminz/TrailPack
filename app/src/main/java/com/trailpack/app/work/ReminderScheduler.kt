package com.trailpack.app.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.trailpack.app.data.model.Rental
import com.trailpack.app.util.DateUtil
import java.util.concurrent.TimeUnit

// Puts the reminder job into WorkManager
object ReminderScheduler {

    private fun workName(rentalId: Int) = "return_reminder_$rentalId"

    fun scheduleReturnReminder(context: Context, rental: Rental) {
        // Work out how long to wait. If the time already passed (short trip), remind soon.
        val remindAt = DateUtil.reminderTimeFor(rental.returnDate)
        var delay = remindAt - System.currentTimeMillis()
        if (delay < 0) delay = TimeUnit.SECONDS.toMillis(10)

        val request = OneTimeWorkRequestBuilder<ReturnReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReturnReminderWorker.KEY_RENTAL_ID to rental.id))
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(workName(rental.id), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelReminder(context: Context, rentalId: Int) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(rentalId))
    }

    // Used by the "Send a test reminder" button, fires after 5 seconds
    fun sendTestReminder(context: Context) {
        val request = OneTimeWorkRequestBuilder<ReturnReminderWorker>()
            .setInitialDelay(5, TimeUnit.SECONDS)
            .setInputData(workDataOf(ReturnReminderWorker.KEY_IS_TEST to true))
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }
}
