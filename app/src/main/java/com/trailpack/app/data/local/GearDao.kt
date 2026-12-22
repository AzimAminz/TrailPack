package com.trailpack.app.data.local

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.trailpack.app.data.model.Gear

@Dao
interface GearDao {

    // Catalogue: only listed gear, filtered by category ("All" shows everything) and by name
    @Query(
        "SELECT * FROM gear " +
            "WHERE isListed = 1 AND isArchived = 0 " +
            "AND (:category = 'All' OR category = :category) " +
            "AND name LIKE '%' || :search || '%' " +
            "ORDER BY createdAt DESC, id"
    )
    fun getGear(category: String, search: String): LiveData<List<Gear>>

    @Query("SELECT * FROM gear WHERE id = :gearId")
    fun getGearById(gearId: Int): LiveData<Gear?>

    @Query("SELECT * FROM gear WHERE id = :gearId")
    suspend fun getGearByIdOnce(gearId: Int): Gear?

    // Everything one seller has listed, hidden ones included
    @Query("SELECT * FROM gear WHERE sellerId = :sellerId AND isArchived = 0 ORDER BY createdAt DESC, id DESC")
    fun getGearBySeller(sellerId: Int): LiveData<List<Gear>>

    @Query("SELECT COUNT(*) FROM gear")
    suspend fun countGear(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(gearList: List<Gear>)

    @Insert
    suspend fun insertGear(gear: Gear): Long

    @Update
    suspend fun updateGear(gear: Gear)

    // When a seller moves a pickup place, listings using it show the new area
    @Query("UPDATE gear SET pickupArea = :area, pickupLat = :lat, pickupLng = :lng, pickupExact = :exact WHERE locationId = :locationId")
    suspend fun updateLocationOnGear(locationId: Int, area: String, lat: Double, lng: Double, exact: Boolean)
}
