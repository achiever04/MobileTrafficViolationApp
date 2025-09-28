package com.atharva.trafficviolationapp

import android.app.Application
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.storage.FirebaseStorage

class MainApplication : Application() {

    companion object {
        lateinit var auth: FirebaseAuth
            private set

        lateinit var firestore: FirebaseFirestore
            private set

        lateinit var storage: FirebaseStorage
            private set

        lateinit var appContext: Context
            private set
    }

    override fun onCreate() {
        super.onCreate()

        // Save global context
        appContext = applicationContext

        // Initialize Firebase once for the app
        FirebaseApp.initializeApp(this)

        // Initialize Firebase services globally
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        // Enable offline persistence for Firestore
        val settings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)
            .build()
        firestore.firestoreSettings = settings
    }
}
