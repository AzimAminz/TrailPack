package com.trailpack.app.ui.bookings

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.trailpack.app.R
import com.trailpack.app.data.model.Rental
import com.trailpack.app.util.Format
import com.trailpack.app.util.TripStatus

class TripAdapter(
    private val onOpen: (Rental) -> Unit
) : ListAdapter<Rental, TripAdapter.TripViewHolder>(DIFF) {

    class TripViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvReference: TextView = view.findViewById(R.id.tvReference)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        val tvCampsite: TextView = view.findViewById(R.id.tvCampsite)
        val tvDates: TextView = view.findViewById(R.id.tvDates)
        val tvItems: TextView = view.findViewById(R.id.tvItems)
        val tvTotal: TextView = view.findViewById(R.id.tvTotal)
        val tvDepositNote: TextView = view.findViewById(R.id.tvDepositNote)
        val btnAction: MaterialButton = view.findViewById(R.id.btnAction)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TripViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_trip, parent, false)
        return TripViewHolder(view)
    }

    override fun onBindViewHolder(holder: TripViewHolder, position: Int) {
        val rental = getItem(position)
        val context = holder.itemView.context
        val status = TripStatus.of(rental)

        holder.tvReference.text = rental.reference
        holder.tvStatus.text = status.label
        holder.tvStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, status.bgColor))
        holder.tvStatus.setTextColor(ContextCompat.getColor(context, status.inkColor))
        holder.tvCampsite.text = rental.campsiteName
        holder.tvDates.text = Format.dateRange(rental.pickupDate, rental.returnDate) + " · " + Format.nights(rental.nights)
        holder.tvItems.text = "From ${rental.sellerName}: ${rental.itemsSummary}"
        holder.tvTotal.text = Format.money(rental.totalDue)
        holder.tvDepositNote.text = "Includes ${Format.money(rental.depositTotal)} deposit"

        // One button with the next step for the renter. The booking page does the rest.
        holder.btnAction.visibility = View.VISIBLE
        holder.btnAction.text = when (status) {
            TripStatus.AWAITING_PAYMENT -> "Pay now"
            TripStatus.REFUND_PENDING -> "See refund"
            else -> "View booking"
        }
        holder.btnAction.setOnClickListener { onOpen(rental) }
        holder.itemView.setOnClickListener { onOpen(rental) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Rental>() {
            override fun areItemsTheSame(oldItem: Rental, newItem: Rental) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Rental, newItem: Rental) = oldItem == newItem
        }
    }
}
