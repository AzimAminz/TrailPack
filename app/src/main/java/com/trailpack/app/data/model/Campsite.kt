package com.trailpack.app.data.model

// A campsite the user can pick. Latitude and longitude are used for the weather API.
data class Campsite(
    val name: String,
    val state: String,
    val latitude: Double,
    val longitude: Double
) {
    val fullName: String
        get() = "$name, $state"
}
