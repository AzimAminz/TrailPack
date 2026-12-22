package com.trailpack.app.ui.places

import android.os.Bundle
import com.trailpack.app.data.model.PickupLocation

// Packs a place into an Intent's extras and back (used when sign-up picks its first place)
object PlaceExtras {

    fun put(place: PickupLocation): Bundle = Bundle().apply {
        putString("name", place.name)
        putString("area", place.area)
        putString("address", place.address)
        putDouble("lat", place.latitude)
        putDouble("lng", place.longitude)
        putString("instructions", place.instructions)
        putBoolean("exact", place.showExact)
    }

    fun get(extras: Bundle?, sellerId: Int): PickupLocation? {
        if (extras == null || !extras.containsKey("lat")) return null
        return PickupLocation(
            sellerId = sellerId,
            name = extras.getString("name").orEmpty(),
            area = extras.getString("area").orEmpty(),
            address = extras.getString("address").orEmpty(),
            latitude = extras.getDouble("lat"),
            longitude = extras.getDouble("lng"),
            instructions = extras.getString("instructions").orEmpty(),
            showExact = extras.getBoolean("exact")
        )
    }
}
