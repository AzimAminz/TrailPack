package com.trailpack.app.util

import com.trailpack.app.data.model.Gear
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Small map maths. Nothing here talks to the internet.
object Geo {

    // Straight-line distance on the earth (haversine formula), in km
    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    // Where the public may see the pickup spot. Private spots are rounded to 2 decimals (about 1 km),
    // so the seller's home can't be found from the app before a booking is confirmed.
    fun publicPoint(gear: Gear): Pair<Double, Double> =
        if (gear.pickupExact) Pair(gear.pickupLat, gear.pickupLng)
        else Pair(round2(gear.pickupLat), round2(gear.pickupLng))

    private fun round2(value: Double): Double = (value * 100).roundToInt() / 100.0

    // Distance from the user to the public spot. Rough spots say "about".
    fun distanceLabel(gear: Gear, userLat: Double, userLng: Double): String {
        val (lat, lng) = publicPoint(gear)
        val km = distanceKm(userLat, userLng, lat, lng)
        return when {
            !gear.pickupExact && km < 2 -> "under 2 km"
            !gear.pickupExact -> "about ${km.roundToInt()} km"
            km < 1 -> "${(km * 1000).roundToInt()} m"
            km < 10 -> String.format(java.util.Locale.UK, "%.1f km", km)
            else -> "${km.roundToInt()} km"
        }
    }
}
