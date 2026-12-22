package com.trailpack.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import androidx.core.util.Consumer

// One location fix from the phone, no Google Play services needed.
// Screens ask for the permission themselves first (see hasPermission and PERMISSIONS).
object LocationFinder {

    val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasPermission(context: Context): Boolean = PERMISSIONS.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun findOnce(context: Context, onFound: (Location) -> Unit, onError: (String) -> Unit) {
        if (!hasPermission(context)) {
            onError("Location is off for TrailPack. Search or move the map instead.")
            return
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (!LocationManagerCompat.isLocationEnabled(manager)) {
            onError("Turn on Location in your phone settings first")
            return
        }
        val provider = if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER
        else LocationManager.NETWORK_PROVIDER
        val callback = Consumer<Location?> { location ->
            if (location == null) onError("Couldn't get a fix. Try near a window, or move the map by hand.") else onFound(location)
        }
        LocationManagerCompat.getCurrentLocation(manager, provider, null as CancellationSignal?, ContextCompat.getMainExecutor(context), callback)
    }
}
