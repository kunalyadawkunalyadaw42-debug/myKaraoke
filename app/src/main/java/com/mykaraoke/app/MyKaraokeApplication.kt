package com.mykaraoke.app

import android.app.Application
import com.mykaraoke.app.data.db.KaraokeDatabase

class MyKaraokeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Lazily initialize database singleton
        KaraokeDatabase.getInstance(this)
    }
}
