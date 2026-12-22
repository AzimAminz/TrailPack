package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// History of everything that happened to a booking and its payment. Rows are only added, never changed.
@Entity(
    tableName = "booking_events",
    foreignKeys = [ForeignKey(entity = Rental::class, parentColumns = ["id"], childColumns = ["bookingId"])],
    indices = [Index("bookingId")]
)
data class BookingEvent(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val bookingId: Int,
    val action: String,
    val actor: String,    // RENTER, SELLER or SYSTEM
    val actorId: Int?,
    val fromStatus: String?,
    val toStatus: String,
    val paymentStatus: String,
    val note: String = "",
    val at: Long = System.currentTimeMillis()
)
