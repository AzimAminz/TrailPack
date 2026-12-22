package com.trailpack.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.trailpack.app.data.model.BookingEvent
import com.trailpack.app.data.model.BookingItem
import com.trailpack.app.data.model.CartItem
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.Handover
import com.trailpack.app.data.model.PaymentReceipt
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.data.model.Rental
import com.trailpack.app.data.model.ReturnInspection
import com.trailpack.app.data.model.SellerProfile
import com.trailpack.app.data.model.User

@Database(
    entities = [
        User::class, SellerProfile::class, PickupLocation::class, Gear::class, CartItem::class,
        Rental::class, BookingItem::class, PaymentReceipt::class, BookingEvent::class,
        Handover::class, ReturnInspection::class
    ],
    version = 3,
    // The schema of every version is saved in app/schemas, so later versions can be migrated
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun gearDao(): GearDao
    abstract fun cartDao(): CartDao
    abstract fun bookingDao(): BookingDao
    abstract fun sellerDao(): SellerDao

    companion object {
        private const val DATABASE_NAME = "trailpack.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Only one database object for the whole app
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    // Versions 1 and 2 were test builds that were never released, so they are rebuilt.
                    // From version 3 on, every schema change needs a real Migration
                    // (there is no general fallback, so bookings and payments are never wiped).
                    .fallbackToDestructiveMigrationFrom(true, 1, 2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
