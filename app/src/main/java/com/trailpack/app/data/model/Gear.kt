package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// A listing: gear that a seller rents out.
// stock = all physical units. unavailableUnits = units in repair, damaged or lost,
// so they are never offered even when no booking uses them.
// imageName is a drawable name (sample gear) or a file path (photo uploaded by a seller).
// Listings are archived instead of deleted, so old bookings still point to them.
@Entity(
    tableName = "gear",
    foreignKeys = [
        ForeignKey(entity = User::class, parentColumns = ["id"], childColumns = ["sellerId"]),
        ForeignKey(entity = PickupLocation::class, parentColumns = ["id"], childColumns = ["locationId"])
    ],
    indices = [Index("sellerId"), Index("locationId")]
)
data class Gear(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sellerId: Int,
    val locationId: Int,
    val name: String,
    val category: String,
    val description: String,
    val pricePerNight: Double,
    val deposit: Double,
    val capacity: String,
    val weight: String,
    val imageName: String,
    val stock: Int,
    val unavailableUnits: Int = 0,
    // Copied from the pickup location so lists can show the area and distance
    val pickupArea: String,
    val pickupLat: Double,
    val pickupLng: Double,
    // False: show only a rough spot (about 1 km) until a booking is confirmed
    val pickupExact: Boolean = false,
    val isListed: Boolean = true,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val usableUnits: Int
        get() = (stock - unavailableUnits).coerceAtLeast(0)
}
