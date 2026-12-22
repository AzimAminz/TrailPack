# TrailPack

Rent camping gear from people near you, or rent out your own.

TrailPack is an Android app where campers rent tents, sleeping bags, stoves and chairs from each other. Renters pick dates, pay the seller and collect the gear. Sellers list what they own, check payments and record each handover and return. The app checks the weather at your campsite while you pack.

<p>
  <img src="docs/screenshots/04_home.jpg" width="200" alt="Home screen with weather and gear list">
  <img src="docs/screenshots/22_pay.jpg" width="200" alt="Booking waiting for payment">
  <img src="docs/screenshots/25_orders.jpg" width="200" alt="Seller orders">
  <img src="docs/screenshots/34_nearby.jpg" width="200" alt="Map of gear nearby">
</p>

## What it does

For renters:

- Browse gear, search by name and filter by type. Each card shows where to collect it and how far away it is.
- See everything for rent on a map. Private pickup spots show only a rough area until your booking is confirmed.
- Check live weather and a 5-day forecast for your campsite.
- Book dates. The app checks that the gear is free on every night you picked.
- Pay by bank transfer and upload the receipt, or choose cash at pickup.
- Cancel any time before pickup for a full refund.
- Get a reminder the day before the gear goes back.

For sellers:

- Set up a shop once: shop name, the bank account renters pay into, and a pickup place picked on the map.
- List gear with a photo, price per night, deposit and number of units.
- Check each receipt against your bank, then verify or reject it.
- Record the handover, then the return. Note damage, keep part of the deposit with a reason, and mark broken units so nobody can book them.

## Screens

| Pay | Receipt | Orders | Check payment |
| --- | --- | --- | --- |
| <img src="docs/screenshots/22_pay.jpg" width="180"> | <img src="docs/screenshots/23_receipt.jpg" width="180"> | <img src="docs/screenshots/25_orders.jpg" width="180"> | <img src="docs/screenshots/26_check_payment.jpg" width="180"> |

| Pickup place | Gear nearby | Return | History |
| --- | --- | --- | --- |
| <img src="docs/screenshots/31_map_picker.jpg" width="180"> | <img src="docs/screenshots/35_nearby_spot.jpg" width="180"> | <img src="docs/screenshots/37_return.jpg" width="180"> | <img src="docs/screenshots/39_history.jpg" width="180"> |

More screenshots are in [docs/screenshots](docs/screenshots).

## How a booking works

1. The renter books. The gear is held for 24 hours.
2. The renter transfers the money to the seller and uploads the receipt. A cash booking waits for the seller to accept instead.
3. The seller checks their bank and taps "Money received". The booking is confirmed and the pickup address appears.
4. On pickup day the seller records the handover. For cash, this is when the money is collected.
5. When the gear comes back, the seller inspects it, records the return and sends back the deposit.

If nobody pays within 24 hours, the hold expires and the gear is free again. A background job checks this every 15 minutes. The full rules, and what happens when something goes wrong, are in [docs/AUDIT.md](docs/AUDIT.md).

## How the price works

Rent is per night, plus a deposit per item. The return day is not charged, and the next renter can book from that day.

Two dome tents at RM 25 a night for two nights:

- Rent: RM 50 a night × 2 nights = RM 100
- Deposit: 2 × RM 50 = RM 100
- Total: RM 200

The booking keeps these prices even if the seller changes them later.

## Built with

- Kotlin and XML layouts
- Room for the local database, with LiveData and ViewModel
- WorkManager for the hold expiry job and the return reminder
- SharedPreferences for the login session and settings
- Retrofit and Gson for the weather API and address search
- osmdroid for OpenStreetMap maps
- Material 3 components and the Manrope font

Screens talk to a ViewModel. The ViewModel talks to a repository. The repository reads from Room or from an API. The booking rules live in their own small package, so the screens and the database follow the same rules.

```
app/src/main/java/com/trailpack/app/
├── data/
│   ├── local/        Room database, DAOs and sample data
│   ├── model/        Entities and small data classes
│   ├── remote/       Retrofit setup, weather and address search
│   └── repository/   Bookings, gear, sellers, cart, users, weather
├── domain/           Booking states, availability and policy values
├── prefs/            SessionManager (SharedPreferences)
├── ui/               Activities, fragments, adapters and ViewModels
├── util/             Prices, dates, maps, photos, validation
└── work/             Hold expiry and return reminder workers
```

## Database

The app keeps everything in one Room database with 11 tables. Bookings never lose their history: each change adds a row to `booking_events`, and the price is copied into `booking_items` when the booking is made.

![TrailPack database tables](docs/database_erd.png)

To edit the diagram, open [docs/database.drawio](docs/database.drawio) in [draw.io](https://app.diagrams.net).

## Data from the internet

- Weather: [Open-Meteo](https://open-meteo.com/), free, no API key.
- Maps: [OpenStreetMap](https://www.openstreetmap.org/copyright) tiles through osmdroid.
- Address search: OpenStreetMap's Nominatim, called only when a seller searches or moves the pin.

The base URLs sit in `app/build.gradle.kts` as `BuildConfig` fields. Requests send the app's name and nothing about the user. If the phone is offline, the weather card shows a retry button, and everything except the map and search still works.

## Run it

You need Android Studio (a recent version) and JDK 11 or newer.

1. Clone the repo and open the folder in Android Studio.
2. Let Gradle sync.
3. Run the `app` configuration on a phone or emulator with Android 7.0 (API 24) or higher.

From the terminal:

```bash
./gradlew assembleDebug                # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest            # 20 unit tests
./gradlew connectedDebugAndroidTest    # 17 database tests, needs an emulator or phone
```

On first launch the app adds two sample shops and 13 items. Register any account to rent. To see the seller side, log in as `hub@trailpack.my` or `ridzuan@trailpack.my` with the password `camping123`. Passwords are stored as salted PBKDF2 hashes.

To see the reminder without waiting, go to Profile and tap "Send a test reminder".

Everything is stored on the phone, so two phones don't share listings or bookings. A shared version would need a server.

## Photo credits

Most gear photos are CC0 from the WordPress Photo Directory. The rest are from Wikimedia Commons:

- Trekking pole tent: "Tent, sleeping bag, and backpack" by Steve Bittinger, CC BY 2.0
- Hammock: "Hammock and tents" by Jess Mann, CC BY-SA 4.0
- Sleeping bag: "Mummy bag" by Smack, public domain
- Self-inflating mat: "Self-inflating mat" by Pierrelagrange, CC BY 3.0
- Butane stove: "Butane camp stove" by Oaktree b, CC BY-SA 4.0
- Mess kit: "Open mess kit" by Kguirnela, CC BY 3.0
- Cooler box: "Large cooler box" by Meganbeckett27, CC BY-SA 3.0
- Lantern: "Streamlight LED Camping Lantern" by Tony Webster, CC BY 2.0

Icons are Material Symbols by Google (Apache 2.0). The font is Manrope (SIL Open Font License). The same list is inside the app under Profile, then Photo credits.
