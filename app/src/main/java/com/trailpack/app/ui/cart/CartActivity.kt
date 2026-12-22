package com.trailpack.app.ui.cart

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.trailpack.app.R
import com.trailpack.app.ui.checkout.CheckoutActivity
import com.trailpack.app.util.Format
import com.trailpack.app.util.PriceCalculator
import com.trailpack.app.util.applySystemBarsPadding

class CartActivity : AppCompatActivity() {

    private val viewModel: CartViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_cart)
        findViewById<View>(R.id.cartRoot).applySystemBarsPadding(bottom = false)
        findViewById<View>(R.id.summaryBar).applySystemBarsPadding(top = false)

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnBrowse).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnPlanTrip).setOnClickListener {
            startActivity(Intent(this, CheckoutActivity::class.java))
        }

        val adapter = CartAdapter(
            onChange = { line, change -> viewModel.changeQuantity(line, change) },
            onRemove = { line -> viewModel.remove(line) }
        )
        val rvCart = findViewById<RecyclerView>(R.id.rvCart)
        rvCart.layoutManager = LinearLayoutManager(this)
        rvCart.adapter = adapter

        val emptyState = findViewById<View>(R.id.emptyState)
        val summaryBar = findViewById<View>(R.id.summaryBar)
        val tvPerNight = findViewById<TextView>(R.id.tvPerNight)
        val tvDeposit = findViewById<TextView>(R.id.tvDeposit)

        viewModel.lines.observe(this) { lines ->
            adapter.submitList(lines)

            val isEmpty = lines.isEmpty()
            emptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
            summaryBar.visibility = if (isEmpty) View.GONE else View.VISIBLE

            // Show who the renter is renting from
            val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
            toolbar.subtitle = lines.firstOrNull()?.let { "From ${it.sellerName} · ${it.pickupArea}" }

            tvPerNight.text = Format.money(PriceCalculator.perNight(lines))
            tvDeposit.text = Format.money(PriceCalculator.depositTotal(lines))
        }
    }
}
