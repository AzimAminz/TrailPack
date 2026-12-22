package com.trailpack.app

import com.trailpack.app.domain.Availability
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.domain.UnitHold
import com.trailpack.app.util.DateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AvailabilityTest {

    private fun dec(day: Int) = DateUtil.isoToUtc("2026-12-" + day.toString().padStart(2, '0'))

    @Test
    fun singleUnit_overlapIsBlocked() {
        // Customer A has the camera 20–25 Dec. B wants 23–27 Dec.
        val holds = listOf(UnitHold(dec(20), dec(25), 1))
        assertEquals(0, Availability.unitsFree(1, holds, dec(23), dec(27)))
    }

    @Test
    fun singleUnit_nextRenterCanStartOnReturnDay() {
        // [start, end): A returns on the 25th, so C can pick up on the 25th
        val holds = listOf(UnitHold(dec(20), dec(25), 1))
        assertEquals(1, Availability.unitsFree(1, holds, dec(25), dec(27)))
    }

    @Test
    fun multiUnit_onlyThreeLeftForCustomerC() {
        // 10 chairs. A: 20–25 x4, B: 22–27 x3. C wants 23–26.
        val holds = listOf(UnitHold(dec(20), dec(25), 4), UnitHold(dec(22), dec(27), 3))
        assertEquals(3, Availability.unitsFree(10, holds, dec(23), dec(26)))
    }

    @Test
    fun multiUnit_bookingsThatDoNotShareDaysDoNotAddUp() {
        // 4 on 20–22 and 4 on 23–25 never meet, so 6 are free for 20–25
        val holds = listOf(UnitHold(dec(20), dec(22), 4), UnitHold(dec(23), dec(25), 4))
        assertEquals(6, Availability.unitsFree(10, holds, dec(20), dec(25)))
    }

    @Test
    fun overdueItemKeepsHoldingPastItsEndDate() {
        val today = dec(27)
        val end = Availability.effectiveEnd(BookingStatus.RENTED_OUT, dec(25), today)
        val holds = listOf(UnitHold(dec(20), end, 1))
        assertEquals(0, Availability.unitsFree(1, holds, dec(27), dec(28)))
    }

    @Test
    fun dates_areChecked() {
        val today = dec(22)
        assertNotNull(Availability.checkDates(dec(21), dec(23), today)) // in the past
        assertNotNull(Availability.checkDates(dec(24), dec(24), today)) // zero nights
        assertNull(Availability.checkDates(dec(22), dec(23), today))
    }
}
