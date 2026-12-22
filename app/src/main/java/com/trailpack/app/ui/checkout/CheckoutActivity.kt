package com.trailpack.app.ui.checkout

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.util.Pair
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.trailpack.app.R
import com.trailpack.app.data.model.CartLine
import com.trailpack.app.domain.PaymentMethod
import com.trailpack.app.ui.bookings.BookingDetailActivity
import com.trailpack.app.ui.common.CampsitePicker
import com.trailpack.app.util.DateUtil
import com.trailpack.app.util.Format
import com.trailpack.app.util.PriceCalculator
import com.trailpack.app.util.WeatherHelper
import com.trailpack.app.util.applySystemBarsPadding

class CheckoutActivity : AppCompatActivity() {

    private val viewModel: CheckoutViewModel by viewModels()
    private var currentLines: List<CartLine> = emptyList()

    private lateinit var tvDates: TextView
    private lateinit var btnConfirm: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_checkout)
        findViewById<View>(R.id.checkoutRoot).applySystemBarsPadding(bottom = false)
        findViewById<View>(R.id.bottomBar).applySystemBarsPadding(top = false)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        tvDates = findViewById(R.id.tvDates)
        btnConfirm = findViewById(R.id.btnConfirm)

        // Campsite row
        val tvCampsite = findViewById<TextView>(R.id.tvCampsite)
        viewModel.campsite.observe(this) { tvCampsite.text = it.fullName }
        findViewById<View>(R.id.rowCampsite).setOnClickListener {
            CampsitePicker.show(this, viewModel.campsite.value) { viewModel.chooseCampsite(it) }
        }

        // Dates row
        findViewById<View>(R.id.rowDates).setOnClickListener { openDatePicker() }
        viewModel.dates.observe(this) { range ->
            if (range != null) {
                tvDates.text = Format.dateRange(range.first, range.second)
                findViewById<TextView>(R.id.tvDatesLabel).text =
                    getString(R.string.dates) + " · " + Format.nights(viewModel.nights())
            }
            showSummary()
        }

        viewModel.tripForecast.observe(this) { day -> showTripWeather(day) }

        viewModel.lines.observe(this) { lines ->
            currentLines = lines
            showSummary()
        }

        btnConfirm.setOnClickListener { confirm() }

        // Booked: go straight to the booking page, where the renter pays or waits for the seller
        viewModel.bookedId.observe(this) { id ->
            val intent = Intent(this, BookingDetailActivity::class.java)
            intent.putExtra(BookingDetailActivity.EXTRA_BOOKING_ID, id)
            startActivity(intent)
            finish()
        }

        // Refused: say why and let them change the dates or the bag
        viewModel.error.observe(this) { reason ->
            if (reason == null) return@observe
            btnConfirm.isEnabled = true
            Snackbar.make(btnConfirm, reason, Snackbar.LENGTH_LONG).setAnchorView(R.id.bottomBar).show()
            viewModel.errorShown()
        }
    }

    private fun openDatePicker() {
        // Only allow dates from today onwards
        val constraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointForward.from(DateUtil.todayUtc()))
            .build()

        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText(R.string.pick_dates)
            .setCalendarConstraints(constraints)
            .setSelection(viewModel.dates.value?.let { Pair(it.first, it.second) })
            .build()

        picker.addOnPositiveButtonClickListener { selection ->
            val start = selection.first
            val end = selection.second
            if (start == null || end == null) return@addOnPositiveButtonClickListener

            if (DateUtil.nightsBetween(start, end) < 1) {
                Snackbar.make(btnConfirm, "Pick at least one night, the return day comes after pickup.", Snackbar.LENGTH_LONG).show()
            } else {
                viewModel.chooseDates(start, end)
            }
        }
        picker.show(supportFragmentManager, "date_range")
    }

    private fun showTripWeather(day: com.trailpack.app.data.repository.DayForecast?) {
        val box = findViewById<View>(R.id.boxTripWeather)
        val tv = findViewById<TextView>(R.id.tvTripWeather)
        val icon = findViewById<ImageView>(R.id.ivTripWeather)
        box.visibility = View.VISIBLE

        if (day == null) {
            icon.setImageResource(R.drawable.ic_calendar_month)
            tv.text = getString(R.string.forecast_not_yet)
        } else {
            icon.setImageResource(WeatherHelper.iconFor(day.weatherCode))
            tv.text = "${WeatherHelper.describe(day.weatherCode)}, ${day.maxTemp}° / ${day.minTemp}°, " +
                "${day.rainChance}% chance of rain"
        }
    }

    // Draw every line of the price summary
    private fun showSummary() {
        val nights = viewModel.nights()
        val nightsForPrice = if (nights == 0) 1 else nights

        val llLines = findViewById<LinearLayout>(R.id.llLines)
        llLines.removeAllViews()
        for (line in currentLines) {
            val label = "${line.quantity} × ${line.name}"
            val amount = line.pricePerNight * line.quantity * nightsForPrice
            addRow(llLines, label, Format.money(amount), muted = false)
        }

        val rent = PriceCalculator.rentalTotal(currentLines, nightsForPrice)
        val deposit = PriceCalculator.depositTotal(currentLines)

        val llTotals = findViewById<LinearLayout>(R.id.llTotals)
        llTotals.removeAllViews()
        val rentLabel = if (nights == 0) "Rent for 1 night" else "Rent for ${Format.nights(nights)}"
        currentLines.firstOrNull()?.let { first ->
            addRow(llTotals, "Pickup", "${first.sellerName}, ${first.pickupArea}", muted = true)
        }
        addRow(llTotals, rentLabel, Format.money(rent), muted = true)
        addRow(llTotals, "Deposit, back on return", Format.money(deposit), muted = true)

        findViewById<TextView>(R.id.tvTotal).text = Format.money(rent + deposit)
    }

    private fun addRow(parent: LinearLayout, label: String, value: String, muted: Boolean) {
        val row = layoutInflater.inflate(R.layout.view_summary_row, parent, false)
        val color = ContextCompat.getColor(this, if (muted) R.color.muted else R.color.ink)
        row.findViewById<TextView>(R.id.tvRowLabel).apply { text = label; setTextColor(color) }
        row.findViewById<TextView>(R.id.tvRowValue).apply { text = value; setTextColor(color) }
        parent.addView(row)
    }

    private fun confirm() {
        if (viewModel.dates.value == null) {
            Snackbar.make(btnConfirm, R.string.choose_dates_first, Snackbar.LENGTH_SHORT).show()
            openDatePicker()
            return
        }
        val payment = if (findViewById<RadioGroup>(R.id.rgPayment).checkedRadioButtonId == R.id.rbQr) {
            PaymentMethod.TRANSFER
        } else {
            PaymentMethod.CASH
        }
        btnConfirm.isEnabled = false
        viewModel.confirmBooking(payment)
    }
}
