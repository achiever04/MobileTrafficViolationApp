package com.atharva.trafficviolationapp.models

import com.google.firebase.Timestamp

data class User(
    val uid: String = "",                         // Firebase Auth UID
    val name: String = "",                        // User’s full name
    val email: String = "",                       // Email for login
    val role: String = "user",                    // "user" (default) | "admin"
    val createdAt: Timestamp = Timestamp.now(),   // Account creation time
    val updatedAt: Timestamp = Timestamp.now()    // Last profile update
)
