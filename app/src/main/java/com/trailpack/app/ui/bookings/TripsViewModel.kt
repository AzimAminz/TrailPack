package com.trailpack.app.ui.bookings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.Rental
import com.trailpack.app.data.repository.BookingRepository
import com.trailpack.app.prefs.SessionManager

// The renter's own bookings. Every action (pay, cancel) happens on the booking page,
// so this screen only lists them.
class TripsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BookingRepository(AppDatabase.getDatabase(application))
    private val userId = SessionManager(application).getUserId()

    val rentals: LiveData<List<Rental>> = repository.watchMyTrips(userId)
}
