package com.trailpack.app.data.local

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.data.model.SellerProfile

@Dao
interface SellerDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProfile(profile: SellerProfile)

    @Update
    suspend fun updateProfile(profile: SellerProfile)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProfiles(profiles: List<SellerProfile>)

    @Query("SELECT * FROM seller_profiles WHERE userId = :userId")
    suspend fun getProfile(userId: Int): SellerProfile?

    @Query("SELECT * FROM seller_profiles WHERE userId = :userId")
    fun watchProfile(userId: Int): LiveData<SellerProfile?>

    @Insert
    suspend fun insertLocation(location: PickupLocation): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLocations(locations: List<PickupLocation>)

    @Update
    suspend fun updateLocation(location: PickupLocation)

    @Query("SELECT * FROM pickup_locations WHERE id = :locationId")
    suspend fun getLocation(locationId: Int): PickupLocation?

    @Query("SELECT * FROM pickup_locations WHERE sellerId = :sellerId AND isArchived = 0 ORDER BY id")
    fun watchLocations(sellerId: Int): LiveData<List<PickupLocation>>

    @Query("SELECT * FROM pickup_locations WHERE sellerId = :sellerId AND isArchived = 0 ORDER BY id")
    suspend fun getLocations(sellerId: Int): List<PickupLocation>
}
