package com.trailpack.app.ui.cart

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.trailpack.app.R
import com.trailpack.app.data.model.CartLine
import com.trailpack.app.util.Format
import com.trailpack.app.util.GearImages

class CartAdapter(
    private val onChange: (CartLine, Int) -> Unit,
    private val onRemove: (CartLine) -> Unit
) : ListAdapter<CartLine, CartAdapter.CartViewHolder>(DIFF) {

    class CartViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivThumb: ImageView = view.findViewById(R.id.ivThumb)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvLinePrice: TextView = view.findViewById(R.id.tvLinePrice)
        val tvQty: TextView = view.findViewById(R.id.tvQty)
        val btnMinus: ImageButton = view.findViewById(R.id.btnMinus)
        val btnPlus: ImageButton = view.findViewById(R.id.btnPlus)
        val btnRemove: ImageButton = view.findViewById(R.id.btnRemove)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CartViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_cart_line, parent, false)
        return CartViewHolder(view)
    }

    override fun onBindViewHolder(holder: CartViewHolder, position: Int) {
        val line = getItem(position)
        GearImages.load(holder.ivThumb, line.imageName, maxSize = 200)
        holder.tvName.text = line.name
        holder.tvLinePrice.text = "${Format.money(line.pricePerNight)} / night each"
        holder.tvQty.text = line.quantity.toString()

        // Going below 1 removes the item
        holder.btnMinus.setOnClickListener { onChange(line, -1) }
        holder.btnPlus.setOnClickListener { onChange(line, +1) }
        holder.btnRemove.setOnClickListener { onRemove(line) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CartLine>() {
            override fun areItemsTheSame(oldItem: CartLine, newItem: CartLine) = oldItem.gearId == newItem.gearId
            override fun areContentsTheSame(oldItem: CartLine, newItem: CartLine) = oldItem == newItem
        }
    }
}
