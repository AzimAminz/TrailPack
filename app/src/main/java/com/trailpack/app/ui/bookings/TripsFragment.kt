package com.trailpack.app.ui.bookings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.trailpack.app.R
import com.trailpack.app.ui.main.MainActivity
import com.trailpack.app.util.TripStatus
import com.trailpack.app.util.applySystemBarsPadding

class TripsFragment : Fragment() {

    private val viewModel: TripsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_trips, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.tripsRoot).applySystemBarsPadding(bottom = false)

        val adapter = TripAdapter(onOpen = { rental ->
            val intent = Intent(requireContext(), BookingDetailActivity::class.java)
            intent.putExtra(BookingDetailActivity.EXTRA_BOOKING_ID, rental.id)
            startActivity(intent)
        })

        val rvTrips = view.findViewById<RecyclerView>(R.id.rvTrips)
        rvTrips.layoutManager = LinearLayoutManager(requireContext())
        rvTrips.adapter = adapter

        val emptyState = view.findViewById<View>(R.id.emptyState)
        val tvSummary = view.findViewById<TextView>(R.id.tvTripsSummary)
        view.findViewById<MaterialButton>(R.id.btnBrowse).setOnClickListener {
            (activity as? MainActivity)?.goToTab(R.id.nav_home)
        }

        viewModel.rentals.observe(viewLifecycleOwner) { rentals ->
            adapter.submitList(rentals)
            emptyState.visibility = if (rentals.isEmpty()) View.VISIBLE else View.GONE

            // "1 upcoming · 2 past"
            val statuses = rentals.map { TripStatus.of(it) }
            val toPay = statuses.count { it == TripStatus.AWAITING_PAYMENT }
            val active = statuses.count { it == TripStatus.ON_TRIP || it == TripStatus.RETURN_DUE || it == TripStatus.OVERDUE }
            val open = statuses.count { it.isOpen }
            val parts = mutableListOf<String>()
            if (toPay > 0) parts.add("$toPay to pay")
            if (active > 0) parts.add("$active on now")
            parts.add("$open open")
            parts.add("${statuses.size - open} past")
            tvSummary.text = parts.joinToString(" · ")
            tvSummary.visibility = if (rentals.isEmpty()) View.GONE else View.VISIBLE
        }
    }
}
