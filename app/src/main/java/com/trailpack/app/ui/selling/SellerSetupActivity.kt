package com.trailpack.app.ui.selling

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.trailpack.app.R
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.domain.RentalPolicy
import com.trailpack.app.ui.places.MapPickerActivity
import com.trailpack.app.ui.places.PlaceExtras
import com.trailpack.app.util.applySystemBarsPadding

// First time: shop name, bank details, first pickup place and the rules.
// Later (from the Shop button): the same form without the rules, plus all pickup places.
class SellerSetupActivity : AppCompatActivity() {

    private val viewModel: SellerSetupViewModel by viewModels()
    private var isNewSeller = true
    private var filled = false

    // Sign-up picks the first place on the map but saves it together with the shop
    private val pickFirstPlace = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val place = PlaceExtras.get(result.data?.extras, viewModel.userId)
        if (result.resultCode == RESULT_OK && place != null) viewModel.setFirstPlace(place)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_seller_setup)
        findViewById<View>(R.id.setupRoot).applySystemBarsPadding(bottom = false)
        findViewById<View>(R.id.bottomBar).applySystemBarsPadding(top = false)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        findViewById<TextView>(R.id.tvRules).text = rulesText()

        // New seller or editing? The profile tells us.
        viewModel.profile.observe(this) { profile ->
            isNewSeller = profile == null
            toolbar.setTitle(if (isNewSeller) R.string.setup_button else R.string.shop_settings)
            findViewById<View>(R.id.boxRules).visibility = if (isNewSeller) View.VISIBLE else View.GONE
            findViewById<MaterialButton>(R.id.btnSaveShop).setText(if (isNewSeller) R.string.open_shop else R.string.save)
            if (profile != null && !filled && savedInstanceState == null) {
                filled = true
                text(R.id.etShopName).setText(profile.displayName)
                text(R.id.etAbout).setText(profile.about)
                text(R.id.etBank).setText(profile.bankName)
                text(R.id.etAccountName).setText(profile.accountName)
                text(R.id.etAccountNumber).setText(profile.accountNumber)
            }
            showPlaces()
        }
        viewModel.places.observe(this) { showPlaces() }
        viewModel.firstPlace.observe(this) { showPlaces() }

        findViewById<View>(R.id.btnAddPlace).setOnClickListener {
            if (isNewSeller) {
                pickFirstPlace.launch(Intent(this, MapPickerActivity::class.java).putExtra(MapPickerActivity.EXTRA_RETURN_ONLY, true))
            } else {
                startActivity(Intent(this, MapPickerActivity::class.java))
            }
        }
        findViewById<MaterialButton>(R.id.btnSaveShop).setOnClickListener { save() }

        viewModel.message.observe(this) { message ->
            if (message == null) return@observe
            Snackbar.make(findViewById(R.id.bottomBar), message, Snackbar.LENGTH_LONG).show()
            viewModel.messageShown()
        }
        viewModel.done.observe(this) { done -> if (done) finish() }
    }

    private fun text(id: Int): TextInputEditText = findViewById(id)

    private fun value(id: Int): String = text(id).text.toString().trim()

    // New seller: the one picked place. Seller: every saved place, tap to edit.
    private fun showPlaces() {
        val list: List<PickupLocation> = if (isNewSeller) listOfNotNull(viewModel.firstPlace.value)
        else viewModel.places.value.orEmpty().filter { !it.isArchived }

        val llPlaces = findViewById<LinearLayout>(R.id.llPlaces)
        llPlaces.removeAllViews()
        for (place in list) {
            val row = layoutInflater.inflate(R.layout.view_summary_row, llPlaces, false)
            row.setPadding(48, 36, 48, 36)
            row.findViewById<TextView>(R.id.tvRowLabel).text = place.name
            row.findViewById<TextView>(R.id.tvRowValue).text = if (place.showExact) place.area else "${place.area} · area only"
            row.setOnClickListener {
                if (place.id != 0) {
                    startActivity(Intent(this, MapPickerActivity::class.java).putExtra(MapPickerActivity.EXTRA_PLACE_ID, place.id))
                }
            }
            llPlaces.addView(row)
        }
        if (list.isEmpty()) {
            val empty = layoutInflater.inflate(R.layout.view_summary_row, llPlaces, false)
            empty.setPadding(48, 36, 48, 36)
            empty.findViewById<TextView>(R.id.tvRowLabel).text = "No place yet"
            llPlaces.addView(empty)
        }
        findViewById<MaterialButton>(R.id.btnAddPlace).text =
            if (isNewSeller && list.isNotEmpty()) "Change place" else getString(R.string.add_place)
    }

    private fun save() {
        val shopName = value(R.id.etShopName)
        val bank = value(R.id.etBank)
        val accountName = value(R.id.etAccountName)
        val accountNumber = value(R.id.etAccountNumber)

        val errors = mapOf(
            R.id.tilShopName to if (shopName.length < 3) "At least 3 letters" else null,
            R.id.tilBank to if (bank.length < 3) "Which bank or e-wallet?" else null,
            R.id.tilAccountName to if (accountName.length < 3) "Name on the account" else null,
            R.id.tilAccountNumber to if (accountNumber.length !in 8..20) "8 to 20 digits" else null
        )
        for ((tilId, error) in errors) findViewById<TextInputLayout>(tilId).error = error
        if (errors.values.any { it != null }) return

        if (isNewSeller && !findViewById<MaterialCheckBox>(R.id.cbTerms).isChecked) {
            Snackbar.make(findViewById(R.id.bottomBar), "Tick the box to agree to the rules", Snackbar.LENGTH_LONG).show()
            return
        }
        viewModel.save(shopName, value(R.id.etAbout), bank, accountName, accountNumber)
    }

    // The same rules the app enforces (see RentalPolicy and BookingRules)
    private fun rulesText(): String = listOf(
        "Renters pay you directly by transfer or in cash at pickup.",
        "A booking holds your gear for ${RentalPolicy.HOLD_HOURS} hours while the renter pays. After that it is released.",
        "A receipt is not proof of payment. Check your bank before you tap \"Money received\".",
        "Renters can cancel for a full refund (rent and deposit) any time before pickup. Nobody can cancel after pickup.",
        "Record the gear's condition at handover and at return. Any amount you keep from the deposit needs a reason.",
        "Return the rest of the deposit after you inspect the gear, then mark it as returned."
    ).joinToString("\n") { "•  $it" }
}
