package com.trailpack.app.ui.selling

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.data.model.SellerProfile
import com.trailpack.app.data.repository.Outcome
import com.trailpack.app.data.repository.SellerRepository
import com.trailpack.app.prefs.SessionManager
import kotlinx.coroutines.launch

class SellerSetupViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SellerRepository(AppDatabase.getDatabase(application))
    val userId = SessionManager(application).getUserId()

    // Null until the user has a shop
    val profile: LiveData<SellerProfile?> = repository.watchProfile(userId)
    val places: LiveData<List<PickupLocation>> = repository.watchLocations(userId)

    // First-time setup: the place picked on the map, not saved yet
    private val _firstPlace = MutableLiveData<PickupLocation?>()
    val firstPlace: LiveData<PickupLocation?> = _firstPlace

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _done = MutableLiveData(false)
    val done: LiveData<Boolean> = _done

    fun setFirstPlace(place: PickupLocation) {
        _firstPlace.value = place
    }

    fun save(shopName: String, about: String, bank: String, accountName: String, accountNumber: String) {
        viewModelScope.launch {
            val existing = profile.value
            val result = if (existing == null) {
                val place = _firstPlace.value
                if (place == null) {
                    _message.value = "Add where renters collect the gear"
                    return@launch
                }
                // Shop and first place are saved together, or not at all
                repository.becomeSeller(
                    SellerProfile(userId, shopName, about, bank, accountName, accountNumber, termsAcceptedAt = System.currentTimeMillis()),
                    place
                )
            } else {
                repository.updateProfile(
                    existing.copy(displayName = shopName, about = about, bankName = bank, accountName = accountName, accountNumber = accountNumber),
                    userId
                )
            }
            when (result) {
                is Outcome.Ok -> _done.value = true
                is Outcome.Refused -> _message.value = result.reason
            }
        }
    }

    fun messageShown() {
        _message.value = null
    }
}
