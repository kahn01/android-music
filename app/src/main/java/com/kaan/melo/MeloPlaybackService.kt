package com.kaan.melo

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * Owns the playback engine and MediaSession independently of the Activity.
 * Media3 publishes the system media notification and routes headset/lock-screen
 * controls through this session. The current queue and position are checkpointed
 * locally so a process restart can restore the listening session without a network
 * dependency. Restored queues start paused to avoid unexpected audio playback.
 */
class MeloPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private val queuePreferences by lazy {
        getSharedPreferences("durka_playback", MODE_PRIVATE)
    }
    private val handler = Handler(Looper.getMainLooper())
    private val checkpoint = object : Runnable {
        override fun run() {
            mediaSession?.player?.let(::persistQueue)
            handler.postDelayed(this, CHECKPOINT_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Timber.i("Durka playback service created")
        val player = ExoPlayer.Builder(this)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                setPauseAtEndOfMediaItems(false)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    true
                )
            }

        restoreQueue(player)
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                persistQueue(player)
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                persistQueue(player)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                persistQueue(player)
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                persistQueue(player)
            }
        })

        val settings = getSharedPreferences("durka_settings", MODE_PRIVATE)
        settings.edit().putInt("audio_session_id", player.audioSessionId).apply()
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
                settings.edit().putInt("audio_session_id", audioSessionId).apply()
            }
        })
        mediaSession = MediaSession.Builder(this, player).build()
        handler.postDelayed(checkpoint, CHECKPOINT_INTERVAL_MS)
    }

    private fun persistQueue(player: Player) {
        runCatching {
            val items = JSONArray()
            for (index in 0 until player.mediaItemCount) {
                val item = player.getMediaItemAt(index)
                val uri = item.localConfiguration?.uri?.toString() ?: continue
                val metadata = item.mediaMetadata
                items.put(JSONObject().apply {
                    put("id", item.mediaId)
                    put("uri", uri)
                    put("title", metadata.title?.toString().orEmpty())
                    put("artist", metadata.artist?.toString().orEmpty())
                    put("artwork", metadata.artworkUri?.toString().orEmpty())
                })
            }
            queuePreferences.edit()
                .putString(KEY_QUEUE, items.toString())
                .putInt(KEY_INDEX, player.currentMediaItemIndex)
                .putLong(KEY_POSITION, player.currentPosition.coerceAtLeast(0L))
                .apply()
        }.onFailure { Timber.w(it, "Could not checkpoint playback queue") }
    }

    private fun restoreQueue(player: ExoPlayer) {
        runCatching {
            val saved = queuePreferences.getString(KEY_QUEUE, null) ?: return
            val json = JSONArray(saved)
            val items = buildList {
                for (index in 0 until json.length()) {
                    val entry = json.optJSONObject(index) ?: continue
                    val uri = entry.optString("uri").takeIf { it.isNotBlank() } ?: continue
                    val metadata = MediaMetadata.Builder()
                        .setTitle(entry.optString("title"))
                        .setArtist(entry.optString("artist"))
                        .apply {
                            entry.optString("artwork").takeIf { it.isNotBlank() }?.let {
                                setArtworkUri(Uri.parse(it))
                            }
                        }
                        .build()
                    add(
                        MediaItem.Builder()
                            .setMediaId(entry.optString("id", index.toString()))
                            .setUri(Uri.parse(uri))
                            .setMediaMetadata(metadata)
                            .build()
                    )
                }
            }
            if (items.isEmpty()) return
            val startIndex = queuePreferences.getInt(KEY_INDEX, 0).coerceIn(items.indices)
            val position = queuePreferences.getLong(KEY_POSITION, 0L).coerceAtLeast(0L)
            player.setMediaItems(items, startIndex, position)
            player.prepare()
            player.pause()
            Timber.i("Restored %d playback queue items", items.size)
        }.onFailure { Timber.w(it, "Could not restore playback queue") }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        handler.removeCallbacks(checkpoint)
        mediaSession?.run {
            persistQueue(player)
            player.release()
            release()
        }
        mediaSession = null
        Timber.i("Durka playback service destroyed")
        super.onDestroy()
    }

    private companion object {
        const val KEY_QUEUE = "queue_json"
        const val KEY_INDEX = "queue_index"
        const val KEY_POSITION = "queue_position"
        const val CHECKPOINT_INTERVAL_MS = 15_000L
    }
}
