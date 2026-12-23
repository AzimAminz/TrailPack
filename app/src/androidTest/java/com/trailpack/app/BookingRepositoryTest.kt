package com.trailpack.app

import androidx.room.Room
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.local.SeedData
import com.trailpack.app.data.model.CartItem
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.User
import com.trailpack.app.data.repository.BookingRepository
import com.trailpack.app.data.repository.CartRepository
import com.trailpack.app.data.repository.GearRepository
import com.trailpack.app.data.repository.Outcome
import com.trailpack.app.data.repository.ReturnForm
import com.trailpack.app.domain.BookingStatus
import com.trailpack.app.domain.DepositStatus
import com.trailpack.app.domain.PaymentMethod
import com.trailpack.app.domain.PaymentStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Runs on a phone or emulator against a real (in-memory) Room database,
// so transactions and unique indexes behave exactly like in the app.
@RunWith(AndroidJUnit4::class)
class BookingRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: BookingRepository

    // A clock we can move forward to test hold expiry
    private var now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000
    private val today = 1_798_934_400_000L // a UTC midnight
    private val seller = 1
    private val renterA = 10
    private val renterB = 11
    private val renterC = 12
    private val singleTent = 100   // stock 1
    private val chairs = 101       // stock 3

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        repo = BookingRepository(db, clock = { now }, today = { today })

        GearRepository(db).seedIfEmpty()
        for (id in listOf(renterA, renterB, renterC)) {
            db.userDao().insertUser(User(id = id, fullName = "Renter $id", email = "r$id@test.my", phone = "01100000$id", passwordHash = "x", passwordSalt = "y"))
        }
        val base = SeedData.gearList.first { it.sellerId == seller }
        db.gearDao().insertAll(
            listOf(
                base.copy(id = singleTent, name = "Only tent", stock = 1, pricePerNight = 20.0, deposit = 50.0),
                base.copy(id = chairs, name = "Chair", stock = 3, pricePerNight = 5.0, deposit = 10.0)
            )
        )
    }

    @After
    fun tearDown() = db.close()

    // ----- helpers -----

    private suspend fun book(renter: Int, gearId: Int, qty: Int, startDay: Int, endDay: Int, key: String = "k-$renter-$gearId-$startDay",
                             method: String = PaymentMethod.TRANSFER): Outcome<Int> {
        db.cartDao().clearCart(renter)
        db.cartDao().saveCartItem(CartItem(renter, gearId, qty))
        return repo.createBooking(renter, key, "Test camp", today + startDay * day, today + endDay * day, method)
    }

    private fun idOf(result: Outcome<Int>): Int = (result as Outcome.Ok).value

    private suspend fun pay(bookingId: Int, renter: Int, hash: String = "hash-$bookingId") =
        repo.submitReceipt(bookingId, renter, "/tmp/r.jpg", hash, "REF$bookingId", repo.getBooking(bookingId)!!.totalDue)

    private fun countEvents(bookingId: Int, action: String): Int {
        db.openHelper.readableDatabase.query(
            SimpleSQLiteQuery("SELECT COUNT(*) FROM booking_events WHERE bookingId = ? AND action = ?", arrayOf(bookingId, action))
        ).use { cursor ->
            cursor.moveToFirst()
            return cursor.getInt(0)
        }
    }

    // ----- availability and double booking -----

    @Test
    fun twoRentersSameSingleUnitAtOnce_onlyOneGetsIt() = runBlocking {
        val results = listOf(renterA, renterB, renterC).map { renter ->
            async(Dispatchers.IO) { book(renter, singleTent, 1, 2, 4) }
        }.awaitAll()
        assertEquals(1, results.count { it is Outcome.Ok })
        assertEquals(2, results.count { it is Outcome.Refused })
    }

    @Test
    fun multiUnit_requestsAddUpToStock() = runBlocking {
        val first = listOf(renterA, renterB).map { renter ->
            async(Dispatchers.IO) { book(renter, chairs, 2, 2, 4) }
        }.awaitAll()
        // 2 + 2 is more than 3 chairs, so only one of the two fits
        assertEquals(1, first.count { it is Outcome.Ok })
        // The last chair is still free
        assertTrue(book(renterC, chairs, 1, 3, 5) is Outcome.Ok)
        assertEquals(0, repo.unitsFree(chairs, today + 3 * day, today + 4 * day))
    }

    @Test
    fun returnDayIsFreeForTheNextRenter() = runBlocking {
        assertTrue(book(renterA, singleTent, 1, 2, 4) is Outcome.Ok)
        // [2,4) and [4,6) do not overlap
        assertTrue(book(renterB, singleTent, 1, 4, 6) is Outcome.Ok)
        assertTrue(book(renterC, singleTent, 1, 3, 5) is Outcome.Refused)
    }

    @Test
    fun sameRequestTwice_makesOneBooking() = runBlocking {
        val one = idOf(book(renterA, chairs, 1, 2, 3, key = "tap-once"))
        db.cartDao().saveCartItem(CartItem(renterA, chairs, 1))
        val two = idOf(repo.createBooking(renterA, "tap-once", "Test camp", today + 2 * day, today + 3 * day, PaymentMethod.TRANSFER))
        assertEquals(one, two)
        assertEquals(1, repo.unitsFree(chairs, today + 2 * day, today + 3 * day).let { 3 - it })
    }

    @Test
    fun sellerCannotRentOwnGear() = runBlocking {
        assertTrue(book(seller, chairs, 1, 2, 3) is Outcome.Refused)
    }

    @Test
    fun priceComesFromDatabaseAndIsSnapshotted() = runBlocking {
        val id = idOf(book(renterA, chairs, 2, 2, 5))
        val b = repo.getBooking(id)!!
        assertEquals(2 * 5.0 * 3, b.rentalTotal, 0.001)
        assertEquals(2 * 10.0, b.depositTotal, 0.001)
        // Seller raises the price later: the booking keeps the old one
        val gear: Gear = db.gearDao().getGearByIdOnce(chairs)!!
        db.gearDao().updateGear(gear.copy(pricePerNight = 50.0))
        assertEquals(30.0, repo.getBooking(id)!!.rentalTotal, 0.001)
        assertEquals(5.0, db.bookingDao().getItems(id).first().pricePerNight, 0.001)
    }

    // ----- payment -----

    @Test
    fun doubleVerify_onlyOnce() = runBlocking {
        val id = idOf(book(renterA, singleTent, 1, 2, 4))
        assertTrue(pay(id, renterA) is Outcome.Ok)
        val results = (1..2).map { async(Dispatchers.IO) { repo.verifyPayment(id, seller) } }.awaitAll()
        assertEquals(1, results.count { it is Outcome.Ok })
        assertEquals(1, countEvents(id, "VERIFY_PAYMENT"))
        val b = repo.getBooking(id)!!
        assertEquals(BookingStatus.CONFIRMED, b.status)
        assertEquals(DepositStatus.HELD, b.depositStatus)
    }

    @Test
    fun renterCannotVerifyOwnPayment() = runBlocking {
        val id = idOf(book(renterA, singleTent, 1, 2, 4))
        pay(id, renterA)
        assertTrue(repo.verifyPayment(id, renterA) is Outcome.Refused)
        assertTrue(repo.verifyPayment(id, renterB) is Outcome.Refused)
    }

    @Test
    fun sameReceiptOnTwoBookings_refused() = runBlocking {
        val a = idOf(book(renterA, chairs, 1, 2, 3))
        val b = idOf(book(renterA, chairs, 1, 5, 6))
        assertTrue(pay(a, renterA, hash = "same") is Outcome.Ok)
        assertTrue(pay(b, renterA, hash = "same") is Outcome.Refused)
    }

    @Test
    fun holdExpires_gearIsFreeAndLateReceiptRefused() = runBlocking {
        val id = idOf(book(renterA, singleTent, 1, 2, 4))
        now += 25 * 60 * 60 * 1000L
        assertTrue(pay(id, renterA) is Outcome.Refused)
        assertEquals(1, repo.expireOldHolds())
        assertEquals(BookingStatus.EXPIRED, repo.getBooking(id)!!.status)
        assertTrue(book(renterB, singleTent, 1, 2, 4) is Outcome.Ok)
    }

    @Test
    fun submittedReceiptKeepsHoldPastExpiry() = runBlocking {
        val id = idOf(book(renterA, singleTent, 1, 2, 4))
        pay(id, renterA)
        now += 30 * 60 * 60 * 1000L
        assertEquals(0, repo.expireOldHolds())
        assertTrue(book(renterB, singleTent, 1, 2, 4) is Outcome.Refused)
    }

    @Test
    fun rejectedReceipt_renterCanSendAnother() = runBlocking {
        val id = idOf(book(renterA, singleTent, 1, 2, 4))
        pay(id, renterA, hash = "blurry")
        assertTrue(repo.rejectPayment(id, seller, "") is Outcome.Refused)
        assertTrue(repo.rejectPayment(id, seller, "Amount not in bank") is Outcome.Ok)
        assertEquals(PaymentStatus.REJECTED, repo.getBooking(id)!!.paymentStatus)
        assertTrue(pay(id, renterA, hash = "clear") is Outcome.Ok)
    }

    // ----- cancel -----

    @Test
    fun cancelAfterPayment_needsRefund_andNoCancelAfterPickup() = runBlocking {
        val paid = idOf(book(renterA, chairs, 1, 0, 2))
        pay(paid, renterA)
        repo.verifyPayment(paid, seller)
        val other = idOf(book(renterB, chairs, 1, 0, 2))
        pay(other, renterB)
        repo.verifyPayment(other, seller)

        assertTrue(repo.cancel(paid, renterA, "Plans changed") is Outcome.Ok)
        val cancelled = repo.getBooking(paid)!!
        assertEquals(PaymentStatus.REFUND_PENDING, cancelled.paymentStatus)
        assertEquals(DepositStatus.REFUND_PENDING, cancelled.depositStatus)
        assertTrue(repo.markRefunded(paid, seller) is Outcome.Ok)

        assertTrue(repo.handOver(other, seller, "Good", "Bag", cashReceived = false) is Outcome.Ok)
        assertTrue(repo.cancel(other, renterB, "Too late") is Outcome.Refused)
    }

    // ----- handover and return -----

    @Test
    fun cashBooking_cannotHandOverWithoutCash() = runBlocking {
        val id = idOf(book(renterA, singleTent, 1, 0, 2, method = PaymentMethod.CASH))
        assertTrue(repo.acceptCashBooking(id, seller) is Outcome.Ok)
        assertTrue(repo.handOver(id, seller, "Good", "", cashReceived = false) is Outcome.Refused)
        assertTrue(repo.handOver(id, seller, "Good", "", cashReceived = true) is Outcome.Ok)
        assertEquals(PaymentStatus.VERIFIED, repo.getBooking(id)!!.paymentStatus)
    }

    @Test
    fun returnWithDamage_keepsPartOfDeposit_andBlocksBrokenUnit() = runBlocking {
        val id = idOf(book(renterA, chairs, 2, 0, 2))
        pay(id, renterA)
        repo.verifyPayment(id, seller)
        repo.handOver(id, seller, "Good", "", false)
        // Renter can't record the return
        val form = ReturnForm("DAMAGED", "", "Leg bent", 5.0, "Fix leg", mapOf(chairs to 1))
        assertTrue(repo.recordReturn(id, renterA, form) is Outcome.Refused)
        // More than the deposit, or no reason: refused
        assertTrue(repo.recordReturn(id, seller, form.copy(deduction = 999.0)) is Outcome.Refused)
        assertTrue(repo.recordReturn(id, seller, form.copy(deductionReason = "")) is Outcome.Refused)
        assertTrue(repo.recordReturn(id, seller, form) is Outcome.Ok)

        val b = repo.getBooking(id)!!
        assertEquals(BookingStatus.RETURNED, b.status)
        assertEquals(DepositStatus.REFUND_PENDING, b.depositStatus)
        assertEquals(1, db.gearDao().getGearByIdOnce(chairs)!!.unavailableUnits)
        assertTrue(repo.settleDeposit(id, seller) is Outcome.Ok)
        assertEquals(BookingStatus.COMPLETED, repo.getBooking(id)!!.status)
    }

    @Test
    fun lateRenter_keepsBlockingTheGear() = runBlocking {
        val id = idOf(book(renterA, singleTent, 1, 0, 2))
        pay(id, renterA)
        repo.verifyPayment(id, seller)
        repo.handOver(id, seller, "Good", "", false)
        // Two days after the return date and still not back
        val lateRepo = BookingRepository(db, clock = { now }, today = { today + 4 * day })
        db.cartDao().saveCartItem(CartItem(renterB, singleTent, 1))
        val result = lateRepo.createBooking(renterB, "late", "Camp", today + 4 * day, today + 6 * day, PaymentMethod.TRANSFER)
        assertTrue(result is Outcome.Refused)
    }

    // ----- listings -----

    @Test
    fun sellerCannotArchiveOrShrinkBookedGear() = runBlocking {
        val gearRepo = GearRepository(db)
        idOf(book(renterA, chairs, 3, 2, 4))
        assertTrue(gearRepo.archiveListing(chairs, seller) is Outcome.Refused)
        val gear = db.gearDao().getGearByIdOnce(chairs)!!
        assertTrue(gearRepo.updateListing(gear.copy(stock = 2), seller) is Outcome.Refused)
        // Another seller can't touch it at all
        assertTrue(gearRepo.updateListing(gear.copy(name = "Mine now"), 2) is Outcome.Refused)
    }

    // ----- No units to lend -----

    @Test
    fun allUnitsOutOfService_cannotGoInTheBag() = runBlocking {
        val cart = CartRepository(db.cartDao())
        assertFalse(cart.addToCart(renterA, singleTent, 1, 0))
        assertTrue(db.cartDao().getCartLinesOnce(renterA).isEmpty())
        assertTrue(cart.addToCart(renterA, singleTent, 1, 1))
    }

    @Test
    fun allUnitsOutOfService_cannotBeBooked() = runBlocking {
        val gear = db.gearDao().getGearByIdOnce(chairs)!!
        db.gearDao().updateGear(gear.copy(unavailableUnits = gear.stock))
        assertTrue(book(renterA, chairs, 1, 1, 3) is Outcome.Refused)
    }

    // A bag saved by the old version may still hold a line with 0 units
    @Test
    fun lineWithZeroUnits_cannotBeBooked() = runBlocking {
        assertTrue(book(renterA, chairs, 0, 1, 3) is Outcome.Refused)
    }
}
