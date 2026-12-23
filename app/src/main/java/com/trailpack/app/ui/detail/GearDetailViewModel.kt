package com.trailpack.app.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.SellerProfile
import com.trailpack.app.data.repository.SellerRepository
import com.trailpack.app.data.repository.CartRepository
import com.trailpack.app.data.repository.GearRepository
import com.trailpack.app.prefs.SessionManager
import kotlinx.coroutines.launch

// What the user picked in the bottom sheet
enum class BagAction { ADD_TO_BAG, RENT_NOW }

class GearDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val gearRepository = GearRepository(db)
    private val cartRepository = CartRepository(db.cartDao())
    val userId = SessionManager(application).getUserId()

    // Quantity picked in the sheet, kept here so it survives screen rotation
    private val _quantity = MutableLiveData(1)
    val quantity: LiveData<Int> = _quantity

    // Fires once after the gear is saved in the bag
    private val _done = MutableLiveData<BagAction?>()
    val done: LiveData<BagAction?> = _done

    // Fires when the bag already has gear from another seller (value = that seller's name)
    private val _otherSeller = MutableLiveData<String?>()
    val otherSeller: LiveData<String?> = _otherSeller

    // Fires when the seller has no unit left to lend
    private val _soldOut = MutableLiveData(false)
    val soldOut: LiveData<Boolean> = _soldOut

    // The action that is waiting for the "Start a new bag?" answer
    private var pendingAction: BagAction? = null

    fun getGear(gearId: Int): LiveData<Gear?> = gearRepository.getGearById(gearId)

    // The shop name renters see (falls back to the seller's own name)
    fun getShop(sellerId: Int): LiveData<SellerProfile?> = SellerRepository(db).watchProfile(sellerId)

    fun resetQuantity() {
        _quantity.value = 1
    }

    fun increase(maxStock: Int) {
        val now = _quantity.value ?: 1
        if (now < maxStock) _quantity.value = now + 1
    }

    fun decrease() {
        val now = _quantity.value ?: 1
        if (now > 1) _quantity.value = now - 1
    }

    fun addToBag(gear: Gear, action: BagAction) {
        viewModelScope.launch {
            // Step 1: one bag can only hold gear from one seller
            val other = cartRepository.otherSellerInBag(userId, gear.sellerId)
            if (other != null) {
                pendingAction = action
                _otherSeller.value = other
                return@launch
            }
            // Step 2: save it
            save(gear, action)
        }
    }

    // The user said yes to "Start a new bag?"
    fun startNewBag(gear: Gear) {
        val action = pendingAction ?: return
        viewModelScope.launch {
            cartRepository.clearCart(userId)
            save(gear, action)
            pendingAction = null
        }
    }

    private suspend fun save(gear: Gear, action: BagAction) {
        val added = cartRepository.addToCart(userId, gear.id, _quantity.value ?: 1, gear.usableUnits)
        if (added) _done.value = action else _soldOut.value = true
    }

    fun soldOutHandled() {
        _soldOut.value = false
    }

    fun otherSellerHandled() {
        _otherSeller.value = null
    }

    fun doneHandled() {
        _done.value = null
    }
}
