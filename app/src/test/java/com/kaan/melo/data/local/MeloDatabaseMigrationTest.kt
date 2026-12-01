package com.kaan.melo.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MeloDatabaseMigrationTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()
    private val databaseName = "durka-migration-test.db"

    @Before fun createVersionOneDatabase() {
        context.deleteDatabase(databaseName)
        val file = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        legacy.execSQL(
            """CREATE TABLE downloaded_tracks (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                title TEXT NOT NULL,
                artist TEXT,
                sourceUrl TEXT NOT NULL,
                localPath TEXT NOT NULL,
                mimeType TEXT NOT NULL,
                addedAt INTEGER NOT NULL
            )"""
        )
        legacy.execSQL(
            """INSERT INTO downloaded_tracks
                (id, title, artist, sourceUrl, localPath, mimeType, addedAt)
                VALUES (1, 'Legacy track', 'Legacy artist',
                'https://example.com/legacy.mp3', '/legacy.mp3', 'audio/mpeg', 123)"""
        )
        legacy.version = 1
        legacy.close()
    }

    @After fun removeDatabase() {
        context.deleteDatabase(databaseName)
    }

    @Test fun migratesVersionOneToCurrentAndPreservesTrackData() = runBlocking {
        val migrated = Room.databaseBuilder(context, MeloDatabase::class.java, databaseName)
            .addMigrations(*MeloDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val legacyTrack = migrated.downloadedTrackDao().findById(1L)
            assertNotNull(legacyTrack)
            assertEquals("Legacy track", legacyTrack?.title)
            assertEquals(0, legacyTrack?.playCount)
            assertNull(legacyTrack?.artworkUrl)
            assertNull(legacyTrack?.lastPlayedAt)

            val playlistId = migrated.playlistDao().create(MusicPlaylist(name = "Migrated playlist"))
            assertEquals("Migrated playlist", migrated.playlistDao().getAllPlaylists().single().name)
            assertNotNull(playlistId)
        } finally {
            migrated.close()
        }
    }
}
