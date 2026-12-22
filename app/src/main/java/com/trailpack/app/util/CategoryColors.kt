package com.trailpack.app.util

import android.content.Context
import android.content.res.ColorStateList
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.trailpack.app.R
import com.trailpack.app.data.model.GearCategory

// Each category has its own pale colour with a darker text colour of the same hue
object CategoryColors {

    private fun colorsFor(category: String): Pair<Int, Int> = when (category) {
        GearCategory.TENTS -> Pair(R.color.cat_tents_bg, R.color.cat_tents_ink)
        GearCategory.SLEEP -> Pair(R.color.cat_sleep_bg, R.color.cat_sleep_ink)
        GearCategory.KITCHEN -> Pair(R.color.cat_kitchen_bg, R.color.cat_kitchen_ink)
        GearCategory.CAMP_LIFE -> Pair(R.color.cat_camp_bg, R.color.cat_camp_ink)
        else -> Pair(R.color.pill_neutral_bg, R.color.pill_neutral_ink)
    }

    // Paint a small pill TextView with the category colours
    fun applyTo(context: Context, pill: TextView, category: String) {
        val (bg, ink) = colorsFor(category)
        pill.text = category
        pill.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, bg))
        pill.setTextColor(ContextCompat.getColor(context, ink))
    }
}
