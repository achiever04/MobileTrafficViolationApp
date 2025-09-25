package com.atharva.trafficviolationapp.models

import com.google.firebase.Timestamp

data class Violation(
    val id: String = "",                  // Firestore doc ID
    val reporterUid: String = "",         // UID of reporting user

    // 🔹 Media fields
    val mediaBase64: String = "",         // Base64-encoded media (image or video)
    val mediaType: String = "image",      // "image" or "video"

    // 🔹 Video-specific fields
    val videoThumbnailBase64: String? = null,  // Thumbnail for videos
    val videoDuration: Double? = null,         // Duration in seconds (for videos)

    // 🔹 Metadata
    val plate: String = "",               // Detected license plate
    val latitude: Double? = null,         // Location latitude
    val longitude: Double? = null,        // Location longitude
    val description: String = "",         // Optional free-text description

    // 🔹 Status & audit info
    val status: String = "pending",       // "pending", "verified", or "rejected"
    val verifiedBy: String? = null,       // Admin UID who verified/rejected

    // 🔹 Timestamps
    val createdAt: Timestamp = Timestamp.now(),  // Firestore timestamp when created
    val updatedAt: Timestamp = Timestamp.now()   // Last updated timestamp
)
