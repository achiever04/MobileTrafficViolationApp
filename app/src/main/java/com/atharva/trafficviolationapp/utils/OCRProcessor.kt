package com.atharva.trafficviolationapp.utils

import android.content.Context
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

            // 🔎 Extract text blocks
            val allText = result.text.trim()
            Log.d(TAG, "Extracted Text: $allText")

            // Simple heuristic: license plates are usually short (5–10 chars, alphanumeric)
            val plateCandidate = result.textBlocks
                .flatMap { it.lines }
                .map { it.text.replace("\\s+".toRegex(), "").uppercase() }
                .firstOrNull { it.length in 5..10 && it.matches("^[A-Z0-9-]+$".toRegex()) }

            plateCandidate ?: allText.ifBlank { null }
        } catch (e: Exception) {
            Log.e(TAG, "OCR failed: ${e.message}", e)
            null
        }
    }
}
