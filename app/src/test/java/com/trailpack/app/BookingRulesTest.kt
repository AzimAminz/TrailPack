package com.trailpack.app

import com.trailpack.app.data.model.Rental
import com.trailpack.app.domain.BookingAction
import com.trailpack.app.domain.BookingRules
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.domain.PaymentMethod
import com.trailpack.app.domain.PaymentStatus
import com.trailpack.app.util.DateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingRulesTest {

    private val renter = 10
    private val seller = 20
    private val stranger = 30
    private val today = DateUtil.isoToUtc("2026-12-22")
    private val now = today + 10 * 60 * 60 * 1000L

    private fun booking(
        status: String = BookingStatus.PENDING_PAYMENT,
        payment: String = PaymentStatus.UNPAID,
        method: String = PaymentMethod.TRANSFER,
        holdExpiresAt: Long? = now + 60_000,
        pickup: Long = today
    ) = Rental(
        id = 1, requestKey = "k", userId = renter, sellerId = seller, sellerName = "S",
        pickupName = "", pickupAddress = "", pickupLat = 0.0, pickupLng = 0.0, pickupInstructions = "",
        campsiteName = "", pickupDate = pickup, returnDate = pickup + 2 * DateUtil.DAY_MS, nights = 2,
        itemsSummary = "", itemCount = 1, rentalTotal = 50.0, depositTotal = 50.0, totalDue = 100.0,
        paymentMethod = method, status = status, paymentStatus = payment, holdExpiresAt = holdExpiresAt
    )

    private fun check(action: BookingAction, b: Rental, actor: Int) = BookingRules.check(action, b, actor, now, today)

    @Test
    fun onlyTheSellerCanVerify_andOnlyOnce() {
        val waiting = booking(BookingStatus.PAYMENT_SUBMITTED, PaymentStatus.SUBMITTED)
        assertNotNull(check(BookingAction.VERIFY_PAYMENT, waiting, renter))
        assertNotNull(check(BookingAction.VERIFY_PAYMENT, waiting, stranger))
        assertNull(check(BookingAction.VERIFY_PAYMENT, waiting, seller))

        // Second approval of the same payment is refused
        val done = booking(BookingStatus.CONFIRMED, PaymentStatus.VERIFIED)
        assertNotNull(check(BookingAction.VERIFY_PAYMENT, done, seller))
    }

    @Test
    fun receiptAfterHoldEnded_isRefused() {
        val expired = booking(holdExpiresAt = now - 1)
        assertNotNull(check(BookingAction.SUBMIT_RECEIPT, expired, renter))
        assertTrue(BookingRules.isHoldOver(expired, now))
        assertFalse(BookingRules.holdsInventory(expired, now))
    }

    @Test
    fun submittedReceiptKeepsTheHold() {
        // The renter paid in time, so the gear stays held while the seller checks it
        val waiting = booking(BookingStatus.PAYMENT_SUBMITTED, PaymentStatus.SUBMITTED, holdExpiresAt = now - 1)
        assertTrue(BookingRules.holdsInventory(waiting, now))
    }

    @Test
    fun noCancelAfterPickup_andRefundAfterPayment() {
        assertNotNull(check(BookingAction.CANCEL, booking(BookingStatus.RENTED_OUT), renter))
        assertNull(check(BookingAction.CANCEL, booking(BookingStatus.CONFIRMED, PaymentStatus.VERIFIED), renter))
        assertNotNull(check(BookingAction.CANCEL, booking(), stranger))
        assertEquals(PaymentStatus.REFUND_PENDING, BookingRules.paymentAfterCancel(PaymentStatus.VERIFIED))
        assertEquals(PaymentStatus.UNPAID, BookingRules.paymentAfterCancel(PaymentStatus.UNPAID))
    }

    @Test
    fun renterCannotHandOverOrReturn() {
        assertNotNull(check(BookingAction.HAND_OVER, booking(BookingStatus.CONFIRMED, PaymentStatus.VERIFIED), renter))
        assertNotNull(check(BookingAction.RECORD_RETURN, booking(BookingStatus.RENTED_OUT, PaymentStatus.VERIFIED), renter))
    }

    @Test
    fun invalidJumps_areRefused() {
        // Straight from unpaid to handover, or returning something not rented out
        assertNotNull(check(BookingAction.HAND_OVER, booking(), seller))
        assertNotNull(check(BookingAction.RECORD_RETURN, booking(BookingStatus.CONFIRMED), seller))
        assertNotNull(check(BookingAction.SETTLE_DEPOSIT, booking(BookingStatus.RENTED_OUT), seller))
        // Handover before the pickup day
        val later = booking(BookingStatus.CONFIRMED, PaymentStatus.VERIFIED, pickup = today + DateUtil.DAY_MS)
        assertNotNull(check(BookingAction.HAND_OVER, later, seller))
    }
}
