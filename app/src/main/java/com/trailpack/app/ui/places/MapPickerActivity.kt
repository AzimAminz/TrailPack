package com.trailpack.app.ui.places

import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.BundleCompat
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.trailpack.app.BuildConfig
import com.trailpack.app.R
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.data.repository.FoundPlace
import com.trailpack.app.prefs.SessionManager
import com.trailpack.app.util.LocationFinder
import com.trailpack.app.util.applySystemBarsPadding
import org.osmdroid.config.Configuration
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import kotlin.math.roundToInt

// Where does the renter collect the gear? The seller moves the map under a fixed pin,
// searches an address, or uses GPS (and then confirms the spot).
// Two uses:
//  - normal: saves the place for the seller (new or EXTRA_PLACE_ID to edit)
//  - EXTRA_RETURN_ONLY: during seller sign-up, hands the place back without saving
class MapPickerActivity : AppCompatActivity() {

    private val viewModel: MapPickerViewModel by viewModels()
    private lateinit var map: MapView
    private var area = ""
    private var returnOnly = false

    // Where the pin was when the address was filled in, and who filled it in.
    // Without this the pin can move to another town while the old address stays.
    private var addressPin: GeoPoint? = null
    private var addressFromMap = false
    private var fillingAddress = false
    private var foundAtPin: FoundPlace? = null

