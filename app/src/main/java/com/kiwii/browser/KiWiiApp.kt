package com.kiwii.browser

import android.app.Application
import com.kiwii.browser.data.Repo

class KiWiiApp : Application() {
    lateinit var repo: Repo
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repo(this)
    }
}
