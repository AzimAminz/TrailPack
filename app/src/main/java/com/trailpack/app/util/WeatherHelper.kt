package com.trailpack.app.util

import com.trailpack.app.R

// Open-Meteo sends a number (WMO weather code). We turn it into words and an icon.
object WeatherHelper {

    fun describe(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67 -> "Rain"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Cloudy"
    }

    fun iconFor(code: Int): Int = when (code) {
        0 -> R.drawable.ic_sunny
        1, 2 -> R.drawable.ic_partly_cloudy_day
        45, 48 -> R.drawable.ic_foggy
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.drawable.ic_rainy
        95, 96, 99 -> R.drawable.ic_thunderstorm
        else -> R.drawable.ic_cloud
    }

    // A short packing tip based on the next few days
    fun campTip(rainChance: Int, maxTemp: Int): String = when {
        rainChance >= 70 -> "Pick a tent with a full rain fly and pack a dry bag."
        rainChance >= 40 -> "Pitch on high ground, away from the river."
        maxTemp >= 32 -> "Hot days ahead. A cooler box and a hammock in the shade will help."
        maxTemp <= 20 -> "Cold nights up here. Bring a proper sleeping bag, not just a sarong."
        else -> "Good camping weather. Pack light and enjoy it."
    }
}
