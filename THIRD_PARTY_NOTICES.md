# zumusika Open Source Attribution & Notices

zumusika (designed by Galactic Horizons LLC) is free software licensed and distributed under the GNU General Public License v3.0 (GPLv3). It combines and adapts components from the following open-source projects:

1. **RetroMusicPlayer** (https://github.com/RetroMusicPlayer/RetroMusicPlayer)
   - License: GNU General Public License v3.0 (GPLv3)
   - Forked/adapted in `:core-music` (MediaStore repositories, audio metadata models,
     blacklist/whitelist filtering, album/artist/genre/folder aggregation, play counts,
     smart playlists, and library query logic).

2. **Pocket Casts Android** (https://github.com/Automattic/pocket-casts-android)
   - License: Mozilla Public License Version 2.0 (MPL-2.0), combined into this GPLv3 Larger Work pursuant to MPL-2.0 Section 3.3.
   - Forked/adapted in `:core-podcasts` and `:app/playback` (`ShiftyTrimSilenceProcessor`,
     `AudioNoisyManager`, `MediaButtonEventHandler` immediate-play-when-paused logic,
     `FocusManager` audio focus and device-removed guard, Media3 `MediaLibraryService`
     `onPlaybackResumption` and foreground notification architecture).
   - zumusika is not affiliated with or endorsed by Automattic or Pocket Casts.

3. **MetroUI** (`:metroui` module)
   - Provides Selawik typography, `MetroPanorama`, `MetroPivot`,
     `MetroAppBar`, `MetroLiveTile`, `MetroLongListSelector`, `MetroPredictiveBackHost`,
     `MetroContinuumOverlay`, `metroTilt()`, and color recipes.
