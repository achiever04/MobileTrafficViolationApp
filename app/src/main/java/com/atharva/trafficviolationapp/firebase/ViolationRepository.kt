package com.atharva.trafficviolationapp.firebase

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import com.atharva.trafficviolationapp.models.Violation
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream

class ViolationRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val violationsRef = FirebaseFirestore.getInstance().collection("violations")

    /**
     * Upload any selected media (image/video) as Base64.
     * For videos, also returns thumbnailBase64 and duration.
     */
    fun uploadMediaAsBase64(context: Context, uri: Uri, mediaType: String): Pair<String?, Map<String, Any?>> {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Pair(null, emptyMap())

            val base64Data = Base64.encodeToString(bytes, Base64.DEFAULT)

            if (mediaType.equals("video", ignoreCase = true)) {
                val retriever = MediaMetadataRetriever()
                return try {
                    retriever.setDataSource(context, uri)

                    // Duration in seconds
                    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toDoubleOrNull()?.div(1000)

                    // Thumbnail at ~1s mark
                    val bitmap: Bitmap? = retriever.getFrameAtTime(1_000_000)
                    val thumbnailBase64 = bitmap?.let { bmp ->
                        val outputStream = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 60, outputStream)
                        Base64.encodeToString(outputStream.toByteArray(), Base64.DEFAULT)
                    }

                    Pair(
                        base64Data,
                        mapOf(
                            "videoThumbnailBase64" to thumbnailBase64,
                            "videoDuration" to duration
                        )
                    )
                } finally {
                    retriever.release()
                }
            }

            Pair(base64Data, emptyMap())
        } catch (e: Exception) {
            e.printStackTrace()
            Pair(null, emptyMap())
        }
    }

    /**
     * Save a violation to Firestore.
     * Automatically sets reporterUid and timestamps.
     */
    suspend fun reportViolation(violation: Violation): Boolean {
        return try {
            val reporterId = violation.reporterUid.ifBlank { auth.currentUser?.uid ?: "anonymous" }
            val v = violation.copy(
                reporterUid = reporterId,
                createdAt = violation.createdAt,
                updatedAt = Timestamp.now()
            )

            val docRef = violationsRef.add(v).await()
            violationsRef.document(docRef.id).update("id", docRef.id).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** Get all violations (newest first) */
    suspend fun getAllViolations(): List<Violation> {
        return try {
            val snapshot = violationsRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get().await()
            snapshot.toObjects(Violation::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /** Get current user's violations only */
    suspend fun getUserViolations(): List<Violation> {
        return try {
            val uid = auth.currentUser?.uid ?: return emptyList()
            val snapshot = violationsRef
                .whereEqualTo("reporterUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get().await()
            snapshot.toObjects(Violation::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /** Update status (verified/rejected) */
    suspend fun updateStatus(id: String, newStatus: String): Boolean {
        return try {
            val updates = mapOf(
                "status" to newStatus,
                "updatedAt" to Timestamp.now(),
                "verifiedBy" to (auth.currentUser?.uid ?: "system")
            )
            violationsRef.document(id).update(updates).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** Update any fields dynamically */
    suspend fun updateViolation(id: String, updates: Map<String, Any?>): Boolean {
        return try {
            val updatesWithTimestamp = updates.toMutableMap().apply {
                this["updatedAt"] = Timestamp.now()
            }
            violationsRef.document(id).update(updatesWithTimestamp).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** Delete a violation (admin use) */
    suspend fun deleteViolation(id: String): Boolean {
        return try {
            violationsRef.document(id).delete().await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
