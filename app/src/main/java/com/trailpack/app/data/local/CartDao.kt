package com.trailpack.app.data.local

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.trailpack.app.data.model.CartItem
import com.trailpack.app.data.model.CartLine

@Dao
interface CartDao {

    // Join cart with gear (and the seller) so we get name, price, photo and seller together
    @Query(
        "SELECT c.gearId, g.name, g.category, g.imageName, g.pricePerNight, g.deposit, c.quantity, " +
            "g.sellerId, COALESCE(sp.displayName, u.fullName) AS sellerName, g.pickupArea, g.stock, g.unavailableUnits " +
            "FROM cart_items c INNER JOIN gear g ON g.id = c.gearId " +
            "INNER JOIN users u ON u.id = g.sellerId " +
            "LEFT JOIN seller_profiles sp ON sp.userId = g.sellerId " +
            "WHERE c.userId = :userId ORDER BY g.id"
    )
    fun getCartLines(userId: Int): LiveData<List<CartLine>>

    @Query(
        "SELECT c.gearId, g.name, g.category, g.imageName, g.pricePerNight, g.deposit, c.quantity, " +
            "g.sellerId, COALESCE(sp.displayName, u.fullName) AS sellerName, g.pickupArea, g.stock, g.unavailableUnits " +
            "FROM cart_items c INNER JOIN gear g ON g.id = c.gearId " +
            "INNER JOIN users u ON u.id = g.sellerId " +
            "LEFT JOIN seller_profiles sp ON sp.userId = g.sellerId " +
            "WHERE c.userId = :userId ORDER BY g.id"
    )
    suspend fun getCartLinesOnce(userId: Int): List<CartLine>

    // Total number of items in the bag (for the little badge)
    @Query("SELECT COALESCE(SUM(quantity), 0) FROM cart_items WHERE userId = :userId")
    fun getItemCount(userId: Int): LiveData<Int>

    @Query("SELECT * FROM cart_items WHERE userId = :userId AND gearId = :gearId")
    suspend fun getCartItem(userId: Int, gearId: Int): CartItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCartItem(item: CartItem)

    @Query("DELETE FROM cart_items WHERE userId = :userId AND gearId = :gearId")
    suspend fun deleteCartItem(userId: Int, gearId: Int)

    // When a seller deletes a listing, take it out of everyone's bag
    @Query("DELETE FROM cart_items WHERE gearId = :gearId")
    suspend fun deleteGearFromAllCarts(gearId: Int)

    @Query("DELETE FROM cart_items WHERE userId = :userId")
    suspend fun clearCart(userId: Int)
}
