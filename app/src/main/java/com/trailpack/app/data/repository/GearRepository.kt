package com.trailpack.app.data.repository

import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.local.SeedData
import com.trailpack.app.data.model.Gear
import com.trailpack.app.domain.Availability
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.domain.UnitHold
import com.trailpack.app.util.DateUtil

class GearRepository(private val db: AppDatabase) {

    private val gearDao = db.gearDao()

    fun getGear(category: String, search: String): LiveData<List<Gear>> = gearDao.getGear(category, search)

    fun getGearById(gearId: Int): LiveData<Gear?> = gearDao.getGearById(gearId)

    fun getMyListings(sellerId: Int): LiveData<List<Gear>> = gearDao.getGearBySeller(sellerId)

    // Only gives the listing back to its own seller
    suspend fun getForEdit(gearId: Int, sellerId: Int): Gear? {
        val gear = gearDao.getGearByIdOnce(gearId) ?: return null
        return if (gear.sellerId == sellerId && !gear.isArchived) gear else null
    }

    suspend fun addListing(gear: Gear, sellerId: Int): Outcome<Int> = guarded {
        db.withTransaction {
            if (db.sellerDao().getProfile(sellerId) == null) throw RuleBroken("Set up your seller profile first")
            val place = db.sellerDao().getLocation(gear.locationId)
            if (place == null || place.sellerId != sellerId) throw RuleBroken("Pick one of your pickup places")
            gearDao.insertGear(
                gear.copy(
                    id = 0, sellerId = sellerId, unavailableUnits = 0,
                    pickupArea = place.area, pickupLat = place.latitude, pickupLng = place.longitude,
                    pickupExact = place.showExact
                )
            ).toInt()
        }
    }

    // The seller can't lower the stock below what is already promised to renters
    suspend fun updateListing(changed: Gear, sellerId: Int): Outcome<Unit> = guarded {
        db.withTransaction {
            val current = gearDao.getGearByIdOnce(changed.id) ?: throw RuleBroken("Listing not found")
            if (current.sellerId != sellerId) throw RuleBroken("This isn't your listing")
            if (changed.unavailableUnits < 0 || changed.unavailableUnits > changed.stock) {
                throw RuleBroken("Units out of service must be between 0 and ${changed.stock}")
            }
            val place = db.sellerDao().getLocation(changed.locationId)
            if (place == null || place.sellerId != sellerId) throw RuleBroken("Pick one of your pickup places")

            val needed = unitsPromisedFromToday(current.id)
            if (changed.stock - changed.unavailableUnits < needed) {
                throw RuleBroken("$needed units are already booked on some days. Keep at least $needed usable.")
            }
            // Never trust ids from the screen: keep the owner and history fields from the database
            gearDao.updateGear(
                changed.copy(
                    sellerId = current.sellerId, createdAt = current.createdAt, isArchived = current.isArchived,
                    pickupArea = place.area, pickupLat = place.latitude, pickupLng = place.longitude,
                    pickupExact = place.showExact
                )
            )
        }
    }

    // Archive instead of delete: old bookings keep their link to the listing
    suspend fun archiveListing(gearId: Int, sellerId: Int): Outcome<Unit> = guarded {
        db.withTransaction {
            val current = gearDao.getGearByIdOnce(gearId) ?: throw RuleBroken("Listing not found")
            if (current.sellerId != sellerId) throw RuleBroken("This isn't your listing")
            if (unitsPromisedFromToday(gearId) > 0) throw RuleBroken("This gear has open bookings. Hide it instead, and remove it after they finish.")
            db.cartDao().deleteGearFromAllCarts(gearId)
            gearDao.updateGear(current.copy(isListed = false, isArchived = true))
        }
    }

    // Most units needed on any day from today on, by bookings that still hold gear
    private suspend fun unitsPromisedFromToday(gearId: Int): Int {
        val now = System.currentTimeMillis()
        val today = DateUtil.todayUtc()
        val holds = db.bookingDao().getHoldsForGear(gearId)
            .filter { !(it.status == BookingStatus.PENDING_PAYMENT && it.holdExpiresAt != null && now >= it.holdExpiresAt) }
            .map { UnitHold(it.pickupDate, Availability.effectiveEnd(it.status, it.returnDate, today), it.quantity) }
        if (holds.isEmpty()) return 0
        val lastDay = holds.maxOf { it.end }
        return Availability.maxUnitsTaken(holds, today, lastDay)
    }

    // Sample sellers, their profiles and places, then their gear (in that order, because of foreign keys)
    suspend fun seedIfEmpty() {
        if (gearDao.countGear() > 0) return
        db.withTransaction {
            db.userDao().insertAll(SeedData.sellers())
            db.sellerDao().insertProfiles(SeedData.sellerProfiles)
            db.sellerDao().insertLocations(SeedData.pickupLocations)
            gearDao.insertAll(SeedData.gearList)
        }
    }

    private suspend fun <T> guarded(block: suspend () -> T): Outcome<T> = try {
        Outcome.Ok(block())
    } catch (e: RuleBroken) {
        Outcome.Refused(e.reason)
    }
}
