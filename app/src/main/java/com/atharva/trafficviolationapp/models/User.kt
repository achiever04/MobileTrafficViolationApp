package com.atharva.trafficviolationapp.models

import com.google.firebase.Timestamp

data class User(
    val uid: String = "",                   // Firebase Auth UID
    val name: String = "",                  // User’s full name
    val email: String = "",                 // Email for login
    val role: String = "reporter",          // reporter | admin
    val createdAt: Timestamp? = null        // Account creation time
)
