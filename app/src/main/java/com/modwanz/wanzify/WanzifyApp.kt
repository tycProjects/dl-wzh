package com.modwanz.wanzify

import android.app.Application
import com.modwanz.wanzify.data.local.AppDatabase
import com.modwanz.wanzify.data.local.LocalMusicScanner
import com.modwanz.wanzify.data.local.PrefsManager
import com.modwanz.wanzify.data.remote.YoutubeApiClient
import com.modwanz.wanzify.data.repository.MusicRepository

class WanzifyApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var prefs: PrefsManager
        private set

    lateinit var repository: MusicRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        prefs = PrefsManager(this)
        repository = MusicRepository(
            context = this,
            db = database,
            youtubeApi = YoutubeApiClient.service,
            localScanner = LocalMusicScanner(this),
            prefs = prefs
        )
    }
}
