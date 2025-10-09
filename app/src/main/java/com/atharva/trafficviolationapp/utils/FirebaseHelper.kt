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

    // 🔒 ---------------- AUTH ----------------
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

    // 🚀 ---------------- COMPLETE VIOLATION UPLOAD (IMPROVED) ----------------
    /**
     * ✅ IMPROVED: Now uses ImageCompressor, handles video properly with thumbnail,
     * and supports location + description
     */
    suspend fun uploadAndSaveViolation(
        context: Context,
        fileUri: Uri,
        mediaType: String,
        plate: String = "",
        description: String = "",
        latitude: Double? = null,
        longitude: Double? = null
    ): Boolean {
        return try {
            val uid = auth.currentUser?.uid ?: return false

            // 1️⃣ Generate Base64 data with compression
            val base64Data: String?
            var videoThumbnailBase64: String? = null
            var videoDuration: Double? = null

            when (mediaType) {
                "image" -> {
                    // ✅ NEW: Use ImageCompressor for images
                    base64Data = ImageCompressor.compressAndEncodeImage(context, fileUri, maxSizeKB = 800)

                    if (base64Data == null) {
                        Log.e(TAG, "❌ Image compression failed")
                        return false
                    }

                    Log.d(TAG, "✅ Image compressed to ${base64Data.length / 1024}KB")
                }
                "video" -> {
                    // ✅ IMPROVED: Extract thumbnail properly for videos
                    videoThumbnailBase64 = VideoUtils.extractThumbnailBase64(context, fileUri)
                    videoDuration = VideoUtils.getVideoDuration(context, fileUri)

                    if (videoThumbnailBase64.isNullOrBlank()) {
                        Log.e(TAG, "❌ Video thumbnail extraction failed")
                        return false
                    }

                    // Store thumbnail as main mediaBase64 for display
                    base64Data = videoThumbnailBase64

                    Log.d(TAG, "✅ Video thumbnail extracted (${videoThumbnailBase64.length / 1024}KB, ${videoDuration}s)")
                }
                else -> {
                    Log.e(TAG, "❌ Unknown media type: $mediaType")
                    return false
                }
            }

            if (base64Data.isNullOrBlank()) return false

            // 2️⃣ Create Violation object with ALL fields
            val violationId = firestore.collection("violations").document().id
            val violation = Violation(
                id = violationId,
                reporterUid = uid,
                mediaBase64 = base64Data,
                mediaType = mediaType,
                videoThumbnailBase64 = videoThumbnailBase64, // ✅ NEW: Properly saved
                videoDuration = videoDuration, // ✅ NEW: Properly saved
                plate = plate,
                description = description, // ✅ NEW: Description support
                latitude = latitude, // ✅ NEW: Location support
                longitude = longitude, // ✅ NEW: Location support
                status = "pending",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )

            // 3️⃣ Save to Firestore
            val success = saveViolation(violation)

            if (success) {
                Log.d(TAG, "✅ Violation uploaded successfully: $violationId")
            } else {
                Log.e(TAG, "❌ Failed to save violation to Firestore")
            }

            success

        } catch (e: Exception) {
            Log.e(TAG, "❌ uploadAndSaveViolation failed: ${e.message}", e)
            false
        }
    }

    // 🆕 ---------------- HELPER FUNCTIONS ----------------

    /**
     * Validate if file size is acceptable before processing.
     */
    fun isFileSizeAcceptable(context: Context, uri: Uri, maxSizeMB: Int = 10): Boolean {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val sizeBytes = inputStream?.available() ?: 0
            inputStream?.close()

            val sizeMB = sizeBytes / (1024 * 1024)
            val acceptable = sizeMB <= maxSizeMB

            if (!acceptable) {
                Log.w(TAG, "⚠️ File too large: ${sizeMB}MB (max: ${maxSizeMB}MB)")
            }

            acceptable
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to check file size: ${e.message}", e)
            false
        }
    }

    /**
     * Get human-readable file size.
     */
    fun getFileSizeString(context: Context, uri: Uri): String {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val sizeBytes = inputStream?.available() ?: 0
            inputStream?.close()

            when {
                sizeBytes < 1024 -> "$sizeBytes B"
                sizeBytes < 1024 * 1024 -> "${sizeBytes / 1024} KB"
                else -> "${sizeBytes / (1024 * 1024)} MB"
            }
        } catch (e: Exception) {
            "Unknown"
        }
    }
}