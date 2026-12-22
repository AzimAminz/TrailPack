package com.trailpack.app.util

// Checks for the "List an item" form. Each one returns an error message, or null if fine.
object ListingValidator {

    fun checkName(name: String): String? = when {
        name.isEmpty() -> "Give your gear a name"
        name.length < 3 -> "Name looks too short"
        else -> null
    }

    fun checkPrice(text: String): String? {
        val price = text.toDoubleOrNull()
        return when {
            text.isEmpty() -> "Enter a price"
            price == null || price <= 0 -> "Price must be more than 0"
            price > 1000 -> "That's a lot for one night"
            else -> null
        }
    }

    // A deposit of 0 is allowed
    fun checkDeposit(text: String): String? {
        val deposit = text.toDoubleOrNull()
        return when {
            text.isEmpty() -> "Enter a deposit, or 0"
            deposit == null || deposit < 0 -> "Deposit can't be negative"
            else -> null
        }
    }

    fun checkStock(text: String): String? {
        val stock = text.toIntOrNull()
        return when {
            text.isEmpty() -> "How many?"
            stock == null || stock < 1 -> "At least 1"
            stock > 99 -> "Up to 99"
            else -> null
        }
    }

    // Broken units can't be more than the units the seller owns
    fun checkOutOfService(units: Int, stock: Int): String? = when {
        units < 0 -> "Can't be negative"
        units > stock -> "You only have $stock"
        else -> null
    }

    fun checkDescription(text: String): String? = if (text.length < 15) "Tell renters a bit more (15 characters or more)" else null
}
