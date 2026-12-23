package com.trailpack.app.ui.bookings

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.trailpack.app.R
import com.trailpack.app.data.model.BookingItem
import com.trailpack.app.data.model.Rental
import com.trailpack.app.data.model.SellerOrder
import com.trailpack.app.data.repository.ReturnForm
import com.trailpack.app.domain.BookingAction
import com.trailpack.app.domain.BookingRules
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.domain.PaymentMethod
import com.trailpack.app.util.DateUtil
import com.trailpack.app.util.Format
import com.trailpack.app.util.TripStatus
import com.trailpack.app.util.applySystemBarsPadding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// One screen for a booking, for both sides:
// the renter pays and can cancel, the seller checks payment, hands over and records the return.
// A button only shows when BookingRules allows that action for this person right now.
class BookingDetailActivity : AppCompatActivity() {

    private val viewModel: BookingDetailViewModel by viewModels()
    private var current: SellerOrder? = null
    private var items: List<BookingItem> = emptyList()
    private var openSheet: BottomSheetDialog? = null

    private val pickReceipt = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.pickReceipt(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_booking_detail)
        findViewById<View>(R.id.detailRoot).applySystemBarsPadding(bottom = false)
        findViewById<View>(R.id.bottomBar).applySystemBarsPadding(top = false)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        viewModel.start(intent.getIntExtra(EXTRA_BOOKING_ID, -1))

        viewModel.booking.observe(this) { order ->
            if (order == null) return@observe
            current = order
            showBooking(order)
            viewModel.refreshShortfall()
        }
        viewModel.items.observe(this) { list ->
            items = list
            showItems(list)
        }
        viewModel.seller.observe(this) { current?.let { showBooking(it) } }
        viewModel.shortfall.observe(this) { missing -> showShortfall(missing) }
        viewModel.receipts.observe(this) { list -> showReceipts(list) }
        viewModel.events.observe(this) { list -> showHistory(list) }
        viewModel.handover.observe(this) { showRecords() }
        viewModel.returnRecord.observe(this) {
            showRecords()
            current?.let { showBooking(it) }
        }

        viewModel.message.observe(this) { message ->
            if (message == null) return@observe
            showMessage(message)
            viewModel.messageShown()
        }

