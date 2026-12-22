package com.trailpack.app.ui.places

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.data.repository.FoundPlace
import com.trailpack.app.data.repository.Outcome
import com.trailpack.app.data.repository.PlaceSearchRepository
import com.trailpack.app.data.repository.SellerRepository
import com.trailpack.app.prefs.SessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MapPickerViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val sellerRepository = SellerRepository(db)
    private val search = PlaceSearchRepository()
    private val sellerId = SessionManager(application).getUserId()

    // The place being edited (null for a new one)
    private val _place = MutableLiveData<PickupLocation?>()
    val place: LiveData<PickupLocation?> = _place
    private var loaded = false

    // Address of the spot under the pin
    private val _found = MutableLiveData<FoundPlace?>()
    val found: LiveData<FoundPlace?> = _found

    private val _results = MutableLiveData<List<FoundPlace>?>()
    val results: LiveData<List<FoundPlace>?> = _results

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _saved = MutableLiveData(false)
    val saved: LiveData<Boolean> = _saved

    private var lookupJob: Job? = null

    fun load(placeId: Int) {
        if (loaded || placeId <= 0) return
        loaded = true
        viewModelScope.launch {
            val existing = db.sellerDao().getLocation(placeId)
            // Only the owner may change a place
            if (existing == null || existing.sellerId != sellerId) {
                _message.value = "You can't edit this place"
                return@launch
            }
            _place.value = existing
        }
    }

    // Called after the map stops moving. A newer call cancels the older one,
    // so we keep to OpenStreetMap's "one request a second" rule.
    fun lookUp(lat: Double, lng: Double) {
        lookupJob?.cancel()
        lookupJob = viewModelScope.launch {
            _found.value = try {
                search.addressAt(lat, lng)
            } catch (e: Exception) {
                null
            }
        }
    }

    fun search(text: String) {
        if (text.length < 3) return
        viewModelScope.launch {
            try {
                val list = search.search(text)
                if (list.isEmpty()) _message.value = "Nothing found for \"$text\"" else _results.value = list
            } catch (e: Exception) {
                _message.value = "Search needs internet. You can still move the map by hand."
            }
        }
    }

    fun resultsShown() {
        _results.value = null
    }

    fun save(place: PickupLocation) {
        viewModelScope.launch {
            when (val result = sellerRepository.savePlace(place.copy(id = _place.value?.id ?: 0), sellerId)) {
                is Outcome.Ok -> _saved.value = true
                is Outcome.Refused -> _message.value = result.reason
            }
        }
    }

    fun messageShown() {
        _message.value = null
    }
}
