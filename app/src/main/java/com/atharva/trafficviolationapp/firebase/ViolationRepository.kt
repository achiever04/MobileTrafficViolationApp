package com.atharva.trafficviolationapp.firebase

import android.net.Uri
import com.atharva.trafficviolationapp.models.Violation
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

/**
 * A simple manager for uploading media and CRUD operations on "violations" collection.
 * Uses callback-style completion so you don't need extra coroutine Play Services libs.
 */
class ViolationRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val violationsRef = firestore.collection("violations")

    /**
     * Uploads media (image/video) to Firebase Storage.
     * - uri: file Uri selected by user
     * - type: "image" or "video" (to pick extension)
     * - onComplete: returns download URL or null on failure
     */
    fun uploadMedia(uri: Uri, type: String, onComplete: (downloadUrl: String?) -> Unit) {
        val ext = if (type.lowercase() == "video") "mp4" else "jpg"
        val fileName = "violations/${System.currentTimeMillis()}.$ext"
        val ref = storage.reference.child(fileName)

        ref.putFile(uri)
            .addOnSuccessListener {
                ref.downloadUrl
                    .addOnSuccessListener { url -> onComplete(url.toString()) }
                    .addOnFailureListener { _ -> onComplete(null) }
            }
            .addOnFailureListener { _ ->
                onComplete(null)
            }
    }

    /**
     * Creates a new violation document in Firestore.
     * - violation: Violation object (id will be set by Firestore)
     * - onComplete: success boolean and optional Exception
     */
    fun reportViolation(violation: Violation, onComplete: (success: Boolean, error: Exception?) -> Unit) {
        // ensure reporterUid exists
        val v = violation.copy(reporterUid = if (violation.reporterUid.isBlank()) (auth.currentUser?.uid ?: "anonymous") else violation.reporterUid)
        violationsRef.add(v)
            .addOnSuccessListener { docRef ->
                // update the id field inside document for easy retrieval later
                violationsRef.document(docRef.id).update("id", docRef.id)
                    .addOnSuccessListener { onComplete(true, null) }
                    .addOnFailureListener { e -> onComplete(false, e) }
            }
            .addOnFailureListener { e ->
                onComplete(false, e)
            }
    }

    /**
     * Fetch all violations (use for admin UI).
     * - onComplete returns a List<Violation>.
     */
    fun getAllViolations(onComplete: (List<Violation>) -> Unit) {
        violationsRef.get()
            .addOnSuccessListener { snapshot ->
                val list = snapshot.toObjects(Violation::class.java)
                onComplete(list)
            }
            .addOnFailureListener {
                onComplete(emptyList())
            }
    }

    /**
     * Update status (e.g., pending -> verified/rejected)
     */
    fun updateStatus(id: String, newStatus: String, onComplete: (success: Boolean, error: Exception?) -> Unit) {
        violationsRef.document(id)
            .update("status", newStatus)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e) }
    }
}
