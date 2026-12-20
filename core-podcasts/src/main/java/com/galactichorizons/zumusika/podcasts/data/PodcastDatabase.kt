/*
 * Adapted from Pocket Casts Android (MPL-2.0) for Zunedroid (2026).
 */
package com.galactichorizons.zumusika.podcasts.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "podcasts")
data class PodcastEntity(
    @PrimaryKey val uuid: String,
    val title: String,
    val author: String,
    val description: String,
    val feedUrl: String,
    val artworkUrl: String,
    val category: String = "",
    val isSubscribed: Boolean = true,
    val autoDownload: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val trimSilenceOrdinal: Int = 0,
    val volumeBoost: Boolean = false,
    val startFromSecs: Int = 0,
    val skipLastSecs: Int = 0,
    val lastRefreshedMs: Long = 0L,
    val addedAtMs: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
)

@Entity(
    tableName = "episodes",
    indices = [Index("podcastUuid"), Index("publishedAtMs"), Index("downloadStatus")]
)
data class EpisodeEntity(
    @PrimaryKey val uuid: String,
    val podcastUuid: String,
    val title: String,
    val description: String,
    val audioUrl: String,
    val artworkUrl: String = "",
    val publishedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val playedUpToMs: Long = 0L,
    val isPlayed: Boolean = false,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val fileSizeBytes: Long = 0L,
    val localFilePath: String? = null,
    val downloadStatus: Int = 0,
    val chaptersJson: String? = null,
    val lastPlayedMs: Long = 0L
)

