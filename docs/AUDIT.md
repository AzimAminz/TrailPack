# TrailPack: audit, decisions and the rental rules

Sections 1 to 4 describe the app as it was before the rental rules were added (database version 2). Sections 5 onwards describe what was decided and built (database version 3).

## 1. Current architecture

| Layer | What exists |
| --- | --- |
| Client | One Android app. Kotlin, XML Views, MVVM (Activity/Fragment → ViewModel → Repository → DAO). |
| Database | Room (SQLite) on the phone, `trailpack.db`, version 2. Tables: `users`, `gear`, `cart_items`, `rentals`. No migrations: version changes wipe the database (`fallbackToDestructiveMigration`). |
| Backend | None. The only network call is the Open-Meteo weather GET. |
| Auth | Local. Email plus unsalted SHA-256 password hash in Room. Session (user id) in plain SharedPreferences. |
| Background work | WorkManager return reminder (9 am the day before return). |
| Payments | None. Booking stores a text field: "Cash at pickup" or "DuitNow QR at pickup". |
| Location | Free-text `pickupArea` per listing. Campsites are a hard-coded list with coordinates, used only for weather. |

The most important fact: there is no server. Every rule in your brief that says "the backend is the source of truth" cannot be met yet, because all data lives on one phone. Two users on two phones never see each other's listings or bookings.

## 2. Current workflows

- Renter: browse → detail → quantity sheet → bag (one seller per bag) → pick dates (`[start, end)`, at least 1 night, no past dates) → confirm → `rentals` row with status `BOOKED` → reminder scheduled.
- Status shown to users is computed from the saved status plus today's date: Upcoming, On trip, Return due, Returned, Cancelled.
- Renter can cancel an upcoming booking, or mark a running booking as returned.
- Seller (new): any user can list gear (photo, price, deposit, stock, pickup area), hide or delete it, see orders for their gear, call the renter, cancel an order, mark it returned.

## 3. Critical problems

| # | Problem | Where | Effect |
| --- | --- | --- | --- |
| C1 | No availability check at all. `stock` is only used to cap the bag quantity. | `CartRepository.addToCart`, `CheckoutViewModel.confirmBooking` | Overbooking. Your single-unit example (A 20–25, B 23–27) and multi-unit example (4+3+4 of 10) both succeed today. |
| C2 | A booking does not record which gear or how many. Items are saved only as a text summary (`itemsSummary`). | `Rental` | Availability cannot be calculated from past bookings. Per-item price snapshot is lost. |
| C3 | Renters can set sensitive statuses (mark their own booking as returned). | `TripsViewModel.markReturned` | Customer closes a rental without the seller inspecting the item. |
| C4 | No payment record or verification. | — | Nothing distinguishes "paid" from "not paid". |
| C5 | Booking creation is not one transaction: read bag → insert rental → clear bag run as separate steps. Bag add is a read-modify-write. | `confirmBooking`, `addToCart` | A crash in the middle leaves a booking with a full bag, or a lost update. Double tap is blocked only by disabling the button. |
| C6 | Ownership is checked only in the UI. `EditListingActivity` loads any gear id it is given and saves it. | `EditListingViewModel.load/save` | Any code path that passes another seller's gear id can edit it. |
| C7 | Schema changes delete all data. | `AppDatabase` | Booking and payment history is not safe across app updates. |
| C8 | Deleting a listing deletes the gear row. | `GearRepository.deleteListing` | Old bookings survive only because they store text, not a link. Once C2 is fixed this will break history. |

## 4. Smaller issues

- Status rules (cancel before trip, return during trip) are written twice, in `TripAdapter` and `OrderAdapter`.
- Unsalted SHA-256 is weak for passwords. Session id in plain SharedPreferences.
- No return inspection, deposit deduction or refund tracking. Deposit is shown as "back on return" but nothing records it.
- No reservation hold or expiry. No late-return handling beyond the "Return due" label.
- Seller earnings count only `RETURNED` orders. There is no idea of payout.

## 5. Decisions

| Question | Decision |
| --- | --- |
| Backend | Room only. One phone is the source of truth. A server is out of scope for this project. |
| Roles | No admin. Every account can rent, and can also sell after setting up a shop. |
| Who receives money | The seller, directly. The seller checks their own bank and verifies the payment. |
| Payment methods | Bank transfer or DuitNow with a receipt upload, or cash at pickup. No card payments. |
| Cancellation | Free until pickup, with a full refund of rent and deposit. Nobody can cancel after pickup. |
| Map | OpenStreetMap through osmdroid, with Nominatim for address search. No API key. |
| Per-unit tracking | Counts only: `stock` and `unavailableUnits` per listing. |

These defaults are in `domain/RentalPolicy.kt`. They were not given in the brief, so the team should confirm them:

- Unpaid hold: 24 hours (`HOLD_HOURS`).
- Buffer between rentals: 0 days (`BUFFER_DAYS`).
- Longest booking: 30 nights (`MAX_NIGHTS`).
- Late return: no automatic fee. The gear stays blocked until it comes back, and the seller can keep part of the deposit with a written reason.

## 6. What was fixed

