package com.atharva.trafficviolationapp.models

import com.google.firebase.Timestamp

data class Violation(
    val id: String = "",                 // Firestore doc ID
    val reporterUid: String = "",        // User who reported
    val mediaUrl: String = "",           // Link to image/video in Firebase Storage
    val mediaType: String = "image",     // "image" or "video"
    val plate: String = "",              // Detected license plate
    val latitude: Double? = null,        // Location latitude
    val longitude: Double? = null,       // Location longitude
    val status: String = "pending",      // pending | verified | rejected
    val createdAt: Timestamp = Timestamp.now() // Firestore native timestamp
)
