package com.trailpack.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.switchMap
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.local.SeedData
import com.trailpack.app.data.model.Campsite
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.GearCategory
import com.trailpack.app.data.repository.CartRepository
import com.trailpack.app.data.repository.GearRepository
import com.trailpack.app.data.repository.WeatherInfo
import com.trailpack.app.data.repository.WeatherRepository
import com.trailpack.app.prefs.SessionManager
import kotlinx.coroutines.launch

// What the weather card should show
sealed class WeatherState {
    data class Loading(val campsite: Campsite) : WeatherState()
    data class Success(val info: WeatherInfo) : WeatherState()
    data class Error(val campsite: Campsite) : WeatherState()
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val gearRepository = GearRepository(db)
    private val cartRepository = CartRepository(db.cartDao())
    private val weatherRepository = WeatherRepository()
    private val session = SessionManager(application)

    val userName: String = session.getUserName()

    // ----- Gear list with filter -----

    private val category = MutableLiveData(GearCategory.ALL)
    private val search = MutableLiveData("")

    // Combine category + search into one value. When either changes, the query runs again.
    private val filter = MediatorLiveData<Pair<String, String>>().apply {
        addSource(category) { value = Pair(it, search.value ?: "") }
        addSource(search) { value = Pair(category.value ?: GearCategory.ALL, it) }
    }

    val gearList: LiveData<List<Gear>> = filter.switchMap { (cat, text) ->
        gearRepository.getGear(cat, text)
    }

    fun setCategory(value: String) {
        if (category.value != value) category.value = value
    }

    fun setSearch(value: String) {
        if (search.value != value) search.value = value
    }

    fun getCategory(): String = category.value ?: GearCategory.ALL

    // ----- Bag badge -----

    val bagCount: LiveData<Int> = cartRepository.getItemCount(session.getUserId())

    // ----- Weather -----

    private val _weather = MutableLiveData<WeatherState>()
    val weather: LiveData<WeatherState> = _weather

    var campsite: Campsite = SeedData.findCampsite(session.getFavouriteCampsite())
        private set

    init {
        loadWeather()
    }

    fun chooseCampsite(newCampsite: Campsite) {
        campsite = newCampsite
        session.setFavouriteCampsite(newCampsite.name)
        loadWeather()
    }

    fun loadWeather() {
        val place = campsite
        _weather.value = WeatherState.Loading(place)

        // Network call runs in a coroutine, so the screen never freezes
        viewModelScope.launch {
            try {
                val info = weatherRepository.getWeather(place)
                _weather.value = WeatherState.Success(info)
            } catch (e: Exception) {
                _weather.value = WeatherState.Error(place)
            }
        }
    }
}
