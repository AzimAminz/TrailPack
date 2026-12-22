package com.trailpack.app.data.repository

// Result of an action that can be refused by a business rule
sealed class Outcome<out T> {
    data class Ok<T>(val value: T) : Outcome<T>()
    data class Refused(val reason: String) : Outcome<Nothing>()
}

// Thrown inside a transaction to stop it. Room then rolls everything back.
class RuleBroken(val reason: String) : Exception(reason)
