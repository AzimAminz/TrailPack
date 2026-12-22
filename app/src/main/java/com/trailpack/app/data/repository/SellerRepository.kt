package com.trailpack.app.data.repository

import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.data.model.SellerProfile

// Becoming a seller and managing pickup places. Same user account, no second login.
class SellerRepository(private val db: AppDatabase) {

    private val sellerDao = db.sellerDao()

    fun watchProfile(userId: Int): LiveData<SellerProfile?> = sellerDao.watchProfile(userId)
    suspend fun getProfile(userId: Int): SellerProfile? = sellerDao.getProfile(userId)
    fun watchLocations(sellerId: Int): LiveData<List<PickupLocation>> = sellerDao.watchLocations(sellerId)
    suspend fun getLocations(sellerId: Int): List<PickupLocation> = sellerDao.getLocations(sellerId)

    // Profile and first pickup place are saved together, or not at all
    suspend fun becomeSeller(profile: SellerProfile, firstPlace: PickupLocation): Outcome<Unit> = try {
        db.withTransaction {
            if (sellerDao.getProfile(profile.userId) != null) throw RuleBroken("You're already a seller")
            sellerDao.insertProfile(profile)
            sellerDao.insertLocation(firstPlace.copy(id = 0, sellerId = profile.userId))
        }
        Outcome.Ok(Unit)
    } catch (e: RuleBroken) {
        Outcome.Refused(e.reason)
    }

    suspend fun updateProfile(profile: SellerProfile, userId: Int): Outcome<Unit> {
        val current = sellerDao.getProfile(userId) ?: return Outcome.Refused("You're not a seller yet")
        sellerDao.updateProfile(profile.copy(userId = current.userId, createdAt = current.createdAt, termsAcceptedAt = current.termsAcceptedAt))
        return Outcome.Ok(Unit)
    }

    // New or changed place. Old bookings keep the place they were made with (it is copied into them).
    suspend fun savePlace(place: PickupLocation, sellerId: Int): Outcome<Int> = try {
        val id = db.withTransaction {
            if (place.id == 0) {
                sellerDao.insertLocation(place.copy(sellerId = sellerId)).toInt()
            } else {
                val current = sellerDao.getLocation(place.id) ?: throw RuleBroken("Place not found")
                if (current.sellerId != sellerId) throw RuleBroken("This isn't your place")
                sellerDao.updateLocation(place.copy(sellerId = sellerId))
                db.gearDao().updateLocationOnGear(place.id, place.area, place.latitude, place.longitude, place.showExact)
                place.id
            }
        }
        Outcome.Ok(id)
    } catch (e: RuleBroken) {
        Outcome.Refused(e.reason)
    }
}
