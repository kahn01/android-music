package com.kaan.melo.data

import com.kaan.melo.data.local.DownloadedTrack
import com.kaan.melo.data.local.MeloDatabase
import com.kaan.melo.data.local.MusicPlaylist
import kotlinx.coroutines.flow.Flow

class LibraryRepository(database: MeloDatabase) {
    private val trackDao = database.downloadedTrackDao()
    private val playlistDao = database.playlistDao()

    fun observeTracks(): Flow<List<DownloadedTrack>> = trackDao.observeAll()
    fun observePlaylists(): Flow<List<MusicPlaylist>> = playlistDao.observePlaylists()

    suspend fun recordPlay(trackId: Long, playedAt: Long) = trackDao.recordPlay(trackId, playedAt)
}
