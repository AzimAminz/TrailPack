package com.trailpack.app.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.trailpack.app.R
import com.trailpack.app.ui.bookings.TripsFragment
import com.trailpack.app.ui.home.HomeFragment
import com.trailpack.app.ui.profile.ProfileFragment
import com.trailpack.app.ui.selling.SellingFragment

// Holds the four main tabs: Gear, My trips, Selling and Profile
class MainActivity : AppCompatActivity() {

    private lateinit var bottomNav: BottomNavigationView

    // Ask for notification permission (Android 13+), used by the return reminder
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        bottomNav = findViewById(R.id.bottomNav)
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> showFragment(HomeFragment())
                R.id.nav_trips -> showFragment(TripsFragment())
                R.id.nav_selling -> showFragment(SellingFragment())
                R.id.nav_profile -> showFragment(ProfileFragment())
            }
            true
        }

        // First open: show the tab asked for (or Gear by default)
        if (savedInstanceState == null) {
            val openTrips = intent.getBooleanExtra(EXTRA_OPEN_TRIPS, false)
            bottomNav.selectedItemId = if (openTrips) R.id.nav_trips else R.id.nav_home
        }

        askNotificationPermission()
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    // Used by fragments, e.g. the "Browse gear" button on an empty trips list
    fun goToTab(itemId: Int) {
        bottomNav.selectedItemId = itemId
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val EXTRA_OPEN_TRIPS = "open_trips"
    }
}
