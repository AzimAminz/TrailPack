package com.trailpack.app

import com.trailpack.app.util.ListingValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ListingValidatorTest {

    @Test
    fun price_mustBeAboveZero() {
        assertNotNull(ListingValidator.checkPrice(""))
        assertNotNull(ListingValidator.checkPrice("0"))
        assertNotNull(ListingValidator.checkPrice("abc"))
        assertNull(ListingValidator.checkPrice("25"))
        assertNull(ListingValidator.checkPrice("12.50"))
    }

    @Test
    fun deposit_canBeZero() {
        assertNull(ListingValidator.checkDeposit("0"))
        assertNotNull(ListingValidator.checkDeposit("-5"))
    }

    @Test
    fun stock_isBetweenOneAndNinetyNine() {
        assertNotNull(ListingValidator.checkStock("0"))
        assertNull(ListingValidator.checkStock("1"))
        assertNotNull(ListingValidator.checkStock("100"))
    }
}
