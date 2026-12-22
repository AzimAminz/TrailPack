package com.trailpack.app.data.model

import androidx.room.Embedded

// Not a table. A booking plus the renter's name and phone, for the seller's Orders list.
data class SellerOrder(
    @Embedded val rental: Rental,
    val renterName: String,
    val renterPhone: String
)
