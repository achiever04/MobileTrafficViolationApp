package com.atharva.trafficviolationapp.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Utility for compressing images before Base64 encoding to avoid Firestore size limits.
 * Firestore has a 1MB document size limit, so we compress images appropriately.
 */
object ImageCompressor {

    private const val TAG = "ImageCompressor"

    // Maximum dimensions for uploaded images
    private const val MAX_WIDTH = 1920
    private const val MAX_HEIGHT = 1920

    // Target file size in KB (adjust based on your needs)
    private const val TARGET_SIZE_KB = 800 // ~800KB to stay under 1MB with other fields

    /**
     * Compress an image from Uri and return compressed Bitmap.
     * Handles EXIF orientation and resizing.
     */
    fun compressImageFromUri(context: Context, uri: Uri, maxSizeKB: Int = TARGET_SIZE_KB): Bitmap? {
        return try {
            // Decode with inJustDecodeBounds to get dimensions first
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream, null, options)
            }

            // Calculate inSampleSize for downsampling
            options.inSampleSize = calculateInSampleSize(options, MAX_WIDTH, MAX_HEIGHT)
            options.inJustDecodeBounds = false

            // Decode the actual bitmap
            val bitmap = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream, null, options)
            } ?: return null

            // Fix orientation based on EXIF data
            val rotatedBitmap = fixOrientation(context, uri, bitmap)

            // Further compress if needed to meet size requirements
            val compressed = compressToTargetSize(rotatedBitmap, maxSizeKB)

            Log.d(TAG, "✅ Image compressed successfully")
            compressed

        } catch (e: Exception) {
            Log.e(TAG, "❌ compressImageFromUri failed: ${e.message}", e)
            null
        }
    }

    /**
     * Compress bitmap to target size in KB.
     */
    fun compressToTargetSize(bitmap: Bitmap, targetSizeKB: Int): Bitmap {
        var quality = 90
        var outputStream: ByteArrayOutputStream

        do {
            outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            val sizeKB = outputStream.size() / 1024

            if (sizeKB <= targetSizeKB) break

            quality -= 5
            outputStream.reset()
        } while (quality > 20) // Don't go below 20% quality

        Log.d(TAG, "🗜️ Compressed to ${outputStream.size() / 1024}KB at $quality% quality")
        return bitmap
    }

    /**
     * Convert compressed Bitmap to Base64 string.
     */
    fun bitmapToBase64(bitmap: Bitmap, quality: Int = 85): String {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        val bytes = outputStream.toByteArray()
        return android.util.Base64.encodeToString(bytes, android.util.Base64.DEFAULT)
    }

    /**
     * Complete flow: Uri → Compressed Bitmap → Base64.
     */
    fun compressAndEncodeImage(context: Context, uri: Uri, maxSizeKB: Int = TARGET_SIZE_KB): String? {
        val compressedBitmap = compressImageFromUri(context, uri, maxSizeKB) ?: return null
        return bitmapToBase64(compressedBitmap)
    }

    /**
     * Calculate sample size for downsampling large images.
     */
    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val height = options.outHeight
        val width = options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2

            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }

        return inSampleSize
    }

    /**
     * Fix image orientation based on EXIF data.
     * Many phones save images rotated, this corrects it.
     */
    private fun fixOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return bitmap
            val exif = ExifInterface(inputStream)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                else -> return bitmap
            }

            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) {
                bitmap.recycle() // Free memory
            }

            Log.d(TAG, "🔄 Fixed image orientation: $orientation")
            rotated
        } catch (e: IOException) {
            Log.e(TAG, "❌ Failed to fix orientation: ${e.message}", e)
            bitmap
        }
    }

    /**
     * Get estimated Base64 size from bitmap without encoding.
     */
    fun getEstimatedBase64Size(bitmap: Bitmap, quality: Int = 85): Int {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        val bytes = outputStream.toByteArray()
        // Base64 increases size by ~33%
        return (bytes.size * 1.33).toInt()
    }

    /**
     * Check if Uri points to a valid image.
     */
    fun isValidImage(context: Context, uri: Uri): Boolean {
        return try {
            val type = context.contentResolver.getType(uri)
            type?.startsWith("image/") == true
        } catch (e: Exception) {
            false
        }
    }
}