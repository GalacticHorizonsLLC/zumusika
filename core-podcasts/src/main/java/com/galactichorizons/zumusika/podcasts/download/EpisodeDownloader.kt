package com.galactichorizons.zumusika.podcasts.download

import android.content.Context
import com.galactichorizons.zumusika.podcasts.data.PodcastDao
import com.galactichorizons.zumusika.podcasts.model.DownloadProgress
import com.galactichorizons.zumusika.podcasts.model.DownloadStatus
import com.galactichorizons.zumusika.podcasts.model.PodcastEpisode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class EpisodeDownloader(
    context: Context,
    private val dao: PodcastDao,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val rootDir = File(context.applicationContext.filesDir, "podcasts").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _progress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val progress: StateFlow<Map<String, DownloadProgress>> = _progress.asStateFlow()

    fun enqueueDownload(episode: PodcastEpisode) {
        if (activeJobs.containsKey(episode.uuid)) return
        if (episode.audioUrl.isBlank()) return
        val job = scope.launch {
            runDownload(episode)
        }
        activeJobs[episode.uuid] = job
    }

    fun cancelDownload(episodeUuid: String) {
        activeJobs.remove(episodeUuid)?.cancel()
        _progress.update { it - episodeUuid }
        scope.launch {
            dao.updateDownload(episodeUuid, DownloadStatus.NOT_DOWNLOADED.ordinal, null, 0L)
        }
    }

    fun deleteDownload(episode: PodcastEpisode) {
        cancelDownload(episode.uuid)
        episode.localFilePath?.let { path ->
            runCatching { File(path).delete() }
        }
        scope.launch {
            dao.updateDownload(episode.uuid, DownloadStatus.NOT_DOWNLOADED.ordinal, null, episode.fileSizeBytes)
        }
    }

    fun totalStorageBytes(): Long =
        rootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private suspend fun runDownload(episode: PodcastEpisode) {
        val dir = File(rootDir, episode.podcastUuid).apply { mkdirs() }
        val ext = guessExtension(episode.audioUrl)
        val target = File(dir, "${episode.uuid}.$ext")
        val partFile = File(dir, "${episode.uuid}.$ext.part")

        dao.updateDownload(episode.uuid, DownloadStatus.DOWNLOADING.ordinal, null, episode.fileSizeBytes)
        _progress.update {
            it + (episode.uuid to DownloadProgress(episode.uuid, 0L, episode.fileSizeBytes, DownloadStatus.DOWNLOADING))
        }

        try {
            val request = Request.Builder()
                .url(episode.audioUrl)
                .header("User-Agent", "Zumusika/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                val body = response.body ?: throw IllegalStateException("Empty body")
                val total = body.contentLength().takeIf { it > 0L } ?: episode.fileSizeBytes
                var downloaded = 0L
                var lastEmit = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (scope.isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 150L) {
                                lastEmit = now
                                _progress.update {
                                    it + (episode.uuid to DownloadProgress(episode.uuid, downloaded, total, DownloadStatus.DOWNLOADING))
                                }
                            }
                        }
                    }
                }
                if (!partFile.renameTo(target)) {
                    partFile.copyTo(target, overwrite = true)
                    partFile.delete()
                }
                dao.updateDownload(episode.uuid, DownloadStatus.DOWNLOADED.ordinal, target.absolutePath, target.length())
                _progress.update {
                    it + (episode.uuid to DownloadProgress(episode.uuid, target.length(), target.length(), DownloadStatus.DOWNLOADED))
                }
            }
        } catch (_: Exception) {
            runCatching { partFile.delete() }
            dao.updateDownload(episode.uuid, DownloadStatus.FAILED.ordinal, null, episode.fileSizeBytes)
            _progress.update {
                it + (episode.uuid to DownloadProgress(episode.uuid, 0L, episode.fileSizeBytes, DownloadStatus.FAILED))
            }
        } finally {
            activeJobs.remove(episode.uuid)
        }
    }

    private fun guessExtension(url: String): String {
        val clean = url.substringBefore("?").lowercase()
        return when {
            clean.endsWith(".m4a") -> "m4a"
            clean.endsWith(".aac") -> "aac"
            clean.endsWith(".ogg") -> "ogg"
            clean.endsWith(".opus") -> "opus"
            clean.endsWith(".wav") -> "wav"
            else -> "mp3"
        }
    }
}
