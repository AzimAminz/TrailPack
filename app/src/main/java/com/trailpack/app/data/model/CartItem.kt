package com.trailpack.app.data.model

import androidx.room.Entity

// Gear that a user has put in their bag. One row per user + gear.
@Entity(tableName = "cart_items", primaryKeys = ["userId", "gearId"])
data class CartItem(
    val userId: Int,
    val gearId: Int,
    val quantity: Int
)
