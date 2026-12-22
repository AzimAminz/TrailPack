package com.trailpack.app.util

import com.trailpack.app.data.model.CartLine

// All money maths for the bag and checkout.
object PriceCalculator {

    // Price of everything in the bag for one night
    fun perNight(lines: List<CartLine>): Double = lines.sumOf { it.pricePerNight * it.quantity }

    fun rentalTotal(lines: List<CartLine>, nights: Int): Double = perNight(lines) * nights

    // Deposit is paid once, not per night, and is given back on return
    fun depositTotal(lines: List<CartLine>): Double = lines.sumOf { it.deposit * it.quantity }

    fun itemCount(lines: List<CartLine>): Int = lines.sumOf { it.quantity }

    // "2 × Dome tent (2 person), 1 × LED camping lantern"
    fun summary(lines: List<CartLine>): String =
        lines.joinToString(", ") { "${it.quantity} × ${it.name}" }
}
