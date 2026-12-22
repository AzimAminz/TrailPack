package com.trailpack.app.ui.checkout

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.local.SeedData
import com.trailpack.app.data.model.Campsite
import com.trailpack.app.data.model.CartLine
import com.trailpack.app.data.repository.CartRepository
import com.trailpack.app.data.repository.DayForecast
import com.trailpack.app.data.repository.BookingRepository
import com.trailpack.app.data.repository.Outcome
import com.trailpack.app.data.repository.WeatherRepository
import com.trailpack.app.prefs.SessionManager
import com.trailpack.app.util.DateUtil
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class CheckoutViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val cartRepository = CartRepository(db.cartDao())
    private val bookingRepository = BookingRepository(db)
    private val weatherRepository = WeatherRepository()
    private val session = SessionManager(application)
    private val userId = session.getUserId()

    val lines: LiveData<List<CartLine>> = cartRepository.getCartLines(userId)

    private val _campsite = MutableLiveData(SeedData.findCampsite(session.getFavouriteCampsite()))
    val campsite: LiveData<Campsite> = _campsite

    // Pickup and return dates (UTC millis). Null until the user picks them.
    private val _dates = MutableLiveData<Pair<Long, Long>?>(null)
    val dates: LiveData<Pair<Long, Long>?> = _dates

    // Forecast for the pickup day. Null means "not in the 7 day window".
    private val _tripForecast = MutableLiveData<DayForecast?>()
    val tripForecast: LiveData<DayForecast?> = _tripForecast

    // The new booking id once it is saved
    private val _bookedId = MutableLiveData<Int>()
    val bookedId: LiveData<Int> = _bookedId

    fun nights(): Int {
        val range = _dates.value ?: return 0
        return DateUtil.nightsBetween(range.first, range.second)
    }

    fun chooseCampsite(newCampsite: Campsite) {
        _campsite.value = newCampsite
        loadTripForecast()
    }

    fun chooseDates(start: Long, end: Long) {
        _dates.value = Pair(start, end)
        loadTripForecast()
    }

    private fun loadTripForecast() {
        val place = _campsite.value ?: return
        val range = _dates.value ?: return

        // The API gives dates like "2026-12-26", so format the pickup date the same way
        val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.UK)
        isoFormat.timeZone = TimeZone.getTimeZone("UTC")
        val pickupIso = isoFormat.format(Date(range.first))

        viewModelScope.launch {
            try {
                val info = weatherRepository.getWeather(place)
                _tripForecast.value = info.days.firstOrNull { it.date == pickupIso }
            } catch (e: Exception) {
                _tripForecast.value = null
            }
        }
    }

    // One key per checkout screen. If the button is pressed twice, or the app retries,
    // the repository sees the same key and gives back the same booking instead of a second one.
    private val requestKey = UUID.randomUUID().toString()

    // Why the booking was refused (gear taken, dates wrong...). Null when there is nothing to show.
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    fun errorShown() {
        _error.value = null
    }

    fun confirmBooking(paymentMethod: String) {
        val place = _campsite.value ?: return
        val range = _dates.value ?: return

        viewModelScope.launch {
            // Everything (availability, prices, the hold) is checked again inside one database transaction
            when (val result = bookingRepository.createBooking(
                userId, requestKey, place.fullName, range.first, range.second, paymentMethod
            )) {
                is Outcome.Ok -> _bookedId.value = result.value
                is Outcome.Refused -> _error.value = result.reason
            }
        }
    }
}