        findViewById<MaterialButton>(R.id.btnCancel).setOnClickListener { askReason(getString(R.string.cancel_booking), "Cancel booking") { viewModel.cancel(it) } }
    }

    // A sheet is its own window on top of this screen, so while one is open
    // the message has to be shown inside the sheet or nobody sees it
    private fun showMessage(message: String) {
        val button = openSheet?.takeIf { it.isShowing }?.findViewById<View>(R.id.btnSheetSubmit)
        val anchor = button ?: findViewById(R.id.bottomBar)
        Snackbar.make(anchor, message, Snackbar.LENGTH_LONG).setAnchorView(anchor).show()
    }

    private fun isSeller(b: Rental) = viewModel.myId == b.sellerId

    private fun allowed(action: BookingAction, b: Rental) =
        BookingRules.check(action, b, viewModel.myId, System.currentTimeMillis(), DateUtil.todayUtc()) == null

    // ----- Main card and buttons -----

    private fun showBooking(order: SellerOrder) {
        val b = order.rental
        val status = TripStatus.of(b)
        val seller = isSeller(b)
        findViewById<MaterialToolbar>(R.id.toolbar).title = "${b.reference} · ${if (seller) "Order" else "Trip"}"

        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        tvStatus.text = status.label
        tvStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, status.bgColor))
        tvStatus.setTextColor(ContextCompat.getColor(this, status.inkColor))

        val (headline, explain) = textFor(b, status, seller)
        findViewById<TextView>(R.id.tvHeadline).text = headline
        findViewById<TextView>(R.id.tvExplain).text = explain
        showPayInfo(b, status, seller)
        showPickup(b, seller)
        showPeople(order, seller)
        showMoney(b)
        showButtons(b, seller)
        showRecords()
    }

    private fun textFor(b: Rental, status: TripStatus, seller: Boolean): Pair<String, String> {
        val total = Format.money(b.totalDue)
        val holdLeft = b.holdExpiresAt?.let { timeLeft(it) } ?: ""
        return when (status) {
            TripStatus.AWAITING_PAYMENT ->
                if (seller) Pair("Waiting for $total", "The renter has $holdLeft to pay and send the receipt. The gear stays held until then.")
                else Pair("Pay $total to confirm", "Transfer to the seller and upload the receipt within $holdLeft. After that the gear is released.")
            TripStatus.AWAITING_SELLER ->
                if (seller) Pair("Accept this booking?", "The renter pays $total in cash at pickup. Accept within $holdLeft or it expires.")
                else Pair("Waiting for the seller", "You'll pay $total in cash at pickup. The seller has $holdLeft to accept.")
            TripStatus.IN_REVIEW ->
                if (seller) Pair("Check the payment", "Open your bank app and make sure $total arrived before you verify. A receipt alone is not proof.")
                else Pair("Receipt sent", "The seller is checking that the money arrived. The gear stays held for you.")
            TripStatus.CONFIRMED, TripStatus.READY ->
                if (seller) Pair("Get the gear ready", "Pickup on ${Format.date(b.pickupDate)}. Record the handover when the renter collects.")
                else Pair("You're booked", "Pick up on ${Format.date(b.pickupDate)} from ${b.pickupName}.")
            TripStatus.ON_TRIP, TripStatus.RETURN_DUE ->
                Pair("Out on rent", "Due back on ${Format.date(b.returnDate)}.")
            TripStatus.OVERDUE -> {
                val late = BookingRules.daysLate(b, DateUtil.todayUtc())
                Pair("$late ${if (late == 1) "day" else "days"} late", "The gear was due back on ${Format.date(b.returnDate)}. It stays blocked for other renters until it's returned.")
            }
            TripStatus.DEPOSIT_PENDING -> {
                val back = viewModel.returnRecord.value?.refundAmount?.let { Format.money(it) } ?: "the deposit"
                if (seller) Pair("Return $back", "Send the renter $back of the deposit, then mark it as returned.")
                else Pair("Gear returned", "The seller will send $back back to you.")
            }
            TripStatus.COMPLETED -> Pair("All done", "This booking is closed.")
            TripStatus.REFUND_PENDING ->
                if (seller) Pair("Refund $total", "The booking was cancelled after payment. Send the full refund, then mark it as refunded.")
                else Pair("Refund on the way", "The seller owes you a full refund of $total.")
            TripStatus.CANCELLED -> Pair("Cancelled", b.cancelReason?.takeIf { it.isNotBlank() } ?: "This booking was cancelled.")
            TripStatus.EXPIRED -> Pair("Expired", "It wasn't paid in time, so the gear was released. If you already paid, contact the seller for a refund and book again.")
        }
    }

    // Bank details, only while the renter still has to pay by transfer
    private fun showPayInfo(b: Rental, status: TripStatus, seller: Boolean) {
        val ll = findViewById<LinearLayout>(R.id.llPayInfo)
        ll.removeAllViews()
        val profile = viewModel.seller.value
        if (seller || status != TripStatus.AWAITING_PAYMENT || b.paymentMethod != PaymentMethod.TRANSFER || profile == null) return
        addRow(ll, "Bank", profile.bankName)
        addRow(ll, "Account name", profile.accountName)
        addRow(ll, "Account no.", profile.accountNumber)
        addRow(ll, "Reference", b.reference)
    }

    private fun showPickup(b: Rental, seller: Boolean) {
        val ll = findViewById<LinearLayout>(R.id.llPickup)
        ll.removeAllViews()
        addRow(ll, "Place", b.pickupName)
        // The exact address is shared once the booking is confirmed
        val canSeeExact = seller || b.status in listOf(BookingStatus.CONFIRMED, BookingStatus.RENTED_OUT, BookingStatus.RETURNED, BookingStatus.COMPLETED)
        addRow(ll, "Address", if (canSeeExact) b.pickupAddress else "Shown after the booking is confirmed")
        if (b.pickupInstructions.isNotBlank() && canSeeExact) addRow(ll, "Notes", b.pickupInstructions)
        addRow(ll, "Dates", Format.dateRange(b.pickupDate, b.returnDate) + " · " + Format.nights(b.nights))
        addRow(ll, "Campsite", b.campsiteName)

        val btnMap = findViewById<MaterialButton>(R.id.btnMap)
        btnMap.visibility = if (canSeeExact) View.VISIBLE else View.GONE
        btnMap.setOnClickListener {
            val label = Uri.encode(b.pickupName)
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${b.pickupLat},${b.pickupLng}?q=${b.pickupLat},${b.pickupLng}($label)")))
        }
    }

    private fun showPeople(order: SellerOrder, seller: Boolean) {
        val b = order.rental
        findViewById<TextView>(R.id.titlePeople).text = if (seller) "Renter" else "Seller"
        val ll = findViewById<LinearLayout>(R.id.llPeople)
        ll.removeAllViews()
        val btnCall = findViewById<MaterialButton>(R.id.btnCall)
        if (seller) {
            addRow(ll, "Name", order.renterName)
            addRow(ll, "Phone", order.renterPhone)
            btnCall.visibility = View.VISIBLE
            btnCall.setOnClickListener { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.renterPhone}"))) }
        } else {
            addRow(ll, "Shop", b.sellerName)
            btnCall.visibility = View.GONE
        }
    }

    private fun showItems(list: List<BookingItem>) {
        val b = current?.rental ?: return
        val ll = findViewById<LinearLayout>(R.id.llItems)
        ll.removeAllViews()
        for (item in list) {
            addRow(ll, "${item.quantity} × ${item.gearName}", Format.money(item.pricePerNight * item.quantity * b.nights))
        }
    }

    private fun showMoney(b: Rental) {
        val ll = findViewById<LinearLayout>(R.id.llMoney)
        ll.removeAllViews()
        addRow(ll, "Rent", Format.money(b.rentalTotal))
        addRow(ll, "Deposit", Format.money(b.depositTotal))
        if (b.extraCharges > 0) addRow(ll, "Other charges", Format.money(b.extraCharges))
        addRow(ll, "Total", Format.money(b.totalDue), bold = true)
        addRow(ll, "Method", if (b.paymentMethod == PaymentMethod.CASH) "Cash at pickup" else "Bank transfer or DuitNow")
        addRow(ll, "Payment", Format.statusWords(b.paymentStatus))
        addRow(ll, "Deposit status", Format.statusWords(b.depositStatus))
    }

    private fun showButtons(b: Rental, seller: Boolean) {
        val primary = findViewById<MaterialButton>(R.id.btnPrimary)
        val secondary = findViewById<MaterialButton>(R.id.btnSecondary)
        secondary.visibility = View.GONE
        primary.visibility = View.VISIBLE

        when {
            !seller && allowed(BookingAction.SUBMIT_RECEIPT, b) -> {
                primary.text = if (b.paymentStatus == com.trailpack.app.domain.PaymentStatus.REJECTED) "Send a new receipt" else "Upload receipt"
                primary.setOnClickListener { openReceiptSheet(b) }
            }
            seller && allowed(BookingAction.VERIFY_PAYMENT, b) -> {
                primary.text = "Money received"
                primary.setOnClickListener { confirm("Verify this payment?", "Only verify after you see ${Format.money(b.totalDue)} in your bank account.", "Verify") { viewModel.verify() } }
                secondary.visibility = View.VISIBLE
                secondary.text = "Reject"
                secondary.setOnClickListener { askReason("Reject receipt", "Reject") { viewModel.reject(it) } }
            }
            seller && allowed(BookingAction.ACCEPT_CASH, b) -> {
                primary.text = "Accept booking"
                primary.setOnClickListener { viewModel.acceptCash() }
            }
            seller && allowed(BookingAction.HAND_OVER, b) -> {
                primary.text = "Hand over gear"
                primary.setOnClickListener { openHandoverSheet(b) }
            }
            seller && allowed(BookingAction.RECORD_RETURN, b) -> {
                primary.text = "Record return"
                primary.setOnClickListener { openReturnSheet(b) }
            }
            seller && allowed(BookingAction.SETTLE_DEPOSIT, b) -> {
                primary.text = "Deposit returned"
                primary.setOnClickListener { confirm("Deposit returned?", "Mark this only after you've sent the money back to the renter.", "Yes, returned") { viewModel.settleDeposit() } }
            }
            seller && allowed(BookingAction.MARK_REFUNDED, b) -> {
                primary.text = "Refund sent"
                primary.setOnClickListener { confirm("Refund sent?", "Mark this only after you've sent ${Format.money(b.totalDue)} back to the renter.", "Yes, sent") { viewModel.markRefunded() } }
            }
            else -> primary.visibility = View.GONE
        }
        findViewById<View>(R.id.bottomBar).visibility = if (primary.visibility == View.VISIBLE) View.VISIBLE else View.GONE

        val btnCancel = findViewById<MaterialButton>(R.id.btnCancel)
        btnCancel.visibility = if (allowed(BookingAction.CANCEL, b)) View.VISIBLE else View.GONE
        btnCancel.text = if (seller) getString(R.string.cancel_order) else getString(R.string.cancel_booking)
    }

    private fun showShortfall(missing: Int) {
        val card = findViewById<View>(R.id.cardWarning)
        val b = current?.rental
        if (missing <= 0 || b == null || !isSeller(b)) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE
        findViewById<TextView>(R.id.tvWarning).text =
            "$missing ${if (missing == 1) "unit isn't" else "units aren't"} free for these dates: an earlier renter is late or units are out of service. Sort it out with the renter before pickup."
    }

    private fun showReceipts(list: List<com.trailpack.app.data.model.PaymentReceipt>) {
        val ll = findViewById<LinearLayout>(R.id.llReceipts)
        ll.removeAllViews()
        val visible = list.isNotEmpty()
        findViewById<View>(R.id.cardReceipts).visibility = if (visible) View.VISIBLE else View.GONE
        findViewById<View>(R.id.titleReceipts).visibility = if (visible) View.VISIBLE else View.GONE
        for (r in list) {
            val label = "${Format.dateTime(r.submittedAt)} · ref ${r.reference}"
            val value = "${Format.money(r.amount)} · ${Format.statusWords(r.status)}"
            val row = addRow(ll, label, value)
            row.setOnClickListener { showReceiptImage(r.filePath) }
            if (r.rejectReason != null) addRow(ll, "Why rejected", r.rejectReason)
            current?.rental?.let { b ->
                if (r.amount != b.totalDue) addRow(ll, "Note", "Amount differs from ${Format.money(b.totalDue)}")
            }
        }
    }

    private fun showRecords() {
        val ll = findViewById<LinearLayout>(R.id.llRecords)
        ll.removeAllViews()
        val handover = viewModel.handover.value
        val inspection = viewModel.returnRecord.value
        if (handover != null) {
            addRow(ll, "Handed over", Format.dateTime(handover.at))
            addRow(ll, "Condition", handover.condition.ifBlank { "-" })
            addRow(ll, "Accessories", handover.accessories.ifBlank { "-" })
            if (handover.cashReceived) addRow(ll, "Cash", "Received at pickup")
        }
        if (inspection != null) {
            addRow(ll, "Returned", Format.dateTime(inspection.returnedAt) + if (inspection.daysLate > 0) " (${inspection.daysLate} days late)" else "")
            addRow(ll, "Condition", Format.statusWords(inspection.condition))
            if (inspection.missingItems.isNotBlank()) addRow(ll, "Missing", inspection.missingItems)
            if (inspection.notes.isNotBlank()) addRow(ll, "Notes", inspection.notes)
            addRow(ll, "Kept from deposit", Format.money(inspection.deduction))
            if (inspection.deductionReason.isNotBlank()) addRow(ll, "Reason", inspection.deductionReason)
            addRow(ll, "Deposit back", Format.money(inspection.refundAmount))
            if (inspection.unitsOutOfService > 0) addRow(ll, "Out of service", "${inspection.unitsOutOfService} units")
        }
        val visible = handover != null || inspection != null
        findViewById<View>(R.id.cardRecords).visibility = if (visible) View.VISIBLE else View.GONE
        findViewById<View>(R.id.titleRecords).visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun showHistory(list: List<com.trailpack.app.data.model.BookingEvent>) {
        val ll = findViewById<LinearLayout>(R.id.llHistory)
        ll.removeAllViews()
        for (e in list) {
            val who = when (e.actor) { "RENTER" -> "Renter"; "SELLER" -> "Seller"; else -> "TrailPack" }
            val label = "${Format.dateTime(e.at)} · $who"
            addRow(ll, label, Format.actionWords(e.action))
        }
    }

    // ----- Sheets and dialogs -----

    private fun openReceiptSheet(b: Rental) {
        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.sheet_receipt, null)
        sheet.setContentView(view)

        val etAmount = view.findViewById<TextInputEditText>(R.id.etAmount)
        etAmount.setText(Format.plain(b.totalDue))
        val ivReceipt = view.findViewById<ImageView>(R.id.ivReceipt)
        val placeholder = view.findViewById<View>(R.id.receiptPlaceholder)
        view.findViewById<View>(R.id.cardReceipt).setOnClickListener {
            pickReceipt.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        val observer = androidx.lifecycle.Observer<com.trailpack.app.util.SavedReceipt?> { saved ->
            ivReceipt.visibility = if (saved != null) View.VISIBLE else View.GONE
            placeholder.visibility = if (saved != null) View.GONE else View.VISIBLE
            if (saved != null) com.trailpack.app.util.GearImages.load(ivReceipt, saved.path, maxSize = 800)
        }
        viewModel.pickedReceipt.observe(this, observer)

        view.findViewById<MaterialButton>(R.id.btnSheetSubmit).setOnClickListener {
            val reference = view.findViewById<TextInputEditText>(R.id.etReference).text.toString()
            val amount = etAmount.text.toString().toDoubleOrNull()
            val send = { viewModel.submitReceipt(reference, amount) { sheet.dismiss() } }
            // Wrong amount: allowed, but the renter must confirm and the seller sees a note
            if (amount != null && amount != b.totalDue) {
                confirm("Amount is different", "You owe ${Format.money(b.totalDue)} but entered ${Format.money(amount)}. The seller may reject it. Send anyway?", "Send") { send() }
            } else {
                send()
            }
        }
        sheet.setOnDismissListener {
            viewModel.pickedReceipt.removeObserver(observer)
        }
        openFully(sheet, view)
    }

    private fun openHandoverSheet(b: Rental) {
        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.sheet_handover, null)
        sheet.setContentView(view)
        val cbCash = view.findViewById<MaterialCheckBox>(R.id.cbCash)
        val needsCash = b.paymentMethod == PaymentMethod.CASH && b.paymentStatus != com.trailpack.app.domain.PaymentStatus.VERIFIED
        cbCash.visibility = if (needsCash) View.VISIBLE else View.GONE
        cbCash.text = "I received ${Format.money(b.totalDue)} in cash"
        view.findViewById<MaterialButton>(R.id.btnSheetSubmit).setOnClickListener {
            viewModel.handOver(
                view.findViewById<TextInputEditText>(R.id.etCondition).text.toString(),
                view.findViewById<TextInputEditText>(R.id.etAccessories).text.toString(),
                cbCash.isChecked
            ) { sheet.dismiss() }
        }
        openFully(sheet, view)
    }

    private fun openReturnSheet(b: Rental) {
        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.sheet_return, null)
        sheet.setContentView(view)

        val late = BookingRules.daysLate(b, DateUtil.todayUtc())
        if (late > 0) {
            view.findViewById<TextView>(R.id.tvSheetSub).text =
                "Returned $late ${if (late == 1) "day" else "days"} late. Inspect the gear before settling the deposit of ${Format.money(b.depositTotal)}."
        }

        // One stepper per item for units that came back broken
        val counts = mutableMapOf<Int, Int>()
        val llUnits = view.findViewById<LinearLayout>(R.id.llUnits)
        for (item in items) {
            counts[item.gearId] = 0
            val row = layoutInflater.inflate(R.layout.item_unit_stepper, llUnits, false)
            row.findViewById<TextView>(R.id.tvUnitName).text = item.gearName
            val tvQty = row.findViewById<TextView>(R.id.tvQty)
            tvQty.text = "0"
            row.findViewById<ImageButton>(R.id.btnPlus).setOnClickListener {
                val n = (counts[item.gearId] ?: 0)
                if (n < item.quantity) { counts[item.gearId] = n + 1; tvQty.text = (n + 1).toString() }
            }
            row.findViewById<ImageButton>(R.id.btnMinus).setOnClickListener {
                val n = (counts[item.gearId] ?: 0)
                if (n > 0) { counts[item.gearId] = n - 1; tvQty.text = (n - 1).toString() }
            }
            llUnits.addView(row)
        }

        val etDeduction = view.findViewById<TextInputEditText>(R.id.etDeduction)
        etDeduction.setText("0")
        view.findViewById<MaterialButton>(R.id.btnSheetSubmit).setOnClickListener {
            val condition = when (view.findViewById<ChipGroup>(R.id.chipCondition).checkedChipId) {
                R.id.chipDamaged -> "DAMAGED"
                R.id.chipMissing -> "MISSING_PARTS"
                else -> "GOOD"
            }
            val form = ReturnForm(
                condition = condition,
                missingItems = view.findViewById<TextInputEditText>(R.id.etMissing).text.toString(),
                notes = view.findViewById<TextInputEditText>(R.id.etNotes).text.toString(),
                deduction = etDeduction.text.toString().toDoubleOrNull() ?: -1.0,
                deductionReason = view.findViewById<TextInputEditText>(R.id.etReason).text.toString(),
                unitsOutOfService = counts.toMap()
            )
            viewModel.recordReturn(form) { sheet.dismiss() }
        }
        openFully(sheet, view)
    }

    // Open the sheet all the way and keep its button above the gesture bar
    private fun openFully(sheet: BottomSheetDialog, content: View) {
        content.applySystemBarsPadding(top = false)
        sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        openSheet = sheet
        sheet.show()
    }

    private fun askReason(title: String, button: String, onReason: (String) -> Unit) {
        val view = layoutInflater.inflate(R.layout.dialog_reason, null)
        val et = view.findViewById<TextInputEditText>(R.id.etReasonInput)
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(view)
            .setNegativeButton(R.string.keep_it, null)
            .setPositiveButton(button) { _, _ -> onReason(et.text.toString()) }
            .show()
    }

    private fun confirm(title: String, message: String, button: String, onYes: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton(R.string.keep_it, null)
            .setPositiveButton(button) { _, _ -> onYes() }
            .show()
    }

    private fun showReceiptImage(path: String) {
        val image = ImageView(this)
        image.adjustViewBounds = true
        com.trailpack.app.util.GearImages.load(image, path, maxSize = 1080)
        MaterialAlertDialogBuilder(this).setView(image).setPositiveButton(R.string.close, null).show()
    }

    // ----- Small helpers -----

    private fun addRow(parent: LinearLayout, label: String, value: String, bold: Boolean = false): View {
        val row = layoutInflater.inflate(R.layout.view_summary_row, parent, false)
        row.findViewById<TextView>(R.id.tvRowLabel).apply {
            text = label
            setTextColor(ContextCompat.getColor(this@BookingDetailActivity, R.color.muted))
        }
        row.findViewById<TextView>(R.id.tvRowValue).apply {
            text = value
            maxWidth = (resources.displayMetrics.widthPixels * 0.55).toInt()
            textAlignment = View.TEXT_ALIGNMENT_VIEW_END
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        parent.addView(row)
        return row
    }

    private fun timeLeft(until: Long): String {
        val minutes = ((until - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
        val hours = minutes / 60
        return if (hours > 0) "${hours}h ${minutes % 60}m" else "${minutes}m"
    }

    companion object {
        const val EXTRA_BOOKING_ID = "booking_id"
    }
}