    private val askLocation = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) findMe() else toast("Location is off for TrailPack. Search or move the map instead.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // osmdroid needs to know who is asking for map tiles (the app id, nothing about the user)
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = BuildConfig.APPLICATION_ID

        enableEdgeToEdge()
        setContentView(R.layout.activity_map_picker)
        findViewById<View>(R.id.pickerRoot).applySystemBarsPadding()
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        returnOnly = intent.getBooleanExtra(EXTRA_RETURN_ONLY, false)
        if (returnOnly) findViewById<MaterialButton>(R.id.btnSavePlace).setText(R.string.use_this_place)

        // Step 1: the map, centred on the last known spot or Kuala Lumpur
        map = findViewById(R.id.map)
        map.setTileSource(TileSourceFactory.MAPNIK)
        map.setMultiTouchControls(true)
        map.zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
        val start = SessionManager(this).getLastLocation()?.let { GeoPoint(it.first, it.second) } ?: GeoPoint(3.1390, 101.6869)
        map.controller.setZoom(16.0)
        map.controller.setCenter(start)

        // Step 2: after the map stops moving for a moment, look up the address under the pin
        map.addMapListener(DelayedMapListener(object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean { lookUpCentre(); return false }
            override fun onZoom(event: ZoomEvent?): Boolean = false
        }, 900))
        viewModel.found.observe(this) { found -> showFound(found) }

        // Step 3: search box
        val etSearch = findViewById<TextInputEditText>(R.id.etSearch)
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { viewModel.search(etSearch.text.toString().trim()); true } else false
        }
        findViewById<TextInputLayout>(R.id.tilSearch).setEndIconOnClickListener {
            viewModel.search(etSearch.text.toString().trim())
        }
        viewModel.results.observe(this) { list -> if (list != null) showResults(list) }

        // Step 4: GPS button
        findViewById<View>(R.id.fabGps).setOnClickListener { askForLocation() }

        // The seller typed in the address box: from now on it is theirs, not the map's
        text(R.id.etAddress).doAfterTextChanged {
            if (fillingAddress) return@doAfterTextChanged
            addressFromMap = false
            addressPin = pin()
        }

        // Step 5: editing an existing place?
        val placeId = intent.getIntExtra(EXTRA_PLACE_ID, 0)
        viewModel.load(placeId)
        viewModel.place.observe(this) { place ->
            if (place == null || savedInstanceState != null) return@observe
            text(R.id.etPlaceName).setText(place.name)
            setAddress(place.address, GeoPoint(place.latitude, place.longitude), fromMap = false)
            text(R.id.etInstructions).setText(place.instructions)
            findViewById<MaterialSwitch>(R.id.switchExact).isChecked = place.showExact
            area = place.area
            map.controller.setCenter(GeoPoint(place.latitude, place.longitude))
        }

        findViewById<MaterialButton>(R.id.btnSavePlace).setOnClickListener { checkAndSave() }

        viewModel.message.observe(this) { message ->
            if (message == null) return@observe
            toast(message)
            viewModel.messageShown()
        }
        viewModel.saved.observe(this) { done -> if (done) finish() }
    }

    override fun onResume() {
        super.onResume()
        map.onResume()
    }

    override fun onPause() {
        super.onPause()
        map.onPause()
    }

    // Rotating the phone builds the screen again, so remember the pin and where the address came from
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable("pin", pin())
        outState.putParcelable("addressPin", addressPin)
        outState.putBoolean("addressFromMap", addressFromMap)
        outState.putString("area", area)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        BundleCompat.getParcelable(savedInstanceState, "pin", GeoPoint::class.java)?.let { map.controller.setCenter(it) }
        addressPin = BundleCompat.getParcelable(savedInstanceState, "addressPin", GeoPoint::class.java)
        addressFromMap = savedInstanceState.getBoolean("addressFromMap")
        area = savedInstanceState.getString("area").orEmpty()
    }

    private fun text(id: Int): TextInputEditText = findViewById(id)

    private fun pin() = GeoPoint(map.mapCenter.latitude, map.mapCenter.longitude)

    // Has the pin left the spot this address was filled in for?
    private fun pinMovedAway(): Boolean {
        val from = addressPin ?: return false
        return from.distanceToAsDouble(pin()) > SAME_PLACE_METRES
    }

    private fun setAddress(address: String, at: GeoPoint, fromMap: Boolean) {
        fillingAddress = true
        text(R.id.etAddress).setText(address)
        fillingAddress = false
        addressPin = at
        addressFromMap = fromMap
    }

    private fun lookUpCentre() {
        val centre = map.mapCenter
        foundAtPin = null
        findViewById<TextView>(R.id.tvFound).text = getString(R.string.move_the_map)
        viewModel.lookUp(centre.latitude, centre.longitude)
    }

    // Fill in the address, but never overwrite what the seller already typed.
    // An address the map filled in earlier is replaced (or cleared) once the pin has moved away.
    private fun showFound(found: FoundPlace?) {
        foundAtPin = found
        val tvFound = findViewById<TextView>(R.id.tvFound)
        val outdated = addressFromMap && pinMovedAway()
        if (found == null) {
            tvFound.text = "Couldn't find the address here. Type it in below."
            if (pinMovedAway()) area = ""
            if (outdated) setAddress("", pin(), fromMap = true)
            return
        }
        tvFound.text = found.label
        area = found.area
        if (outdated || text(R.id.etAddress).text.isNullOrBlank()) setAddress(found.label, pin(), fromMap = true)
    }

    private fun showResults(list: List<FoundPlace>) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Pick the right one")
            .setItems(list.map { it.label }.toTypedArray()) { _, which ->
                val chosen = list[which]
                map.controller.animateTo(GeoPoint(chosen.lat, chosen.lng))
                area = chosen.area
                setAddress(chosen.label, GeoPoint(chosen.lat, chosen.lng), fromMap = true)
            }
            .setNegativeButton(R.string.close, null)
            .show()
        viewModel.resultsShown()
    }

    private fun askForLocation() {
        if (LocationFinder.hasPermission(this)) findMe() else askLocation.launch(LocationFinder.PERMISSIONS)
    }

    // One location fix. GPS can be tens of metres off, so the seller confirms before the pin moves.
    private fun findMe() {
        toast("Finding you…")
        LocationFinder.findOnce(this, onFound = { confirmFix(it) }, onError = { toast(it) })
    }

    private fun confirmFix(location: Location) {
        val metres = location.accuracy.roundToInt()
        MaterialAlertDialogBuilder(this)
            .setTitle("Move the pin here?")
            .setMessage("Your phone puts you within about $metres m. Check the pin after it moves and drag the map if it's off.")
            .setNegativeButton(R.string.keep_it, null)
            .setPositiveButton("Move pin") { _, _ ->
                SessionManager(this).setLastLocation(location.latitude, location.longitude)
                map.controller.animateTo(GeoPoint(location.latitude, location.longitude))
            }
            .show()
    }

    // The address and the pin are saved together, so ask when they may not be the same spot
    private fun checkAndSave() {
        if (text(R.id.etAddress).text.isNullOrBlank() || !pinMovedAway()) {
            save()
            return
        }
        val found = foundAtPin
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Is the address still right?")
            .setMessage(
                "You moved the pin after this address was filled in:\n\n${text(R.id.etAddress).text}" +
                    if (found != null) "\n\nThe pin is now at:\n\n${found.label}" else ""
            )
            .setNegativeButton("Keep my address") { _, _ -> save() }
        if (found != null) {
            dialog.setPositiveButton("Use the pin's address") { _, _ ->
                setAddress(found.label, pin(), fromMap = true)
                save()
            }
        } else {
            dialog.setPositiveButton("Change it", null)
        }
        dialog.show()
    }

    private fun save() {
        val name = text(R.id.etPlaceName).text.toString().trim()
        val address = text(R.id.etAddress).text.toString().trim()
        findViewById<TextInputLayout>(R.id.tilPlaceName).error = if (name.length < 2) "Give the place a short name" else null
        findViewById<TextInputLayout>(R.id.tilAddress).error = if (address.length < 8) "Add the full address" else null
        if (name.length < 2 || address.length < 8) return

        val centre = map.mapCenter
        val place = PickupLocation(
            sellerId = SessionManager(this).getUserId(),
            name = name,
            area = area.ifBlank { name },
            address = address,
            latitude = centre.latitude,
            longitude = centre.longitude,
            instructions = text(R.id.etInstructions).text.toString().trim(),
            showExact = findViewById<MaterialSwitch>(R.id.switchExact).isChecked
        )
        if (returnOnly) {
            setResult(RESULT_OK, Intent().putExtras(PlaceExtras.put(place)))
            finish()
        } else {
            viewModel.save(place)
        }
    }

    private fun toast(message: String) {
        Snackbar.make(findViewById(R.id.btnSavePlace), message, Snackbar.LENGTH_LONG).show()
    }

    companion object {
        const val EXTRA_PLACE_ID = "place_id"
        const val EXTRA_RETURN_ONLY = "return_only"

        // Small nudges of the pin (the gate instead of the house) keep the same address
        private const val SAME_PLACE_METRES = 100.0
    }
}
