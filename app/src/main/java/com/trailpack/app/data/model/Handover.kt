package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// What the seller noted when giving the gear to the renter. One per booking.
@Entity(
    tableName = "handovers",
    foreignKeys = [ForeignKey(entity = Rental::class, parentColumns = ["id"], childColumns = ["bookingId"])],
    indices = [Index(value = ["bookingId"], unique = true)]
)
data class Handover(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val bookingId: Int,
    val condition: String,
    val accessories: String,
    val cashReceived: Boolean,
    val recordedBy: Int,
    val at: Long = System.currentTimeMillis()
)
