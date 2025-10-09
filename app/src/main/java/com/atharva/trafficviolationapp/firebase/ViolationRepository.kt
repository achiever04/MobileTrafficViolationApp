package com.atharva.trafficviolationapp.firebase

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import com.atharva.trafficviolationapp.models.Violation
import com.atharva.trafficviolationapp.utils.ImageCompressor
import com.atharva.trafficviolationapp.utils.VideoUtils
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
     * ✅ IMPROVED: Upload media with compression and proper video handling.
     * For videos, returns thumbnail and metadata.
     */
    fun uploadMediaAsBase64(context: Context, uri: Uri, mediaType: String): Pair<String?, Map<String, Any?>> {
        return try {
            if (mediaType.equals("image", ignoreCase = true)) {
                // ✅ NEW: Use ImageCompressor for images
                val base64Data = ImageCompressor.compressAndEncodeImage(context, uri, maxSizeKB = 800)

                if (base64Data != null) {
                    Pair(base64Data, emptyMap())
                } else {
                    Pair(null, emptyMap())
                }

            } else if (mediaType.equals("video", ignoreCase = true)) {
                // ✅ Video handling with thumbnail extraction
                val retriever = MediaMetadataRetriever()
                return try {
                    retriever.setDataSource(context, uri)

                    // Duration in seconds
                    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toDoubleOrNull()?.div(1000)

                    // Thumbnail at ~1s mark with compression
                    val bitmap: Bitmap? = retriever.getFrameAtTime(1_000_000)
                    val thumbnailBase64 = bitmap?.let { bmp ->
                        val outputStream = ByteArrayOutputStream()
                        // ✅ Compress thumbnail to 60% quality
                        bmp.compress(Bitmap.CompressFormat.JPEG, 60, outputStream)
                        Base64.encodeToString(outputStream.toByteArray(), Base64.DEFAULT)
                    }

                    // Note: We're only storing thumbnail, not full video
                    // Full video would exceed Firestore limits
                    Pair(
                        thumbnailBase64,
                        mapOf(
                            "videoThumbnailBase64" to thumbnailBase64,
                            "videoDuration" to duration
                        )
                    )
                } finally {
                    retriever.release()
                }
            } else {
                Pair(null, emptyMap())
            }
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

    /**
     * ✅ IMPROVED: Get all violations with optional pagination support.
     */
    suspend fun getAllViolations(limit: Int = 50): List<Violation> {
        return try {
            val snapshot = violationsRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get().await()
            snapshot.toObjects(Violation::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /**
     * ✅ IMPROVED: Get current user's violations with pagination support.
     */
    suspend fun getUserViolations(limit: Int = 50): List<Violation> {
        return try {
            val uid = auth.currentUser?.uid ?: return emptyList()
            val snapshot = violationsRef
                .whereEqualTo("reporterUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get().await()
            snapshot.toObjects(Violation::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /**
     * 🆕 Get violations by status with pagination.
     */
    suspend fun getViolationsByStatus(status: String, limit: Int = 50): List<Violation> {
        return try {
            val snapshot = violationsRef
                .whereEqualTo("status", status)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get().await()
            snapshot.toObjects(Violation::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /**
     * 🆕 Search violations by plate number.
     */
    suspend fun searchByPlate(plateNumber: String): List<Violation> {
        return try {
            val snapshot = violationsRef
                .whereEqualTo("plate", plateNumber.uppercase())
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

    /**
     * 🆕 Get violation statistics for admin dashboard.
     */
    suspend fun getViolationStats(): Map<String, Int> {
        return try {
            val allViolations = getAllViolations(limit = 1000)
            mapOf(
                "total" to allViolations.size,
                "pending" to allViolations.count { it.status == "pending" },
                "verified" to allViolations.count { it.status == "verified" },
                "rejected" to allViolations.count { it.status == "rejected" }
            )
        } catch (e: Exception) {
            e.printStackTrace()
            emptyMap()
        }
    }

    /**
     * 🆕 Get violations within a date range.
     */
    suspend fun getViolationsByDateRange(
        startTimestamp: Timestamp,
        endTimestamp: Timestamp
    ): List<Violation> {
        return try {
            val snapshot = violationsRef
                .whereGreaterThanOrEqualTo("createdAt", startTimestamp)
                .whereLessThanOrEqualTo("createdAt", endTimestamp)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get().await()
            snapshot.toObjects(Violation::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /**
     * 🆕 Get violations near a location (simple implementation).
     */
    suspend fun getViolationsNearLocation(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 5.0
    ): List<Violation> {
        return try {
            val allViolations = getAllViolations(limit = 1000)

            allViolations.filter { violation ->
                if (violation.latitude != null && violation.longitude != null) {
                    val distance = calculateDistance(
                        latitude, longitude,
                        violation.latitude, violation.longitude
                    )
                    distance <= radiusKm * 1000
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return earthRadius * c
    }
}