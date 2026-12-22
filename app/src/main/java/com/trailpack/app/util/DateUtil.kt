package com.trailpack.app.util

import java.util.Calendar
import java.util.TimeZone

// Dates from the date picker are UTC midnight in milliseconds.
// These helpers keep all date maths in one place.
object DateUtil {

    const val DAY_MS = 24L * 60 * 60 * 1000

    // Today's date as UTC midnight, so we can compare with picker dates
    fun todayUtc(): Long {
        val local = Calendar.getInstance()
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        return utc.timeInMillis
    }

    fun nightsBetween(start: Long, end: Long): Int = ((end - start) / DAY_MS).toInt()

    // 9:00 am (phone time) on the day before the return date
    fun reminderTimeFor(returnDateUtc: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.timeInMillis = returnDateUtc - DAY_MS

        val local = Calendar.getInstance()
        local.clear()
        local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 9, 0)
        return local.timeInMillis
    }

    // "2026-12-26" -> UTC millis
    fun isoToUtc(iso: String): Long {
        val parts = iso.split("-")
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        return utc.timeInMillis
    }
}
