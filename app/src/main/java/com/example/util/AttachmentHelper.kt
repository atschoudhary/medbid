package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.MarketplaceRules
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class ValidatedAttachment(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val previewBase64: String?
)

object AttachmentHelper {

    fun createPrescriptionCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "prescriptions").apply { mkdirs() }
        val file = File(dir, "rx_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun readAndValidate(
        context: Context,
        uri: Uri,
        maxSizeMb: Long = 10L
    ): Result<ValidatedAttachment> {
        return runCatching {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri) ?: inferMimeFromUri(uri)
            val fileName = queryFileName(context, uri) ?: "document_${System.currentTimeMillis()}"
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Could not read selected file.")

            val validationError = MarketplaceRules.validateAttachment(
                mimeType = rawMime,
                sizeBytes = bytes.size.toLong(),
                maxMb = maxSizeMb
            )
            if (validationError != null) error(validationError)

            val previewBase64 = if (rawMime.startsWith("image/")) {
                compressImageToBase64(bytes)
            } else {
                null
            }

            ValidatedAttachment(
                fileName = fileName.take(160),
                mimeType = rawMime.lowercase(),
                sizeBytes = bytes.size.toLong(),
                previewBase64 = previewBase64
            )
        }
    }

    private fun compressImageToBase64(bytes: ByteArray): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > 900 || bounds.outHeight / sampleSize > 900) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val out = ByteArrayOutputStream()
        var quality = 65
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > 130_000 && quality > 25) {
            out.reset()
            quality -= 15
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        bitmap.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun decodePreviewBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return runCatching {
            val decoded = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
        }.getOrNull()
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }

    private fun inferMimeFromUri(uri: Uri): String {
        val path = uri.toString().lowercase()
        return when {
            path.endsWith(".pdf") -> "application/pdf"
            path.endsWith(".png") -> "image/png"
            else -> "image/jpeg"
        }
    }
}
