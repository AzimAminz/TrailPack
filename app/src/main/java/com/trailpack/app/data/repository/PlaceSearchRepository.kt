package com.trailpack.app.data.repository

import com.trailpack.app.data.remote.ApiConfig
import com.trailpack.app.data.remote.GeoPlace

// A place found by search or by dropping a pin
data class FoundPlace(val label: String, val area: String, val lat: Double, val lng: Double)

class PlaceSearchRepository {

    private val api = ApiConfig.geocoderApi

    suspend fun search(text: String): List<FoundPlace> =
        api.search(text).mapNotNull { toFound(it) }

    suspend fun addressAt(lat: Double, lng: Double): FoundPlace? = toFound(api.reverse(lat, lng))

    private fun toFound(place: GeoPlace): FoundPlace? {
        val lat = place.lat?.toDoubleOrNull() ?: return null
        val lng = place.lng?.toDoubleOrNull() ?: return null
        val label = place.displayName ?: return null
        val area = place.address?.shortArea().orEmpty().ifBlank { label.split(",").take(2).joinToString(",").trim() }
        return FoundPlace(label, area, lat, lng)
    }
}
