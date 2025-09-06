package com.atharva.trafficviolationapp.utils

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.atharva.trafficviolationapp.models.User
import com.atharva.trafficviolationapp.models.Violation
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object FirebaseHelper {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    // 🔑 ---------------- AUTH ----------------
    fun getCurrentUser() = auth.currentUser

    suspend fun registerUser(email: String, password: String, name: String, role: String): Boolean {
        return try {
            // 1. Create user with Firebase Auth
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: return false

            // 2. Build User object
            val user = User(
                uid = uid,
                name = name,
                email = email,
                role = "user" // default role
                // createdAt will auto-fill with Timestamp.now()
            )

            // 3. Save to Firestore
            saveUser(user)
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun loginUser(email: String, password: String): Boolean {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun logoutUser() {
        auth.signOut()
    }

    suspend fun getUserProfile(uid: String): User? {
        return try {
            val snapshot = firestore.collection("users")
                .document(uid)
                .get()
                .await()
            snapshot.toObject(User::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // 👤 ---------------- USER ----------------
    suspend fun saveUser(user: User): Boolean {
        return try {
            firestore.collection("users")
                .document(user.uid)
                .set(user)
                .await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // 🚦 ---------------- VIOLATION ----------------
    suspend fun saveViolation(violation: Violation): Boolean {
        return try {
            firestore.collection("violations")
                .document(violation.id)
                .set(violation)
                .await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // 🚀 ---------------- COMPLETE VIOLATION UPLOAD ----------------
    suspend fun uploadAndSaveViolation(
        context: Context,
        fileUri: Uri,
        mediaType: String,
        plate: String = ""
    ): Boolean {
        return try {
            val uid = auth.currentUser?.uid ?: return false

            // 1. Convert media to Base64
            val base64Data = context.contentResolver.openInputStream(fileUri)?.use { inputStream ->
                val bytes = inputStream.readBytes()
                Base64.encodeToString(bytes, Base64.DEFAULT)
            } ?: return false

            // 2. Create Violation object (Base64 stored directly)
            val violationId = firestore.collection("violations").document().id
            val violation = Violation(
                id = violationId,
                reporterUid = uid,
                mediaBase64 = base64Data,
                mediaType = mediaType,
                plate = plate,
                status = "pending",
                createdAt = Timestamp.now()
            )

            // 3. Save to Firestore
            saveViolation(violation)
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
