package com.atharva.trafficviolationapp.utils

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File

object VideoUtils {

    /**
     * Extracts a thumbnail (Bitmap) from a video Uri.
     */
    fun extractThumbnail(context: Context, videoUri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, videoUri)
            retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) // ~1s
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            retriever.release()
        }
    }

    /**
     * Extracts a Base64-encoded thumbnail directly for Firestore.
     */
    fun extractThumbnailBase64(context: Context, videoUri: Uri): String? {
        val bitmap = extractThumbnail(context, videoUri) ?: return null
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
        val bytes = outputStream.toByteArray()
        return Base64.encodeToString(bytes, Base64.DEFAULT)
    }

    /**
     * Reads video duration in seconds from a Uri.
     */
    fun getVideoDuration(context: Context, videoUri: Uri): Double {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, videoUri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationStr?.toDoubleOrNull()?.div(1000) ?: 0.0
        } catch (e: Exception) {
            e.printStackTrace()
            0.0
        } finally {
            retriever.release()
        }
    }

    /**
     * Deletes a local video file by path.
     */
    fun deleteLocalFile(videoPath: String) {
        try {
            val file = File(videoPath)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
