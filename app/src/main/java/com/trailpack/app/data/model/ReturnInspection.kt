package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// The seller's check when the gear comes back, and how the deposit is settled. One per booking.
@Entity(
    tableName = "returns",
    foreignKeys = [ForeignKey(entity = Rental::class, parentColumns = ["id"], childColumns = ["bookingId"])],
    indices = [Index(value = ["bookingId"], unique = true)]
)
data class ReturnInspection(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val bookingId: Int,
    val condition: String, // GOOD, DAMAGED or MISSING_PARTS
    val missingItems: String,
    val notes: String,
    val daysLate: Int,
    val deduction: Double,
    val deductionReason: String,
    val refundAmount: Double,
    val unitsOutOfService: Int,
    val recordedBy: Int,
    val returnedAt: Long = System.currentTimeMillis(),
    val depositRefundedAt: Long? = null
)
