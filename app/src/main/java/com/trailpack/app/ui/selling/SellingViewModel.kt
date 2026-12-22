package com.trailpack.app.ui.selling

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.SellerOrder
import com.trailpack.app.data.model.SellerProfile
import com.trailpack.app.data.repository.BookingRepository
import com.trailpack.app.data.repository.GearRepository
import com.trailpack.app.data.repository.SellerRepository
import com.trailpack.app.prefs.SessionManager

// Which list the Selling tab is showing
enum class SellingTab { LISTINGS, ORDERS }

class SellingViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val sellerId = SessionManager(application).getUserId()

    // All three come straight from Room, so they update by themselves
    val profile: LiveData<SellerProfile?> = SellerRepository(db).watchProfile(sellerId)
    val listings: LiveData<List<Gear>> = GearRepository(db).getMyListings(sellerId)
    val orders: LiveData<List<SellerOrder>> = BookingRepository(db).watchOrders(sellerId)

    // Kept here so the chosen tab survives screen rotation
    private val _tab = MutableLiveData(SellingTab.LISTINGS)
    val tab: LiveData<SellingTab> = _tab

    fun showTab(value: SellingTab) {
        if (_tab.value != value) _tab.value = value
    }
}
