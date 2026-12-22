package com.trailpack.app

import com.trailpack.app.data.model.CartLine
import com.trailpack.app.util.DateUtil
import com.trailpack.app.util.PriceCalculator
import com.trailpack.app.util.Validator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PriceCalculatorTest {

    private val bag = listOf(
        CartLine(1, "Dome tent (2 person)", "Tents", "gear_tent_dome", 25.0, 50.0, 2, 1, "TrailPack Hub", "Bangi", 4, 0),
        CartLine(12, "LED camping lantern", "Camp life", "gear_lantern", 6.0, 20.0, 1, 1, "TrailPack Hub", "Bangi", 10, 0)
    )

    @Test
    fun perNight_addsEveryItemTimesQuantity() {
        // 2 x 25 + 1 x 6 = 56
        assertEquals(56.0, PriceCalculator.perNight(bag), 0.001)
    }

    @Test
    fun rentalTotal_multipliesByNights() {
        assertEquals(112.0, PriceCalculator.rentalTotal(bag, 2), 0.001)
    }

    @Test
    fun deposit_isNotPerNight() {
        // 2 x 50 + 1 x 20 = 120, same for any number of nights
        assertEquals(120.0, PriceCalculator.depositTotal(bag), 0.001)
    }

    @Test
    fun nightsBetween_countsWholeDays() {
        val start = DateUtil.isoToUtc("2026-12-26")
        val end = DateUtil.isoToUtc("2026-12-28")
        assertEquals(2, DateUtil.nightsBetween(start, end))
    }

    @Test
    fun validator_checksMalaysianPhone() {
        assertNull(Validator.checkPhone("012-345 6789"))
        assertNotNull(Validator.checkPhone("12345"))
    }
}
