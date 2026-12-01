package com.kaan.melo.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaan.melo.core.links.LinkParser
import com.kaan.melo.core.links.MusicSource
import com.kaan.melo.download.YoutubeAudioResolver
import com.kaan.melo.download.YoutubePlaylistItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

data class HomeUiState(
    val link: String = "",
    val title: String = "",
    val source: MusicSource? = null,
    val playlistTitle: String? = null,
    val playlistItems: List<YoutubePlaylistItem> = emptyList(),
    val resolvingPlaylist: Boolean = false
)

class HomeViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = mutableState.asStateFlow()

    fun onLinkChanged(link: String) {
        mutableState.update {
            it.copy(
                link = link,
                source = null,
                playlistTitle = null,
                playlistItems = emptyList(),
                resolvingPlaylist = false
            )
        }
    }

    fun onTitleChanged(title: String) {
        mutableState.update { it.copy(title = title) }
    }

    fun analyze(onMessage: (String) -> Unit) {
        val currentLink = mutableState.value.link.trim()
        val source = LinkParser.parse(currentLink)
        mutableState.update {
            it.copy(
                source = source,
                playlistTitle = null,
                playlistItems = emptyList(),
                resolvingPlaylist = false
            )
        }

        if (source == MusicSource.YOUTUBE && YoutubeAudioResolver.isPlaylistUrl(currentLink)) {
            mutableState.update { it.copy(resolvingPlaylist = true) }
            onMessage("Oynatma listesi çözümleniyor...")
            viewModelScope.launch {
                runCatching { withContext(Dispatchers.IO) { YoutubeAudioResolver.resolvePlaylist(currentLink) } }
                    .onSuccess { result ->
                        mutableState.update {
                            it.copy(
                                playlistTitle = result.title,
                                playlistItems = result.items,
                                resolvingPlaylist = false
                            )
                        }
                        onMessage(
                            if (result.items.isEmpty()) "Bu oynatma listesinde görüntülenebilir parça bulunamadı."
                            else "${result.items.size} parça listelendi. İndirme hakkına sahip olduğun parçaları tek tek seçebilirsin."
                        )
                    }
                    .onFailure { error ->
                        Timber.e(error, "Playlist resolution failed")
                        mutableState.update { it.copy(resolvingPlaylist = false) }
                        onMessage("Playlist çözümlenemedi: ${error.message ?: "YouTube geçici olarak yanıt vermedi."}")
                    }
            }
        } else {
            onMessage(
                when (source) {
                    null -> "Bu bağlantı tanınmadı. Doğrudan MP3, WAV, FLAC, M4A, OGG veya AAC dosyası deneyebilirsin."
                    MusicSource.DIRECT -> "Doğrudan ses dosyası algılandı. İndirmeyi başlatabilirsin."
                    MusicSource.YOUTUBE -> "YouTube videosu algılandı. Bağlantıyı çözümleyip işleme alabilirsin."
                    else -> "${source.displayName} bağlantısı tanındı. Bu servis için doğrudan ses dosyası indirme desteği bulunmuyor."
                }
            )
        }
    }
}