| # | Fix |
| --- | --- |
| C1 | `BookingRepository.createBooking` checks availability per day inside one transaction. The shared rule is in `domain/Availability.kt`. |
| C2 | New table `booking_items` stores gear id, quantity, and the price and deposit at the time of booking. |
| C3 | Only the seller can record handover, return and deposit refund. `domain/BookingRules.check` decides who may do what, and every repository action goes through it. |
| C4 | New tables `payment_receipts` and `booking_events`, plus `paymentStatus` and `depositStatus` on the booking. |
| C5 | Each change is one Room transaction. A `requestKey` with a unique index makes a repeated checkout return the same booking. |
| C6 | `GearRepository` and `SellerRepository` check the owner in the database, not in the screen. |
| C7 | `fallbackToDestructiveMigrationFrom(1, 2)` only. From version 3 on, a schema change needs a real migration, and the schema is exported to `app/schemas`. |
| C8 | Listings are archived, never deleted. Archiving is refused while bookings are open. |

Passwords now use PBKDF2 with a salt (`util/PasswordUtil.kt`).

## 7. Booking states

```
PENDING_PAYMENT --receipt sent--> PAYMENT_SUBMITTED --seller verifies--> CONFIRMED
      |   ^                              |
      |   +--------seller rejects--------+   (renter gets a new 24 h hold)
      |
      +--cash booking, seller accepts--> CONFIRMED
      +--24 h pass, nothing sent-------> EXPIRED   (HoldExpiryWorker, every 15 min)

CONFIRMED --seller records handover (on or after pickup day)--> RENTED_OUT
RENTED_OUT --seller records return--> RETURNED --seller returns deposit--> COMPLETED
                                  (no deposit left to return goes straight to COMPLETED)

Any state before RENTED_OUT --renter or seller cancels--> CANCELLED
```

Payment: `UNPAID → SUBMITTED → VERIFIED` or `REJECTED`, and `EXPIRED`, `REFUND_PENDING → REFUNDED` after a paid booking is cancelled.
Deposit: `NOT_PAID → HELD → REFUND_PENDING → REFUNDED`, or `KEPT` when the whole deposit covers damage.
"Overdue" is not stored. It is worked out from `RENTED_OUT` plus today's date.

## 8. Availability rule

A booking holds gear while it is `PENDING_PAYMENT` (hold not expired), `PAYMENT_SUBMITTED`, `CONFIRMED` or `RENTED_OUT`. Dates are `[pickup, return)`: the return day is free for the next renter.

```
usable = stock - unavailableUnits
for each day in the requested range:
    taken(day) = sum of quantity in holding bookings that cover that day
free = usable - the largest taken(day)
```

An overdue booking keeps covering days up to today, so the next renter is refused until the gear is back. The brief's examples are unit tests in `AvailabilityTest`.

## 9. What happens when things go wrong

| Situation | What the app does |
| --- | --- |
| Two renters book the last unit at the same moment | Both requests run in transactions one after the other. The second one sees the first booking and is refused. |
| Renter taps Confirm twice, or the app retries | Same `requestKey`, so the second call returns the first booking. |
| Seller changes the price after a booking | The booking keeps its own copy of the price. |
| Renter never pays | The hold expires after 24 hours and the gear is free again. A receipt sent after that is refused. |
| The same receipt image is used for two bookings | The SHA-256 hash has a unique index, so the second upload is refused. |
| Amount on the receipt is wrong | The renter is warned before sending, and the seller sees a note. The seller decides. |
| Seller taps Verify twice | The second tap is refused by `BookingRules`, and only one history row is written. |
| Renter tries to verify, hand over or return | Refused: these are seller actions. |
| Cancel after a paid booking | Booking `CANCELLED`, payment and deposit `REFUND_PENDING`, until the seller marks the refund as sent. |
| Gear returned late | Blocks the next renter. The seller sees a warning on the later booking and records the days late. |
| Gear returned damaged | Seller keeps up to the full deposit with a reason, and marks broken units as out of service. |
| Seller lowers stock below what is booked, or archives booked gear | Refused. |

## 10. Map and privacy

- A seller adds pickup places on a map. They drag the map under a fixed pin, search an address (Nominatim), or use GPS. After a GPS fix the app shows its accuracy and asks before moving the pin.
- With "show the exact spot" off, renters see only a point rounded to about 1 km and a rough distance. The full address and notes appear on the booking once it is confirmed.
- The location permission is asked for only when the user taps the GPS button. Requests to OpenStreetMap carry only the app name, nothing about the user.

## 11. Tests

- Unit tests (`app/src/test`): `AvailabilityTest`, `BookingRulesTest`, `PriceCalculatorTest`, `ListingValidatorTest`, 20 tests in total.
- Device tests (`app/src/androidTest/BookingRepositoryTest`): 20 tests on a real in-memory Room database. They cover parallel bookings on a single unit, multi-unit totals, the return-day boundary, repeated requests, price snapshots, double verify, the wrong person verifying, duplicate receipts, hold expiry, rejected receipts, cancel and refund, cash handover, damaged returns, late returns, listing changes, and gear with no usable units.

Run them with `./gradlew testDebugUnitTest` and `./gradlew connectedDebugAndroidTest` (needs an emulator or phone).

## 12. Limits

- Everything lives on one phone. Two people on two phones never see each other's listings. Real use needs a server, with Room kept as a cache.
- There is no admin, so a dispute between renter and seller is settled outside the app.
- The app does not move money. It only records what the seller says they received or sent.
- The return reminder and the hold expiry run on the same phone.
