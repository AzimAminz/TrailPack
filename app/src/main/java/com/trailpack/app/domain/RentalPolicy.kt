package com.trailpack.app.domain

// Business numbers in one place. Change them here and every rule follows.
// Values marked "default" were not decided by the business yet (see docs/AUDIT.md).
object RentalPolicy {

    // How long unpaid gear stays reserved after booking (default)
    const val HOLD_HOURS = 24L

    // Days kept free after a return for cleaning and checking (default: none)
    const val BUFFER_DAYS = 0

    // Longest booking allowed (default)
    const val MAX_NIGHTS = 30

    // Receipt photos bigger than this are refused
    const val MAX_RECEIPT_BYTES = 5L * 1024 * 1024

    // Cancellation (decided): free cancellation with a full refund of rent and deposit
    // at any time before the gear is handed over. No cancellation after pickup.
}
