package com.trailpack.app.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

// OpenStreetMap's Nominatim: turns an address into a map point and back.
// Free, but the usage policy asks for at most 1 request a second and an app name in the User-Agent.
interface GeocoderApi {

    // "Seksyen 9 Bangi" -> a few matching places
    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("limit") limit: Int = 5,
        @Query("countrycodes") country: String = "my",
        @Query("addressdetails") details: Int = 1
    ): List<GeoPlace>

    // A pin on the map -> its address
    @GET("reverse")
    suspend fun reverse(
        @Query("lat") lat: Double,
        @Query("lon") lng: Double,
        @Query("format") format: String = "jsonv2",
        @Query("zoom") zoom: Int = 18,
        @Query("addressdetails") details: Int = 1
    ): GeoPlace
}

data class GeoPlace(
    @SerializedName("display_name") val displayName: String?,
    @SerializedName("lat") val lat: String?,
    @SerializedName("lon") val lng: String?,
    @SerializedName("address") val address: GeoAddress?
)

data class GeoAddress(
    @SerializedName("suburb") val suburb: String?,
    @SerializedName("town") val town: String?,
    @SerializedName("city") val city: String?,
    @SerializedName("village") val village: String?,
    @SerializedName("state") val state: String?
) {
    // "Bangi, Selangor": short enough for a card
    fun shortArea(): String {
        val place = (town ?: city ?: suburb ?: village)
            // "Majlis Perbandaran Kajang" is the council's name; people just say "Kajang"
            ?.removePrefix("Majlis Bandaraya ")?.removePrefix("Majlis Perbandaran ")?.removePrefix("Majlis Daerah ")
        return listOfNotNull(place, state).joinToString(", ")
    }
}
