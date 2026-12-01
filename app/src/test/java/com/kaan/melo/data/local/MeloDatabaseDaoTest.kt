package com.kaan.melo.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MeloDatabaseDaoTest {
    private lateinit var database: MeloDatabase

    @Before fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MeloDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After fun closeDatabase() {
        database.close()
    }

    @Test fun downloadedTrackCanBeInsertedFoundAndUpdated() = runBlocking {
        val id = database.downloadedTrackDao().insert(
            DownloadedTrack(
                title = "Test track",
                artist = "Test artist",
                sourceUrl = "https://example.com/test.mp3",
                localPath = "/tmp/test.mp3",
                mimeType = "audio/mpeg"
            )
        )

        val stored = database.downloadedTrackDao().findById(id)
        assertNotNull(stored)
        assertEquals("Test track", stored?.title)

        database.downloadedTrackDao().recordPlay(id, 1234L)
        val updated = database.downloadedTrackDao().findById(id)
        assertEquals(1, updated?.playCount)
        assertEquals(1234L, updated?.lastPlayedAt)
    }

    @Test fun playlistCanBeCreatedAndLinkedToTrack() = runBlocking {
        val trackId = database.downloadedTrackDao().insert(
            DownloadedTrack(
                title = "Playlist track",
                sourceUrl = "https://example.com/playlist.mp3",
                localPath = "/tmp/playlist.mp3",
                mimeType = "audio/mpeg"
            )
        )
        val playlistId = database.playlistDao().create(MusicPlaylist(name = "Favorites"))
        database.playlistDao().addTrack(PlaylistTrack(playlistId, trackId, addedAt = 10L))

        val playlists = database.playlistDao().getAllPlaylists()
        val members = database.playlistDao().getPlaylistTracks(playlistId)
        assertEquals("Favorites", playlists.single().name)
        assertEquals(trackId, members.single().trackId)
    }
}
