package com.trailpack.app.domain

// All status values are saved as plain text in Room, so they are easy to read in the database.

// The life of a booking. See BookingRules for which moves are allowed.
object BookingStatus {
    const val PENDING_PAYMENT = "PENDING_PAYMENT"     // created, gear held, waiting for payment
    const val PAYMENT_SUBMITTED = "PAYMENT_SUBMITTED" // renter uploaded a receipt, seller must check it
    const val CONFIRMED = "CONFIRMED"                 // paid (or cash accepted), waiting for pickup
    const val RENTED_OUT = "RENTED_OUT"               // seller handed the gear over
    const val RETURNED = "RETURNED"                   // gear is back, deposit not settled yet
    const val COMPLETED = "COMPLETED"                 // deposit settled, nothing left to do
    const val CANCELLED = "CANCELLED"
    const val EXPIRED = "EXPIRED"                     // hold ran out before payment

    // These still take up inventory. RENTED_OUT keeps holding the gear even after the end date
    // (an overdue item is still physically with the renter).
    val HOLDING = listOf(PENDING_PAYMENT, PAYMENT_SUBMITTED, CONFIRMED, RENTED_OUT)
}

// Money is tracked apart from the booking, so "receipt uploaded" never means "paid".
object PaymentStatus {
    const val UNPAID = "UNPAID"
    const val SUBMITTED = "SUBMITTED"           // receipt uploaded, not checked yet
    const val VERIFIED = "VERIFIED"             // seller saw the money arrive (or took the cash)
    const val REJECTED = "REJECTED"             // receipt was wrong, renter can send a new one
    const val EXPIRED = "EXPIRED"
    const val REFUND_PENDING = "REFUND_PENDING" // booking cancelled after money was sent
    const val REFUNDED = "REFUNDED"
}

object PaymentMethod {
    const val TRANSFER = "TRANSFER" // bank transfer or DuitNow, with a receipt
    const val CASH = "CASH"         // paid in cash at pickup
}

// The security deposit is settled after the return inspection
object DepositStatus {
    const val NOT_PAID = "NOT_PAID"
    const val HELD = "HELD"
    const val REFUND_PENDING = "REFUND_PENDING"
    const val REFUNDED = "REFUNDED"
    const val KEPT = "KEPT"         // whole deposit deducted for damage or loss
}

// Who did something. There is no admin in TrailPack, only renters, sellers and the app itself.
object Actor {
    const val RENTER = "RENTER"
    const val SELLER = "SELLER"
    const val SYSTEM = "SYSTEM"
}
