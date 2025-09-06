package com.atharva.trafficviolationapp.models

import com.google.firebase.Timestamp

data class Violation(
    val id: String = "",                  // Firestore doc ID
    val reporterUid: String = "",         // UID of reporting user
    val mediaBase64: String = "",         // 📌 Media stored as Base64 (instead of URL)
    val mediaType: String = "image",      // "image" or "video"
    val plate: String = "",               // Detected license plate
    val latitude: Double? = null,         // Location latitude
    val longitude: Double? = null,        // Location longitude
    val description: String = "",         // Optional free-text description
    val status: String = "pending",       // pending | verified | rejected
    val verifiedBy: String? = null,       // Admin UID who verified/rejected
    val createdAt: Timestamp = Timestamp.now(),  // Firestore timestamp when created
    val updatedAt: Timestamp = Timestamp.now()   // Last updated timestamp
)
