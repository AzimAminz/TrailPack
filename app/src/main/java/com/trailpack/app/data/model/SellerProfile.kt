package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// A user becomes a seller by filling this in. Same account, no second login.
@Entity(
    tableName = "seller_profiles",
    foreignKeys = [ForeignKey(entity = User::class, parentColumns = ["id"], childColumns = ["userId"])]
)
data class SellerProfile(
    @PrimaryKey val userId: Int,
    val displayName: String,
    val about: String,
    // Where renters send money (the seller collects payment directly)
    val bankName: String,
    val accountName: String,
    val accountNumber: String,
    val termsAcceptedAt: Long,
    val createdAt: Long = System.currentTimeMillis()
)
