package com.kaan.melo.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.kaan.melo.data.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    val currentTrackId: Long? = null,
    val isPlaying: Boolean = false,
    val sleepTimerMinutes: Int = 0
)

class PlayerViewModel(private val repository: LibraryRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = mutableState.asStateFlow()

    private var boundPlayer: Player? = null
    private var sleepTimerJob: Job? = null
    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            mutableState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId?.toLongOrNull()
            mutableState.update { it.copy(currentTrackId = id) }
            if (id != null) {
                viewModelScope.launch {
                    runCatching { repository.recordPlay(id, System.currentTimeMillis()) }
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                mutableState.update { it.copy(isPlaying = false) }
            }
        }
    }

    fun bind(player: Player?) {
        if (boundPlayer === player) return
        boundPlayer?.removeListener(listener)
        boundPlayer = player
        player?.addListener(listener)
        mutableState.update {
            it.copy(
                currentTrackId = player?.currentMediaItem?.mediaId?.toLongOrNull(),
                isPlaying = player?.isPlaying == true
            )
        }
    }

    fun selectTrack(trackId: Long) {
        mutableState.update { it.copy(currentTrackId = trackId) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val duration = minutes.coerceAtLeast(0)
        mutableState.update { it.copy(sleepTimerMinutes = duration) }
        if (duration > 0) {
            sleepTimerJob = viewModelScope.launch {
                delay(duration * 60_000L)
                boundPlayer?.pause()
                mutableState.update { it.copy(sleepTimerMinutes = 0, isPlaying = false) }
                sleepTimerJob = null
            }
        }
    }

    fun cancelSleepTimer() = setSleepTimer(0)

    fun clearSelection() {
        mutableState.update { it.copy(currentTrackId = null, isPlaying = false) }
    }

    override fun onCleared() {
        boundPlayer?.removeListener(listener)
        boundPlayer = null
        sleepTimerJob?.cancel()
        super.onCleared()
    }
}

class PlayerViewModelFactory(
    private val repository: LibraryRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(PlayerViewModel::class.java))
        return PlayerViewModel(repository) as T
    }
}
