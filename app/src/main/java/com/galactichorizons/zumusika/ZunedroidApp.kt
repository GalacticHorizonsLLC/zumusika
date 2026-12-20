package com.galactichorizons.zumusika

import android.app.Application
import com.galactichorizons.zumusika.external.ExternalMediaController
import com.galactichorizons.zumusika.music.audio.MusicAudioEffects
import com.galactichorizons.zumusika.pinned.PinnedHomeStore
import com.galactichorizons.zumusika.music.repository.MusicLibraryRepository
import com.galactichorizons.zumusika.playback.ZunePlaybackPersistence
import com.galactichorizons.zumusika.playback.ZunePlayerController
import com.galactichorizons.zumusika.podcasts.repository.PodcastRepository
import com.galactichorizons.zumusika.ui.theme.ZuneThemePreferences
import com.galactichorizons.zumusika.wear.WatchTransferManager

class ZunedroidApp : Application() {
    lateinit var musicRepository: MusicLibraryRepository
        private set
    lateinit var audioEffects: MusicAudioEffects
        private set
    lateinit var podcastRepository: PodcastRepository
        private set
    lateinit var playbackPersistence: ZunePlaybackPersistence
        private set
    lateinit var playerController: ZunePlayerController
        private set
    lateinit var themePreferences: ZuneThemePreferences
        private set
    lateinit var externalMediaController: ExternalMediaController
        private set
    lateinit var watchTransferManager: WatchTransferManager
        private set
    lateinit var pinnedHomeStore: PinnedHomeStore
        private set

    override fun onCreate() {
        super.onCreate()
        musicRepository = MusicLibraryRepository(this)
        audioEffects = MusicAudioEffects(musicRepository.preferences)
        podcastRepository = PodcastRepository(this)
        playbackPersistence = ZunePlaybackPersistence(this)
        playerController = ZunePlayerController(this, playbackPersistence)
        themePreferences = ZuneThemePreferences(this)
        externalMediaController = ExternalMediaController(this)
        watchTransferManager = WatchTransferManager(this)
        pinnedHomeStore = PinnedHomeStore(this)
    }
}
