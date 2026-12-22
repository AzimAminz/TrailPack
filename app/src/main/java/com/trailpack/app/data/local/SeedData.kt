package com.trailpack.app.data.local

import com.trailpack.app.data.model.Campsite
import com.trailpack.app.data.model.Gear
import com.trailpack.app.data.model.GearCategory
import com.trailpack.app.data.model.PickupLocation
import com.trailpack.app.data.model.SellerProfile
import com.trailpack.app.data.model.User
import com.trailpack.app.util.PasswordUtil

// Starting data. Saved into Room the first time the app opens.
object SeedData {

    // Two sample sellers, so the catalogue isn't empty on a new phone.
    // You can log in as them (password: camping123) to see the seller side.
    const val SAMPLE_PASSWORD = "camping123"

    // Built when needed, because hashing the password takes a moment
    fun sellers(): List<User> = listOf(
        sampleUser(1, "Hafiz Rahman", "hub@trailpack.my", "0193456721"),
        sampleUser(2, "Ridzuan Ahmad", "ridzuan@trailpack.my", "0178823410")
    )

    private fun sampleUser(id: Int, name: String, email: String, phone: String): User {
        val salt = PasswordUtil.newSalt()
        return User(
            id = id,
            fullName = name,
            email = email,
            phone = phone,
            passwordHash = PasswordUtil.hash(SAMPLE_PASSWORD, salt),
            passwordSalt = salt
        )
    }

    // Shop names and where renters pay (sample bank details, not real accounts)
    val sellerProfiles = listOf(
        SellerProfile(1, "TrailPack Hub", "Tents and camp kitchen gear, cleaned and checked after every trip.",
            "Maybank", "TrailPack Hub", "514012345678", termsAcceptedAt = 0L),
        SellerProfile(2, "Ridzuan Outdoor", "Sleeping gear and camp chairs. Weekend pickups in Shah Alam.",
            "CIMB", "Ridzuan Ahmad", "7012345678", termsAcceptedAt = 0L)
    )

    // Public meeting points (not home addresses)
    val pickupLocations = listOf(
        PickupLocation(1, 1, "TrailPack Hub, Bangi", "Bangi, Selangor", "Seksyen 9, Bandar Baru Bangi, Selangor",
            2.9636, 101.7642, "Shop lot beside the petrol station. Open 9am to 6pm.", showExact = true),
        PickupLocation(2, 2, "Shah Alam meeting point", "Shah Alam, Selangor", "Seksyen 7, Shah Alam, Selangor",
            3.0733, 101.4985, "Exact spot is shared after your booking is confirmed.", showExact = false)
    )

