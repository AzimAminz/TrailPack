package com.trailpack.app.data.repository

import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.model.BookingEvent
import com.trailpack.app.data.model.BookingItem
import com.trailpack.app.data.model.Handover
import com.trailpack.app.data.model.PaymentReceipt
import com.trailpack.app.data.model.Rental
import com.trailpack.app.data.model.ReturnInspection
import com.trailpack.app.data.model.SellerOrder
import com.trailpack.app.domain.Actor
import com.trailpack.app.domain.Availability
import com.trailpack.app.domain.BookingAction
import com.trailpack.app.domain.BookingRules
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.domain.DepositStatus
import com.trailpack.app.domain.PaymentStatus
import com.trailpack.app.domain.RentalPolicy
import com.trailpack.app.domain.UnitHold
import com.trailpack.app.util.DateUtil
import com.trailpack.app.util.PriceCalculator

// What the seller fills in when the gear comes back
data class ReturnForm(
    val condition: String,
    val missingItems: String,
    val notes: String,
    val deduction: Double,
    val deductionReason: String,
    // gearId -> units that can't be rented again until fixed
    val unitsOutOfService: Map<Int, Int>
)

// All booking and payment changes happen here.
// Each change: open a transaction -> read the booking fresh -> ask BookingRules -> write -> add a history row.
// If anything fails, the whole change is rolled back.
class BookingRepository(
    private val db: AppDatabase,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val today: () -> Long = { DateUtil.todayUtc() }
) {
    private val bookingDao = db.bookingDao()
    private val gearDao = db.gearDao()
    private val cartDao = db.cartDao()
    private val sellerDao = db.sellerDao()

    // ----- Reading -----

    fun watchMyTrips(userId: Int): LiveData<List<Rental>> = bookingDao.getRentalsForUser(userId)
    fun watchOrders(sellerId: Int): LiveData<List<SellerOrder>> = bookingDao.getOrdersForSeller(sellerId)
    fun watchBooking(bookingId: Int): LiveData<SellerOrder?> = bookingDao.watchOrder(bookingId)
    fun watchItems(bookingId: Int) = bookingDao.watchItems(bookingId)
    fun watchReceipts(bookingId: Int) = bookingDao.watchReceipts(bookingId)
    fun watchEvents(bookingId: Int) = bookingDao.watchEvents(bookingId)
    fun watchHandover(bookingId: Int) = bookingDao.watchHandover(bookingId)
    fun watchReturn(bookingId: Int) = bookingDao.watchReturn(bookingId)
    suspend fun getBooking(bookingId: Int): Rental? = bookingDao.getBooking(bookingId)

    // Units of a listing still free for [start, end), leaving out one booking if asked
    suspend fun unitsFree(gearId: Int, start: Long, end: Long, ignoreBookingId: Int? = null): Int {
        val gear = gearDao.getGearByIdOnce(gearId) ?: return 0
        return Availability.unitsFree(gear.usableUnits, activeHolds(gearId, ignoreBookingId), start, end)
    }

    private suspend fun activeHolds(gearId: Int, ignoreBookingId: Int?): List<UnitHold> {
        val now = clock()
        val day = today()
        return bookingDao.getHoldsForGear(gearId)
            .filter { it.bookingId != ignoreBookingId }
            // Unpaid bookings whose time ran out don't hold anything, even before the cleanup job runs
            .filter { !(it.status == BookingStatus.PENDING_PAYMENT && it.holdExpiresAt != null && now >= it.holdExpiresAt) }
            .map { UnitHold(it.pickupDate, Availability.effectiveEnd(it.status, it.returnDate, day), it.quantity) }
    }

    // ----- Create -----

    // Turns the renter's bag into a booking. requestKey is made once per checkout screen,
    // so pressing the button twice (or retrying after a crash) never makes two bookings.
    suspend fun createBooking(
        renterId: Int,
        requestKey: String,
        campsiteName: String,
        start: Long,
        end: Long,
        paymentMethod: String
    ): Outcome<Int> = run {
        db.withTransaction {
            // Step 1: same request again? Give back the booking we already made.
            bookingDao.getByRequestKey(requestKey)?.let { return@withTransaction it.id }

            // Step 2: dates
            Availability.checkDates(start, end, today())?.let { throw RuleBroken(it) }
            val nights = DateUtil.nightsBetween(start, end)

            // Step 3: read the bag fresh from the database (never trust what the screen showed)
            val lines = cartDao.getCartLinesOnce(renterId)
            if (lines.isEmpty()) throw RuleBroken("Your bag is empty")
            val sellerId = lines.first().sellerId
            if (lines.any { it.sellerId != sellerId }) throw RuleBroken("A booking can only have one seller's gear")
            if (sellerId == renterId) throw RuleBroken("You can't rent your own gear")

            // Step 4: check every line is still listed and has enough free units for these dates
            for (line in lines) {
                val gear = gearDao.getGearByIdOnce(line.gearId)
                if (gear == null || gear.isArchived || !gear.isListed) throw RuleBroken("${line.name} is no longer listed")
                if (gear.usableUnits <= 0) throw RuleBroken("${gear.name} is not available right now")
                // A line with 0 units would pass the check below and make an empty RM 0 booking
                if (line.quantity <= 0) throw RuleBroken("Choose at least 1 × ${gear.name}")
                val free = Availability.unitsFree(gear.usableUnits, activeHolds(gear.id, null), start, end)
                if (line.quantity > free) {
                    throw RuleBroken(
                        if (free == 0) "${gear.name} is fully booked for these dates"
                        else "Only $free × ${gear.name} left for these dates"
                    )
                }
            }

            // Step 5: prices come from the listings now, then they are frozen in the booking
            val rent = PriceCalculator.rentalTotal(lines, nights)
            val deposit = PriceCalculator.depositTotal(lines)
            val firstGear = gearDao.getGearByIdOnce(lines.first().gearId)!!
            val place = sellerDao.getLocation(firstGear.locationId) ?: throw RuleBroken("The seller has no pickup place yet")

            val booking = Rental(
                requestKey = requestKey,
                userId = renterId,
                sellerId = sellerId,
                sellerName = lines.first().sellerName,
                pickupName = place.name,
                pickupAddress = place.address,
                pickupLat = place.latitude,
                pickupLng = place.longitude,
                pickupInstructions = place.instructions,
                campsiteName = campsiteName,
                pickupDate = start,
                returnDate = end,
                nights = nights,
                itemsSummary = PriceCalculator.summary(lines),
                itemCount = PriceCalculator.itemCount(lines),
                rentalTotal = rent,
                depositTotal = deposit,
                totalDue = rent + deposit,
                paymentMethod = paymentMethod,
                holdExpiresAt = clock() + RentalPolicy.HOLD_HOURS * 60 * 60 * 1000
            )
            val bookingId = bookingDao.insertBooking(booking).toInt()
            bookingDao.insertItems(lines.map {
                BookingItem(
                    bookingId = bookingId, gearId = it.gearId, gearName = it.name, quantity = it.quantity,
                    pricePerNight = it.pricePerNight, deposit = it.deposit
                )
            })
            bookingDao.insertEvent(event(booking.copy(id = bookingId), "CREATED", Actor.RENTER, renterId, null, ""))

            // Step 6: the bag is now a booking
            cartDao.clearCart(renterId)
            bookingId
        }
    }

    // ----- Payment -----

    // receiptPath and hash come from ReceiptStore (the file is copied before this is called)
    suspend fun submitReceipt(
        bookingId: Int, renterId: Int, receiptPath: String, fileHash: String, reference: String, amount: Double
    ): Outcome<Unit> = act(bookingId, renterId, BookingAction.SUBMIT_RECEIPT) { b ->
        if (bookingDao.countReceiptsWithHash(fileHash) > 0) throw RuleBroken("This receipt was already sent. Upload the receipt for this payment.")
        if (reference.isBlank()) throw RuleBroken("Enter the transfer reference number")
        if (amount <= 0) throw RuleBroken("Enter the amount you transferred")

        bookingDao.insertReceipt(
            PaymentReceipt(
                bookingId = b.id, filePath = receiptPath, fileHash = fileHash, reference = reference.trim(),
                amount = amount, status = PaymentStatus.SUBMITTED
            )
        )
        val note = if (amount != b.totalDue) "Amount ${amount} differs from ${b.totalDue}" else "Ref ${reference.trim()}"
        Change(b.copy(status = BookingStatus.PAYMENT_SUBMITTED, paymentStatus = PaymentStatus.SUBMITTED), note)
    }

    suspend fun verifyPayment(bookingId: Int, sellerId: Int): Outcome<Unit> =
        act(bookingId, sellerId, BookingAction.VERIFY_PAYMENT) { b ->
            ensureStillAvailable(b)
            val receipt = bookingDao.getLatestReceipt(b.id) ?: throw RuleBroken("No receipt found")
            bookingDao.updateReceipt(receipt.copy(status = PaymentStatus.VERIFIED, reviewedAt = clock(), reviewedBy = sellerId))
            Change(
                b.copy(status = BookingStatus.CONFIRMED, paymentStatus = PaymentStatus.VERIFIED, depositStatus = DepositStatus.HELD),
                "Receipt ${receipt.reference} checked"
            )
        }

    // The renter gets a fresh hold to send a correct receipt
    suspend fun rejectPayment(bookingId: Int, sellerId: Int, reason: String): Outcome<Unit> =
        act(bookingId, sellerId, BookingAction.REJECT_PAYMENT) { b ->
            if (reason.isBlank()) throw RuleBroken("Tell the renter why")
            val receipt = bookingDao.getLatestReceipt(b.id) ?: throw RuleBroken("No receipt found")
            bookingDao.updateReceipt(
                receipt.copy(status = PaymentStatus.REJECTED, reviewedAt = clock(), reviewedBy = sellerId, rejectReason = reason.trim())
            )
            Change(
                b.copy(
                    status = BookingStatus.PENDING_PAYMENT, paymentStatus = PaymentStatus.REJECTED,
                    holdExpiresAt = clock() + RentalPolicy.HOLD_HOURS * 60 * 60 * 1000
                ),
                reason.trim()
            )
        }

    // Cash at pickup: the seller agrees to the booking, money changes hands at handover
    suspend fun acceptCashBooking(bookingId: Int, sellerId: Int): Outcome<Unit> =
        act(bookingId, sellerId, BookingAction.ACCEPT_CASH) { b ->
            ensureStillAvailable(b)
            Change(b.copy(status = BookingStatus.CONFIRMED, holdExpiresAt = null), "Cash at pickup")
        }

    // ----- Cancel, refund, expire -----

    suspend fun cancel(bookingId: Int, actorId: Int, reason: String): Outcome<Unit> =
        act(bookingId, actorId, BookingAction.CANCEL) { b ->
            val who = if (actorId == b.userId) Actor.RENTER else Actor.SELLER
            val payment = BookingRules.paymentAfterCancel(b.paymentStatus)
            val deposit = if (payment == PaymentStatus.REFUND_PENDING) DepositStatus.REFUND_PENDING else b.depositStatus
            Change(
                b.copy(
                    status = BookingStatus.CANCELLED, paymentStatus = payment, depositStatus = deposit,
                    cancelledBy = who, cancelReason = reason.trim()
                ),
                reason.trim()
            )
        }

    suspend fun markRefunded(bookingId: Int, sellerId: Int): Outcome<Unit> =
        act(bookingId, sellerId, BookingAction.MARK_REFUNDED) { b ->
            val deposit = if (b.depositStatus == DepositStatus.REFUND_PENDING) DepositStatus.REFUNDED else b.depositStatus
            Change(b.copy(paymentStatus = PaymentStatus.REFUNDED, depositStatus = deposit), "Full refund of ${b.totalDue} sent")
        }

    // Called by HoldExpiryWorker. Returns how many bookings expired.
    suspend fun expireOldHolds(): Int {
        var count = 0
        for (b in bookingDao.getExpiredHolds(clock())) {
            val result = act(b.id, null, BookingAction.EXPIRE) { fresh ->
                Change(fresh.copy(status = BookingStatus.EXPIRED, paymentStatus = PaymentStatus.EXPIRED), "Not paid in time")
            }
            if (result is Outcome.Ok) count++
        }
        return count
    }

    // ----- Handover and return -----

    suspend fun handOver(
        bookingId: Int, sellerId: Int, condition: String, accessories: String, cashReceived: Boolean
    ): Outcome<Unit> = act(bookingId, sellerId, BookingAction.HAND_OVER) { b ->
        var paymentStatus = b.paymentStatus
        var depositStatus = b.depositStatus
        if (paymentStatus != PaymentStatus.VERIFIED) {
            // Only cash bookings can be paid right at the handover
            if (b.paymentMethod != com.trailpack.app.domain.PaymentMethod.CASH || !cashReceived) {
                throw RuleBroken("Collect the payment before handing over the gear")
            }
            paymentStatus = PaymentStatus.VERIFIED
            depositStatus = DepositStatus.HELD
        }
        bookingDao.insertHandover(
            Handover(bookingId = b.id, condition = condition.trim(), accessories = accessories.trim(), cashReceived = cashReceived, recordedBy = sellerId)
        )
        Change(b.copy(status = BookingStatus.RENTED_OUT, paymentStatus = paymentStatus, depositStatus = depositStatus), condition.trim())
    }

    suspend fun recordReturn(bookingId: Int, sellerId: Int, form: ReturnForm): Outcome<Unit> =
        act(bookingId, sellerId, BookingAction.RECORD_RETURN) { b ->
            if (form.deduction < 0 || form.deduction > b.depositTotal) throw RuleBroken("Deduction must be between 0 and the deposit")
            if (form.deduction > 0 && form.deductionReason.isBlank()) throw RuleBroken("Say why part of the deposit is kept")

            // Units that came back broken stop being offered until the seller fixes them
            val items = bookingDao.getItems(b.id)
            var outOfService = 0
            for ((gearId, units) in form.unitsOutOfService) {
                if (units <= 0) continue
                val line = items.firstOrNull { it.gearId == gearId } ?: throw RuleBroken("That item isn't in this booking")
                if (units > line.quantity) throw RuleBroken("Only ${line.quantity} × ${line.gearName} were rented")
                val gear = gearDao.getGearByIdOnce(gearId) ?: continue
                gearDao.updateGear(gear.copy(unavailableUnits = (gear.unavailableUnits + units).coerceAtMost(gear.stock)))
                outOfService += units
            }

            val refund = b.depositTotal - form.deduction
            bookingDao.insertReturn(
                ReturnInspection(
                    bookingId = b.id, condition = form.condition, missingItems = form.missingItems.trim(),
                    notes = form.notes.trim(), daysLate = BookingRules.daysLate(b, today()),
                    deduction = form.deduction, deductionReason = form.deductionReason.trim(),
                    refundAmount = refund, unitsOutOfService = outOfService, recordedBy = sellerId
                )
            )
            // Nothing to give back means the booking is already finished
            val next = if (refund > 0) {
                b.copy(status = BookingStatus.RETURNED, depositStatus = DepositStatus.REFUND_PENDING)
            } else {
                b.copy(status = BookingStatus.COMPLETED, depositStatus = DepositStatus.KEPT)
            }
            Change(next, "${form.condition}, deposit back ${refund}")
        }

    suspend fun settleDeposit(bookingId: Int, sellerId: Int): Outcome<Unit> =
        act(bookingId, sellerId, BookingAction.SETTLE_DEPOSIT) { b ->
            val inspection = bookingDao.getReturn(b.id) ?: throw RuleBroken("Record the return first")
            bookingDao.updateReturn(inspection.copy(depositRefundedAt = clock()))
            Change(b.copy(status = BookingStatus.COMPLETED, depositStatus = DepositStatus.REFUNDED), "Deposit ${inspection.refundAmount} returned")
        }

    // A confirmed booking can be short if an earlier renter is late or units broke.
    // Returns how many units are missing (0 = fine).
    suspend fun shortfall(bookingId: Int): Int {
        val b = bookingDao.getBooking(bookingId) ?: return 0
        if (b.status !in listOf(BookingStatus.CONFIRMED, BookingStatus.PAYMENT_SUBMITTED, BookingStatus.PENDING_PAYMENT)) return 0
        var missing = 0
        for (item in bookingDao.getItems(b.id)) {
            val free = unitsFree(item.gearId, b.pickupDate, b.returnDate, ignoreBookingId = b.id)
            if (item.quantity > free) missing += item.quantity - free
        }
        return missing
    }

    // ----- Shared steps -----

    private data class Change(val booking: Rental, val note: String)

    private suspend fun ensureStillAvailable(b: Rental) {
        for (item in bookingDao.getItems(b.id)) {
            val free = unitsFree(item.gearId, b.pickupDate, b.returnDate, ignoreBookingId = b.id)
            if (item.quantity > free) {
                throw RuleBroken("Only $free × ${item.gearName} can be lent for these dates now. Cancel the booking and refund the renter.")
            }
        }
    }

    // Runs one action safely. actorId = null means the app itself.
    private suspend fun act(
        bookingId: Int, actorId: Int?, action: BookingAction, change: suspend (Rental) -> Change
    ): Outcome<Unit> = run {
        db.withTransaction {
            val booking = bookingDao.getBooking(bookingId) ?: throw RuleBroken("Booking not found")
            BookingRules.check(action, booking, actorId ?: -1, clock(), today())?.let { throw RuleBroken(it) }
            val result = change(booking)
            bookingDao.updateBooking(result.booking.copy(updatedAt = clock()))
            val actor = when (actorId) {
                null -> Actor.SYSTEM
                booking.userId -> Actor.RENTER
                else -> Actor.SELLER
            }
            bookingDao.insertEvent(event(result.booking, action.name, actor, actorId, booking.status, result.note))
        }
    }

    private fun event(b: Rental, action: String, actor: String, actorId: Int?, from: String?, note: String) = BookingEvent(
        bookingId = b.id, action = action, actor = actor, actorId = actorId, fromStatus = from,
        toStatus = b.status, paymentStatus = b.paymentStatus, note = note, at = clock()
    )

    // Turns a broken rule into Outcome.Refused instead of a crash
    private suspend fun <T> run(block: suspend () -> T): Outcome<T> = try {
        Outcome.Ok(block())
    } catch (e: RuleBroken) {
        Outcome.Refused(e.reason)
    } catch (e: android.database.sqlite.SQLiteConstraintException) {
        Outcome.Refused("That was already saved")
    }
}
