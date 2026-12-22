package com.trailpack.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream

// Copies a photo the seller picked into the app's own folder, made smaller.
// We keep our own copy because the gallery link can stop working later.
object PhotoStore {

    private const val MAX_SIDE = 1280
    private const val FOLDER = "listing_photos"

    // Call this on a background thread. Returns the saved file path.
    fun saveFromGallery(context: Context, uri: Uri): String {
        // Step 1: read the photo, already scaled down
        val bitmap = decodeSmall(context, uri)

        // Step 2: save it as a JPEG in files/listing_photos/
        val folder = File(context.filesDir, FOLDER)
        if (!folder.exists()) folder.mkdirs()
        val file = File(folder, "listing_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        return file.absolutePath
    }

    // Remove a photo we saved before (sample gear photos are not files, so they are skipped)
    fun delete(path: String?) {
        if (path != null && path.startsWith("/")) File(path).delete()
    }

    private fun decodeSmall(context: Context, uri: Uri): Bitmap {
        // Android 9+ can scale while decoding, and it also turns the photo the right way up
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > MAX_SIDE) {
                    val scale = MAX_SIDE.toFloat() / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
            }
        }

        // Older phones: read the size first, then decode at a smaller sample size
        val options = BitmapFactory.Options()
        options.inJustDecodeBounds = true
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IllegalArgumentException("Could not read that photo")
    }
}