    val gearList = listOf(
        Gear(
            id = 1,
            sellerId = 1,
            locationId = 1,
            name = "Dome tent (2 person)",
            category = GearCategory.TENTS,
            description = "Easy two-pole dome that one person can pitch in about ten minutes. " +
                "Comes with a full rain fly, a ground sheet and eight pegs. " +
                "Good for a weekend at Janda Baik or Hulu Langat.",
            pricePerNight = 25.0,
            deposit = 50.0,
            capacity = "Sleeps 2",
            weight = "2.6 kg",
            imageName = "gear_tent_dome",
            stock = 8,
            pickupArea = "Bangi, Selangor",
            pickupLat = 2.9636,
            pickupLng = 101.7642,
            pickupExact = true,
            createdAt = 0L
        ),
        Gear(
            id = 2,
            sellerId = 1,
            locationId = 1,
            name = "Family tent (4 person)",
            category = GearCategory.TENTS,
            description = "Tall enough to sit up in, with a front porch for shoes and wet bags. " +
                "Two doors, so nobody climbs over anyone at 3am.",
            pricePerNight = 45.0,
            deposit = 100.0,
            capacity = "Sleeps 4",
            weight = "6.8 kg",
            imageName = "gear_tent_family",
            stock = 5,
            pickupArea = "Bangi, Selangor",
            pickupLat = 2.9636,
            pickupLng = 101.7642,
            pickupExact = true,
            createdAt = 0L
        ),
        Gear(
            id = 3,
            sellerId = 1,
            locationId = 1,
            name = "A-frame tent (3 person)",
            category = GearCategory.TENTS,
            description = "Classic A-frame with steep walls that shed heavy rain fast. " +
                "Bright yellow, so you can find it again after the night walk.",
            pricePerNight = 30.0,
            deposit = 60.0,
            capacity = "Sleeps 3",
            weight = "4.1 kg",
            imageName = "gear_tent_aframe",
            stock = 4,
            pickupArea = "Bangi, Selangor",
            pickupLat = 2.9636,
            pickupLng = 101.7642,
            pickupExact = true,
            createdAt = 0L
        ),
        Gear(
            id = 4,
            sellerId = 1,
            locationId = 1,
            name = "Trekking pole tent (1 person)",
            category = GearCategory.TENTS,
            description = "Ultralight shelter that stands on your trekking poles. " +
                "Made for summit trips like Gunung Ledang, where every gram counts. Poles not included.",
            pricePerNight = 35.0,
            deposit = 120.0,
            capacity = "Sleeps 1",
            weight = "0.9 kg",
            imageName = "gear_tent_trekking",
            stock = 3,
            pickupArea = "Bangi, Selangor",
            pickupLat = 2.9636,
            pickupLng = 101.7642,
            pickupExact = true,
            createdAt = 0L
        ),
        Gear(
            id = 5,
            sellerId = 2,
            locationId = 2,
            name = "Parachute hammock",
            category = GearCategory.SLEEP,
            description = "Ripstop nylon hammock with tree straps and two carabiners. " +
                "Find two trees, clip in, done. Holds up to 150 kg.",
            pricePerNight = 12.0,
            deposit = 30.0,
            capacity = "1 person",
            weight = "0.6 kg",
            imageName = "gear_hammock",
            stock = 10,
            pickupArea = "Shah Alam, Selangor",
            pickupLat = 3.0733,
            pickupLng = 101.4985,
            createdAt = 0L
        ),
        Gear(
            id = 6,
            sellerId = 2,
            locationId = 2,
            name = "Mummy sleeping bag",
            category = GearCategory.SLEEP,
            description = "Warm enough for cold nights at Cameron Highlands. " +
                "Washed and aired after every rental. Packs into its own stuff sack.",
            pricePerNight = 10.0,
            deposit = 30.0,
            capacity = "Comfort 10°C",
            weight = "1.2 kg",
            imageName = "gear_sleeping_bag",
            stock = 15,
            pickupArea = "Shah Alam, Selangor",
            pickupLat = 3.0733,
            pickupLng = 101.4985,
            createdAt = 0L
        ),
        Gear(
            id = 7,
            sellerId = 2,
            locationId = 2,
            name = "Self-inflating mat",
            category = GearCategory.SLEEP,
            description = "Open the valve and it fills itself in a few minutes. " +
                "Three centimetres of foam between you and the roots and rocks.",
            pricePerNight = 8.0,
            deposit = 20.0,
            capacity = "183 × 51 cm",
            weight = "1.0 kg",
            imageName = "gear_mat",
            stock = 12,
            pickupArea = "Shah Alam, Selangor",
            pickupLat = 3.0733,
            pickupLng = 101.4985,
            createdAt = 0L
        ),
        Gear(
            id = 8,
            sellerId = 1,
            locationId = 1,
            name = "Portable butane stove",
            category = GearCategory.KITCHEN,
            description = "The same stove you see at every pasar malam, in a hard carry case. " +
                "Two butane cans included. Boils a pot of water in about five minutes.",
            pricePerNight = 12.0,
            deposit = 40.0,
            capacity = "1 burner",
            weight = "1.8 kg",
            imageName = "gear_stove_butane",
            stock = 10,
            pickupArea = "Bangi, Selangor",
            pickupLat = 2.9636,
            pickupLng = 101.7642,
            pickupExact = true,
            createdAt = 0L
        ),
        Gear(
            id = 9,
            sellerId = 1,
            locationId = 1,
            name = "Hiking burner and pot",
            category = GearCategory.KITCHEN,
            description = "Small gas burner that screws onto a canister, with a 1 litre pot that packs over it. " +
                "Best for hikers cooking Maggi at the summit.",
            pricePerNight = 15.0,
            deposit = 60.0,
            capacity = "1 L pot",
            weight = "0.7 kg",
            imageName = "gear_burner_kit",
            stock = 6,
            pickupArea = "Bangi, Selangor",
            pickupLat = 2.9636,
            pickupLng = 101.7642,
            pickupExact = true,
            createdAt = 0L
        ),
        Gear(
            id = 10,
            sellerId = 1,
            locationId = 1,
            name = "Mess kit set",
            category = GearCategory.KITCHEN,
            description = "Aluminium plate, pan, cup and water bottle that fit inside each other. " +
                "Rinsed and dried after every trip.",
            pricePerNight = 6.0,
            deposit = 15.0,
            capacity = "4 pieces",
            weight = "0.5 kg",
            imageName = "gear_mess_kit",
            stock = 15,
            pickupArea = "Bangi, Selangor",
            pickupLat = 2.9636,
            pickupLng = 101.7642,
            pickupExact = true,
            createdAt = 0L
        ),
        Gear(
            id = 11,
            sellerId = 1,
            locationId = 1,
            name = "Cooler box 45 L",
            category = GearCategory.KITCHEN,
            description = "Keeps drinks and ice cold for up to two days in the shade. " +
                "Fits about 60 cans and has a drain plug at the bottom.",
            pricePerNight = 15.0,
            deposit = 40.0,
            capacity = "45 litres",
            weight = "4.5 kg",
            imageName = "gear_cooler",
            stock = 8,
            pickupArea = "Bangi, Selangor",
            pickupLat = 2.9636,
            pickupLng = 101.7642,
            pickupExact = true,
            createdAt = 0L
        ),
        Gear(
            id = 12,
            sellerId = 2,
            locationId = 2,
            name = "LED camping lantern",
            category = GearCategory.CAMP_LIFE,
            description = "Bright enough for the whole tent, with a warm mode for late-night talks. " +
                "Charges by USB-C and lasts about 12 hours on low.",
            pricePerNight = 6.0,
            deposit = 20.0,
            capacity = "300 lumens",
            weight = "0.4 kg",
            imageName = "gear_lantern",
            stock = 20,
            pickupArea = "Shah Alam, Selangor",
            pickupLat = 3.0733,
            pickupLng = 101.4985,
            createdAt = 0L
        ),
        Gear(
            id = 13,
            sellerId = 2,
            locationId = 2,
            name = "Folding camp chair",
            category = GearCategory.CAMP_LIFE,
            description = "Padded seat with armrests and a cup holder. " +
                "Folds flat in two seconds and comes with a shoulder bag.",
            pricePerNight = 8.0,
            deposit = 25.0,
            capacity = "Holds 120 kg",
            weight = "2.3 kg",
            imageName = "gear_chair",
            stock = 16,
            pickupArea = "Shah Alam, Selangor",
            pickupLat = 3.0733,
            pickupLng = 101.4985,
            createdAt = 0L
        )
    )

    // Popular campsites around Peninsular Malaysia
    val campsites = listOf(
        Campsite("Janda Baik", "Pahang", 3.3290, 101.8640),
        Campsite("Hulu Langat", "Selangor", 3.1100, 101.8200),
        Campsite("Kuala Kubu Bharu", "Selangor", 3.5650, 101.6590),
        Campsite("Cameron Highlands", "Pahang", 4.4710, 101.3770),
        Campsite("Gunung Ledang", "Johor", 2.3730, 102.6080),
        Campsite("Sungai Lembing", "Pahang", 3.9150, 103.0350)
    )

    fun findCampsite(name: String?): Campsite {
        return campsites.firstOrNull { it.name == name } ?: campsites[0]
    }
}
