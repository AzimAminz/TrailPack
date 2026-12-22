package com.trailpack.app.util

import com.trailpack.app.R
import com.trailpack.app.data.model.Rental
import com.trailpack.app.domain.BookingRules
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.domain.PaymentMethod
import com.trailpack.app.domain.PaymentStatus

// The label people see. It depends on the saved status AND the date,
// e.g. a RENTED_OUT booking past its return date shows as "Overdue".
enum class TripStatus(val label: String, val bgColor: Int, val inkColor: Int) {
    AWAITING_PAYMENT("Awaiting payment", R.color.pill_warning_bg, R.color.pill_warning_ink),
    AWAITING_SELLER("Awaiting seller", R.color.pill_warning_bg, R.color.pill_warning_ink),
    IN_REVIEW("Payment in review", R.color.pill_warning_bg, R.color.pill_warning_ink),
    CONFIRMED("Confirmed", R.color.accent_soft, R.color.accent_ink),
    READY("Ready for pickup", R.color.accent_soft, R.color.accent_ink),
    ON_TRIP("On trip", R.color.pill_positive_bg, R.color.pill_positive_ink),
    RETURN_DUE("Return due", R.color.pill_warning_bg, R.color.pill_warning_ink),
    OVERDUE("Overdue", R.color.pill_negative_bg, R.color.pill_negative_ink),
    DEPOSIT_PENDING("Deposit pending", R.color.pill_neutral_bg, R.color.pill_neutral_ink),
    COMPLETED("Completed", R.color.pill_neutral_bg, R.color.pill_neutral_ink),
    REFUND_PENDING("Refund pending", R.color.pill_negative_bg, R.color.pill_negative_ink),
    CANCELLED("Cancelled", R.color.pill_negative_bg, R.color.pill_negative_ink),
    EXPIRED("Expired", R.color.pill_neutral_bg, R.color.pill_neutral_ink);

    // Bookings that still need something from someone
    val isOpen: Boolean
        get() = this !in listOf(COMPLETED, CANCELLED, EXPIRED)

    companion object {
        fun of(b: Rental, today: Long = DateUtil.todayUtc(), now: Long = System.currentTimeMillis()): TripStatus =
            when (b.status) {
                BookingStatus.PENDING_PAYMENT -> when {
                    BookingRules.isHoldOver(b, now) -> EXPIRED
                    b.paymentMethod == PaymentMethod.CASH -> AWAITING_SELLER
                    else -> AWAITING_PAYMENT
                }
                BookingStatus.PAYMENT_SUBMITTED -> IN_REVIEW
                BookingStatus.CONFIRMED -> if (today >= b.pickupDate) READY else CONFIRMED
                BookingStatus.RENTED_OUT -> when {
                    today > b.returnDate -> OVERDUE
                    today == b.returnDate -> RETURN_DUE
                    else -> ON_TRIP
                }
                BookingStatus.RETURNED -> DEPOSIT_PENDING
                BookingStatus.COMPLETED -> COMPLETED
                BookingStatus.CANCELLED -> if (b.paymentStatus == PaymentStatus.REFUND_PENDING) REFUND_PENDING else CANCELLED
                else -> EXPIRED
            }
    }
}
