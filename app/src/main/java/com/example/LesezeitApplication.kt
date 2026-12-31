package com.example

import android.app.Application
import com.example.data.AppContainer

class LesezeitApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(
                this,
                com.google.firebase.FirebaseOptions.Builder()
                    .setApplicationId("1:1234567890:android:abc123")
                    .setApiKey("local-test-key")
                    .setProjectId("local-test")
                    .build()
            )
        }
        container = AppContainer(this)
    }
}
