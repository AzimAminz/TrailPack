package com.trailpack.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.prefs.SessionManager
import com.trailpack.app.util.Format

// Runs in the background (even if the app is closed) and reminds the user
// to return their gear one day before the return date.
class ReturnReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val rentalId = inputData.getInt(KEY_RENTAL_ID, -1)
        val isTest = inputData.getBoolean(KEY_IS_TEST, false)

        // Step 1: respect the user's setting
        if (!SessionManager(applicationContext).isRemindersOn()) {
            return Result.success()
        }

        // Step 2: a test reminder from the profile screen
        if (isTest) {
            NotificationHelper.show(
                applicationContext,
                TEST_NOTIFICATION_ID,
                "Reminders are working",
                "This is how we'll remind you the day before your gear is due back."
            )
            return Result.success()
        }

        // Step 3: read the booking from Room
        val rental = AppDatabase.getDatabase(applicationContext).bookingDao().getBooking(rentalId)
            ?: return Result.success()

        // Step 4: only remind while the gear is booked or out with the renter
        if (rental.status != BookingStatus.CONFIRMED && rental.status != BookingStatus.RENTED_OUT) {
            return Result.success()
        }

        // Step 5: show the notification
        NotificationHelper.show(
            applicationContext,
            rental.id,
            "Gear due back tomorrow",
            "${rental.reference}: please return ${Format.items(rental.itemCount)} on " +
                "${Format.date(rental.returnDate)} to get your ${Format.money(rental.depositTotal)} deposit back."
        )
        return Result.success()
    }

    companion object {
        const val KEY_RENTAL_ID = "rental_id"
        const val KEY_IS_TEST = "is_test"
        private const val TEST_NOTIFICATION_ID = 9999
    }
}
