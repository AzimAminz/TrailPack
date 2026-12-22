package com.trailpack.app.ui.selling

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.trailpack.app.R
import com.trailpack.app.data.model.Gear
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.ui.bookings.BookingDetailActivity
import com.trailpack.app.data.model.SellerOrder
import com.trailpack.app.util.Format
import com.trailpack.app.util.TripStatus
import com.trailpack.app.util.applySystemBarsPadding

// The seller side of the app: my listings, orders I received, and a button to list new gear
class SellingFragment : Fragment() {

    private val viewModel: SellingViewModel by viewModels()

    private lateinit var rvSelling: RecyclerView
    private lateinit var listingAdapter: ListingAdapter
    private lateinit var orderAdapter: OrderAdapter

    private var listings: List<Gear> = emptyList()
    private var orders: List<SellerOrder> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_selling, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.sellingRoot).applySystemBarsPadding(bottom = false)

        // Step 1: the two adapters (only one is on screen at a time)
        listingAdapter = ListingAdapter { gear -> openEditor(gear.id) }
        orderAdapter = OrderAdapter(
            onCall = { order -> callRenter(order) },
            onOpen = { order -> openBooking(order) }
        )
        rvSelling = view.findViewById(R.id.rvSelling)
        rvSelling.layoutManager = LinearLayoutManager(requireContext())

        // Step 2: Listings / Orders chips
        view.findViewById<ChipGroup>(R.id.chipTabs).setOnCheckedStateChangeListener { _, checkedIds ->
            val tab = if (checkedIds.firstOrNull() == R.id.chipOrders) SellingTab.ORDERS else SellingTab.LISTINGS
            viewModel.showTab(tab)
        }
        viewModel.tab.observe(viewLifecycleOwner) { tab ->
            val chipId = if (tab == SellingTab.ORDERS) R.id.chipOrders else R.id.chipListings
            view.findViewById<Chip>(chipId).isChecked = true
            showCurrentList(view)
        }

        // Step 3: data from Room
        viewModel.listings.observe(viewLifecycleOwner) { list ->
            listings = list
            showStats(view)
            showCurrentList(view)
        }
        viewModel.orders.observe(viewLifecycleOwner) { list ->
            orders = list
            showStats(view)
            showCurrentList(view)
        }

        // Step 4: list a new item
        val fab = view.findViewById<ExtendedFloatingActionButton>(R.id.fabAdd)
        fab.setOnClickListener { openEditor(null) }

        // Step 5: no shop yet? Ask them to set one up before anything else.
        val openSetup = View.OnClickListener { startActivity(Intent(requireContext(), SellerSetupActivity::class.java)) }
        view.findViewById<View>(R.id.btnSetup).setOnClickListener(openSetup)
        view.findViewById<View>(R.id.btnShop).setOnClickListener(openSetup)
        viewModel.profile.observe(viewLifecycleOwner) { profile ->
            val hasShop = profile != null
            view.findViewById<View>(R.id.setupState).visibility = if (hasShop) View.GONE else View.VISIBLE
            view.findViewById<View>(R.id.btnShop).visibility = if (hasShop) View.VISIBLE else View.GONE
            if (hasShop) fab.show() else fab.hide()
        }
    }

    private fun showStats(view: View) {
        val active = orders.count { TripStatus.of(it.rental).isOpen }
        // Money only counts once the gear is back. Deposits go back to the renter, so they are left out.
        val earned = orders
            .filter { it.rental.status == BookingStatus.RETURNED || it.rental.status == BookingStatus.COMPLETED }
            .sumOf { it.rental.rentalTotal }

        val stats = listOf(
            Pair(getString(R.string.listings), listings.size.toString()),
            Pair(getString(R.string.active_orders), active.toString()),
            Pair(getString(R.string.earned), Format.money(earned))
        )
        val llStats = view.findViewById<LinearLayout>(R.id.llStats)
        llStats.removeAllViews()
        for ((label, value) in stats) {
            val cell = layoutInflater.inflate(R.layout.view_spec_cell, llStats, false)
            cell.findViewById<TextView>(R.id.tvSpecLabel).text = label
            cell.findViewById<TextView>(R.id.tvSpecValue).apply {
                text = value
                textSize = 20f
            }
            llStats.addView(cell)
        }

        // Show the counts on the chips too
        view.findViewById<Chip>(R.id.chipListings).text = "${getString(R.string.listings)} (${listings.size})"
        view.findViewById<Chip>(R.id.chipOrders).text = "${getString(R.string.orders)} (${orders.size})"
    }

    private fun showCurrentList(view: View) {
        val isOrders = viewModel.tab.value == SellingTab.ORDERS
        val isEmpty: Boolean

        if (isOrders) {
            if (rvSelling.adapter !== orderAdapter) rvSelling.adapter = orderAdapter
            orderAdapter.submitList(orders)
            isEmpty = orders.isEmpty()
        } else {
            if (rvSelling.adapter !== listingAdapter) rvSelling.adapter = listingAdapter
            listingAdapter.submitList(listings)
            isEmpty = listings.isEmpty()
        }

        view.findViewById<View>(R.id.emptyState).visibility = if (isEmpty) View.VISIBLE else View.GONE
        view.findViewById<TextView>(R.id.tvEmptyTitle)
            .setText(if (isOrders) R.string.orders_empty_title else R.string.listings_empty_title)
        view.findViewById<TextView>(R.id.tvEmptyBody)
            .setText(if (isOrders) R.string.orders_empty_body else R.string.listings_empty_body)
    }

    // gearId = null means a brand new listing
    private fun openEditor(gearId: Int?) {
        val intent = Intent(requireContext(), EditListingActivity::class.java)
        if (gearId != null) intent.putExtra(EditListingActivity.EXTRA_GEAR_ID, gearId)
        startActivity(intent)
    }

    // Opens the phone's dialer with the renter's number filled in
    private fun callRenter(order: SellerOrder) {
        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.renterPhone}")))
    }

    private fun openBooking(order: SellerOrder) {
        val intent = Intent(requireContext(), BookingDetailActivity::class.java)
        intent.putExtra(BookingDetailActivity.EXTRA_BOOKING_ID, order.rental.id)
        startActivity(intent)
    }
}
