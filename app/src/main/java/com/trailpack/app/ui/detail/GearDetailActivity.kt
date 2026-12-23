package com.trailpack.app.ui.detail

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.trailpack.app.R
import com.trailpack.app.data.model.Gear
import com.trailpack.app.ui.cart.CartActivity
import com.trailpack.app.ui.checkout.CheckoutActivity
import com.trailpack.app.ui.selling.EditListingActivity
import com.trailpack.app.util.CategoryColors
import com.trailpack.app.util.Format
import com.trailpack.app.util.GearImages
import com.trailpack.app.util.applySystemBarsPadding

class GearDetailActivity : AppCompatActivity() {

    private val viewModel: GearDetailViewModel by viewModels()
    private var currentGear: Gear? = null
    private var sellerShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_gear_detail)

        // Back button sits under the status bar, bottom bar above the nav bar
        val btnBack = findViewById<ImageButton>(R.id.btnBack)
        ViewCompat.setOnApplyWindowInsetsListener(btnBack) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.updateLayoutParams<android.widget.FrameLayout.LayoutParams> { topMargin = top + 12 }
            insets
        }
        findViewById<View>(R.id.bottomBar).applySystemBarsPadding(top = false)
        btnBack.setOnClickListener { finish() }

        val gearId = intent.getIntExtra(EXTRA_GEAR_ID, -1)
        viewModel.getGear(gearId).observe(this) { gear ->
            if (gear == null) {
                finish()
                return@observe
            }
            currentGear = gear
            showGear(gear)
            showFooterFor(gear)
        }

        // Both buttons open the same sheet, only the final action is different
        findViewById<MaterialButton>(R.id.btnAddToBag).setOnClickListener { openSheet(BagAction.ADD_TO_BAG) }
        findViewById<MaterialButton>(R.id.btnRentNow).setOnClickListener { openSheet(BagAction.RENT_NOW) }

        findViewById<MaterialButton>(R.id.btnEditListing).setOnClickListener {
            val intent = Intent(this, EditListingActivity::class.java)
            intent.putExtra(EditListingActivity.EXTRA_GEAR_ID, gearId)
            startActivity(intent)
        }

        // The bag has gear from someone else: ask before replacing it
        viewModel.otherSeller.observe(this) { sellerName ->
            if (sellerName == null) return@observe
            val gear = currentGear ?: return@observe
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.new_bag_title)
                .setMessage("Your bag has gear from $sellerName. You pick up from one seller at a time, so we'll clear it first.")
                .setNegativeButton(R.string.keep_it, null)
                .setPositiveButton(R.string.start_new_bag) { _, _ -> viewModel.startNewBag(gear) }
                .show()
            viewModel.otherSellerHandled()
        }

        viewModel.done.observe(this) { action ->
            when (action) {
                BagAction.ADD_TO_BAG -> showAddedMessage()
                BagAction.RENT_NOW -> startActivity(Intent(this, CheckoutActivity::class.java))
                null -> return@observe
            }
            viewModel.doneHandled()
        }

        viewModel.soldOut.observe(this) { soldOut ->
            if (!soldOut) return@observe
            Snackbar.make(findViewById(R.id.bottomBar), R.string.not_available_now, Snackbar.LENGTH_LONG)
                .setAnchorView(R.id.bottomBar)
                .show()
            viewModel.soldOutHandled()
        }
    }

    private fun showGear(gear: Gear) {
        GearImages.load(findViewById(R.id.ivGear), gear.imageName, maxSize = 1080)
        CategoryColors.applyTo(this, findViewById(R.id.tvCategory), gear.category)
        findViewById<TextView>(R.id.tvName).text = gear.name
        findViewById<TextView>(R.id.tvPrice).text = Format.money(gear.pricePerNight)
        findViewById<TextView>(R.id.tvDeposit).text =
            "Plus ${Format.money(gear.deposit)} refundable deposit"
        findViewById<TextView>(R.id.tvDescription).text = gear.description

        showSeller(gear)

        // Build the three spec cells
        val llSpecs = findViewById<LinearLayout>(R.id.llSpecs)
        llSpecs.removeAllViews()
        val specs = listOf(
            Pair(getString(R.string.capacity), gear.capacity),
            Pair(getString(R.string.weight), gear.weight),
            Pair(getString(R.string.in_stock), "${gear.usableUnits} units")
        )
        for ((label, value) in specs) {
            val cell = layoutInflater.inflate(R.layout.view_spec_cell, llSpecs, false)
            cell.findViewById<TextView>(R.id.tvSpecLabel).text = label
            cell.findViewById<TextView>(R.id.tvSpecValue).text = value
            llSpecs.addView(cell)
        }
    }

    // Seller card: who listed it and where to pick it up
    private fun showSeller(gear: Gear) {
        findViewById<TextView>(R.id.tvPickupArea).text = "Pickup in ${gear.pickupArea}"

        // Only start watching the seller once, even if the gear updates
        if (sellerShown) return
        sellerShown = true

        val tvSellerName = findViewById<TextView>(R.id.tvSellerName)
        val tvSellerInitials = findViewById<TextView>(R.id.tvSellerInitials)
        viewModel.getShop(gear.sellerId).observe(this) { shop ->
            val name = shop?.displayName ?: "a camper"
            tvSellerName.text = if (gear.sellerId == viewModel.userId) "Listed by you" else "Listed by $name"
            tvSellerInitials.text = Format.initials(name)
        }
    }

    // Renters see Add to bag and Rent now. The seller sees Edit listing instead.
    private fun showFooterFor(gear: Gear) {
        val isMine = gear.sellerId == viewModel.userId
        val canRent = gear.usableUnits > 0
        val btnAddToBag = findViewById<MaterialButton>(R.id.btnAddToBag)
        btnAddToBag.visibility = if (isMine) View.GONE else View.VISIBLE
        findViewById<View>(R.id.btnRentNow).visibility = if (isMine || !canRent) View.GONE else View.VISIBLE
        // Every unit is out of service: one faded button instead of the two actions
        btnAddToBag.isEnabled = canRent
        btnAddToBag.alpha = if (canRent) 1f else 0.6f
        btnAddToBag.setText(if (canRent) R.string.add_to_bag else R.string.not_available_now)
        findViewById<View>(R.id.btnEditListing).visibility = if (isMine) View.VISIBLE else View.GONE
    }

    // Bottom sheet that slides up with the photo, price and quantity
    private fun openSheet(action: BagAction) {
        val gear = currentGear ?: return
        viewModel.resetQuantity()

        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.sheet_quantity, null)
        sheet.setContentView(view)

        // Step 1: fill in the gear info
        GearImages.load(view.findViewById(R.id.ivSheetGear), gear.imageName, maxSize = 200)
        view.findViewById<TextView>(R.id.tvSheetPrice).text = Format.money(gear.pricePerNight)
        view.findViewById<TextView>(R.id.tvSheetName).text = gear.name
        view.findViewById<TextView>(R.id.tvSheetStock).text =
            "${gear.usableUnits} available · ${Format.money(gear.deposit)} deposit each"

        // Step 2: quantity buttons
        val tvQty = view.findViewById<TextView>(R.id.tvQty)
        val tvTotalLabel = view.findViewById<TextView>(R.id.tvSheetTotalLabel)
        val tvTotal = view.findViewById<TextView>(R.id.tvSheetTotal)
        view.findViewById<ImageButton>(R.id.btnPlus).setOnClickListener { viewModel.increase(gear.usableUnits) }
        view.findViewById<ImageButton>(R.id.btnMinus).setOnClickListener { viewModel.decrease() }

        val qtyObserver = androidx.lifecycle.Observer<Int> { qty ->
            tvQty.text = qty.toString()
            tvTotalLabel.text = if (qty == 1) "Total per night" else "Total for $qty, per night"
            tvTotal.text = Format.money(gear.pricePerNight * qty)
        }
        viewModel.quantity.observe(this, qtyObserver)

        // Step 3: the confirm button matches the button the user tapped
        val btnConfirm = view.findViewById<MaterialButton>(R.id.btnSheetConfirm)
        btnConfirm.setText(if (action == BagAction.RENT_NOW) R.string.rent_now else R.string.add_to_bag)
        btnConfirm.setOnClickListener {
            viewModel.addToBag(gear, action)
            sheet.dismiss()
        }
        view.findViewById<ImageButton>(R.id.btnSheetClose).setOnClickListener { sheet.dismiss() }

        sheet.setOnDismissListener { viewModel.quantity.removeObserver(qtyObserver) }
        sheet.show()
    }

    private fun showAddedMessage() {
        Snackbar.make(findViewById(R.id.bottomBar), R.string.added_to_bag, Snackbar.LENGTH_LONG)
            .setAnchorView(R.id.bottomBar)
            .setAction(R.string.view_bag) {
                startActivity(Intent(this, CartActivity::class.java))
            }
            .show()
    }

    companion object {
        const val EXTRA_GEAR_ID = "gear_id"
    }
}
