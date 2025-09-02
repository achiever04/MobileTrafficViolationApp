package com.atharva.trafficviolationapp.firebase

import android.net.Uri
import com.atharva.trafficviolationapp.models.Violation
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

class ViolationRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val violationsRef = firestore.collection("violations")

    // ✅ Upload media (image/video) and return download URL
    suspend fun uploadMedia(uri: Uri, type: String): String? {
        return try {
            val ext = if (type.lowercase() == "video") "mp4" else "jpg"
            val fileName = "violations/${System.currentTimeMillis()}.$ext"
            val ref = storage.reference.child(fileName)

            ref.putFile(uri).await()
            ref.downloadUrl.await().toString()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // ✅ Save violation to Firestore
    suspend fun reportViolation(violation: Violation): Boolean {
        return try {
            val v = violation.copy(
                reporterUid = if (violation.reporterUid.isBlank()) {
                    auth.currentUser?.uid ?: "anonymous"
                } else violation.reporterUid
            )

            val docRef = violationsRef.add(v).await()
            violationsRef.document(docRef.id).update("id", docRef.id).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // ✅ Get all violations (ordered by newest first)
    suspend fun getAllViolations(): List<Violation> {
        return try {
            val snapshot = violationsRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get().await()
            snapshot.toObjects(Violation::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    // ✅ Get violations of current user only
    suspend fun getUserViolations(): List<Violation> {
        return try {
            val uid = auth.currentUser?.uid ?: return emptyList()
            val snapshot = violationsRef
                .whereEqualTo("reporterUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get().await()
            snapshot.toObjects(Violation::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    // ✅ Update status (verified/rejected)
    suspend fun updateStatus(id: String, newStatus: String): Boolean {
        return try {
            violationsRef.document(id).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to com.google.firebase.Timestamp.now(),
                    "verifiedBy" to (auth.currentUser?.uid ?: "system")
                )
            ).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // ✅ Update any violation fields dynamically
    suspend fun updateViolation(id: String, updates: Map<String, Any?>): Boolean {
        return try {
            val updatesWithTimestamp = updates.toMutableMap().apply {
                this["updatedAt"] = com.google.firebase.Timestamp.now()
            }
            violationsRef.document(id).update(updatesWithTimestamp).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // ✅ Delete a violation (in case admin needs cleanup)
    suspend fun deleteViolation(id: String): Boolean {
        return try {
            violationsRef.document(id).delete().await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
