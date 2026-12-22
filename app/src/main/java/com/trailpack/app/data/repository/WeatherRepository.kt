package com.trailpack.app.data.repository

import com.trailpack.app.BuildConfig
import com.trailpack.app.data.model.Campsite
import com.trailpack.app.data.remote.ApiConfig
import com.trailpack.app.data.remote.WeatherApi

// Clean data for the screens, so they don't deal with raw JSON lists
data class WeatherInfo(
    val campsite: Campsite,
    val temperature: Int,
    val humidity: Int,
    val windSpeed: Int,
    val weatherCode: Int,
    val days: List<DayForecast>
)

data class DayForecast(
    val date: String,          // "2026-12-26"
    val weatherCode: Int,
    val maxTemp: Int,
    val minTemp: Int,
    val rainChance: Int
)

class WeatherRepository(private val api: WeatherApi = ApiConfig.weatherApi) {

    // Must be called from a coroutine. Throws an exception if there is no internet.
    suspend fun getWeather(campsite: Campsite): WeatherInfo {
        val response = api.getForecast(
            latitude = campsite.latitude,
            longitude = campsite.longitude,
            timezone = BuildConfig.WEATHER_TIMEZONE
        )

        val current = response.current ?: throw IllegalStateException("No current weather")
        val daily = response.daily ?: throw IllegalStateException("No daily forecast")

        // Step 1: turn the separate lists into one list of days
        val days = mutableListOf<DayForecast>()
        for (i in daily.dates.indices) {
            days.add(
                DayForecast(
                    date = daily.dates[i],
                    weatherCode = daily.weatherCodes[i],
                    maxTemp = Math.round(daily.maxTemps[i]).toInt(),
                    minTemp = Math.round(daily.minTemps[i]).toInt(),
                    rainChance = daily.rainChances.getOrNull(i) ?: 0
                )
            )
        }

        // Step 2: build the final object for the UI
        return WeatherInfo(
            campsite = campsite,
            temperature = Math.round(current.temperature).toInt(),
            humidity = current.humidity,
            windSpeed = Math.round(current.windSpeed).toInt(),
            weatherCode = current.weatherCode,
            days = days
        )
    }
}
