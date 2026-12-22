package com.trailpack.app.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

// Open-Meteo forecast endpoint.
// Full example: https://api.open-meteo.com/v1/forecast?latitude=3.33&longitude=101.86&current=...
interface WeatherApi {

    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code",
        @Query("daily") daily: String = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max",
        @Query("timezone") timezone: String,
        @Query("forecast_days") forecastDays: Int = 7
    ): WeatherResponse
}
