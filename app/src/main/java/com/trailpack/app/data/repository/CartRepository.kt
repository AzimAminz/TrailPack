package com.trailpack.app.data.repository

import androidx.lifecycle.LiveData
import com.trailpack.app.data.local.CartDao
import com.trailpack.app.data.model.CartItem
import com.trailpack.app.data.model.CartLine

class CartRepository(private val cartDao: CartDao) {

    fun getCartLines(userId: Int): LiveData<List<CartLine>> = cartDao.getCartLines(userId)

    suspend fun getCartLinesOnce(userId: Int): List<CartLine> = cartDao.getCartLinesOnce(userId)

    fun getItemCount(userId: Int): LiveData<Int> = cartDao.getItemCount(userId)

    // One bag = one seller, because the renter meets one seller to pick up the gear.
    // Returns the other seller's name if the bag already has their gear, or null if it is fine.
    suspend fun otherSellerInBag(userId: Int, sellerId: Int): String? {
        val lines = cartDao.getCartLinesOnce(userId)
        return lines.firstOrNull { it.sellerId != sellerId }?.sellerName
    }

    // If the gear is already in the bag, add to the quantity instead of making a new row.
    // Returns false (and changes nothing) when there is no unit to lend, e.g. all are out of service.
    suspend fun addToCart(userId: Int, gearId: Int, quantity: Int, maxStock: Int): Boolean {
        if (quantity <= 0 || maxStock <= 0) return false
        val existing = cartDao.getCartItem(userId, gearId)
        val newQuantity = (existing?.quantity ?: 0) + quantity
        cartDao.saveCartItem(CartItem(userId, gearId, newQuantity.coerceAtMost(maxStock)))
        return true
    }

    suspend fun setQuantity(userId: Int, gearId: Int, quantity: Int) {
        if (quantity <= 0) {
            cartDao.deleteCartItem(userId, gearId)
        } else {
            cartDao.saveCartItem(CartItem(userId, gearId, quantity))
        }
    }

    suspend fun removeItem(userId: Int, gearId: Int) = cartDao.deleteCartItem(userId, gearId)

    suspend fun clearCart(userId: Int) = cartDao.clearCart(userId)
}
