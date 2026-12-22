package com.trailpack.app.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// One row = one registered user. Email must be unique.
@Entity(tableName = "users", indices = [Index(value = ["email"], unique = true)])
data class User(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val fullName: String,
    val email: String,
    val phone: String,
    val passwordHash: String,
    val passwordSalt: String,
    val createdAt: Long = System.currentTimeMillis()
)
