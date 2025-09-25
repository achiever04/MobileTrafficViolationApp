package com.atharva.trafficviolationapp.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

object OCRProcessor {

    private const val TAG = "OCRProcessor"

    /**
     * Extract license plate text from an image Uri
     */
    suspend fun extractPlateFromUri(context: Context, uri: Uri): String? {
        return try {
            val image = InputImage.fromFilePath(context, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val result = recognizer.process(image).await()

            val allText = result.text.trim()
            Log.d(TAG, "🔎 Extracted Text: $allText")

            val candidates = result.textBlocks
                .flatMap { it.lines }
                .map { it.text.replace("\\s+".toRegex(), "").uppercase() }
                .filter { it.length in 5..12 && it.matches("^[A-Z0-9-]+$".toRegex()) }

            Log.d(TAG, "✅ Candidates: $candidates")

            val indianRegex = Regex("^[A-Z]{2}[0-9]{1,2}[A-Z]{0,2}[0-9]{1,4}$")
            val genericRegex = Regex("^[A-Z0-9-]{5,12}$")

            candidates.firstOrNull { indianRegex.matches(it) }
                ?: candidates.firstOrNull { genericRegex.matches(it) }
                ?: candidates.firstOrNull()
                ?: allText.ifBlank { null }
        } catch (e: Exception) {
            Log.e(TAG, "❌ OCR failed: ${e.message}", e)
            null
        }
    }

    /**
     * Draw bounding boxes on detected text for debugging.
     * For development / preview only.
     */
    suspend fun drawBoundingBoxes(context: Context, uri: Uri): Bitmap? {
        return try {
            val image = InputImage.fromFilePath(context, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val result = recognizer.process(image).await()

            // Decode bitmap from Uri if InputImage has no internal bitmap
            val bitmap: Bitmap = image.bitmapInternal
                ?: context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: return null

            val mutable = bitmap.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(mutable)
            val paint = Paint().apply {
                color = Color.RED
                style = Paint.Style.STROKE
                strokeWidth = 4f
                textSize = 36f
            }

            result.textBlocks.forEach { block ->
                block.boundingBox?.let { rect ->
                    canvas.drawRect(rect, paint)
                    canvas.drawText(block.text, rect.left.toFloat(), rect.top.toFloat() - 10, paint)
                }
            }

            Log.d(TAG, "📸 Bounding boxes drawn for debug")
            mutable
        } catch (e: Exception) {
            Log.e(TAG, "❌ Bounding box overlay failed: ${e.message}", e)
            null
        }
    }
}
