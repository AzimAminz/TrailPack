package com.trailpack.app.data.model

// All gear categories in one place, so we don't mistype them.
object GearCategory {
    const val ALL = "All"
    const val TENTS = "Tents"
    const val SLEEP = "Sleep"
    const val KITCHEN = "Kitchen"
    const val CAMP_LIFE = "Camp life"

    val list = listOf(ALL, TENTS, SLEEP, KITCHEN, CAMP_LIFE)
}
