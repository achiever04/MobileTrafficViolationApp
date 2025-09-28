package com.atharva.trafficviolationapp.models

import com.google.firebase.Timestamp

/**
 * Represents an application user, stored in Firestore.
 */
data class User(
    val uid: String = "",                          // Firebase Auth UID
    val name: String = "",                         // User’s full name
    val email: String = "",                        // Email for login
    val role: String = "user",                     // "user" (default) | "admin"
    val createdAt: Timestamp = Timestamp.now(),    // Account creation time
    val updatedAt: Timestamp = Timestamp.now()     // Last profile update
) {
    /** True if this user is an admin. */
    val isAdmin: Boolean
        get() = role.equals("admin", ignoreCase = true)

    /** True if user profile is minimally complete. */
    val isProfileComplete: Boolean
        get() = name.isNotBlank() && email.isNotBlank()
}
