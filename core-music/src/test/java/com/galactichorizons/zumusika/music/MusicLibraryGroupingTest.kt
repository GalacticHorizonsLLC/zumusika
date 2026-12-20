package com.galactichorizons.zumusika.music

import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.music.model.SongSortOrder
import com.galactichorizons.zumusika.music.repository.MusicLibraryRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class MusicLibraryGroupingTest {

    private val sampleSongs = listOf(
        Song(1, "Zebra", 2, 2024, 180_000, "/music/a/2.mp3", 0, 100, 10, "Alpha", 100, "Artist One", genreId = 1, genreName = "Rock"),
        Song(2, "Apple", 1, 2024, 240_000, "/music/a/1.mp3", 0, 200, 10, "Alpha", 100, "Artist One", genreId = 1, genreName = "Rock"),
        Song(3, "Middle", 1, 2022, 120_000, "/music/b/1.mp3", 0, 50, 20, "Beta", 200, "Artist Two", genreId = 2, genreName = "Jazz")
    )

    @Test
    fun sortSongs_titleAscAndDesc() {
        val asc = MusicLibraryRepository.sortSongs(sampleSongs, SongSortOrder.TITLE_ASC)
        assertEquals(listOf("Apple", "Middle", "Zebra"), asc.map { it.title })

        val desc = MusicLibraryRepository.sortSongs(sampleSongs, SongSortOrder.TITLE_DESC)
        assertEquals(listOf("Zebra", "Middle", "Apple"), desc.map { it.title })
    }

    @Test
    fun splitIntoAlbums_ordersByTrackNumber() {
        val albums = MusicLibraryRepository.splitIntoAlbums(sampleSongs)
        assertEquals(2, albums.size)
        val alpha = albums.first { it.title == "Alpha" }
        assertEquals(listOf("Apple", "Zebra"), alpha.songs.map { it.title })
        assertEquals(420_000L, alpha.totalDurationMs)
    }

    @Test
    fun splitIntoArtists_andFolders_groupCorrectly() {
        val albums = MusicLibraryRepository.splitIntoAlbums(sampleSongs)
        val artists = MusicLibraryRepository.splitIntoArtists(albums)
        assertEquals(2, artists.size)
        assertEquals(2, artists.first { it.name == "Artist One" }.songCount)

        val folders = MusicLibraryRepository.buildFolders(sampleSongs)
        assertEquals(2, folders.size)
        assertEquals(2, folders.first { it.name == "a" }.songCount)
    }
}
