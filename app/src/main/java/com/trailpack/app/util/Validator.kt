package com.trailpack.app.util

// Simple input checks. Each one returns an error message, or null if the input is fine.
object Validator {

    private val emailPattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val phonePattern = Regex("^01[0-9]{8,9}$")

    fun checkName(name: String): String? = when {
        name.isEmpty() -> "Please enter your name"
        name.length < 3 -> "Name looks too short"
        else -> null
    }

    fun checkEmail(email: String): String? = when {
        email.isEmpty() -> "Please enter your email"
        !emailPattern.matches(email) -> "That doesn't look like an email"
        else -> null
    }

    // Malaysian mobile numbers, e.g. 0123456789. Dashes and spaces are removed first.
    fun checkPhone(phone: String): String? {
        val clean = phone.replace("-", "").replace(" ", "")
        return when {
            clean.isEmpty() -> "Please enter your phone number"
            !phonePattern.matches(clean) -> "Use a Malaysian mobile number, e.g. 0123456789"
            else -> null
        }
    }

    fun checkPassword(password: String): String? = when {
        password.isEmpty() -> "Please enter a password"
        password.length < 6 -> "Use at least 6 characters"
        else -> null
    }
}
