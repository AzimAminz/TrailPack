package com.trailpack.app.ui.selling

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.trailpack.app.R
import com.trailpack.app.data.model.Gear
import com.trailpack.app.util.Format
import com.trailpack.app.util.GearImages

// The seller's own gear, live or hidden
class ListingAdapter(
    private val onClick: (Gear) -> Unit
) : ListAdapter<Gear, ListingAdapter.ListingViewHolder>(DIFF) {

    class ListingViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivThumb: ImageView = view.findViewById(R.id.ivThumb)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvPrice: TextView = view.findViewById(R.id.tvPrice)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ListingViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_listing, parent, false)
        return ListingViewHolder(view)
    }

    override fun onBindViewHolder(holder: ListingViewHolder, position: Int) {
        val gear = getItem(position)
        val context = holder.itemView.context

        GearImages.load(holder.ivThumb, gear.imageName, maxSize = 200)
        holder.tvName.text = gear.name
        holder.tvPrice.text = "${Format.money(gear.pricePerNight)} / night · ${gear.stock} units"

        // Green pill when people can see it, grey when hidden
        val bg = if (gear.isListed) R.color.pill_positive_bg else R.color.pill_neutral_bg
        val ink = if (gear.isListed) R.color.pill_positive_ink else R.color.pill_neutral_ink
        holder.tvStatus.setText(if (gear.isListed) R.string.status_live else R.string.status_hidden)
        holder.tvStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, bg))
        holder.tvStatus.setTextColor(ContextCompat.getColor(context, ink))

        holder.itemView.setOnClickListener { onClick(gear) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Gear>() {
            override fun areItemsTheSame(oldItem: Gear, newItem: Gear) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Gear, newItem: Gear) = oldItem == newItem
        }
    }
}
