package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// A place where a seller hands gear over. Chosen on the map.
// If showExact is false, renters only see the area name and a rough distance
// until their booking is confirmed.
@Entity(
    tableName = "pickup_locations",
    foreignKeys = [ForeignKey(entity = User::class, parentColumns = ["id"], childColumns = ["sellerId"])],
    indices = [Index("sellerId")]
)
data class PickupLocation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sellerId: Int,
    val name: String,
    val area: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val instructions: String,
    val showExact: Boolean,
    val isArchived: Boolean = false
)
