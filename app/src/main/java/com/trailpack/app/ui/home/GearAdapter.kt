package com.trailpack.app.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.trailpack.app.R
import com.trailpack.app.data.model.Gear
import com.trailpack.app.util.CategoryColors
import com.trailpack.app.util.Format
import com.trailpack.app.util.Geo
import com.trailpack.app.util.GearImages

// Shows gear as cards in a 2 column grid
class GearAdapter(
    private val onClick: (Gear) -> Unit
) : ListAdapter<Gear, GearAdapter.GearViewHolder>(DIFF) {

    class GearViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivGear: ImageView = view.findViewById(R.id.ivGear)
        val tvCategory: TextView = view.findViewById(R.id.tvCategory)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvPrice: TextView = view.findViewById(R.id.tvPrice)
        val tvMeta: TextView = view.findViewById(R.id.tvMeta)
    }

    // Last location the user shared (null = never). Set by the screen.
    var userPoint: Pair<Double, Double>? = null
        set(value) {
            if (field != value) {
                field = value
                notifyItemRangeChanged(0, itemCount)
            }
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GearViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_gear, parent, false)
        return GearViewHolder(view)
    }

    override fun onBindViewHolder(holder: GearViewHolder, position: Int) {
        val gear = getItem(position)
        val context = holder.itemView.context

        GearImages.load(holder.ivGear, gear.imageName, maxSize = 400)
        holder.ivGear.contentDescription = gear.name
        CategoryColors.applyTo(context, holder.tvCategory, gear.category)
        holder.tvName.text = gear.name
        holder.tvPrice.text = Format.money(gear.pricePerNight)
        // Where to collect it, and how far away when we know where the user is
        val here = userPoint
        holder.tvMeta.text = if (here == null) gear.pickupArea
        else "${gear.pickupArea} · ${Geo.distanceLabel(gear, here.first, here.second)}"

        holder.itemView.setOnClickListener { onClick(gear) }
    }

    companion object {
        // Lets the list only redraw the cards that really changed
        private val DIFF = object : DiffUtil.ItemCallback<Gear>() {
            override fun areItemsTheSame(oldItem: Gear, newItem: Gear) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Gear, newItem: Gear) = oldItem == newItem
        }
    }
}
