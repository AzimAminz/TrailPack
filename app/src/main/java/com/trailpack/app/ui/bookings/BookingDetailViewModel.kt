package com.trailpack.app.ui.bookings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.BookingEvent
import com.trailpack.app.data.model.BookingItem
import com.trailpack.app.data.model.Handover
import com.trailpack.app.data.model.PaymentReceipt
import com.trailpack.app.data.model.ReturnInspection
import com.trailpack.app.data.model.SellerOrder
import com.trailpack.app.data.model.SellerProfile
import com.trailpack.app.data.repository.BookingRepository
import com.trailpack.app.data.repository.Outcome
import com.trailpack.app.data.repository.ReturnForm
import com.trailpack.app.data.repository.SellerRepository
import com.trailpack.app.prefs.SessionManager
import com.trailpack.app.util.ReceiptStore
import com.trailpack.app.util.SavedReceipt
import com.trailpack.app.work.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// One booking, seen by its renter or its seller. The screen decides what to show
// from who is looking; every change still goes through BookingRepository.
class BookingDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = BookingRepository(db)
    private val sellerRepository = SellerRepository(db)
    val myId = SessionManager(application).getUserId()

    private var bookingId = -1
    lateinit var booking: LiveData<SellerOrder?>
        private set

    // Made once in start(), so the screen and .value always look at the same LiveData
    lateinit var items: LiveData<List<BookingItem>>
        private set
    lateinit var receipts: LiveData<List<PaymentReceipt>>
        private set
    lateinit var events: LiveData<List<BookingEvent>>
        private set
    lateinit var handover: LiveData<Handover?>
        private set
    lateinit var returnRecord: LiveData<ReturnInspection?>
        private set

    private val _seller = MutableLiveData<SellerProfile?>()
    val seller: LiveData<SellerProfile?> = _seller

    // Units this booking is short (an earlier renter is late, or units broke)
    private val _shortfall = MutableLiveData(0)
    val shortfall: LiveData<Int> = _shortfall

    // Receipt picked in the sheet, kept here so it survives rotation
    private val _pickedReceipt = MutableLiveData<SavedReceipt?>()
    val pickedReceipt: LiveData<SavedReceipt?> = _pickedReceipt

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    fun start(id: Int) {
        if (bookingId == id) return
        bookingId = id
        booking = repository.watchBooking(id)
        items = repository.watchItems(id)
        receipts = repository.watchReceipts(id)
        events = repository.watchEvents(id)
        handover = repository.watchHandover(id)
        returnRecord = repository.watchReturn(id)
        viewModelScope.launch {
            val b = repository.getBooking(id) ?: return@launch
            _seller.value = sellerRepository.getProfile(b.sellerId)
        }
    }

    // Called each time the booking changes
    fun refreshShortfall() {
        viewModelScope.launch { _shortfall.value = repository.shortfall(bookingId) }
    }

    // ----- Receipt -----

    fun pickReceipt(uri: Uri) {
        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { ReceiptStore.save(getApplication(), uri) }
                _pickedReceipt.value?.let { ReceiptStore.delete(it.path) }
                _pickedReceipt.value = saved
            } catch (e: IllegalArgumentException) {
                _message.value = e.message
            }
        }
    }

    fun submitReceipt(reference: String, amount: Double?, onDone: () -> Unit) {
        val receipt = _pickedReceipt.value
        if (receipt == null) {
            _message.value = "Add a photo or screenshot of the receipt"
            return
        }
        if (amount == null) {
            _message.value = "Enter the amount you transferred"
            return
        }
        perform(onDone) {
            val result = repository.submitReceipt(bookingId, myId, receipt.path, receipt.hash, reference, amount)
            if (result is Outcome.Ok) _pickedReceipt.value = null
            result
        }
    }

    fun clearPickedReceipt() {
        _pickedReceipt.value?.let { ReceiptStore.delete(it.path) }
        _pickedReceipt.value = null
    }

    // ----- Seller actions -----

    fun verify() = perform({ scheduleReminder() }) { repository.verifyPayment(bookingId, myId) }
    fun reject(reason: String) = perform { repository.rejectPayment(bookingId, myId, reason) }
    fun acceptCash() = perform({ scheduleReminder() }) { repository.acceptCashBooking(bookingId, myId) }
    fun handOver(condition: String, accessories: String, cash: Boolean, onDone: () -> Unit) =
        perform(onDone) { repository.handOver(bookingId, myId, condition, accessories, cash) }
    fun recordReturn(form: ReturnForm, onDone: () -> Unit) = perform({
        ReminderScheduler.cancelReminder(getApplication(), bookingId)
        onDone()
    }) { repository.recordReturn(bookingId, myId, form) }
    fun settleDeposit() = perform { repository.settleDeposit(bookingId, myId) }
    fun markRefunded() = perform { repository.markRefunded(bookingId, myId) }

    // ----- Both sides -----

    fun cancel(reason: String) = perform({ ReminderScheduler.cancelReminder(getApplication(), bookingId) }) {
        repository.cancel(bookingId, myId, reason)
    }

    fun messageShown() {
        _message.value = null
    }

    private fun scheduleReminder() {
        viewModelScope.launch {
            val b = repository.getBooking(bookingId) ?: return@launch
            if (SessionManager(getApplication()).isRemindersOn()) ReminderScheduler.scheduleReturnReminder(getApplication(), b)
        }
    }

    // Runs one action and turns a refusal into a message for the screen
    private fun perform(onDone: () -> Unit = {}, block: suspend () -> Outcome<Unit>) {
        viewModelScope.launch {
            when (val result = block()) {
                is Outcome.Ok -> {
                    onDone()
                    refreshShortfall()
                }
                is Outcome.Refused -> _message.value = result.reason
            }
        }
    }
}
