package com.example.ytlist

import android.app.Application
import com.example.ytlist.data.AppDatabase
import com.example.ytlist.data.VideoRepository
import com.example.ytlist.network.YouTubeApi

class App : Application() {
    val repository: VideoRepository by lazy {
        VideoRepository(
            api = YouTubeApi.create(),
            dao = AppDatabase.get(this).savedVideoDao(),
        )
    }
}
