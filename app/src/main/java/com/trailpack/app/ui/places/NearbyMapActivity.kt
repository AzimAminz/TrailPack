package com.trailpack.app.ui.places

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.trailpack.app.BuildConfig
import com.trailpack.app.R
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.GearCategory
import com.trailpack.app.data.repository.GearRepository
import com.trailpack.app.prefs.SessionManager
import com.trailpack.app.ui.detail.GearDetailActivity
import com.trailpack.app.util.Format
import com.trailpack.app.util.Geo
import com.trailpack.app.util.LocationFinder
import com.trailpack.app.util.applySystemBarsPadding
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

// Every listed item on a map, one pin per pickup spot.
// Private spots are drawn as a shaded circle around a rounded point, never the real address.
class NearbyMapActivity : AppCompatActivity() {

    private lateinit var map: MapView
    private var gear: List<Gear> = emptyList()
    private var me: GeoPoint? = null

    private val askLocation = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) findMe() else toast("Location is off. You can still move the map by hand.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = BuildConfig.APPLICATION_ID

        enableEdgeToEdge()
        setContentView(R.layout.activity_nearby_map)
        findViewById<View>(R.id.nearbyRoot).applySystemBarsPadding()
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        map = findViewById(R.id.map)
        map.setTileSource(TileSourceFactory.MAPNIK)
        map.setMultiTouchControls(true)
        map.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        map.controller.setZoom(11.0)
        val last = SessionManager(this).getLastLocation()
        me = last?.let { GeoPoint(it.first, it.second) }
        map.controller.setCenter(me ?: GeoPoint(3.06, 101.62))

        GearRepository(AppDatabase.getDatabase(this)).getGear(GearCategory.ALL, "").observe(this) { list ->
            gear = list
            drawPins()
        }
        findViewById<View>(R.id.fabGps).setOnClickListener {
            if (LocationFinder.hasPermission(this)) findMe() else askLocation.launch(LocationFinder.PERMISSIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        map.onResume()
    }

    override fun onPause() {
        super.onPause()
        map.onPause()
    }

    private fun findMe() {
        LocationFinder.findOnce(this, onFound = { location ->
            SessionManager(this).setLastLocation(location.latitude, location.longitude)
            me = GeoPoint(location.latitude, location.longitude)
            map.controller.setZoom(13.0)
            map.controller.animateTo(me)
            drawPins()
        }, onError = { toast(it) })
    }

    private fun drawPins() {
        map.overlays.clear()
        val accent = ContextCompat.getColor(this, R.color.accent)

        // Group the gear by the spot the public may see
        for ((point, items) in gear.groupBy { Geo.publicPoint(it) }) {
            val spot = GeoPoint(point.first, point.second)
            val exact = items.first().pickupExact
            if (!exact) {
                val circle = Polygon(map)
                circle.points = Polygon.pointsAsCircle(spot, 1000.0)
                circle.fillPaint.color = Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent))
                circle.outlinePaint.color = Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent))
                circle.outlinePaint.strokeWidth = 3f
                circle.setOnClickListener { _, _, _ -> showSpot(items); true }
                map.overlays.add(circle)
            }
            val marker = Marker(map)
            marker.position = spot
            marker.icon = ContextCompat.getDrawable(this, R.drawable.ic_location_on)?.mutate()?.apply { setTint(accent) }
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            marker.setOnMarkerClickListener { _, _ -> showSpot(items); true }
            map.overlays.add(marker)
        }

        // The user, as a small dark dot
        me?.let { point ->
            val dot = Marker(map)
            dot.position = point
            dot.icon = ContextCompat.getDrawable(this, R.drawable.ic_my_location)?.mutate()?.apply {
                setTint(ContextCompat.getColor(this@NearbyMapActivity, R.color.ink))
            }
            dot.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            dot.setInfoWindow(null)
            map.overlays.add(dot)
        }
        map.invalidate()
    }

    // What can be rented at this spot. Tap one to open it.
    private fun showSpot(items: List<Gear>) {
        val first = items.first()
        val distance = me?.let { " · " + Geo.distanceLabel(first, it.latitude, it.longitude) } ?: ""
        MaterialAlertDialogBuilder(this)
            .setTitle(first.pickupArea + distance)
            .setItems(items.map { "${it.name}  ·  ${Format.money(it.pricePerNight)}/night" }.toTypedArray()) { _, which ->
                startActivity(Intent(this, GearDetailActivity::class.java).putExtra(GearDetailActivity.EXTRA_GEAR_ID, items[which].id))
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun toast(message: String) {
        Snackbar.make(map, message, Snackbar.LENGTH_LONG).show()
    }
}
