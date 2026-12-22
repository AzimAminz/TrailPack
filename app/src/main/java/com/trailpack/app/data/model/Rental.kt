package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.domain.DepositStatus
import com.trailpack.app.domain.PaymentStatus

// One booking between a renter (userId) and a seller.
// Dates are UTC midnight millis, period is [pickupDate, returnDate).
// Prices and the pickup place are copied in when the booking is made, so later edits
// to the listing or the seller's location never change an existing booking.
@Entity(
    tableName = "rentals",
    indices = [
        Index(value = ["requestKey"], unique = true), // stops the same checkout being saved twice
        Index(value = ["userId"]),
        Index(value = ["sellerId"]),
        Index(value = ["status"])
    ]
)
data class Rental(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val requestKey: String,
    val userId: Int,
    val sellerId: Int,
    val sellerName: String,

    // Pickup place snapshot
    val pickupName: String,
    val pickupAddress: String,
    val pickupLat: Double,
    val pickupLng: Double,
    val pickupInstructions: String,

    val campsiteName: String,
    val pickupDate: Long,
    val returnDate: Long,
    val nights: Int,
    val itemsSummary: String,
    val itemCount: Int,

    // Money snapshot. Rent and deposit are kept apart on purpose.
    val rentalTotal: Double,
    val depositTotal: Double,
    val extraCharges: Double = 0.0,
    val totalDue: Double,

    val paymentMethod: String,
    val status: String = BookingStatus.PENDING_PAYMENT,
    val paymentStatus: String = PaymentStatus.UNPAID,
    val depositStatus: String = DepositStatus.NOT_PAID,
    val holdExpiresAt: Long? = null,

    val cancelledBy: String? = null,
    val cancelReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    // Booking reference shown to the user, e.g. TP-0007
    val reference: String
        get() = "TP-" + id.toString().padStart(4, '0')
}
