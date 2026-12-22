package com.trailpack.app.ui.selling

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.data.repository.GearRepository
import com.trailpack.app.data.repository.Outcome
import com.trailpack.app.data.repository.SellerRepository
import com.trailpack.app.prefs.SessionManager
import com.trailpack.app.util.PhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Everything the seller typed into the form
data class ListingForm(
    val name: String,
    val category: String,
    val price: Double,
    val deposit: Double,
    val stock: Int,
    val outOfService: Int,
    val capacity: String,
    val weight: String,
    val locationId: Int,
    val description: String,
    val isListed: Boolean
)

class EditListingViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val gearRepository = GearRepository(db)
    private val session = SessionManager(application)
    private val sellerId = session.getUserId()

    // The seller's own pickup places, for the dropdown
    val places: LiveData<List<PickupLocation>> = SellerRepository(db).watchLocations(sellerId)

    // The listing being edited. Stays null for a new listing.
    private val _gear = MutableLiveData<Gear?>()
    val gear: LiveData<Gear?> = _gear
    private var loaded = false

    // Path of the photo to show and save. Kept here so it survives rotation.
    private val _photoPath = MutableLiveData<String?>()
    val photoPath: LiveData<String?> = _photoPath

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    // Fires once when saving or removing is finished
    private val _finished = MutableLiveData(false)
    val finished: LiveData<Boolean> = _finished

    fun load(gearId: Int) {
        if (loaded || gearId == -1) return
        loaded = true
        viewModelScope.launch {
            // getForEdit only returns the listing to its own seller
            val existing = gearRepository.getForEdit(gearId, sellerId)
            if (existing == null) {
                _message.value = "You can't edit this listing"
                _finished.value = true
                return@launch
            }
            _gear.value = existing
            _photoPath.value = existing.imageName
        }
    }

    // Copy the picked photo into the app (slow work, so it runs on the IO thread)
    fun usePhoto(uri: Uri) {
        viewModelScope.launch {
            try {
                val path = withContext(Dispatchers.IO) { PhotoStore.saveFromGallery(getApplication(), uri) }
                // Throw away the last photo the seller picked in this session, if it was never saved
                val old = _photoPath.value
                if (old != null && old != _gear.value?.imageName) PhotoStore.delete(old)
                _photoPath.value = path
            } catch (e: Exception) {
                _message.value = "Couldn't open that photo. Try another one."
            }
        }
    }

    fun save(form: ListingForm) {
        val photo = _photoPath.value
        if (photo == null) {
            _message.value = "Add a photo so renters can see the gear"
            return
        }
        viewModelScope.launch {
            val existing = _gear.value
            val result = if (existing == null) {
                // New listing. Area and map point are copied from the place by the repository.
                gearRepository.addListing(
                    Gear(
                        sellerId = sellerId,
                        locationId = form.locationId,
                        name = form.name,
                        category = form.category,
                        description = form.description,
                        pricePerNight = form.price,
                        deposit = form.deposit,
                        capacity = form.capacity,
                        weight = form.weight,
                        imageName = photo,
                        stock = form.stock,
                        pickupArea = "",
                        pickupLat = 0.0,
                        pickupLng = 0.0
                    ),
                    sellerId
                )
            } else {
                // Edit: keep the id, seller and created date, change the rest
                gearRepository.updateListing(
                    existing.copy(
                        locationId = form.locationId,
                        name = form.name,
                        category = form.category,
                        description = form.description,
                        pricePerNight = form.price,
                        deposit = form.deposit,
                        capacity = form.capacity,
                        weight = form.weight,
                        imageName = photo,
                        stock = form.stock,
                        unavailableUnits = form.outOfService,
                        isListed = form.isListed
                    ),
                    sellerId
                )
            }
            when (result) {
                is Outcome.Ok -> {
                    if (existing != null && existing.imageName != photo) PhotoStore.delete(existing.imageName)
                    _finished.value = true
                }
                is Outcome.Refused -> _message.value = result.reason
            }
        }
    }

    // Removing keeps the row (archived) so old bookings still point at it. The photo stays for the same reason.
    fun remove() {
        val existing = _gear.value ?: return
        viewModelScope.launch {
            when (val result = gearRepository.archiveListing(existing.id, sellerId)) {
                is Outcome.Ok -> _finished.value = true
                is Outcome.Refused -> _message.value = result.reason
            }
        }
    }

    fun messageShown() {
        _message.value = null
    }
}
