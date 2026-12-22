package com.trailpack.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// Turns numbers and dates into text for the screen
object Format {

    private val locale = Locale.UK

    // 25.0 -> "RM 25", 25.5 -> "RM 25.50"
    fun money(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            "RM " + String.format(locale, "%,.0f", amount)
        } else {
            "RM " + String.format(locale, "%,.2f", amount)
        }
    }

    private fun utcFormat(pattern: String): SimpleDateFormat {
        val format = SimpleDateFormat(pattern, locale)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format
    }

    // "Fri, 26 Dec"
    fun date(utcMillis: Long): String = utcFormat("EEE, d MMM").format(Date(utcMillis))

    // "Fri, 26 Dec – Sun, 28 Dec"
    fun dateRange(start: Long, end: Long): String = date(start) + " – " + date(end)

    // "Fri" from "2026-12-26"
    fun dayName(isoDate: String): String = utcFormat("EEE").format(Date(DateUtil.isoToUtc(isoDate)))

    fun nights(count: Int): String = if (count == 1) "1 night" else "$count nights"

    // "Aina Natasha" -> "AN"
    fun initials(name: String): String = name.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }

    fun items(count: Int): String = if (count == 1) "1 item" else "$count items"

    // "22 Dec, 3:05 PM" in the phone's own time zone (for events, not trip days)
    fun dateTime(millis: Long): String = SimpleDateFormat("d MMM, h:mm a", locale).format(Date(millis))

    // 120.0 -> "120", 120.5 -> "120.50" (for pre-filling number fields)
    fun plain(amount: Double): String =
        if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(Locale.US, "%.2f", amount)

    // "REFUND_PENDING" -> "Refund pending"
    fun statusWords(code: String): String =
        code.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

    // Booking history line for each action stored in booking_events
    fun actionWords(action: String): String = when (action) {
        "CREATED" -> "Booking made"
        "SUBMIT_RECEIPT" -> "Receipt sent"
        "VERIFY_PAYMENT" -> "Payment verified"
        "REJECT_PAYMENT" -> "Receipt rejected"
        "ACCEPT_CASH" -> "Accepted, cash at pickup"
        "CANCEL" -> "Cancelled"
        "HAND_OVER" -> "Gear handed over"
        "RECORD_RETURN" -> "Gear returned"
        "SETTLE_DEPOSIT" -> "Deposit returned"
        "MARK_REFUNDED" -> "Refund sent"
        "EXPIRE" -> "Hold expired"
        else -> statusWords(action)
    }
}
