package com.atharva.trafficviolationapp.utils

import android.net.Uri
import com.atharva.trafficviolationapp.models.Violation
import com.atharva.trafficviolationapp.models.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

object FirebaseHelper {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }

    // 🔑 ---------------- AUTH ----------------
    fun getCurrentUser() = auth.currentUser

    suspend fun signInAnonymously(): Boolean {
        return try {
            auth.signInAnonymously().await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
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

    // ☁️ ---------------- STORAGE ----------------
    suspend fun uploadMedia(fileUri: Uri, path: String): String? {
        return try {
            val ref = storage.reference.child(path)
            ref.putFile(fileUri).await()
            ref.downloadUrl.await().toString()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    // 🚀 ---------------- COMPLETE VIOLATION UPLOAD ----------------
    suspend fun uploadAndSaveViolation(
        fileUri: Uri,
        mediaType: String,
        plate: String = ""
    ): Boolean {
        return try {
            val uid = auth.currentUser?.uid ?: "anonymous"
            val fileName = "violations/$uid/${System.currentTimeMillis()}_${fileUri.lastPathSegment}"

            // 1. Upload file to Storage
            val downloadUrl = uploadMedia(fileUri, fileName) ?: return false

            // 2. Create Violation object
            val violationId = firestore.collection("violations").document().id
            val violation = Violation(
                id = violationId,
                reporterUid = uid,
                mediaUrl = downloadUrl,
                mediaType = mediaType,
                plate = plate,
                status = "pending",
                createdAt = com.google.firebase.Timestamp.now()
            )

            // 3. Save to Firestore
            saveViolation(violation)
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
