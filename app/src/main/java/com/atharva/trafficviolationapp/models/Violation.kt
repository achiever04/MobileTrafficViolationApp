package com.atharva.trafficviolationapp.models

import com.google.firebase.Timestamp

/**
 * Represents a reported traffic violation.
 */
data class Violation(
    val id: String = "",                   // Firestore doc ID
    val reporterUid: String = "",          // UID of reporting user

    // 🔹 Media fields
    val mediaBase64: String = "",          // Base64-encoded media (image or video)
    val mediaType: String = "image",       // "image" or "video"

    // 🔹 Video-specific fields
    val videoThumbnailBase64: String? = null,   // Thumbnail for videos
    val videoDuration: Double? = null,          // Duration in seconds (for videos)

    // 🔹 Metadata
    val plate: String = "",                // Detected license plate
    val latitude: Double? = null,          // Location latitude
    val longitude: Double? = null,         // Location longitude
    val description: String = "",          // Optional free-text description

    // 🔹 Status & audit info
    val status: String = "pending",        // "pending", "verified", or "rejected"
    val verifiedBy: String? = null,        // Admin UID who verified/rejected

    // 🔹 Timestamps
    val createdAt: Timestamp = Timestamp.now(),  // Firestore timestamp when created
    val updatedAt: Timestamp = Timestamp.now()   // Last updated timestamp
) {
    /** True if this violation is still pending review. */
    val isPending: Boolean
        get() = status.equals("pending", ignoreCase = true)

    /** Convenience flag for verified violations. */
    val isVerified: Boolean
        get() = status.equals("verified", ignoreCase = true)

    /** True if violation was rejected. */
    val isRejected: Boolean
        get() = status.equals("rejected", ignoreCase = true)

    /** Quick human-readable label */
    fun statusLabel(): String = when (status.lowercase()) {
        "verified" -> "✅ Verified"
        "rejected" -> "❌ Rejected"
        else -> "⏳ Pending"
    }
}
