package com.trailpack.app.ui.selling

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.trailpack.app.R
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.GearCategory
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.ui.places.MapPickerActivity
import com.trailpack.app.util.Format
import com.trailpack.app.util.GearImages
import com.trailpack.app.util.ListingValidator
import com.trailpack.app.util.applySystemBarsPadding

// One screen for both "List an item" and "Edit listing"
class EditListingActivity : AppCompatActivity() {

    private val viewModel: EditListingViewModel by viewModels()

    private lateinit var chipCategory: ChipGroup
    private val categoryChips = mutableMapOf<String, Chip>()

    // Pickup places for the dropdown, and the one chosen
    private var places: List<PickupLocation> = emptyList()
    private var chosenPlaceId = 0

    // Opens the system photo picker. No storage permission is needed for this.
    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.usePhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit_listing)
        findViewById<View>(R.id.listingRoot).applySystemBarsPadding(bottom = false)
        findViewById<View>(R.id.bottomBar).applySystemBarsPadding(top = false)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        // Step 1: category chips (every category except "All")
        chipCategory = findViewById(R.id.chipCategory)
        for (category in GearCategory.list.filter { it != GearCategory.ALL }) {
            val chip = Chip(this)
            chip.text = category
            chip.isCheckable = true
            chip.id = View.generateViewId()
            chipCategory.addView(chip)
            categoryChips[category] = chip
        }

        // Step 2: photo
        findViewById<View>(R.id.cardPhoto).setOnClickListener {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        viewModel.photoPath.observe(this) { path -> showPhoto(path) }

        // Step 3: new listing or edit?
        val gearId = intent.getIntExtra(EXTRA_GEAR_ID, -1)
        if (gearId == -1) {
            categoryChips[GearCategory.TENTS]?.isChecked = true
        } else {
            toolbar.setTitle(R.string.edit_listing)
            findViewById<MaterialButton>(R.id.btnSave).setText(R.string.save)
            findViewById<View>(R.id.rowListed).visibility = View.VISIBLE
            findViewById<View>(R.id.btnDelete).visibility = View.VISIBLE
            findViewById<View>(R.id.tilOutOfService).visibility = View.VISIBLE
            viewModel.load(gearId)
        }

        // Step 4: pickup place dropdown. A new seller's first place is picked by default.
        if (savedInstanceState != null) chosenPlaceId = savedInstanceState.getInt(KEY_PLACE)
        val actPlace = findViewById<MaterialAutoCompleteTextView>(R.id.actPlace)
        viewModel.places.observe(this) { list ->
            places = list.filter { !it.isArchived }
            actPlace.setSimpleItems(places.map { "${it.name}, ${it.area}" }.toTypedArray())
            if (chosenPlaceId == 0 && gearId == -1) chosenPlaceId = places.firstOrNull()?.id ?: 0
            showChosenPlace()
        }
        actPlace.setOnItemClickListener { _, _, position, _ ->
            chosenPlaceId = places[position].id
            findViewById<TextInputLayout>(R.id.tilPlace).error = null
        }
        findViewById<View>(R.id.btnAddPlace).setOnClickListener {
            startActivity(Intent(this, MapPickerActivity::class.java))
        }

        // Fill the form once when the listing arrives (not again after rotation)
        viewModel.gear.observe(this) { gear ->
            if (gear != null && savedInstanceState == null) fillForm(gear)
        }

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener { save() }
        findViewById<MaterialButton>(R.id.btnDelete).setOnClickListener { confirmDelete() }

        viewModel.message.observe(this) { message ->
            if (message == null) return@observe
            Snackbar.make(findViewById(R.id.btnSave), message, Snackbar.LENGTH_LONG)
                .setAnchorView(R.id.bottomBar)
                .show()
            viewModel.messageShown()
        }
        viewModel.finished.observe(this) { done -> if (done) finish() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PLACE, chosenPlaceId)
    }

    private fun showChosenPlace() {
        val place = places.firstOrNull { it.id == chosenPlaceId } ?: return
        findViewById<MaterialAutoCompleteTextView>(R.id.actPlace).setText("${place.name}, ${place.area}", false)
    }

    private fun text(id: Int): TextInputEditText = findViewById(id)

    private fun value(id: Int): String = text(id).text.toString().trim()

    private fun showPhoto(path: String?) {
        val ivPhoto = findViewById<ImageView>(R.id.ivPhoto)
        val hasPhoto = path != null
        ivPhoto.visibility = if (hasPhoto) View.VISIBLE else View.GONE
        findViewById<View>(R.id.photoPlaceholder).visibility = if (hasPhoto) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvPhotoHint).visibility = if (hasPhoto) View.VISIBLE else View.GONE
        if (path != null) GearImages.load(ivPhoto, path, maxSize = 1080)
    }

    private fun fillForm(gear: Gear) {
        text(R.id.etName).setText(gear.name)
        categoryChips[gear.category]?.isChecked = true
        text(R.id.etPrice).setText(Format.plain(gear.pricePerNight))
        text(R.id.etDeposit).setText(Format.plain(gear.deposit))
        text(R.id.etStock).setText(gear.stock.toString())
        text(R.id.etWeight).setText(gear.weight)
        text(R.id.etCapacity).setText(gear.capacity)
        text(R.id.etOutOfService).setText(gear.unavailableUnits.toString())
        chosenPlaceId = gear.locationId
        showChosenPlace()
        text(R.id.etDescription).setText(gear.description)
        findViewById<MaterialSwitch>(R.id.switchListed).isChecked = gear.isListed
    }

    private fun save() {
        // Step 1: check every field and show the errors under them
        val name = value(R.id.etName)
        val price = value(R.id.etPrice)
        val deposit = value(R.id.etDeposit)
        val stock = value(R.id.etStock)
        val outOfService = value(R.id.etOutOfService).toIntOrNull() ?: 0
        val description = value(R.id.etDescription)

        val errors = mapOf(
            R.id.tilName to ListingValidator.checkName(name),
            R.id.tilPrice to ListingValidator.checkPrice(price),
            R.id.tilDeposit to ListingValidator.checkDeposit(deposit),
            R.id.tilStock to ListingValidator.checkStock(stock),
            R.id.tilOutOfService to ListingValidator.checkOutOfService(outOfService, stock.toIntOrNull() ?: 0),
            R.id.tilPlace to if (places.none { it.id == chosenPlaceId }) "Pick where renters collect it" else null,
            R.id.tilDescription to ListingValidator.checkDescription(description)
        )
        for ((tilId, error) in errors) {
            findViewById<TextInputLayout>(tilId).error = error
        }
        if (errors.values.any { it != null }) return

        // Step 2: hand everything to the ViewModel
        val category = categoryChips.entries.firstOrNull { it.value.isChecked }?.key ?: GearCategory.TENTS
        val form = ListingForm(
            name = name,
            category = category,
            price = price.toDouble(),
            deposit = deposit.toDouble(),
            stock = stock.toInt(),
            outOfService = outOfService,
            capacity = value(R.id.etCapacity).ifEmpty { "One size" },
            weight = value(R.id.etWeight).ifEmpty { "-" },
            locationId = chosenPlaceId,
            description = description,
            isListed = findViewById<MaterialSwitch>(R.id.switchListed).isChecked || viewModel.gear.value == null
        )
        viewModel.save(form)
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_listing_title)
            .setMessage(R.string.delete_listing_body)
            .setNegativeButton(R.string.keep_it, null)
            .setPositiveButton(R.string.delete) { _, _ -> viewModel.remove() }
            .show()
    }

    companion object {
        const val EXTRA_GEAR_ID = "gear_id"
        private const val KEY_PLACE = "place_id"
    }
}
