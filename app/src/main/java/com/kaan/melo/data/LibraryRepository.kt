package com.kaan.melo.data

import com.kaan.melo.data.local.DownloadedTrack
import com.kaan.melo.data.local.MeloDatabase
import com.kaan.melo.data.local.MusicPlaylist
import com.kaan.melo.data.local.PlaylistTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(database: MeloDatabase) {
    private val trackDao = database.downloadedTrackDao()
    private val playlistDao = database.playlistDao()

    fun observeTracks(): Flow<List<DownloadedTrack>> = trackDao.observeAll()
    fun observePlaylists(): Flow<List<MusicPlaylist>> = playlistDao.observePlaylists()
    fun observePlaylistTrackIds(playlistId: Long): Flow<Set<Long>> =
        playlistDao.observePlaylistTracks(playlistId).map { rows -> rows.map { it.trackId }.toSet() }

    suspend fun recordPlay(trackId: Long, playedAt: Long) = trackDao.recordPlay(trackId, playedAt)
    suspend fun updateArtwork(trackId: Long, url: String) = trackDao.updateArtwork(trackId, url)
    suspend fun deleteTrack(trackId: Long) = trackDao.deleteById(trackId)
    suspend fun deleteTracks(trackIds: List<Long>) = trackDao.deleteByIds(trackIds)
    suspend fun createPlaylist(name: String): Long = playlistDao.create(MusicPlaylist(name = name))
    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) =
        playlistDao.addTrack(PlaylistTrack(playlistId, trackId))
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) =
        playlistDao.removeTrack(playlistId, trackId)
    suspend fun deletePlaylist(playlistId: Long) = playlistDao.deletePlaylist(playlistId)
}
