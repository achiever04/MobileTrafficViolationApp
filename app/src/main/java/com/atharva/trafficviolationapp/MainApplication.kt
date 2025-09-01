package com.atharva.trafficviolationapp

import android.app.Application
import com.google.firebase.FirebaseApp

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize Firebase once for the app
        FirebaseApp.initializeApp(this)
    }
}
