package com.trailpack.app.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.Rental
import com.trailpack.app.data.model.User
import com.trailpack.app.data.repository.BookingRepository
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.data.repository.UserRepository
import com.trailpack.app.prefs.SessionManager
import kotlinx.coroutines.launch

class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val userRepository = UserRepository(db.userDao())
    private val bookingRepository = BookingRepository(db)
    val session = SessionManager(application)

    val user: LiveData<User?> = userRepository.getUser(session.getUserId())
    val rentals: LiveData<List<Rental>> = bookingRepository.watchMyTrips(session.getUserId())

    private val _saved = MutableLiveData<Boolean>()
    val saved: LiveData<Boolean> = _saved

    // Cancelled and expired bookings don't count in the numbers
    fun countedTrips(list: List<Rental>) =
        list.filter { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }

    fun updateProfile(fullName: String, phone: String) {
        viewModelScope.launch {
            val current = userRepository.getUserOnce(session.getUserId()) ?: return@launch
            userRepository.updateUser(current.copy(fullName = fullName, phone = phone))
            session.updateUserName(fullName)
            _saved.value = true
        }
    }
}
