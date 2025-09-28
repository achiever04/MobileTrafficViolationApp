package com.atharva.trafficviolationapp.utils

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.atharva.trafficviolationapp.models.User
import com.atharva.trafficviolationapp.models.Violation
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object FirebaseHelper {

    private const val TAG = "FirebaseHelper"

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    // 🔑 ---------------- AUTH ----------------
    fun getCurrentUser() = auth.currentUser

    suspend fun registerUser(
        email: String,
        password: String,
        name: String,
        role: String = "user"
    ): Boolean {
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: return false

            val user = User(
                uid = uid,
                name = name,
                email = email,
                role = role
            )

            saveUser(user)
        } catch (e: Exception) {
            Log.e(TAG, "❌ registerUser failed: ${e.message}", e)
            false
        }
    }

    suspend fun loginUser(email: String, password: String): Boolean {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ loginUser failed: ${e.message}", e)
            false
        }
    }

    fun logoutUser() {
        auth.signOut()
    }

    // Returns role only (via callback)
    fun getUserRole(uid: String, callback: (String?) -> Unit) {
        firestore.collection("users").document(uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val role = snapshot.toObject(User::class.java)?.role
                callback(role)
            }
            .addOnFailureListener {
                Log.e(TAG, "❌ getUserRole failed", it)
                callback(null)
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
            Log.e(TAG, "❌ saveUser failed: ${e.message}", e)
            false
        }
    }

    suspend fun getUserById(uid: String): User? {
        return try {
            val snapshot = firestore.collection("users").document(uid).get().await()
            snapshot.toObject(User::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "❌ getUserById failed: ${e.message}", e)
            null
        }
    }

    suspend fun getAllUsers(): List<User> {
        return try {
            val snapshot = firestore.collection("users").get().await()
            snapshot.toObjects(User::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "❌ getAllUsers failed: ${e.message}", e)
            emptyList()
        }
    }

    // 🚦 ---------------- VIOLATION ----------------
    suspend fun saveViolation(violation: Violation): Boolean {
        return try {
            val docRef = if (violation.id.isBlank()) {
                firestore.collection("violations").document()
            } else {
                firestore.collection("violations").document(violation.id)
            }

            val violationWithId = violation.copy(id = docRef.id)
            docRef.set(violationWithId).await()
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ saveViolation failed: ${e.message}", e)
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

            // 1️⃣ Generate Base64 data
            val base64Data: String? = when (mediaType) {
                "image" -> context.contentResolver.openInputStream(fileUri)?.use { inputStream ->
                    val bytes = inputStream.readBytes()
                    Base64.encodeToString(bytes, Base64.DEFAULT)
                }
                "video" -> {
                    // Extract video thumbnail Base64
                    VideoUtils.extractThumbnailBase64(context, fileUri)
                }
                else -> null
            }

            if (base64Data.isNullOrBlank()) return false

            // 2️⃣ Create Violation object
            val violationId = firestore.collection("violations").document().id
            val violation = Violation(
                id = violationId,
                reporterUid = uid,
                mediaBase64 = base64Data,
                mediaType = mediaType,
                plate = plate,
                status = "pending",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )

            // 3️⃣ Save to Firestore
            saveViolation(violation)
        } catch (e: Exception) {
            Log.e(TAG, "❌ uploadAndSaveViolation failed: ${e.message}", e)
            false
        }
    }
}
