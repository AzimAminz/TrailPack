package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// One line of a booking: which listing, how many, and the price agreed at the time.
// Availability is worked out from these rows.
@Entity(
    tableName = "booking_items",
    foreignKeys = [
        ForeignKey(entity = Rental::class, parentColumns = ["id"], childColumns = ["bookingId"]),
        ForeignKey(entity = Gear::class, parentColumns = ["id"], childColumns = ["gearId"])
    ],
    indices = [Index("bookingId"), Index("gearId")]
)
data class BookingItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val bookingId: Int,
    val gearId: Int,
    val gearName: String,
    val quantity: Int,
    val pricePerNight: Double,
    val deposit: Double
)
