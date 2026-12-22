package com.trailpack.app.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

// Small settings that don't need a database are kept in SharedPreferences.
class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // ----- Login session -----

    fun saveLogin(userId: Int, userName: String) {
        prefs.edit {
            putBoolean(KEY_LOGGED_IN, true)
            putInt(KEY_USER_ID, userId)
            putString(KEY_USER_NAME, userName)
        }
    }

    fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_LOGGED_IN, false)

    fun getUserId(): Int = prefs.getInt(KEY_USER_ID, -1)

    fun getUserName(): String = prefs.getString(KEY_USER_NAME, "") ?: ""

    fun updateUserName(name: String) {
        prefs.edit { putString(KEY_USER_NAME, name) }
    }

    fun logout() {
        // Keep "remember email" and settings, only clear the session
        prefs.edit {
            remove(KEY_LOGGED_IN)
            remove(KEY_USER_ID)
            remove(KEY_USER_NAME)
        }
    }

    // ----- Remember my email (login screen) -----

    fun saveRememberedEmail(email: String?) {
        prefs.edit {
            if (email == null) remove(KEY_REMEMBERED_EMAIL) else putString(KEY_REMEMBERED_EMAIL, email)
        }
    }

    fun getRememberedEmail(): String? = prefs.getString(KEY_REMEMBERED_EMAIL, null)

    // ----- App settings -----

    fun setRemindersOn(isOn: Boolean) {
        prefs.edit { putBoolean(KEY_REMINDERS_ON, isOn) }
    }

    fun isRemindersOn(): Boolean = prefs.getBoolean(KEY_REMINDERS_ON, true)

    fun setFavouriteCampsite(name: String) {
        prefs.edit { putString(KEY_CAMPSITE, name) }
    }

    fun getFavouriteCampsite(): String? = prefs.getString(KEY_CAMPSITE, null)

    // ----- Selling -----

    // Last place the user shared for "near me". Saved as text so the exact number survives.
    fun setLastLocation(lat: Double, lng: Double) {
        prefs.edit {
            putString(KEY_LAST_LAT, lat.toString())
            putString(KEY_LAST_LNG, lng.toString())
        }
    }

    fun getLastLocation(): Pair<Double, Double>? {
        val lat = prefs.getString(KEY_LAST_LAT, null)?.toDoubleOrNull() ?: return null
        val lng = prefs.getString(KEY_LAST_LNG, null)?.toDoubleOrNull() ?: return null
        return Pair(lat, lng)
    }

    companion object {
        private const val PREF_NAME = "trailpack_prefs"
        private const val KEY_LOGGED_IN = "is_logged_in"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_REMEMBERED_EMAIL = "remembered_email"
        private const val KEY_REMINDERS_ON = "reminders_on"
        private const val KEY_CAMPSITE = "favourite_campsite"
        private const val KEY_LAST_LAT = "last_lat"
        private const val KEY_LAST_LNG = "last_lng"
    }
}
