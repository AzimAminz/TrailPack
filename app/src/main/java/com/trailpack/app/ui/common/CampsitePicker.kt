package com.trailpack.app.ui.common

import android.content.Context
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.trailpack.app.R
import com.trailpack.app.data.local.SeedData
import com.trailpack.app.data.model.Campsite

// The same campsite list dialog is used on Home, Checkout and Profile
object CampsitePicker {

    fun show(context: Context, current: Campsite?, onPicked: (Campsite) -> Unit) {
        val campsites = SeedData.campsites
        val names = campsites.map { it.fullName }.toTypedArray()
        val selected = campsites.indexOfFirst { it.name == current?.name }

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.change_campsite)
            .setSingleChoiceItems(names, selected) { dialog, which ->
                onPicked(campsites[which])
                dialog.dismiss()
            }
            .show()
    }
}
