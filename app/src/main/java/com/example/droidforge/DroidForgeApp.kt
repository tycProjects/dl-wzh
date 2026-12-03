package com.example.droidforge

import android.app.Application
import com.google.android.material.color.DynamicColors

class DroidForgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ProjectStore.init(this)
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
