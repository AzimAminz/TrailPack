package com.trailpack.app.domain

import com.trailpack.app.util.DateUtil

// One existing booking line that uses some units of a listing.
// Dates are UTC midnight millis and the period is [start, end): the gear is
// free again on the end date (plus the buffer days).
data class UnitHold(val start: Long, val end: Long, val quantity: Int)

object Availability {

    // Checks the dates themselves. Returns an error message, or null if they are fine.
    fun checkDates(start: Long, end: Long, today: Long): String? {
        val nights = DateUtil.nightsBetween(start, end)
        return when {
            start < today -> "The pickup date has already passed"
            end <= start -> "The return date must be after the pickup date"
            nights > RentalPolicy.MAX_NIGHTS -> "Bookings can be up to ${RentalPolicy.MAX_NIGHTS} nights"
            else -> null
        }
    }

    // The highest number of units already taken on any single day of [start, end).
    // We look day by day, because two bookings only clash on the days they share.
    fun maxUnitsTaken(holds: List<UnitHold>, start: Long, end: Long): Int {
        var highest = 0
        var day = start
        while (day < end) {
            var taken = 0
            for (hold in holds) {
                val holdEnd = hold.end + RentalPolicy.BUFFER_DAYS * DateUtil.DAY_MS
                if (hold.start <= day && day < holdEnd) taken += hold.quantity
            }
            if (taken > highest) highest = taken
            day += DateUtil.DAY_MS
        }
        return highest
    }

    // How many units are still free for the whole of [start, end)
    fun unitsFree(usableUnits: Int, holds: List<UnitHold>, start: Long, end: Long): Int {
        val free = usableUnits - maxUnitsTaken(holds, start, end)
        return if (free < 0) 0 else free
    }

    // A booking still out with the renter keeps the gear until it really comes back,
    // so an overdue item is never shown as free to the next renter.
    fun effectiveEnd(status: String, end: Long, today: Long): Long =
        if (status == BookingStatus.RENTED_OUT && today >= end) today + DateUtil.DAY_MS else end
}
