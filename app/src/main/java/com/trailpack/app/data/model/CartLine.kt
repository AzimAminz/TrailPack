package com.trailpack.app.data.model

// Not a table. This is the result of joining cart_items with gear and users,
// so the bag screen gets the name, price, photo and seller in one query.
data class CartLine(
    val gearId: Int,
    val name: String,
    val category: String,
    val imageName: String,
    val pricePerNight: Double,
    val deposit: Double,
    val quantity: Int,
    val sellerId: Int,
    val sellerName: String,
    val pickupArea: String,
    val stock: Int,
    val unavailableUnits: Int
)
