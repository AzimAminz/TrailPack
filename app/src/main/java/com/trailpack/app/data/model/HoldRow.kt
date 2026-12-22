package com.trailpack.app.data.model

// Not a table. One booking line that might be using units of a listing.
data class HoldRow(
    val bookingId: Int,
    val pickupDate: Long,
    val returnDate: Long,
    val status: String,
    val holdExpiresAt: Long?,
    val quantity: Int
)
