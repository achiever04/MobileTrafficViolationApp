package com.atharva.trafficviolationapp

import android.annotation.SuppressLint
import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.storage.FirebaseStorage

class MainApplication : Application() {

    companion object {
        lateinit var auth: FirebaseAuth
            private set

        @SuppressLint("StaticFieldLeak")
        lateinit var firestore: FirebaseFirestore
            private set

        lateinit var storage: FirebaseStorage
            private set
    }

    override fun onCreate() {
        super.onCreate()

        // ✅ Initialize Firebase once for the app
        FirebaseApp.initializeApp(this)

        // ✅ Initialize Firebase services globally
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        // ✅ Enable offline persistence for Firestore
        val settings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)
            .build()
        firestore.firestoreSettings = settings
    }
}
