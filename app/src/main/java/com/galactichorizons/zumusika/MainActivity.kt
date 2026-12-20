package com.galactichorizons.zumusika

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.galactichorizons.zumusika.backup.ZumusikaBackupHelper
import com.galactichorizons.zumusika.music.artwork.AlbumArtworkEmbedder
import com.galactichorizons.zumusika.music.model.Album
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.playback.ZunePlaybackService
import com.galactichorizons.zumusika.ui.ZunedroidAppRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var openNowPlayingSignal by mutableStateOf(false)
    private var opmlImportStatus by mutableStateOf<String?>(null)
    private var preferencesBackupStatus by mutableStateOf<String?>(null)
    private var pendingDeleteCallback: (() -> Unit)? = null
    private var pendingArtworkRetryAlbum: Album? = null
    private var pendingArtworkIsRemove: Boolean = false
    private var artworkStatusCallback: ((String) -> Unit)? = null

    private val audioPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val app = application as ZunedroidApp
        lifecycleScope.launch { app.musicRepository.refreshLibrary() }
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private val opmlImportLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = application as ZunedroidApp
        lifecycleScope.launch {
            opmlImportStatus = "reading export file..."
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (text.isNullOrBlank()) {
                opmlImportStatus = "could not read selected file."
                return@launch
            }
            val imported = app.podcastRepository.importOpml(text) { done, total, count ->
                opmlImportStatus = "importing $done of $total ($count added)..."
            }
            opmlImportStatus = "imported $imported podcast subscriptions."
        }
    }

    private val opmlExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/x-opml")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = application as ZunedroidApp
        lifecycleScope.launch {
            val xml = app.podcastRepository.exportOpml()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(xml) }
                    true
                }.getOrDefault(false)
            }
            opmlImportStatus = if (ok) "saved opml export file." else "failed to save opml file."
        }
    }

    private val prefsExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = application as ZunedroidApp
        lifecycleScope.launch {
            preferencesBackupStatus = "exporting preferences..."
            val (json, summary) = ZumusikaBackupHelper.exportJson(app.musicRepository, app.podcastRepository)
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                    true
                }.getOrDefault(false)
            }
            preferencesBackupStatus = if (ok) {
                "exported ${summary.audiobooks} audiobooks, ${summary.hiddenSongs} hidden, ${summary.favorites} favorites, ${summary.playlists} playlists, ${summary.musicHistory} history, ${summary.podcastEpisodesTotal} podcast states."
            } else {
                "failed to save backup file."
            }
        }
    }

    private val prefsImportLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = application as ZunedroidApp
        lifecycleScope.launch {
            preferencesBackupStatus = "importing preferences..."
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (text.isNullOrBlank()) {
                preferencesBackupStatus = "could not read backup file."
                return@launch
            }
            val result = runCatching {
                ZumusikaBackupHelper.importJson(text, app.musicRepository, app.podcastRepository)
            }
            preferencesBackupStatus = result.fold(
                onSuccess = { s ->
                    "restored ${s.audiobooks} audiobooks, ${s.hiddenSongs} hidden, ${s.favorites} favorites, ${s.playlists} playlists, ${s.musicHistory} history, ${s.podcastEpisodesMatched}/${s.podcastEpisodesTotal} podcast states."
                },
                onFailure = { "invalid backup file: ${it.message ?: "parse error"}" }
            )
        }
    }

    private val artworkWriteRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val app = application as ZunedroidApp
        val album = pendingArtworkRetryAlbum
        val isRemove = pendingArtworkIsRemove
        val cb = artworkStatusCallback
        pendingArtworkRetryAlbum = null
        pendingArtworkIsRemove = false
        artworkStatusCallback = null
        if (result.resultCode == Activity.RESULT_OK && album != null) {
            lifecycleScope.launch {
                if (isRemove) {
                    val res = AlbumArtworkEmbedder.removeArtworkFromAlbum(this@MainActivity, album)
                    app.musicRepository.bumpArtworkVersion()
                    cb?.invoke(res.message)
                } else {
                    val cached = withContext(Dispatchers.IO) {
                        val f = AlbumArtworkEmbedder.cachedArtworkFile(this@MainActivity, album.id)
                        if (f.exists()) f.readBytes() else null
                    }
                    val res = AlbumArtworkEmbedder.searchDownloadAndEmbed(this@MainActivity, album, cached)
                    app.musicRepository.bumpArtworkVersion()
                    cb?.invoke(res.message)
                }
            }
        } else {
            cb?.invoke(
                if (isRemove) "cleared cached artwork (file write permission denied)."
                else "artwork saved to app cache (file write permission denied)."
            )
        }
    }

    private val deleteRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val app = application as ZunedroidApp
        if (result.resultCode == Activity.RESULT_OK) {
            lifecycleScope.launch { app.musicRepository.refreshLibrary() }
            pendingDeleteCallback?.invoke()
        }
        pendingDeleteCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ZunedroidApp
        if (intent?.getBooleanExtra(ZunePlaybackService.EXTRA_OPEN_NOW_PLAYING, false) == true) {
            openNowPlayingSignal = true
        }

        requestInitialPermissionsIfNeeded()
        lifecycleScope.launch { app.musicRepository.refreshLibrary() }

        setContent {
            ZunedroidAppRoot(
                app = app,
                openNowPlayingSignal = openNowPlayingSignal,
                onConsumedOpenNowPlaying = { openNowPlayingSignal = false },
                opmlImportStatus = opmlImportStatus,
                preferencesBackupStatus = preferencesBackupStatus,
                onPickOpmlImportFile = {
                    opmlImportLauncher.launch(arrayOf("text/xml", "application/xml", "text/x-opml", "text/plain", "*/*"))
                },
                onPickOpmlExportFile = {
                    opmlExportLauncher.launch("zumusika-podcasts.opml")
                },
                onPickPreferencesExportFile = {
                    prefsExportLauncher.launch("zumusika-preferences.json")
                },
                onPickPreferencesImportFile = {
                    prefsImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onRequestArtworkWritePermission = { album, songs, isRemove, onResult ->
                    val sender = AlbumArtworkEmbedder.createWriteRequestIntentSender(this, songs)
                    if (sender != null) {
                        pendingArtworkRetryAlbum = album
                        pendingArtworkIsRemove = isRemove
                        artworkStatusCallback = onResult
                        artworkWriteRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    } else {
                        onResult(if (isRemove) "cleared cached artwork." else "artwork saved to app cache.")
                    }
                },
                onDeleteSongs = { songs, onComplete ->
                    handleDeleteSongs(songs, onComplete)
                },
                onRequestAudioPermission = { requestAudioPermission() },
                onRequestNotificationPermission = { requestNotificationPermission() }
            )
        }
    }

    private fun handleDeleteSongs(songs: List<Song>, onComplete: () -> Unit) {
        val app = application as ZunedroidApp
        val sender = app.musicRepository.createDeleteRequestIntentSender(songs)
        if (sender != null) {
            pendingDeleteCallback = onComplete
            deleteRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } else {
            lifecycleScope.launch {
                app.musicRepository.deleteSongsLegacy(songs)
                onComplete()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(ZunePlaybackService.EXTRA_OPEN_NOW_PLAYING, false)) {
            openNowPlayingSignal = true
        }
    }

    override fun onStart() {
        super.onStart()
        val app = application as ZunedroidApp
        app.playerController.connect()
        app.externalMediaController.start()
    }

    override fun onResume() {
        super.onResume()
        (application as ZunedroidApp).externalMediaController.refresh()
    }

    override fun onStop() {
        (application as ZunedroidApp).externalMediaController.stop()
        super.onStop()
    }

    override fun onDestroy() {
        (application as ZunedroidApp).playerController.disconnect()
        super.onDestroy()
    }

    private fun requestInitialPermissionsIfNeeded() {
        val perms = mutableListOf<String>()
        val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, audioPerm) != PackageManager.PERMISSION_GRANTED) {
            perms += audioPerm
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            perms += Manifest.permission.POST_NOTIFICATIONS
        }
        if (perms.isNotEmpty()) {
            audioPermLauncher.launch(perms.toTypedArray())
        }
    }

    private fun requestAudioPermission() {
        val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        audioPermLauncher.launch(arrayOf(audioPerm))
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
