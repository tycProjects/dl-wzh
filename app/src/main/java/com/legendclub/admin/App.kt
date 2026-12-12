package com.legendclub.admin

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.legendclub.admin.data.Session

/** Firebase is initialised in code (client config only, no secrets), same project as the user app. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) FirebaseApp.initializeApp(this, FirebaseOptions.Builder()
            .setApiKey("AIzaSyA9Xa6CSJ1kPaTNOxUsyjkwraKJOrAM2RI").setApplicationId("1:935616938265:android:d5b6bf4f652f6610f34588").setProjectId("legend-club-99aeb")
            .setGcmSenderId("935616938265").setStorageBucket("legend-club-99aeb.firebasestorage.app").setDatabaseUrl(BuildConfig.DATABASE_URL).build())
        Session.init(this)
    }
}