@Entity(tableName = "up_next")
data class UpNextEntity(
    @PrimaryKey val episodeUuid: String,
    val position: Int,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks", indices = [Index("episodeUuid")])
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val episodeUuid: String,
    val podcastUuid: String,
    val timeMs: Long,
    val title: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface PodcastDao {
    @Query("SELECT * FROM podcasts WHERE isSubscribed = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeSubscribedPodcasts(): Flow<List<PodcastEntity>>

    @Query("SELECT * FROM podcasts WHERE isSubscribed = 1")
    suspend fun getSubscribedPodcasts(): List<PodcastEntity>

    @Query("SELECT * FROM podcasts WHERE uuid = :uuid")
    suspend fun getPodcast(uuid: String): PodcastEntity?

    @Query("SELECT * FROM podcasts WHERE feedUrl = :feedUrl LIMIT 1")
    suspend fun getPodcastByFeedUrl(feedUrl: String): PodcastEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPodcast(entity: PodcastEntity)

    @Query("UPDATE podcasts SET isSubscribed = 0 WHERE uuid = :uuid")
    suspend fun unsubscribePodcast(uuid: String)

    @Query("UPDATE podcasts SET isPinned = :pinned WHERE uuid = :uuid")
    suspend fun setPodcastPinned(uuid: String, pinned: Boolean)

    @Query("UPDATE podcasts SET autoDownload = :enabled WHERE uuid = :uuid")
    suspend fun setAutoDownload(uuid: String, enabled: Boolean)

    @Query("UPDATE podcasts SET playbackSpeed = :speed, trimSilenceOrdinal = :trimOrdinal, volumeBoost = :boost WHERE uuid = :uuid")
    suspend fun updatePodcastEffects(uuid: String, speed: Float, trimOrdinal: Int, boost: Boolean)

    @Query("UPDATE podcasts SET lastRefreshedMs = :timeMs WHERE uuid = :uuid")
    suspend fun updateLastRefreshed(uuid: String, timeMs: Long)

    @Query("SELECT * FROM episodes WHERE podcastUuid = :podcastUuid ORDER BY publishedAtMs DESC")
    fun observeEpisodesForPodcast(podcastUuid: String): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes ORDER BY publishedAtMs DESC LIMIT 300")
    fun observeAllEpisodes(): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE downloadStatus = 3 ORDER BY publishedAtMs DESC")
    fun observeDownloadedEpisodes(): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE lastPlayedMs > 0 ORDER BY lastPlayedMs DESC LIMIT 50")
    fun observeRecentEpisodes(): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE uuid = :uuid")
    suspend fun getEpisode(uuid: String): EpisodeEntity?

    @Query("SELECT * FROM episodes WHERE podcastUuid = :podcastUuid")
    suspend fun getEpisodesForPodcast(podcastUuid: String): List<EpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpisodesIgnore(entities: List<EpisodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpisode(entity: EpisodeEntity)

    @Query("UPDATE episodes SET playedUpToMs = :posMs, lastPlayedMs = :nowMs, isPlayed = :played WHERE uuid = :uuid")
    suspend fun updateProgress(uuid: String, posMs: Long, nowMs: Long, played: Boolean)

    @Query("UPDATE episodes SET isPlayed = :played, playedUpToMs = CASE WHEN :played THEN durationMs ELSE 0 END WHERE uuid = :uuid")
    suspend fun setPlayed(uuid: String, played: Boolean)

    @Query("UPDATE episodes SET isPlayed = :played, playedUpToMs = CASE WHEN :played THEN durationMs ELSE 0 END WHERE uuid IN (:uuids)")
    suspend fun setPlayedBatch(uuids: List<String>, played: Boolean)

    @Query("UPDATE episodes SET isPlayed = :played, playedUpToMs = :playedUpToMs, lastPlayedMs = :lastPlayedMs WHERE uuid = :uuid")
    suspend fun restoreEpisodeState(uuid: String, played: Boolean, playedUpToMs: Long, lastPlayedMs: Long)

    @Query("SELECT * FROM podcasts")
    suspend fun getAllPodcasts(): List<PodcastEntity>

    @Query("SELECT * FROM episodes")
    suspend fun getAllEpisodesUnbounded(): List<EpisodeEntity>

    @Query("UPDATE episodes SET isStarred = :starred WHERE uuid = :uuid")
    suspend fun setStarred(uuid: String, starred: Boolean)

    @Query("UPDATE episodes SET isArchived = :archived WHERE uuid = :uuid")
    suspend fun setArchived(uuid: String, archived: Boolean)

    @Query("UPDATE episodes SET downloadStatus = :status, localFilePath = :localPath, fileSizeBytes = :sizeBytes WHERE uuid = :uuid")
    suspend fun updateDownload(uuid: String, status: Int, localPath: String?, sizeBytes: Long)

    @Query("DELETE FROM episodes WHERE podcastUuid = :podcastUuid AND downloadStatus != 3")
    suspend fun deleteNonDownloadedEpisodesForPodcast(podcastUuid: String)

    @Query("SELECT * FROM up_next ORDER BY position ASC")
    fun observeUpNext(): Flow<List<UpNextEntity>>

    @Query("SELECT * FROM up_next ORDER BY position ASC")
    suspend fun getUpNext(): List<UpNextEntity>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM up_next")
    suspend fun nextUpNextPosition(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUpNext(entity: UpNextEntity)

    @Query("DELETE FROM up_next WHERE episodeUuid = :episodeUuid")
    suspend fun removeFromUpNext(episodeUuid: String)

    @Query("DELETE FROM up_next")
    suspend fun clearUpNext()

    @Query("SELECT * FROM bookmarks ORDER BY createdAtMs DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE episodeUuid = :episodeUuid ORDER BY timeMs ASC")
    fun observeBookmarksForEpisode(episodeUuid: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(entity: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)
}

@Database(
    entities = [
        PodcastEntity::class,
        EpisodeEntity::class,
        UpNextEntity::class,
        BookmarkEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PodcastDatabase : RoomDatabase() {
    abstract fun podcastDao(): PodcastDao

    companion object {
        @Volatile private var instance: PodcastDatabase? = null

        fun get(context: Context): PodcastDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PodcastDatabase::class.java,
                    "zumusika_podcasts.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
            }
        }
    }
}
