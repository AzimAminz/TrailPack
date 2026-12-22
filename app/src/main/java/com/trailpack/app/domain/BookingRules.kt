package com.trailpack.app.domain

import com.trailpack.app.data.model.Rental

// Everything a person (or the app) can do to a booking
enum class BookingAction {
    SUBMIT_RECEIPT,  // renter
    VERIFY_PAYMENT,  // seller
    REJECT_PAYMENT,  // seller
    ACCEPT_CASH,     // seller, for "cash at pickup" bookings
    CANCEL,          // renter or seller
    HAND_OVER,       // seller
    RECORD_RETURN,   // seller
    SETTLE_DEPOSIT,  // seller
    MARK_REFUNDED,   // seller, after a cancelled booking was refunded
    EXPIRE           // the app, when the hold runs out
}

// The one place that decides if an action is allowed. Repositories call this inside
// the database transaction, so the screens can never skip it.
object BookingRules {

    // Returns why the action is not allowed, or null if it is allowed.
    fun check(action: BookingAction, booking: Rental, actorId: Int, now: Long, today: Long): String? {
        val isRenter = actorId == booking.userId
        val isSeller = actorId == booking.sellerId
        val status = booking.status

        return when (action) {
            BookingAction.SUBMIT_RECEIPT -> when {
                !isRenter -> "Only the renter can send a receipt"
                booking.paymentMethod != PaymentMethod.TRANSFER -> "This booking is paid in cash at pickup"
                status == BookingStatus.PAYMENT_SUBMITTED -> "A receipt is already waiting for the seller"
                status != BookingStatus.PENDING_PAYMENT -> "This booking can't take a receipt any more"
                isHoldOver(booking, now) -> "The hold has ended. Please book again."
                else -> null
            }

            BookingAction.VERIFY_PAYMENT, BookingAction.REJECT_PAYMENT -> when {
                !isSeller -> "Only the seller can check this payment"
                booking.paymentStatus == PaymentStatus.VERIFIED -> "This payment is already verified"
                status != BookingStatus.PAYMENT_SUBMITTED -> "There is no receipt waiting to be checked"
                else -> null
            }

            BookingAction.ACCEPT_CASH -> when {
                !isSeller -> "Only the seller can accept this booking"
                booking.paymentMethod != PaymentMethod.CASH -> "This booking is paid by transfer"
                status != BookingStatus.PENDING_PAYMENT -> "This booking was already handled"
                isHoldOver(booking, now) -> "The hold has ended"
                else -> null
            }

            // Policy: free cancellation any time before handover
            BookingAction.CANCEL -> when {
                !isRenter && !isSeller -> "This isn't your booking"
                status == BookingStatus.RENTED_OUT -> "The gear is already picked up, so it can't be cancelled"
                status !in listOf(BookingStatus.PENDING_PAYMENT, BookingStatus.PAYMENT_SUBMITTED, BookingStatus.CONFIRMED) ->
                    "This booking can't be cancelled"
                else -> null
            }

            BookingAction.HAND_OVER -> when {
                !isSeller -> "Only the seller records the handover"
                status != BookingStatus.CONFIRMED -> "Only confirmed bookings can be handed over"
                today < booking.pickupDate -> "Handover opens on the pickup day"
                else -> null
            }

            BookingAction.RECORD_RETURN -> when {
                !isSeller -> "Only the seller records the return"
                status != BookingStatus.RENTED_OUT -> "The gear isn't out on rent"
                else -> null
            }

            BookingAction.SETTLE_DEPOSIT -> when {
                !isSeller -> "Only the seller settles the deposit"
                status != BookingStatus.RETURNED -> "Record the return first"
                else -> null
            }

            BookingAction.MARK_REFUNDED -> when {
                !isSeller -> "Only the seller sends refunds"
                booking.paymentStatus != PaymentStatus.REFUND_PENDING -> "There is no refund waiting"
                else -> null
            }

            BookingAction.EXPIRE -> when {
                status != BookingStatus.PENDING_PAYMENT -> "Only unpaid bookings expire"
                !isHoldOver(booking, now) -> "The hold is still running"
                else -> null
            }
        }
    }

    // An unpaid booking stops holding gear once its time is up.
    // A booking with a receipt waiting keeps the gear until the seller decides.
    fun isHoldOver(booking: Rental, now: Long): Boolean =
        booking.status == BookingStatus.PENDING_PAYMENT &&
            booking.holdExpiresAt != null && now >= booking.holdExpiresAt

    fun holdsInventory(booking: Rental, now: Long): Boolean =
        booking.status in BookingStatus.HOLDING && !isHoldOver(booking, now)

    // Cancelling after money was sent means the seller owes a full refund (policy)
    fun paymentAfterCancel(paymentStatus: String): String = when (paymentStatus) {
        PaymentStatus.SUBMITTED, PaymentStatus.VERIFIED -> PaymentStatus.REFUND_PENDING
        else -> paymentStatus
    }

    // Overdue is worked out from the date, not saved
    fun isOverdue(booking: Rental, today: Long): Boolean =
        booking.status == BookingStatus.RENTED_OUT && today > booking.returnDate

    fun daysLate(booking: Rental, returnedOn: Long): Int {
        val late = ((returnedOn - booking.returnDate) / com.trailpack.app.util.DateUtil.DAY_MS).toInt()
        return if (late > 0) late else 0
    }
}
