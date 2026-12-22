package com.trailpack.app.data.remote

import com.trailpack.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

// All the network setup lives here.
// The base URL comes from build.gradle.kts (BuildConfig), so it is easy to change later.
object ApiConfig {

    private const val TIMEOUT_SECONDS = 15L

    // Nominatim wants to know which app is calling. A plain app name, nothing about the user.
    const val USER_AGENT = "TrailPack-Android/1.0"

    private fun createClient(): OkHttpClient {
        // Print requests in Logcat only for debug builds
        val logging = HttpLoggingInterceptor()
        logging.level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }

        return OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
            }
            .addInterceptor(logging)
            .build()
    }

    // "by lazy" means Retrofit is only built the first time we need it
    val weatherApi: WeatherApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.WEATHER_BASE_URL)
            .client(createClient())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WeatherApi::class.java)
    }

    val geocoderApi: GeocoderApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.GEOCODER_BASE_URL)
            .client(createClient())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GeocoderApi::class.java)
    }
}
