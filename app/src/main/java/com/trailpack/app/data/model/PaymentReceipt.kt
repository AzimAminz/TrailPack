package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// A receipt the renter uploaded. Uploading it does NOT mean the booking is paid:
// only the seller can mark it VERIFIED after checking the money arrived.
@Entity(
    tableName = "payment_receipts",
    foreignKeys = [ForeignKey(entity = Rental::class, parentColumns = ["id"], childColumns = ["bookingId"])],
    indices = [
        Index("bookingId"),
        Index(value = ["fileHash"], unique = true) // the same receipt file can't be used twice
    ]
)
data class PaymentReceipt(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val bookingId: Int,
    val filePath: String,
    val fileHash: String,
    val reference: String,
    val amount: Double,
    val status: String, // SUBMITTED, VERIFIED or REJECTED
    val submittedAt: Long = System.currentTimeMillis(),
    val reviewedAt: Long? = null,
    val reviewedBy: Int? = null,
    val rejectReason: String? = null
)
