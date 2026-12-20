package com.galactichorizons.zumusika.wear

import android.app.Application

class WearZumusikaApp : Application() {
    lateinit var mediaStore: WearMediaStore
        private set
    lateinit var playbackManager: WearPlaybackManager
        private set

    override fun onCreate() {
        super.onCreate()
        mediaStore = WearMediaStore(this)
        playbackManager = WearPlaybackManager(this)
    }
}
