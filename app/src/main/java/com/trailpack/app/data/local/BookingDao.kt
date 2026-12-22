package com.trailpack.app.data.local

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.trailpack.app.data.model.BookingEvent
import com.trailpack.app.data.model.BookingItem
import com.trailpack.app.data.model.Handover
import com.trailpack.app.data.model.HoldRow
import com.trailpack.app.data.model.PaymentReceipt
import com.trailpack.app.data.model.Rental
import com.trailpack.app.data.model.ReturnInspection
import com.trailpack.app.data.model.SellerOrder

// Bookings and everything attached to them.
// Changes always go through BookingRepository, which wraps them in a transaction.
@Dao
interface BookingDao {

    // ----- Bookings -----

    @Insert
    suspend fun insertBooking(booking: Rental): Long

    @Update
    suspend fun updateBooking(booking: Rental)

    @Query("SELECT * FROM rentals WHERE id = :bookingId")
    suspend fun getBooking(bookingId: Int): Rental?

    @Query("SELECT * FROM rentals WHERE id = :bookingId")
    fun watchBooking(bookingId: Int): LiveData<Rental?>

    @Query("SELECT * FROM rentals WHERE requestKey = :requestKey")
    suspend fun getByRequestKey(requestKey: String): Rental?

    // Renter side: newest trip first
    @Query("SELECT * FROM rentals WHERE userId = :userId ORDER BY pickupDate DESC, id DESC")
    fun getRentalsForUser(userId: Int): LiveData<List<Rental>>

    // Seller side: bookings for my gear, with the renter's name and phone
    @Query(
        "SELECT r.*, u.fullName AS renterName, u.phone AS renterPhone " +
            "FROM rentals r INNER JOIN users u ON u.id = r.userId " +
            "WHERE r.sellerId = :sellerId ORDER BY r.pickupDate DESC, r.id DESC"
    )
    fun getOrdersForSeller(sellerId: Int): LiveData<List<SellerOrder>>

    @Query(
        "SELECT r.*, u.fullName AS renterName, u.phone AS renterPhone " +
            "FROM rentals r INNER JOIN users u ON u.id = r.userId WHERE r.id = :bookingId"
    )
    fun watchOrder(bookingId: Int): LiveData<SellerOrder?>

    // Unpaid bookings whose hold time is over
    @Query("SELECT * FROM rentals WHERE status = 'PENDING_PAYMENT' AND holdExpiresAt IS NOT NULL AND holdExpiresAt <= :now")
    suspend fun getExpiredHolds(now: Long): List<Rental>

    // ----- Items -----

    @Insert
    suspend fun insertItems(items: List<BookingItem>)

    @Query("SELECT * FROM booking_items WHERE bookingId = :bookingId ORDER BY id")
    suspend fun getItems(bookingId: Int): List<BookingItem>

    @Query("SELECT * FROM booking_items WHERE bookingId = :bookingId ORDER BY id")
    fun watchItems(bookingId: Int): LiveData<List<BookingItem>>

    // Every booking line for this listing that might still be using units.
    // The repository then drops expired holds and checks the dates.
    @Query(
        "SELECT r.id AS bookingId, r.pickupDate, r.returnDate, r.status, r.holdExpiresAt, bi.quantity " +
            "FROM booking_items bi INNER JOIN rentals r ON r.id = bi.bookingId " +
            "WHERE bi.gearId = :gearId " +
            "AND r.status IN ('PENDING_PAYMENT', 'PAYMENT_SUBMITTED', 'CONFIRMED', 'RENTED_OUT')"
    )
    suspend fun getHoldsForGear(gearId: Int): List<HoldRow>

    // ----- Receipts -----

    @Insert
    suspend fun insertReceipt(receipt: PaymentReceipt): Long

    @Update
    suspend fun updateReceipt(receipt: PaymentReceipt)

    @Query("SELECT * FROM payment_receipts WHERE bookingId = :bookingId ORDER BY id DESC LIMIT 1")
    suspend fun getLatestReceipt(bookingId: Int): PaymentReceipt?

    @Query("SELECT * FROM payment_receipts WHERE bookingId = :bookingId ORDER BY id DESC")
    fun watchReceipts(bookingId: Int): LiveData<List<PaymentReceipt>>

    @Query("SELECT COUNT(*) FROM payment_receipts WHERE fileHash = :hash")
    suspend fun countReceiptsWithHash(hash: String): Int

    // ----- History, handover, return -----

    @Insert
    suspend fun insertEvent(event: BookingEvent)

    @Query("SELECT * FROM booking_events WHERE bookingId = :bookingId ORDER BY at, id")
    fun watchEvents(bookingId: Int): LiveData<List<BookingEvent>>

    @Insert
    suspend fun insertHandover(handover: Handover)

    @Query("SELECT * FROM handovers WHERE bookingId = :bookingId")
    fun watchHandover(bookingId: Int): LiveData<Handover?>

    @Insert
    suspend fun insertReturn(inspection: ReturnInspection)

    @Update
    suspend fun updateReturn(inspection: ReturnInspection)

    @Query("SELECT * FROM returns WHERE bookingId = :bookingId")
    suspend fun getReturn(bookingId: Int): ReturnInspection?

    @Query("SELECT * FROM returns WHERE bookingId = :bookingId")
    fun watchReturn(bookingId: Int): LiveData<ReturnInspection?>
}
