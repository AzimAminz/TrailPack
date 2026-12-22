package com.trailpack.app.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.trailpack.app.domain.RentalPolicy
import java.io.File
import java.security.MessageDigest

data class SavedReceipt(val path: String, val hash: String)

// Copies a receipt image into the app's private folder and fingerprints it,
// so the same receipt can't be used for two payments.
object ReceiptStore {

    private val allowedTypes = listOf("image/jpeg", "image/png", "image/webp")

    // Call on a background thread. Throws IllegalArgumentException with a message the user can read.
    fun save(context: Context, uri: Uri): SavedReceipt {
        val resolver = context.contentResolver

        // Step 1: only photos or screenshots
        val type = resolver.getType(uri)
        if (type !in allowedTypes) throw IllegalArgumentException("Use a JPG, PNG or WEBP image of the receipt")

        // Step 2: size limit
        val size = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
        if (size != null && size > RentalPolicy.MAX_RECEIPT_BYTES) throw IllegalArgumentException("The receipt image must be 5 MB or less")

        // Step 3: copy and hash in one pass
        val folder = File(context.filesDir, "receipts")
        if (!folder.exists()) folder.mkdirs()
        val file = File(folder, "receipt_${System.currentTimeMillis()}.img")
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        resolver.openInputStream(uri).use { input ->
            if (input == null) throw IllegalArgumentException("Couldn't open that image")
            file.outputStream().use { out ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > RentalPolicy.MAX_RECEIPT_BYTES) {
                        file.delete()
                        throw IllegalArgumentException("The receipt image must be 5 MB or less")
                    }
                    digest.update(buffer, 0, read)
                    out.write(buffer, 0, read)
                }
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        return SavedReceipt(file.absolutePath, hash)
    }

    fun delete(path: String) {
        File(path).delete()
    }
}
