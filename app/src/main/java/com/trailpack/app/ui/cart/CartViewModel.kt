package com.trailpack.app.ui.cart

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.CartLine
import com.trailpack.app.data.repository.CartRepository
import com.trailpack.app.prefs.SessionManager
import kotlinx.coroutines.launch

class CartViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CartRepository(AppDatabase.getDatabase(application).cartDao())
    private val userId = SessionManager(application).getUserId()

    // Room updates this list by itself whenever the bag changes
    val lines: LiveData<List<CartLine>> = repository.getCartLines(userId)

    fun changeQuantity(line: CartLine, change: Int) {
        viewModelScope.launch {
            // Never more than the units the seller can actually lend (broken ones don't count)
            val usable = (line.stock - line.unavailableUnits).coerceAtLeast(1)
            repository.setQuantity(userId, line.gearId, (line.quantity + change).coerceAtMost(usable))
        }
    }

    fun remove(line: CartLine) {
        viewModelScope.launch {
            repository.removeItem(userId, line.gearId)
        }
    }
}
