package com.atharva.trafficviolationapp.firebase

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.atharva.trafficviolationapp.models.Violation
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.Timestamp
import kotlinx.coroutines.tasks.await

class ViolationRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val violationsRef = FirebaseFirestore.getInstance().collection("violations")

    // ✅ Convert any selected file (image/video) to Base64
    fun uploadMediaAsBase64(context: Context, uri: Uri, mediaType: String): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bytes = inputStream?.readBytes()
            inputStream?.close()

            if (bytes != null) {
                Base64.encodeToString(bytes, Base64.DEFAULT)
            } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // ✅ Save violation to Firestore
    suspend fun reportViolation(violation: Violation): Boolean {
        return try {
            val reporterId = violation.reporterUid.ifBlank {
                auth.currentUser?.uid ?: "anonymous"
            }

            val v = violation.copy(
                reporterUid = reporterId,
                createdAt = violation.createdAt, // Violation model already ensures default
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
                    "updatedAt" to Timestamp.now(),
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
    @Suppress("unused")
    suspend fun updateViolation(id: String, updates: Map<String, Any?>): Boolean {
        return try {
            val updatesWithTimestamp = updates.toMutableMap().apply {
                this["updatedAt"] = Timestamp.now()
            }
            violationsRef.document(id).update(updatesWithTimestamp).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // ✅ Delete a violation (in case admin needs cleanup)
    @Suppress("unused")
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
