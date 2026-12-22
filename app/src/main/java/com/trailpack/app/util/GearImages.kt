package com.trailpack.app.util

import android.graphics.BitmapFactory
import android.widget.ImageView
import com.trailpack.app.R
import java.io.File

// Sample gear uses photos inside the app (drawables).
// Gear listed by a seller uses a photo file saved in the app's own storage.
object GearImages {

    fun imageFor(imageName: String): Int = when (imageName) {
        "gear_tent_dome" -> R.drawable.gear_tent_dome
        "gear_tent_family" -> R.drawable.gear_tent_family
        "gear_tent_aframe" -> R.drawable.gear_tent_aframe
        "gear_tent_trekking" -> R.drawable.gear_tent_trekking
        "gear_hammock" -> R.drawable.gear_hammock
        "gear_sleeping_bag" -> R.drawable.gear_sleeping_bag
        "gear_mat" -> R.drawable.gear_mat
        "gear_stove_butane" -> R.drawable.gear_stove_butane
        "gear_burner_kit" -> R.drawable.gear_burner_kit
        "gear_mess_kit" -> R.drawable.gear_mess_kit
        "gear_cooler" -> R.drawable.gear_cooler
        "gear_lantern" -> R.drawable.gear_lantern
        "gear_chair" -> R.drawable.gear_chair
        else -> R.drawable.bg_campsite
    }

    // Use this everywhere a gear photo is shown
    fun load(imageView: ImageView, imageName: String, maxSize: Int = 720) {
        val isFile = imageName.startsWith("/")
        if (!isFile) {
            imageView.setImageResource(imageFor(imageName))
            return
        }

        val file = File(imageName)
        if (!file.exists()) {
            imageView.setImageResource(R.drawable.bg_campsite)
            return
        }

        // Step 1: read only the size of the photo
        val options = BitmapFactory.Options()
        options.inJustDecodeBounds = true
        BitmapFactory.decodeFile(imageName, options)

        // Step 2: shrink big photos so the list stays smooth
        var sample = 1
        while (options.outWidth / (sample * 2) >= maxSize && options.outHeight / (sample * 2) >= maxSize) {
            sample *= 2
        }
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        imageView.setImageBitmap(BitmapFactory.decodeFile(imageName, options))
    }
}
