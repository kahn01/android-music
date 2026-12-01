package com.kaan.melo.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kaan.melo.data.LibraryRepository
import com.kaan.melo.data.local.DownloadedTrack
import com.kaan.melo.data.local.MusicPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(private val repository: LibraryRepository) : ViewModel() {
    val tracks: StateFlow<List<DownloadedTrack>> =
        repository.observeTracks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<MusicPlaylist>> =
        repository.observePlaylists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun observePlaylistTrackIds(playlistId: Long) = repository.observePlaylistTrackIds(playlistId)

    fun updateArtwork(trackId: Long, url: String) {
        viewModelScope.launch(Dispatchers.IO) { repository.updateArtwork(trackId, url) }
    }

    fun removeMissingTrack(trackId: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteTrack(trackId) }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { repository.createPlaylist(name) }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repository.addTrackToPlaylist(playlistId, trackId) }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    /**
     * Removes tracks from the library database only.
     * Downloaded audio files are user data and must never be deleted by library actions.
     */
    fun deleteTracks(tracks: List<DownloadedTrack>) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteTracks(tracks.map { it.id })
        }
    }

    /** Removes a track's database entry without touching its audio file. */
    fun deleteTrack(track: DownloadedTrack) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteTrack(track.id)
        }
    }
}

class LibraryViewModelFactory(
    private val repository: LibraryRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(LibraryViewModel::class.java))
        return LibraryViewModel(repository) as T
    }
}
