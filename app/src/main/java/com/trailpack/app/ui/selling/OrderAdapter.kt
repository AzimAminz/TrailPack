package com.trailpack.app.ui.selling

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
import com.trailpack.app.data.model.SellerOrder
import com.trailpack.app.util.Format
import com.trailpack.app.util.TripStatus

// Bookings other campers made for the seller's gear
class OrderAdapter(
    private val onCall: (SellerOrder) -> Unit,
    private val onOpen: (SellerOrder) -> Unit
) : ListAdapter<SellerOrder, OrderAdapter.OrderViewHolder>(DIFF) {

    class OrderViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvReference: TextView = view.findViewById(R.id.tvReference)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        val tvRenter: TextView = view.findViewById(R.id.tvRenter)
        val tvCampsite: TextView = view.findViewById(R.id.tvCampsite)
        val tvDates: TextView = view.findViewById(R.id.tvDates)
        val tvItems: TextView = view.findViewById(R.id.tvItems)
        val tvTotal: TextView = view.findViewById(R.id.tvTotal)
        val tvEarn: TextView = view.findViewById(R.id.tvDepositNote)
        val btnCall: MaterialButton = view.findViewById(R.id.btnCall)
        val btnAction: MaterialButton = view.findViewById(R.id.btnAction)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_order, parent, false)
        return OrderViewHolder(view)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        val order = getItem(position)
        val rental = order.rental
        val context = holder.itemView.context
        val status = TripStatus.of(rental)

        holder.tvReference.text = rental.reference
        holder.tvStatus.text = status.label
        holder.tvStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, status.bgColor))
        holder.tvStatus.setTextColor(ContextCompat.getColor(context, status.inkColor))
        holder.tvRenter.text = order.renterName
        holder.tvCampsite.text = "Going to ${rental.campsiteName}"
        holder.tvDates.text = Format.dateRange(rental.pickupDate, rental.returnDate) + " · " + Format.nights(rental.nights)
        holder.tvItems.text = rental.itemsSummary
        holder.tvTotal.text = Format.money(rental.totalDue)
        holder.tvEarn.text = "You earn ${Format.money(rental.rentalTotal)}"

        holder.btnCall.setOnClickListener { onCall(order) }

        // The button names what the seller has to do next. The booking page does the work.
        holder.btnAction.visibility = View.VISIBLE
        holder.btnAction.text = when (status) {
            TripStatus.IN_REVIEW -> "Check payment"
            TripStatus.AWAITING_SELLER -> "Accept"
            TripStatus.READY -> "Hand over"
            TripStatus.RETURN_DUE, TripStatus.OVERDUE, TripStatus.ON_TRIP -> "Record return"
            TripStatus.DEPOSIT_PENDING -> "Return deposit"
            TripStatus.REFUND_PENDING -> "Send refund"
            else -> "View"
        }
        holder.btnAction.setOnClickListener { onOpen(order) }
        holder.itemView.setOnClickListener { onOpen(order) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<SellerOrder>() {
            override fun areItemsTheSame(oldItem: SellerOrder, newItem: SellerOrder) = oldItem.rental.id == newItem.rental.id
            override fun areContentsTheSame(oldItem: SellerOrder, newItem: SellerOrder) = oldItem == newItem
        }
    }
}
